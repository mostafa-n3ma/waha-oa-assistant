package com.mostafanema.wahaoa.data.repository

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class OvertimePayloadTest {
    @Test
    fun serializesTheOaListRowFormat() {
        assertEquals(
            "2026/07/11`08:00`16:00`8`CRT Activities`",
            serializeOvertimeRow(
                date = LocalDate(2026, 7, 11),
                fromTime = "08:00",
                toTime = "16:00",
                durationHours = 8.0,
                description = "CRT Activities",
            ),
        )
    }

    @Test
    fun protectsTheOaRowDelimiter() {
        assertEquals(
            "2026/07/11`08:15`10:45`2.5`Work ' reason`",
            serializeOvertimeRow(
                date = LocalDate(2026, 7, 11),
                fromTime = "08:15",
                toTime = "10:45",
                durationHours = 2.5,
                description = "Work ` reason",
            ),
        )
    }
}
