package vip.mystery0.pixel.snooze.holiday

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeParseException
import org.json.JSONException

class LocalFirstHolidayDataSource(
    private val context: Context,
    private val assetName: String = "holiday.json",
    private val cacheFileName: String = "holiday.json",
    private val preferences: UserPreferencesRepository
) : RefreshableHolidayDataSource {
    private val assetDataSource = AssetHolidayDataSource(context, assetName)

    override fun loadCalendar(): HolidayCalendar {
        val cacheFile = cacheFile()
        if (cacheFile.isFile) {
            val cachedCalendar = try {
                AssetHolidayDataSource.parse(cacheFile.readText(Charsets.UTF_8))
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                Log.w(TAG, "Cached holiday data is invalid", error)
                clearCache()
                null
            }
            if (cachedCalendar != null) {
                if (!preferences.isUsingDefaultHolidayDataUrl()) return cachedCalendar
                val bundled = assetDataSource.loadCalendar()
                if (!shouldPreferBundled(bundled, cachedCalendar, LocalDate.now().year)) {
                    return cachedCalendar
                }
                clearCache()
                return bundled
            }
        } else if (preferences.lastHolidaySyncTimeMillis() != 0L) {
            preferences.updateLastHolidaySyncTimeMillis(0L)
        }
        return assetDataSource.loadCalendar()
    }

    override fun downloadValidatedJson(remoteUrl: String): HolidayDownload? {
        val content = downloadRemoteHolidayJson(remoteUrl)
        val calendar = AssetHolidayDataSource.parse(content)
        // 先比较再落盘，避免用过期响应替换仍然可用的缓存。
        if (remoteUrl == HolidayDataConfig.DEFAULT_REMOTE_URL &&
            shouldPreferBundled(assetDataSource.loadCalendar(), calendar, LocalDate.now().year)
        ) return null
        return HolidayDownload(content, calendar)
    }

    override fun clearCache() {
        val target = cacheFile()
        if (target.isFile && !target.delete()) {
            Log.w(TAG, "Failed to delete cached holiday data")
        }
        preferences.updateLastHolidaySyncTimeMillis(0L)
    }

    private fun downloadRemoteHolidayJson(remoteUrl: String): String {
        val connection = URL(remoteUrl).openConnection() as HttpURLConnection
        connection.connectTimeout = NETWORK_TIMEOUT_MILLIS
        connection.readTimeout = NETWORK_TIMEOUT_MILLIS
        connection.requestMethod = "GET"
        return connection.use {
            if (responseCode !in 200..299) {
                throw UnexpectedHolidayResponseException(responseCode)
            }
            inputStream.bufferedReader(Charsets.UTF_8).use { reader -> reader.readText() }
        }
    }

    override fun writeCache(content: String) {
        val target = cacheFile()
        val temp = File(target.parentFile, "$cacheFileName.tmp")
        temp.writeText(content, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            temp.delete()
            error("Failed to replace holiday cache")
        }
    }

    private fun cacheFile(): File {
        return File(context.filesDir, cacheFileName)
    }

    companion object {
        private const val TAG = "HolidayDataSource"
        private const val NETWORK_TIMEOUT_MILLIS = 30_000
    }
}

internal fun shouldPreferBundled(
    bundled: HolidayCalendar,
    cached: HolidayCalendar,
    currentYear: Int
): Boolean {
    val available = bundled.populatedYears
    val existing = cached.populatedYears
    // 滚动更新会移除旧年份，不能仅因缓存缺少历史年份就丢弃新数据。
    for (year in currentYear..currentYear + 1) {
        if (year in available && year !in existing) return true
        if (year in existing && year !in available) return false
    }
    val newestBundled = available.maxOrNull() ?: return false
    val newestCached = existing.maxOrNull() ?: return true
    if (newestBundled != newestCached) return newestBundled > newestCached
    return cached.years.any { it.year in available && it.year !in existing }
}

private class UnexpectedHolidayResponseException(
    val responseCode: Int
) : IllegalStateException("Unexpected holiday response code: $responseCode")

internal fun Throwable.toHolidayRefreshErrorMessage(): String {
    return when (this) {
        is UnknownHostException -> "无法连接到数据源，请检查 URL 或网络连接"
        is SocketTimeoutException -> "连接数据源超时，请稍后重试"
        is UnexpectedHolidayResponseException -> "数据源响应异常（HTTP $responseCode）"
        is JSONException -> "响应内容不是有效的 Pixel Snooze 节假日 JSON"
        is DateTimeParseException -> "响应内容包含不符合 yyyy-MM-dd 格式的日期"
        is IOException -> "无法读取云端节假日数据"
        else -> "节假日数据不可用，请检查 URL 和 JSON 格式"
    }
}

private inline fun <T : HttpURLConnection, R> T.use(block: T.() -> R): R {
    return try {
        block()
    } finally {
        disconnect()
    }
}
