package com.mostafanema.wahaoa.util

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnnualLeaveDatesTest {
    @Test
    fun durationIncludesStartAndEndDates() {
        assertEquals(
            5,
            annualLeaveDuration(LocalDate(2026, 7, 12), LocalDate(2026, 7, 16)),
        )
    }

    @Test
    fun durationRejectsEndBeforeStart() {
        assertNull(annualLeaveDuration(LocalDate(2026, 7, 16), LocalDate(2026, 7, 12)))
    }
}
