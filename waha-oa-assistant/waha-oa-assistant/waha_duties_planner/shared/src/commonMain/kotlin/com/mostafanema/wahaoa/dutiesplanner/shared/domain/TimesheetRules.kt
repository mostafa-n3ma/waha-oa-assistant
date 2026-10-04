package com.mostafanema.wahaoa.dutiesplanner.shared.domain

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

data class PlannerTimesheetPeriod(
    val start: LocalDate,
    val endInclusive: LocalDate,
) {
    init {
        require(start <= endInclusive) { "Timesheet period cannot end before it starts." }
    }

    val dates: List<LocalDate>
        get() = (start.toEpochDays()..endInclusive.toEpochDays()).map(LocalDate::fromEpochDays)
}

enum class WahaDutyDateRule {
    REGULAR_ONLY,
    REGULAR_OR_OVERTIME,
    OVERTIME_ONLY,
}

fun LocalDate.toPlannerTimesheetPeriod(): PlannerTimesheetPeriod {
    val monthNumber = month.ordinal + 1
    val startsThisMonth = day >= 26
    val startMonth = if (startsThisMonth) year to monthNumber else previousMonth(year, monthNumber)
    val endMonth = if (startsThisMonth) nextMonth(year, monthNumber) else year to monthNumber
    return PlannerTimesheetPeriod(
        start = LocalDate(startMonth.first, startMonth.second, 26),
        endInclusive = LocalDate(endMonth.first, endMonth.second, 25),
    )
}

fun LocalDate.toCalendarMonthPeriod(): PlannerTimesheetPeriod = PlannerTimesheetPeriod(
    start = LocalDate(year, month, 1),
    endInclusive = LocalDate(year, month, month.daysInMonth(year)),
)

fun PlannerTimesheetPeriod.requiredRegularDutyDays(holidayDates: Set<LocalDate>): Int =
    dates.count { date -> !date.isDefaultWeekend() && date !in holidayDates }

fun completedRegularDutyDays(
    regularDutyDates: Collection<LocalDate>,
    leaveDates: Collection<LocalDate>,
): Int = (regularDutyDates + leaveDates).toSet().size

fun LocalDate.wahaDutyDateRule(holidayDates: Set<LocalDate>): WahaDutyDateRule = when {
    this in holidayDates -> WahaDutyDateRule.OVERTIME_ONLY
    isDefaultWeekend() -> WahaDutyDateRule.REGULAR_OR_OVERTIME
    else -> WahaDutyDateRule.REGULAR_ONLY
}

fun WahaDutyDateRule.allowedDutyTypes(): Set<WahaDutyType> = when (this) {
    WahaDutyDateRule.REGULAR_ONLY -> setOf(WahaDutyType.ON_DUTY)
    WahaDutyDateRule.REGULAR_OR_OVERTIME -> WahaDutyType.entries.toSet()
    WahaDutyDateRule.OVERTIME_ONLY -> setOf(WahaDutyType.OVERTIME)
}

fun LocalDate.isDefaultWeekend(): Boolean =
    dayOfWeek == DayOfWeek.FRIDAY || dayOfWeek == DayOfWeek.SATURDAY

private fun previousMonth(year: Int, month: Int): Pair<Int, Int> =
    if (month == 1) year - 1 to 12 else year to month - 1

private fun nextMonth(year: Int, month: Int): Pair<Int, Int> =
    if (month == 12) year + 1 to 1 else year to month + 1

private fun Month.daysInMonth(year: Int): Int = when (this) {
    Month.APRIL, Month.JUNE, Month.SEPTEMBER, Month.NOVEMBER -> 30
    Month.FEBRUARY -> if (year.isLeapYear()) 29 else 28
    else -> 31
}

private fun Int.isLeapYear(): Boolean = this % 400 == 0 || (this % 4 == 0 && this % 100 != 0)
