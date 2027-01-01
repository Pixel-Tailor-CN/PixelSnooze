package vip.mystery0.pixel.snooze.schedule

import java.time.LocalDate
import vip.mystery0.pixel.snooze.holiday.HolidayCalendar
import vip.mystery0.pixel.snooze.holiday.HolidayRepository
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestPreferencesRepository
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestState
import vip.mystery0.pixel.snooze.temporaryrest.isActive

class RestDayRepository(
    private val holidayRepository: HolidayRepository,
    private val schedulePreferencesRepository: RestSchedulePreferencesRepository,
    private val temporaryRestPreferencesRepository: TemporaryRestPreferencesRepository,
    private val todayProvider: () -> LocalDate = { LocalDate.now() }
) {
    fun isRestDay(): Boolean = evaluateToday().isRestDay

    fun evaluateToday(): TodayRestDecision = evaluateToday(
        todayProvider(), currentRule(), temporaryRestPreferencesRepository.currentState()
    ) { holidayRepository.currentCalendar() }

    // 首页传入已订阅的日历快照，冷启动时绝不阻塞主线程等待磁盘。
    fun evaluateToday(
        today: LocalDate,
        rule: RestScheduleRule,
        temporary: TemporaryRestState,
        calendar: () -> HolidayCalendar
    ): TodayRestDecision {
        val reason = when {
            temporary.isActive(today) -> RestReason.TEMPORARY_REST
            rule is RestScheduleRule.Custom -> {
                if (rule.isScheduleRestDay(today)) RestReason.CUSTOM_REST else RestReason.CUSTOM_UNMARKED
            }
            else -> {
                val data = calendar()
                when (today) {
                    in data.workdays -> RestReason.MAKEUP_WORKDAY
                    in data.holidays -> RestReason.HOLIDAY_REST
                    else -> if (rule.isScheduleRestDay(today)) RestReason.SCHEDULE_REST else RestReason.SCHEDULE_WORK
                }
            }
        }
        return TodayRestDecision(today, reason, rule, temporary)
    }

    fun currentRule(): RestScheduleRule {
        return schedulePreferencesRepository.currentRule()
    }
}

enum class RestReason(val rest: Boolean) {
    TEMPORARY_REST(true), CUSTOM_REST(true), CUSTOM_UNMARKED(false),
    MAKEUP_WORKDAY(false), HOLIDAY_REST(true), SCHEDULE_REST(true), SCHEDULE_WORK(false)
}

data class TodayRestDecision(
    val date: LocalDate,
    val reasonType: RestReason,
    val rule: RestScheduleRule,
    val temporary: TemporaryRestState
) {
    val isRestDay get() = reasonType.rest
    val title get() = if (isRestDay) "今天休息" else "今天上班"
    val label get() = when (reasonType) {
        RestReason.TEMPORARY_REST -> "临时休息"
        RestReason.CUSTOM_REST -> "手动标记"
        RestReason.CUSTOM_UNMARKED -> "未标记休息"
        RestReason.MAKEUP_WORKDAY -> "调休补班"
        RestReason.HOLIDAY_REST -> "法定节假日"
        RestReason.SCHEDULE_WORK -> "工作日"
        RestReason.SCHEDULE_REST -> rule.shortName()
    }
}
