package vip.mystery0.pixel.snooze.holiday

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import java.time.LocalDate
import java.util.concurrent.TimeUnit

internal enum class ScheduleReason { CHECK, EXTERNAL_SYNC, WORKER_FINISHED, RESET }

class HolidaySyncScheduler(
    private val context: Context,
    private val preferences: UserPreferencesRepository
) {
    // 由仓库的串行 IO 协程调用。返回 true 表示已有 Worker 正在执行。
    internal fun schedule(
        state: HolidayCalendarState,
        reason: ScheduleReason
    ): Boolean {
        val manager = WorkManager.getInstance(context)
        if (!preferences.isAutoUpdateHolidayEnabled()) {
            manager.cancelUniqueWork(WORK_NAME).result.get()
            return false
        }

        val active = manager.getWorkInfosForUniqueWork(WORK_NAME).get().firstOrNull {
            it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
        }
        val running = active?.state == WorkInfo.State.RUNNING
        if (running && reason == ScheduleReason.CHECK) return true

        val days = state.calendar.syncIntervalDays(LocalDate.now())
        val interval = TimeUnit.DAYS.toMillis(days)
        val now = System.currentTimeMillis()
        // 远端数据落后也算完成了一次检查，未来时间戳不参与节流。
        val lastCheck = listOf(state.lastSyncTimeMillis, preferences.rejectedHolidayDataTimeMillis())
            .filter { it in 1..now }
            .maxOrNull()
        val samePeriod = active?.periodicityInfo?.repeatIntervalMillis == interval

        if (samePeriod && reason == ScheduleReason.WORKER_FINISHED) return running
        val rebuild = !running && active != null &&
            (reason == ScheduleReason.RESET || active.nextScheduleTimeMillis > now + interval)
        if (samePeriod && reason == ScheduleReason.CHECK && !rebuild) return false

        if (rebuild) {
            // UPDATE 会沿用已执行次数和上次入队时间。恢复默认或时钟回拨时重新计时。
            manager.cancelUniqueWork(WORK_NAME).result.get()
        }

        val delay = when {
            lastCheck != null -> (interval - (now - lastCheck)).coerceAtLeast(0L)
            state.lastSyncTimeMillis == 0L && days == 7L -> interval
            else -> 0L
        }
        val builder = PeriodicWorkRequestBuilder<HolidaySyncWorker>(days, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        val policy = when {
            reason == ScheduleReason.WORKER_FINISHED && running -> {
                // 本轮结束后由 WorkManager 从完成时间开始按新周期计时。
                builder.clearNextScheduleTimeOverride()
                ExistingPeriodicWorkPolicy.UPDATE
            }
            active == null || rebuild -> {
                builder.setInitialDelay(delay, TimeUnit.MILLISECONDS)
                ExistingPeriodicWorkPolicy.KEEP
            }
            else -> {
                // 已运行过的任务会忽略初始延迟。零延迟表示尽早运行，仍遵守系统最小周期间隔。
                builder.setNextScheduleTimeOverride(now + delay)
                ExistingPeriodicWorkPolicy.UPDATE
            }
        }
        manager.enqueueUniquePeriodicWork(WORK_NAME, policy, builder.build()).result.get()
        return running
    }

    private companion object {
        const val WORK_NAME = "holiday_calendar_sync"
    }
}
