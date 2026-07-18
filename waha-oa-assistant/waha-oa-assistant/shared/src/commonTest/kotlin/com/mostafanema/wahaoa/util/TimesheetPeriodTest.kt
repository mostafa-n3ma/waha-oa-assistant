package com.mostafanema.wahaoa.util

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimesheetPeriodTest {
    @Test
    fun dateBeforeCutoffUsesPreviousMonth() {
        val period = LocalDate(2026, 7, 13).toTimesheetPeriod()

        assertEquals(LocalDate(2026, 6, 26), period.start)
        assertEquals(LocalDate(2026, 7, 25), period.endInclusive)
    }

    @Test
    fun dateOnCutoffStartsNewPeriod() {
        val period = LocalDate(2026, 7, 26).toTimesheetPeriod()

        assertEquals(LocalDate(2026, 7, 26), period.start)
        assertEquals(LocalDate(2026, 8, 25), period.endInclusive)
    }

    @Test
    fun yearBoundariesAreHandled() {
        assertEquals(
            DatePeriod(LocalDate(2025, 12, 26), LocalDate(2026, 1, 25)),
            LocalDate(2026, 1, 1).toTimesheetPeriod(),
        )
        assertEquals(
            DatePeriod(LocalDate(2026, 12, 26), LocalDate(2027, 1, 25)),
            LocalDate(2026, 12, 31).toTimesheetPeriod(),
        )
    }

    @Test
    fun overlapUsesActualActivityDatesAndIsInclusive() {
        val period = LocalDate(2026, 7, 13).toTimesheetPeriod()

        assertTrue(period.overlaps(LocalDate(2026, 6, 26)))
        assertTrue(period.overlaps(LocalDate(2026, 7, 25)))
        assertTrue(period.overlaps(LocalDate(2026, 6, 1), LocalDate(2026, 8, 1)))
        assertFalse(period.overlaps(LocalDate(2026, 7, 26)))
    }

    @Test
    fun twoPeriodWindowIncludesCurrentAndPreviousCompanyPeriods() {
        assertEquals(
            DatePeriod(LocalDate(2026, 5, 26), LocalDate(2026, 7, 25)),
            LocalDate(2026, 7, 18).toTwoTimesheetPeriodsWindow(),
        )
    }

    @Test
    fun twoPeriodWindowHandlesYearBoundary() {
        assertEquals(
            DatePeriod(LocalDate(2025, 11, 26), LocalDate(2026, 1, 25)),
            LocalDate(2026, 1, 10).toTwoTimesheetPeriodsWindow(),
        )
    }
}
