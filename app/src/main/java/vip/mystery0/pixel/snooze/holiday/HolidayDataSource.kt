package vip.mystery0.pixel.snooze.holiday

interface HolidayDataSource {
    fun loadCalendar(): HolidayCalendar
}

interface RefreshableHolidayDataSource : HolidayDataSource {
    fun downloadValidatedJson(remoteUrl: String): HolidayDownload?
    fun writeCache(content: String)
    fun clearCache()
}

data class HolidayDownload(val content: String, val calendar: HolidayCalendar)

data class HolidayRefreshResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val retryable: Boolean = false,
)
