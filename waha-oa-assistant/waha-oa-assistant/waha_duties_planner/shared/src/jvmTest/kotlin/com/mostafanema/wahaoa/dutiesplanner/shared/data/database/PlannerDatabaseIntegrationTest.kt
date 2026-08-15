package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PlannerDatabaseIntegrationTest {
    @Test
    fun storesAndReplacesOneCompleteDailyHistorySnapshot() = runBlocking {
        val databasePath = "${System.getProperty("java.io.tmpdir")}/planner-${System.nanoTime()}.db"
        val database = createWahaDutiesPlannerDatabase(databasePath)

        try {
            val dao = database.plannerDao()
            val date = LocalDate(2026, 8, 8)

            val wahaDriverId = dao.upsertWahaDriver(
                WahaDriverEntity(
                    wahaId = "1310",
                    englishName = "Adel Khayoon Meraid",
                    arabicName = "عادل خيون",
                    phone = "000",
                ),
            )
            val carId = dao.upsertWahaCar(
                WahaCarEntity(
                    type = WahaCarType.LAND_CRUISER,
                    plateNumber = "147",
                    status = WahaCarStatus.ACTIVE,
                ),
            )
            val rentDriverId = dao.upsertRentDriver(
                RentDriverEntity(
                    englishName = "Hadi Saleh",
                    arabicName = "هادي صالح",
                    phone = "111",
                    carPlateNumber = "34181",
                ),
            )

            dao.upsertFuelRefill(CarFuelRefillEntity(carId = carId, refillDate = date))
            assertEquals(date, dao.observeLatestFuelRefillDate(carId).first())
            assertEquals(date, dao.observeWahaCarDirectory().first().single().lastFuelRefillDate)

            dao.saveWahaCar(
                WahaCarEntity(
                    id = carId,
                    type = WahaCarType.LAND_CRUISER,
                    plateNumber = "147",
                    status = WahaCarStatus.BROKEN,
                ),
            )
            assertEquals(WahaCarStatus.BROKEN, dao.observeWahaCarDirectory().first().single().status)
            val newerRefillDate = LocalDate(2026, 8, 11)
            dao.recordFuelRefill(carId, newerRefillDate)
            assertEquals(newerRefillDate, dao.observeWahaCarDirectory().first().single().lastFuelRefillDate)

            val holidayDate = LocalDate(2026, 8, 9)
            dao.upsertHoliday(PlannerHolidayEntity(date = holidayDate, name = "Governorate holiday"))
            assertTrue(dao.isHoliday(holidayDate))
            assertEquals("Governorate holiday", dao.observeHolidays(holidayDate, holidayDate).first().single().name)

            dao.upsertWahaDriverLeave(WahaDriverLeaveEntity(driverId = wahaDriverId, date = date))
            assertTrue(dao.isWahaDriverOnLeave(wahaDriverId, date))
            assertFalse(dao.observeAvailableWahaDrivers(date).first().any { it.id == wahaDriverId })
            dao.deleteWahaDriverLeave(wahaDriverId, date)

            dao.replaceHistoryForDate(
                date = date,
                wahaRecords = listOf(
                    WahaAssignmentHistoryEntity(
                        driverId = wahaDriverId,
                        driverWahaIdSnapshot = "1310",
                        driverNameSnapshot = "Adel Khayoon Meraid",
                        date = date,
                        carId = carId,
                        carPlateSnapshot = "147",
                        carTypeSnapshot = WahaCarType.LAND_CRUISER,
                        usedBy = "Wang",
                        destination = "CPF",
                        dutyType = WahaDutyType.OVERTIME,
                    ),
                ),
                rentRecords = listOf(
                    RentAssignmentHistoryEntity(
                        driverId = rentDriverId,
                        driverNameSnapshot = "Hadi Saleh",
                        carPlateSnapshot = "34181",
                        date = date,
                        usedBy = null,
                        destination = null,
                        dutyStatus = RentDutyStatus.ON_REST,
                        dutyType = null,
                    ),
                ),
            )

            assertEquals(WahaDutyTotals(regularDutyDays = 0, overtimeDays = 1), dao.observeWahaDutyTotals(wahaDriverId, date, date).first())
            assertEquals(
                DailyHistorySummary(
                    date = date,
                    wahaAssignments = 1,
                    wahaOvertime = 1,
                    rentOnDuty = 0,
                    rentOnRest = 1,
                    rentAbsent = 0,
                    rentBaghdad = 0,
                ),
                dao.observeDailyHistorySummaries().first().single(),
            )
            val storedWaha = dao.observeWahaHistory(date).first().single()
            dao.saveWahaHistoryRecord(storedWaha.copy(usedBy = "Civil", destination = "FSF"))
            val editedWaha = dao.observeWahaHistory(date).first().single()
            assertEquals("Civil", editedWaha.usedBy)

            val storedRent = dao.observeRentHistory(date).first().single()
            dao.saveRentHistoryRecord(storedRent.copy(dutyStatus = RentDutyStatus.ABSENT))
            assertEquals(RentDutyStatus.ABSENT, dao.observeRentHistory(date).first().single().dutyStatus)
            assertEquals(null, dao.observeRentHistory(date).first().single().usedBy)

            val addedRecordDate = LocalDate(2026, 8, 11)
            dao.saveWahaHistoryRecord(
                editedWaha.copy(id = 0, date = addedRecordDate, dutyType = WahaDutyType.ON_DUTY),
            )
            val addedWaha = dao.observeWahaHistory(addedRecordDate).first().single()
            assertEquals("Civil", addedWaha.usedBy)
            dao.deleteWahaHistoryRecord(addedWaha.id)
            assertTrue(dao.observeWahaHistory(addedRecordDate).first().isEmpty())

            dao.saveRentHistoryRecord(
                storedRent.copy(id = 0, date = addedRecordDate, dutyStatus = RentDutyStatus.ON_REST),
            )
            val addedRent = dao.observeRentHistory(addedRecordDate).first().single()
            dao.deleteRentHistoryRecord(addedRent.id)
            assertTrue(dao.observeRentHistory(addedRecordDate).first().isEmpty())
            assertEquals(
                RentAttendanceTotals(countedAttendanceDays = 0, absentDays = 1, baghdadDays = 0),
                dao.observeRentAttendanceTotals(rentDriverId, date, date).first(),
            )

            val baghdadDate = LocalDate(2026, 8, 10)
            dao.replaceHistoryForDate(
                date = baghdadDate,
                wahaRecords = emptyList(),
                rentRecords = listOf(
                    RentAssignmentHistoryEntity(
                        driverId = rentDriverId,
                        driverNameSnapshot = "Hadi Saleh",
                        carPlateSnapshot = "34181",
                        date = baghdadDate,
                        usedBy = "Control",
                        destination = "Baghdad",
                        dutyStatus = RentDutyStatus.ON_DUTY,
                        dutyType = RentDutyType.BAGHDAD,
                    ),
                ),
            )
            val rentDirectory = dao.observeRentDriverDirectory(date, baghdadDate).first().single()
            assertEquals(0L, rentDirectory.internalDutyDays)
            assertEquals(1L, rentDirectory.baghdadDutyDays)
            assertEquals(0L, rentDirectory.onRestDays)
            assertEquals(1L, rentDirectory.absentDays)

            assertFailsWith<IllegalArgumentException> {
                dao.replaceHistoryForDate(
                    date = holidayDate,
                    wahaRecords = listOf(
                        WahaAssignmentHistoryEntity(
                            driverId = wahaDriverId,
                            driverWahaIdSnapshot = "1310",
                            driverNameSnapshot = "Adel Khayoon Meraid",
                            date = holidayDate,
                            carId = carId,
                            carPlateSnapshot = "147",
                            carTypeSnapshot = WahaCarType.LAND_CRUISER,
                            usedBy = "Wang",
                            destination = "CPF",
                            dutyType = WahaDutyType.ON_DUTY,
                        ),
                    ),
                    rentRecords = emptyList(),
                )
            }

            dao.replaceHistoryForDate(date, wahaRecords = emptyList(), rentRecords = emptyList())
            assertTrue(dao.observeWahaHistory(date).first().isEmpty())
            assertTrue(dao.observeRentHistory(date).first().isEmpty())
        } finally {
            database.close()
            File(databasePath).delete()
            File("$databasePath-shm").delete()
            File("$databasePath-wal").delete()
        }
    }
}
