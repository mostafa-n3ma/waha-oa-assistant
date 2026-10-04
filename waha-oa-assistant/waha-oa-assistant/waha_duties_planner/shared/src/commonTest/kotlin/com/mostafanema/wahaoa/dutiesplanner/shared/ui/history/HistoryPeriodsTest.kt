package com.mostafanema.wahaoa.dutiesplanner.shared.ui.history

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.DailyHistorySummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

class HistoryPeriodsTest {
    @Test
    fun groupsPlansIntoNewestCalendarMonthFirst() {
        val periods = groupHistoryByMonth(
            listOf(
                summary("2026-08-31"),
                summary("2026-09-02"),
                summary("2025-12-30"),
                summary("2026-09-20"),
            ),
        )

        assertEquals(listOf("2026-9", "2026-8", "2025-12"), periods.map { it.key })
        assertEquals(listOf(LocalDate(2026, 9, 20), LocalDate(2026, 9, 2)), periods.first().plans.map { it.date })
    }

    @Test
    fun periodUsesFirstAndLastCalendarDayIncludingLeapYear() {
        val period = groupHistoryByMonth(listOf(summary("2028-02-14"))).single()

        assertEquals(Month.FEBRUARY, period.month)
        assertEquals(LocalDate(2028, 2, 1), period.startDate)
        assertEquals(LocalDate(2028, 2, 29), period.endDate)
        assertEquals("February 2028", period.title)
    }

    private fun summary(date: String) = DailyHistorySummary(
        date = LocalDate.parse(date),
        wahaAssignments = 1,
        wahaOvertime = 0,
        rentOnDuty = 1,
        rentOnRest = 0,
        rentAbsent = 0,
        rentBaghdad = 0,
    )
}
