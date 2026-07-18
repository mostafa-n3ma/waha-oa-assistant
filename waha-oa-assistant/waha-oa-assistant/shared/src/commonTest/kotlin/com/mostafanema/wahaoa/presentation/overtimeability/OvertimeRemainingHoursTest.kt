package com.mostafanema.wahaoa.presentation.overtimeability

import com.mostafanema.wahaoa.domain.model.OvertimeCounters
import kotlin.test.Test
import kotlin.test.assertEquals

class OvertimeRemainingHoursTest {
    @Test
    fun calculatesRemainingNinetyDayAndYearHours() {
        val remaining = counters(last90Days = 32.0, currentYear = 32.0)
            .toOvertimeRemainingHours()

        assertEquals(8.0, remaining.last90Days)
        assertEquals(88.0, remaining.currentYear)
    }

    @Test
    fun remainingHoursNeverBecomeNegative() {
        val remaining = counters(last90Days = 42.0, currentYear = 125.0)
            .toOvertimeRemainingHours()

        assertEquals(0.0, remaining.last90Days)
        assertEquals(0.0, remaining.currentYear)
    }

    private fun counters(last90Days: Double, currentYear: Double) = OvertimeCounters(
        currentMonthHours = 0.0,
        last90DaysHours = last90Days,
        currentYearHours = currentYear,
        responsibleDepartmentLeader = "",
    )
}
