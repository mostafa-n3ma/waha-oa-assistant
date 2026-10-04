package com.mostafanema.wahaoa.dutiesplanner.shared.data.remote

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlannerRemoteModelsTest {
    @Test
    fun dailyPlanRpcPayloadIncludesRentRowsWithDatabaseColumnNames() {
        val record = rentRecord()
        val payload = Json.encodeToJsonElement(
            ReplaceDailyPlanParameters(
                date = record.date.toString(),
                waha = emptyList(),
                rent = listOf(record.toRemoteWrite(includeDate = false)),
            ),
        ).jsonObject

        val rentRows = payload.getValue("p_rent").jsonArray
        assertEquals(1, rentRows.size)
        val row = rentRows.single().jsonObject
        assertEquals("11", row.getValue("driver_id").jsonPrimitive.content)
        assertEquals("ON_DUTY", row.getValue("duty_status").jsonPrimitive.content)
        assertEquals("BAGHDAD", row.getValue("duty_type").jsonPrimitive.content)
        assertFalse("driverId" in row)
    }

    @Test
    fun remoteRentVerificationIgnoresIdsAndWhitespaceButDetectsMissingRows() {
        val expected = rentRecord()
        val stored = expected.copy(id = 91, usedBy = "  SE Department ")

        assertTrue(rentPlanMatches(listOf(stored), listOf(expected)))
        assertFalse(rentPlanMatches(emptyList(), listOf(expected)))
    }

    private fun rentRecord() = RentAssignmentHistoryEntity(
        driverId = 11,
        driverNameSnapshot = "Ali Hassan",
        carPlateSnapshot = "12892",
        date = LocalDate(2026, 9, 16),
        usedBy = "SE Department",
        destination = "Baghdad",
        dutyStatus = RentDutyStatus.ON_DUTY,
        dutyType = RentDutyType.BAGHDAD,
    )
}
