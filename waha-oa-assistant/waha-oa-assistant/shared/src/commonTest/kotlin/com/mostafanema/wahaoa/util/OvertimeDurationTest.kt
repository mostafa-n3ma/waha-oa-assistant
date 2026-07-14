package com.mostafanema.wahaoa.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OvertimeDurationTest {
    @Test
    fun calculatesWholeHours() {
        assertEquals(8.0, overtimeDurationHours("08:00", "16:00"))
    }

    @Test
    fun calculatesPartialHours() {
        assertEquals(2.5, overtimeDurationHours("08:15", "10:45"))
    }

    @Test
    fun rejectsInvalidOrReversedRanges() {
        assertNull(overtimeDurationHours("16:00", "08:00"))
        assertNull(overtimeDurationHours("bad", "16:00"))
    }
}
