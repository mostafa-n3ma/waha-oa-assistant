package com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DailyPlannerStateTest {
    @Test
    fun whatsAppRequestsRemoveTimestampsAndKeepMultilineMessagesTogether() {
        val requests = parseWhatsAppRequests(
            """
            [16/08/2026, 4:44:28 PM] طاهر بحلوك Se 😈: السلام عليكم
            سياره مستأجره بلا زحمه

            [16/08/2026, 4:45:09 PM] محمد مطر SE: السلام عليكم، احتاج سيارة باجر ان شاء الله
            """.trimIndent(),
        )

        assertEquals(2, requests.size)
        assertEquals("طاهر بحلوك Se 😈", requests[0].requesterName)
        assertEquals("السلام عليكم\nسياره مستأجره بلا زحمه", requests[0].message)
        assertEquals("محمد مطر SE", requests[1].requesterName)
        assertFalse(requests.any { it.message.contains("16/08/2026") })
    }

    @Test
    fun importedRequestsAreTemporaryChecklistStateAndDuplicatesAreIgnored() {
        val state = DailyPlannerState(sampleDailyPlannerState())
        val text = "[16/08/2026, 4:45:09 PM] محمد مطر SE: احتاج سيارة باجر"

        assertEquals(1, state.importWhatsAppRequests(text))
        assertEquals(0, state.importWhatsAppRequests(text))
        val request = state.uiState.requests.single()
        state.toggleRequest(request.id)

        assertTrue(state.uiState.requests.single().isCompleted)
    }

    @Test
    fun whatsAppIosDirectionMarksAndParagraphSeparatorsDoNotHideLaterMessages() {
        val copiedText =
            "[16/08/2026, 4:44:28 PM] First Person: First request" +
                '\u2028' +
                "\u200E[16/08/2026, 4:45:09 PM] Second Person: Second request" +
                '\u2029' +
                "\u2067[16/08/2026, 4:49:55 PM] Third Person: Third request"

        val requests = parseWhatsAppRequests(copiedText)

        assertEquals(3, requests.size)
        assertEquals(listOf("First Person", "Second Person", "Third Person"), requests.map { it.requesterName })
    }

    @Test
    fun completeSamplePlanPassesSaveValidation() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        assertTrue(state.validateForSave().isEmpty())
    }

    @Test
    fun assignedActiveWahaCarRequiresUserAndDestination() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        state.assignWahaDriver(carId = 7, driverId = 8)
        val issues = state.validateForSave()

        assertEquals(1, issues.size)
        assertEquals("Waha car 3275", issues.single().title)
        assertTrue(issues.single().description.contains("Used by and destination are required"))
    }

    @Test
    fun onDutyRentDriverRequiresUserAndDestination() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        state.updateRentStatus(driverId = 1, status = RentDutyStatus.ON_DUTY)
        val issues = state.validateForSave()

        assertEquals(1, issues.size)
        assertEquals("Rent driver Abbas Adnan", issues.single().title)
        assertTrue(issues.single().description.contains("Used by and destination are required"))
    }

    @Test
    fun selectedDriverIsRemovedFromOtherCarPickers() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        state.assignWahaDriver(carId = 7, driverId = 8)

        assertFalse(state.uiState.availableDriversFor(carId = 8).any { it.id == 8L })
        assertTrue(state.uiState.availableDriversFor(carId = 7).any { it.id == 8L })
    }

    @Test
    fun driverOnLeaveIsNeverAvailable() {
        val state = sampleDailyPlannerState()

        assertFalse(state.availableDriversFor(carId = 7).any { it.isOnLeave })
    }

    @Test
    fun repairTransferCannotHaveAUser() {
        val state = DailyPlannerState(sampleDailyPlannerState())
        val repairCar = state.uiState.wahaCars.first { it.carStatus == WahaCarStatus.BROKEN }

        state.updateWahaUser(repairCar.carId, "Civil")

        assertNull(state.uiState.wahaCars.first { it.carId == repairCar.carId }.usedBy)
    }

    @Test
    fun rentRestCountsAsAStatusAndClearsDutyFields() {
        val state = DailyPlannerState(sampleDailyPlannerState())
        val driverId = 3L

        state.updateRentStatus(driverId, RentDutyStatus.ON_REST)
        val result = state.uiState.rentDrivers.first { it.driverId == driverId }

        assertEquals(RentDutyStatus.ON_REST, result.dutyStatus)
        assertNull(result.dutyType)
        assertNull(result.usedBy)
        assertNull(result.destination)
    }

    @Test
    fun returningRentDriverToDutyDefaultsToInternal() {
        val state = DailyPlannerState(sampleDailyPlannerState())
        val driverId = 1L

        state.updateRentStatus(driverId, RentDutyStatus.ON_DUTY)

        assertEquals(RentDutyType.INTERNAL, state.uiState.rentDrivers.first { it.driverId == driverId }.dutyType)
    }

    @Test
    fun brokenCarBecomesRepairTransferAndCannotKeepUser() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        state.updateWahaCarStatus(carId = 1, status = WahaCarStatus.BROKEN)
        val result = state.uiState.wahaCars.first { it.carId == 1L }

        assertEquals(WahaCarStatus.BROKEN, result.carStatus)
        assertNull(result.usedBy)
        assertEquals("Repair shop", result.destination)
    }

    @Test
    fun carInRepairIsRemovedFromDailyPlan() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        state.updateWahaCarStatus(carId = 1, status = WahaCarStatus.IN_REPAIR)
        val result = state.uiState.wahaCars.first { it.carId == 1L }

        assertEquals(WahaCarStatus.IN_REPAIR, result.carStatus)
        assertNull(result.driverId)
        assertNull(result.usedBy)
        assertNull(result.destination)
    }

    @Test
    fun newSavedDestinationsAreSharedAndAddedToTheSelection() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        state.saveNewValue(SavedValueTarget.WahaDestination(carId = 7), "New Yard")
        state.saveNewValue(SavedValueTarget.WahaDestination(carId = 7), "CPF")

        assertTrue("New Yard" in state.uiState.savedDestinations)
        assertTrue("CPF" in state.uiState.savedDestinations)
        assertEquals("New Yard, CPF", state.uiState.wahaCars.first { it.carId == 7L }.destination)
    }

    @Test
    fun governmentHolidayForcesAssignedWahaDutiesToOvertime() {
        val holidayDate = LocalDate(2026, 8, 15)
        val state = DailyPlannerState(sampleDailyPlannerState())

        state.updateHolidays(listOf(PlannerHoliday(holidayDate, "Governorate holiday")))

        assertEquals(setOf(WahaDutyType.OVERTIME), state.uiState.allowedWahaDutyTypes)
        assertTrue(state.uiState.wahaCars.all { it.dutyType == WahaDutyType.OVERTIME })
    }

    @Test
    fun weekendAllowsEitherRegularOrOvertimeButNeverBothRecords() {
        val state = DailyPlannerState(sampleDailyPlannerState())

        assertEquals(WahaDutyType.entries.toSet(), state.uiState.allowedWahaDutyTypes)
        state.updateWahaDutyType(carId = 1, dutyType = WahaDutyType.OVERTIME)

        assertEquals(WahaDutyType.OVERTIME, state.uiState.wahaCars.first { it.carId == 1L }.dutyType)
    }

    @Test
    fun databaseDriverEditsReachPlannerAndKeepAssignmentsByWahaId() {
        val state = DailyPlannerState(sampleDailyPlannerState())
        val original = state.uiState.drivers.first()

        state.updateDrivers(
            state.uiState.drivers.map { driver ->
                if (driver.wahaId == original.wahaId) {
                    driver.copy(id = 900, englishName = "Updated Driver")
                } else {
                    driver
                }
            },
        )

        assertEquals("Updated Driver", state.uiState.drivers.first { it.wahaId == original.wahaId }.englishName)
        assertEquals(900L, state.uiState.wahaCars.first { it.driverId == 900L }.driverId)
    }

}
