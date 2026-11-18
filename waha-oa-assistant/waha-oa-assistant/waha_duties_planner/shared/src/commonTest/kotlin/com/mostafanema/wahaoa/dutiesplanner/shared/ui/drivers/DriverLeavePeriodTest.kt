package com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class DriverLeavePeriodTest {
    @Test
    fun groupsAcrossMonthAndYearBoundariesWithoutJoiningGaps() {
        val dates = listOf("2027-01-02", "2026-12-31", "2027-01-01", "2027-01-01", "2027-01-04").map(LocalDate::parse)
        assertEquals(
            listOf(
                DriverLeavePeriod(LocalDate.parse("2026-12-31"), LocalDate.parse("2027-01-02")),
                DriverLeavePeriod(LocalDate.parse("2027-01-04"), LocalDate.parse("2027-01-04")),
            ),
            groupLeavePeriods(dates),
        )
    }

    @Test
    fun noLeaveHasNoPeriods() {
        assertEquals(emptyList(), groupLeavePeriods(emptyList()))
    }
}
