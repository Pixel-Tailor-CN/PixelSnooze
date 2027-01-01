package vip.mystery0.pixel.snooze.preferences

import android.content.Context
import androidx.core.content.edit
import vip.mystery0.pixel.snooze.holiday.HolidayDataConfig
import vip.mystery0.pixel.snooze.notification.AlarmDismissActionFinder

class UserPreferencesRepository(context: Context) {
    private val preferences = context.getSharedPreferences("pixel_snooze_preferences", Context.MODE_PRIVATE)

    fun keyword(): String {
        return preferences.getString(KEY_ALARM_KEYWORD, DEFAULT_KEYWORD) ?: DEFAULT_KEYWORD
    }

    fun updateKeyword(keyword: String) {
        preferences.edit { putString(KEY_ALARM_KEYWORD, keyword.trim()) }
    }

    fun dismissWords(): List<String> {
        val savedValue = preferences.getString(KEY_DISMISS_WORDS, null)
        return savedValue.toDismissWordList()
            .ifEmpty { AlarmDismissActionFinder.DEFAULT_DISMISS_WORDS }
    }

    fun dismissWordsText(): String {
        return dismissWords().joinToString("\n")
    }

    fun updateDismissWords(text: String) {
        val words =
            text.toDismissWordList().ifEmpty { AlarmDismissActionFinder.DEFAULT_DISMISS_WORDS }
        preferences.edit { putString(KEY_DISMISS_WORDS, words.joinToString("\n")) }
    }

    fun holidayDataUrl(): String {
        return preferences.getString(KEY_HOLIDAY_DATA_URL, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: HolidayDataConfig.DEFAULT_REMOTE_URL
    }

    fun isUsingDefaultHolidayDataUrl(): Boolean {
        return preferences.getString(KEY_HOLIDAY_DATA_URL, null).isNullOrBlank()
    }

    fun updateHolidayDataUrl(url: String) {
        val normalizedUrl = url.trim()
        preferences.edit {
            if (normalizedUrl.isEmpty() || normalizedUrl == HolidayDataConfig.DEFAULT_REMOTE_URL) {
                remove(KEY_HOLIDAY_DATA_URL)
            } else {
                putString(KEY_HOLIDAY_DATA_URL, normalizedUrl)
            }
        }
    }

    fun resetHolidayDataUrl() {
        preferences.edit {
            remove(KEY_HOLIDAY_DATA_URL)
            remove(KEY_LAST_HOLIDAY_SYNC_TIME)
            remove(KEY_REJECTED_HOLIDAY_DATA_TIME)
        }
    }

    fun isAutoUpdateHolidayEnabled(): Boolean {
        return preferences.getBoolean(KEY_AUTO_UPDATE_HOLIDAY, true)
    }

    fun updateAutoUpdateHolidayEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_AUTO_UPDATE_HOLIDAY, enabled) }
    }

    fun lastHolidaySyncTimeMillis(): Long {
        return preferences.getLong(KEY_LAST_HOLIDAY_SYNC_TIME, 0L)
    }

    fun updateLastHolidaySyncTimeMillis(timestamp: Long) {
        preferences.edit {
            putLong(KEY_LAST_HOLIDAY_SYNC_TIME, timestamp)
            remove(KEY_REJECTED_HOLIDAY_DATA_TIME)
        }
    }

    fun rejectedHolidayDataTimeMillis(): Long {
        return preferences.getLong(KEY_REJECTED_HOLIDAY_DATA_TIME, 0L)
    }

    fun markHolidayDataRejected(timestamp: Long) {
        preferences.edit { putLong(KEY_REJECTED_HOLIDAY_DATA_TIME, timestamp) }
    }

    fun hasSeenOnboardingGuide(): Boolean {
        return preferences.getBoolean(KEY_ONBOARDING_GUIDE_SEEN, false)
    }

    fun markOnboardingGuideSeen() {
        preferences.edit { putBoolean(KEY_ONBOARDING_GUIDE_SEEN, true) }
    }

    fun isHolidayReminderEnabled(): Boolean {
        return preferences.getBoolean(KEY_HOLIDAY_REMINDER_ENABLED, false)
    }

    fun updateHolidayReminderEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_HOLIDAY_REMINDER_ENABLED, enabled) }
    }

    fun holidayReminderHour(): Int {
        return preferences.getInt(KEY_HOLIDAY_REMINDER_HOUR, DEFAULT_REMINDER_HOUR)
    }

    fun holidayReminderMinute(): Int {
        return preferences.getInt(KEY_HOLIDAY_REMINDER_MINUTE, DEFAULT_REMINDER_MINUTE)
    }

    fun updateHolidayReminderTime(hour: Int, minute: Int) {
        preferences.edit {
            putInt(KEY_HOLIDAY_REMINDER_HOUR, hour)
            putInt(KEY_HOLIDAY_REMINDER_MINUTE, minute)
        }
    }

    companion object {
        const val DEFAULT_KEYWORD = "节假日闹钟"
        const val DEFAULT_REMINDER_HOUR = 20
        const val DEFAULT_REMINDER_MINUTE = 0
        private const val KEY_ALARM_KEYWORD = "alarm_keyword"
        private const val KEY_DISMISS_WORDS = "dismiss_words"
        private const val KEY_HOLIDAY_DATA_URL = "holiday_data_url"
        private const val KEY_AUTO_UPDATE_HOLIDAY = "auto_update_holiday"
        private const val KEY_LAST_HOLIDAY_SYNC_TIME = "last_holiday_sync_time"
        private const val KEY_REJECTED_HOLIDAY_DATA_TIME = "rejected_holiday_data_time"
        private const val KEY_ONBOARDING_GUIDE_SEEN = "onboarding_guide_seen"
        private const val KEY_HOLIDAY_REMINDER_ENABLED = "holiday_reminder_enabled"
        private const val KEY_HOLIDAY_REMINDER_HOUR = "holiday_reminder_hour"
        private const val KEY_HOLIDAY_REMINDER_MINUTE = "holiday_reminder_minute"
    }
}

internal fun String?.toDismissWordList(): List<String> {
    if (isNullOrBlank()) return emptyList()
    return split('\n', ',', '，', ';', '；', '、')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}
