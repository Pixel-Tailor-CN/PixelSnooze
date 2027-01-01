package vip.mystery0.pixel.snooze.holiday

import java.time.LocalDate

data class HolidayCalendar(
    val years: List<HolidayYear>,
) {
    val holidays: Set<LocalDate> = years.flatMap { it.holidays }.toSet()
    val workdays: Set<LocalDate> = years.flatMap { it.workdays }.toSet()
    internal val populatedYears = years.filter { it.holidays.isNotEmpty() || it.workdays.isNotEmpty() }
        .map { it.year }.toSet()

    fun missingYears(today: LocalDate): List<Int> = buildList {
        if (today.year !in populatedYears) add(today.year)
        if (today.monthValue >= 11 && today.year + 1 !in populatedYears) add(today.year + 1)
    }

    fun syncIntervalDays(today: LocalDate): Long = if (missingYears(today).isEmpty()) 7L else 1L

    fun holidayCount(): Int = holidays.size

    fun workdayCount(): Int = workdays.size
}

data class HolidayYear(
    val year: Int,
    val holidays: Set<LocalDate>,
    val workdays: Set<LocalDate> = emptySet(),
) {
    fun holidayCount(): Int = holidays.size

    fun workdayCount(): Int = workdays.size
}
