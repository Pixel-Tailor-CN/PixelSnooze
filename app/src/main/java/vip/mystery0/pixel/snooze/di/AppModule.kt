package vip.mystery0.pixel.snooze.di

import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import vip.mystery0.pixel.snooze.history.AlarmHistoryRepository
import vip.mystery0.pixel.snooze.holiday.HolidayRepository
import vip.mystery0.pixel.snooze.holiday.HolidaySyncScheduler
import vip.mystery0.pixel.snooze.holiday.LocalFirstHolidayDataSource
import vip.mystery0.pixel.snooze.holiday.RefreshableHolidayDataSource
import vip.mystery0.pixel.snooze.notification.AlarmDismissActionFinder
import vip.mystery0.pixel.snooze.notification.AlarmNotificationParser
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.reminder.HolidayReminderNotification
import vip.mystery0.pixel.snooze.reminder.HolidayReminderScheduler
import vip.mystery0.pixel.snooze.schedule.RestDayRepository
import vip.mystery0.pixel.snooze.schedule.RestSchedulePreferencesRepository
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestPreferencesRepository
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestManager
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestStatusNotification

val appModule = module {
    single<RefreshableHolidayDataSource> {
        val preferences = get<UserPreferencesRepository>()
        LocalFirstHolidayDataSource(
            context = androidContext(),
            preferences = preferences
        )
    }
    single { HolidaySyncScheduler(androidContext(), get()) }
    single { HolidayRepository(androidContext(), get(), get(), get()) }
    single { RestSchedulePreferencesRepository(androidContext()) }
    single { TemporaryRestPreferencesRepository(androidContext()) }
    single { TemporaryRestStatusNotification(androidContext()) }
    single { TemporaryRestManager(androidContext(), get(), get()) }
    single { RestDayRepository(get(), get(), get()) }
    single { AlarmNotificationParser() }
    single { AlarmDismissActionFinder() }
    single { UserPreferencesRepository(androidContext()) }
    single { AlarmHistoryRepository(androidContext()) }
    single { HolidayReminderNotification(androidContext()) }
    single { HolidayReminderScheduler(androidContext(), get()) }
}
