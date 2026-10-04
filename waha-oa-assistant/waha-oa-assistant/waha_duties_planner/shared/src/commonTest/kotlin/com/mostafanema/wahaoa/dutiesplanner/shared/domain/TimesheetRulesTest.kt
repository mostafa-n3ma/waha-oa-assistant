package com.mostafanema.wahaoa.dutiesplanner.shared.domain

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class TimesheetRulesTest {
    private val period = PlannerTimesheetPeriod(
        start = LocalDate(2026, 7, 26),
        endInclusive = LocalDate(2026, 8, 25),
    )

    @Test
    fun requiredDaysExcludeUniqueWeekendAndHolidayDates() {
        val holidays = setOf(
            LocalDate(2026, 8, 3),
            LocalDate(2026, 8, 4),
            LocalDate(2026, 8, 5),
        )

        assertEquals(31, period.dates.size)
        assertEquals(20, period.requiredRegularDutyDays(holidays))
    }

    @Test
    fun holidayOverlappingWeekendIsSubtractedOnlyOnce() {
        val fridayHoliday = setOf(LocalDate(2026, 7, 31))

        assertEquals(23, period.requiredRegularDutyDays(fridayHoliday))
    }

    @Test
    fun regularDutyAndLeaveAreCreditsButOvertimeIsNotPartOfTheInput() {
        assertEquals(
            3,
            completedRegularDutyDays(
                regularDutyDates = listOf(LocalDate(2026, 8, 1), LocalDate(2026, 8, 2)),
                leaveDates = listOf(LocalDate(2026, 8, 2), LocalDate(2026, 8, 3)),
            ),
        )
    }

    @Test
    fun normalWeekendAndHolidayDatesExposeCorrectDutyChoices() {
        val holiday = LocalDate(2026, 8, 3)
        val holidays = setOf(holiday)

        assertEquals(setOf(WahaDutyType.ON_DUTY), LocalDate(2026, 8, 2).wahaDutyDateRule(holidays).allowedDutyTypes())
        assertEquals(WahaDutyType.entries.toSet(), LocalDate(2026, 8, 1).wahaDutyDateRule(holidays).allowedDutyTypes())
        assertEquals(setOf(WahaDutyType.OVERTIME), holiday.wahaDutyDateRule(holidays).allowedDutyTypes())
    }

    @Test
    fun rentReportUsesTheFullCalendarMonth() {
        val september = LocalDate(2026, 9, 18).toCalendarMonthPeriod()
        val leapFebruary = LocalDate(2028, 2, 10).toCalendarMonthPeriod()

        assertEquals(LocalDate(2026, 9, 1), september.start)
        assertEquals(LocalDate(2026, 9, 30), september.endInclusive)
        assertEquals(30, september.dates.size)
        assertEquals(LocalDate(2028, 2, 29), leapFebruary.endInclusive)
    }
}
