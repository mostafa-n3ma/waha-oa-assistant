package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlannerDriverCrudIntegrationTest {
    @Test
    fun rentHistoryUsesPersistedDriverOrderForPreviewAndImages() = runBlocking {
        val databasePath = "${System.getProperty("java.io.tmpdir")}/planner-rent-order-${System.nanoTime()}.db"
        val database = createWahaDutiesPlannerDatabase(databasePath)
        try {
            val dao = database.plannerDao()
            val alphabeticFirstId = dao.saveRentDriver(
                RentDriverEntity(
                    englishName = "Alpha Driver",
                    arabicName = "الفا",
                    phone = "1",
                    carPlateNumber = "R-1",
                    displayOrder = 1,
                ),
            )
            val arrangedFirstId = dao.saveRentDriver(
                RentDriverEntity(
                    englishName = "Zulu Driver",
                    arabicName = "زولو",
                    phone = "2",
                    carPlateNumber = "R-2",
                    displayOrder = 0,
                ),
            )
            val date = LocalDate(2026, 8, 17)
            dao.replaceHistoryForDate(
                date = date,
                wahaRecords = emptyList(),
                rentRecords = listOf(
                    RentAssignmentHistoryEntity(
                        driverId = alphabeticFirstId,
                        driverNameSnapshot = "Alpha Driver",
                        carPlateSnapshot = "R-1",
                        date = date,
                        usedBy = "Team",
                        destination = "Site",
                        dutyStatus = RentDutyStatus.ON_DUTY,
                        dutyType = RentDutyType.INTERNAL,
                    ),
                    RentAssignmentHistoryEntity(
                        driverId = arrangedFirstId,
                        driverNameSnapshot = "Zulu Driver",
                        carPlateSnapshot = "R-2",
                        date = date,
                        usedBy = "Team",
                        destination = "Site",
                        dutyStatus = RentDutyStatus.ON_DUTY,
                        dutyType = RentDutyType.INTERNAL,
                    ),
                ),
            )

            assertEquals(
                listOf("Zulu Driver", "Alpha Driver"),
                dao.observeRentHistory(date).first().map { it.driverNameSnapshot },
            )

            val nextMonthDate = LocalDate(2026, 9, 1)
            dao.replaceHistoryForDate(
                date = nextMonthDate,
                wahaRecords = emptyList(),
                rentRecords = listOf(
                    RentAssignmentHistoryEntity(
                        driverId = arrangedFirstId,
                        driverNameSnapshot = "Zulu Driver",
                        carPlateSnapshot = "R-2",
                        date = nextMonthDate,
                        usedBy = null,
                        destination = null,
                        dutyStatus = RentDutyStatus.ON_REST,
                        dutyType = null,
                    ),
                ),
            )
            assertEquals(
                listOf("2026-09", "2026-08"),
                dao.observeRentHistoryMonthKeys().first(),
            )
        } finally {
            database.close()
            File(databasePath).delete()
            File("$databasePath-shm").delete()
            File("$databasePath-wal").delete()
        }
    }

    @Test
    fun createsEditsValidatesAndSafelyDeletesDrivers() = runBlocking {
        val databasePath = "${System.getProperty("java.io.tmpdir")}/planner-crud-${System.nanoTime()}.db"
        val database = createWahaDutiesPlannerDatabase(databasePath)
        try {
            val dao = database.plannerDao()
            val wahaId = dao.saveWahaDriver(
                WahaDriverEntity(
                    wahaId = " 1400 ",
                    englishName = " Test Driver ",
                    arabicName = " سائق تجريبي ",
                    phone = " 07700000000 ",
                ),
            )
            val createdWaha = dao.observeWahaDrivers().first().single()
            assertEquals("1400", createdWaha.wahaId)
            assertEquals("Test Driver", createdWaha.englishName)

            dao.saveWahaDriver(createdWaha.copy(phone = "07800000000"))
            assertEquals("07800000000", dao.observeWahaDrivers().first().single().phone)
            assertFailsWith<IllegalArgumentException> {
                dao.saveWahaDriver(
                    WahaDriverEntity(
                        wahaId = "1400",
                        englishName = "Duplicate",
                        arabicName = "مكرر",
                        phone = "1",
                    ),
                )
            }

            val unusedWahaId = dao.saveWahaDriver(
                WahaDriverEntity(wahaId = "1401", englishName = "Unused", arabicName = "غير مستخدم", phone = "2"),
            )
            assertEquals(DriverDeleteResult.DELETED, dao.deleteWahaDriverSafely(unusedWahaId))

            val carId = dao.upsertWahaCar(
                WahaCarEntity(type = WahaCarType.FORD, plateNumber = "900", status = WahaCarStatus.ACTIVE),
            )
            val date = LocalDate(2026, 8, 10)
            dao.replaceHistoryForDate(
                date = date,
                wahaRecords = listOf(
                    WahaAssignmentHistoryEntity(
                        driverId = wahaId,
                        driverWahaIdSnapshot = "1400",
                        driverNameSnapshot = "Test Driver",
                        date = date,
                        carId = carId,
                        carPlateSnapshot = "900",
                        carTypeSnapshot = WahaCarType.FORD,
                        usedBy = "Team",
                        destination = "Site",
                        dutyType = WahaDutyType.ON_DUTY,
                    ),
                ),
                rentRecords = emptyList(),
            )
            assertEquals(DriverDeleteResult.HAS_HISTORY, dao.deleteWahaDriverSafely(wahaId))

            val rentId = dao.saveRentDriver(
                RentDriverEntity(
                    englishName = " Rent Driver ",
                    arabicName = " سائق إيجار ",
                    phone = " 3 ",
                    carPlateNumber = " R-100 ",
                ),
            )
            assertEquals("R-100", dao.observeRentDrivers().first().single().carPlateNumber)
            assertEquals(DriverDeleteResult.DELETED, dao.deleteRentDriverSafely(rentId))
        } finally {
            database.close()
            File(databasePath).delete()
            File("$databasePath-shm").delete()
            File("$databasePath-wal").delete()
        }
    }
}
