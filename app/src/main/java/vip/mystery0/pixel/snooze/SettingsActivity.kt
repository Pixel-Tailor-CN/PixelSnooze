package vip.mystery0.pixel.snooze

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import org.koin.android.ext.android.inject
import vip.mystery0.pixel.snooze.holiday.HolidayRepository
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.reminder.HolidayReminderNotification
import vip.mystery0.pixel.snooze.reminder.HolidayReminderScheduler
import vip.mystery0.pixel.snooze.ui.settings.SettingsScreen
import vip.mystery0.pixel.snooze.ui.settings.SourceUpdateState
import vip.mystery0.pixel.snooze.ui.theme.PixelSnoozeTheme

class SettingsActivity : ComponentActivity() {
    private val holidayRepository: HolidayRepository by inject()
    private val preferencesRepository: UserPreferencesRepository by inject()
    private val holidayReminderScheduler: HolidayReminderScheduler by inject()

    private val notification: HolidayReminderNotification by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sourceUpdate = ViewModelProvider(this)[SourceUpdateState::class.java]
        setContent {
            PixelSnoozeTheme {
                SettingsScreen(
                    holidayRepository = holidayRepository,
                    preferencesRepository = preferencesRepository,
                    holidayReminderScheduler = holidayReminderScheduler,
                    notification = notification,
                    sourceUpdate = sourceUpdate,
                    onNavigateBack = { finish() }
                )
            }
        }
    }
}
