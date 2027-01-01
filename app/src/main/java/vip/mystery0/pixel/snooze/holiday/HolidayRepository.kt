package vip.mystery0.pixel.snooze.holiday

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.widget.HolidaySnoozeWidgetReceiver
import java.time.LocalDate
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

data class HolidayCalendarState(val calendar: HolidayCalendar, val lastSyncTimeMillis: Long)

class HolidayRepository(
    private val context: Context,
    private val dataSource: RefreshableHolidayDataSource,
    private val preferences: UserPreferencesRepository,
    private val scheduler: HolidaySyncScheduler
) {
    // 状态与文件提交都在串行队列上完成。网络下载单独执行，不阻塞开关或地址切换。
    private val serial = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + serial)
    private val state = MutableStateFlow<HolidayCalendarState?>(null)
    val calendarState = state.asStateFlow()
    private val initialLoad = CompletableFuture.supplyAsync({
        val calendar = dataSource.loadCalendar()
        HolidayCalendarState(calendar, preferences.lastHolidaySyncTimeMillis()).also { state.value = it }
    }, serial.asExecutor())

    private var sourceVersion = 0L
    private var inFlight: Refresh? = null

    private class Refresh(val url: String, val version: Long, var manual: Boolean, var worker: Boolean) {
        lateinit var result: Deferred<HolidayRefreshResult>
    }

    // 首页只订阅状态。同步读取者在首次加载完成前不能用空日历判断今天是否休息。
    private fun snapshot(): HolidayCalendarState = state.value ?: initialLoad.join()

    fun currentCalendar(): HolidayCalendar = snapshot().calendar

    fun isHoliday(): Boolean = LocalDate.now() in currentCalendar().holidays

    fun setAutoUpdateEnabled(enabled: Boolean) {
        preferences.updateAutoUpdateHolidayEnabled(enabled)
        scope.launch { checkForRefresh() }
    }

    fun refreshIfNeeded() {
        scope.launch { checkForRefresh() }
    }

    private fun checkForRefresh() {
        if (!preferences.isAutoUpdateHolidayEnabled() || !isDue(periodic = false)) {
            schedule(ScheduleReason.CHECK)
            return
        }
        val offline = context.getSystemService(ConnectivityManager::class.java)?.activeNetwork == null
        val running = schedule(ScheduleReason.CHECK)
        if (!offline && !running) refreshCurrent()
    }

    private fun isDue(periodic: Boolean): Boolean {
        val days = currentCalendar().syncIntervalDays(LocalDate.now())
        val intervalMillis = TimeUnit.DAYS.toMillis(days)
        val now = System.currentTimeMillis()
        val lastSync = snapshot().lastSyncTimeMillis
        val elapsed = now - lastSync
        if (lastSync > 0 && elapsed in 0 until intervalMillis) return false
        if (lastSync == 0L && !periodic && days == 7L) return false
        val rejected = preferences.rejectedHolidayDataTimeMillis()
        return rejected == 0L || now - rejected !in 0 until intervalMillis
    }

    // 仅真实的网络、解析或写入错误需要退避。关闭开关、旧请求失效都正常结束。
    suspend fun runPeriodicSync(): Boolean = withContext(serial) {
        if (!preferences.isAutoUpdateHolidayEnabled()) return@withContext true
        val result = if (isDue(periodic = true)) refreshCurrent(worker = true).await() else null
        if (!preferences.isAutoUpdateHolidayEnabled()) return@withContext true
        schedule(ScheduleReason.WORKER_FINISHED)
        result?.retryable != true
    }

    fun refreshFromRemote(): Deferred<HolidayRefreshResult> = scope.async {
        refreshCurrent(manual = true).await()
    }

    private fun refreshCurrent(
        manual: Boolean = false,
        worker: Boolean = false
    ): Deferred<HolidayRefreshResult> {
        val url = preferences.holidayDataUrl()
        inFlight?.let {
            if (it.url == url && it.version == sourceVersion) {
                if (manual) it.manual = true
                if (worker) it.worker = true
                return it.result
            }
        }
        val request = Refresh(url, sourceVersion, manual, worker)
        inFlight = request
        request.result = scope.async {
            try {
                downloadAndApply(request, switching = false)
            } finally {
                if (inFlight === request) inFlight = null
            }
        }
        return request.result
    }

    fun switchSource(url: String): Deferred<HolidayRefreshResult> = scope.async {
        if (url == preferences.holidayDataUrl()) {
            refreshCurrent(manual = true).await()
        } else {
            // 新地址的探测不占用当前数据源的请求，失败时也不会改变版本。
            downloadAndApply(Refresh(url, sourceVersion, manual = true, worker = false), switching = true)
        }
    }

    private suspend fun downloadAndApply(request: Refresh, switching: Boolean): HolidayRefreshResult {
        return try {
            val download = withContext(Dispatchers.IO) { dataSource.downloadValidatedJson(request.url) }
            if (request.version != sourceVersion) return HolidayRefreshResult(false, "数据源已更改")
            if (!request.manual && !preferences.isAutoUpdateHolidayEnabled()) {
                return HolidayRefreshResult(false, "自动更新已关闭")
            }
            if (download == null) {
                // 远端落后时只记录节流时间，不能把内置数据标成云端已更新。
                if (!switching) {
                    preferences.markHolidayDataRejected(System.currentTimeMillis())
                    if (!request.worker) schedule(ScheduleReason.EXTERNAL_SYNC)
                }
                return HolidayRefreshResult(false, "云端日历不如内置数据完整，已保留本地数据")
            }

            dataSource.writeCache(download.content)
            if (switching) {
                preferences.updateHolidayDataUrl(request.url)
                sourceVersion++
            }
            val now = System.currentTimeMillis()
            preferences.updateLastHolidaySyncTimeMillis(now)
            publishCalendar(HolidayCalendarState(download.calendar, now))
            if (!request.worker) schedule(ScheduleReason.EXTERNAL_SYNC)
            HolidayRefreshResult(true)
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            if (request.version != sourceVersion) return HolidayRefreshResult(false, "数据源已更改")
            Log.w(TAG, "Remote holiday update failed", error)
            HolidayRefreshResult(false, error.toHolidayRefreshErrorMessage(), retryable = true)
        }
    }

    fun resetToDefault(): Deferred<HolidayRefreshResult> = scope.async {
        try {
            dataSource.clearCache()
            preferences.resetHolidayDataUrl()
            sourceVersion++
            publishCalendar(HolidayCalendarState(dataSource.loadCalendar(), 0L))
            schedule(ScheduleReason.RESET)
            HolidayRefreshResult(true)
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            Log.e(TAG, "Failed to restore default holiday data", error)
            HolidayRefreshResult(false, "无法恢复默认节假日数据，请稍后重试")
        }
    }

    private fun schedule(reason: ScheduleReason): Boolean {
        return try {
            scheduler.schedule(snapshot(), reason)
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            Log.e(TAG, "Failed to schedule holiday sync", error)
            false
        }
    }

    private fun publishCalendar(updated: HolidayCalendarState) {
        state.value = updated
        context.sendBroadcast(
            Intent(context, HolidaySnoozeWidgetReceiver::class.java)
                .setAction(HolidaySnoozeWidgetReceiver.ACTION_REFRESH_WIDGET)
        )
    }

    private companion object {
        const val TAG = "HolidayRepository"
    }
}
