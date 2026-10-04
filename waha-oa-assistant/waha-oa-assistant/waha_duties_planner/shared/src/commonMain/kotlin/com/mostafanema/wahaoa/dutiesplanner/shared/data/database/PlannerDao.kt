package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

data class WahaDutyTotals(
    val regularDutyDays: Long,
    val overtimeDays: Long,
)

data class RentAttendanceTotals(
    val countedAttendanceDays: Long,
    val absentDays: Long,
    val baghdadDays: Long,
)

data class WahaDriverDirectoryEntry(
    val id: Long,
    val wahaId: String,
    val englishName: String,
    val arabicName: String,
    val phone: String,
    val displayOrder: Int,
    val regularDutyDays: Long,
    val overtimeDays: Long,
    val leaveDays: Long,
    val isOnLeave: Boolean,
)

data class RentDriverDirectoryEntry(
    val id: Long,
    val englishName: String,
    val arabicName: String,
    val phone: String,
    val carPlateNumber: String,
    val displayOrder: Int,
    val onDutyDays: Long,
    val internalDutyDays: Long,
    val baghdadDutyDays: Long,
    val onRestDays: Long,
    val absentDays: Long,
)

data class WahaCarDirectoryEntry(
    val id: Long,
    val type: WahaCarType,
    val plateNumber: String,
    val status: WahaCarStatus,
    val displayOrder: Int,
    val lastFuelRefillDate: LocalDate?,
)

data class FuelRefillDirectoryEntry(
    val id: Long,
    val carId: Long,
    val carPlateNumber: String,
    val carType: WahaCarType,
    val refillDate: LocalDate,
)

data class DailyHistorySummary(
    val date: LocalDate,
    val wahaAssignments: Long,
    val wahaOvertime: Long,
    val rentOnDuty: Long,
    val rentOnRest: Long,
    val rentAbsent: Long,
    val rentBaghdad: Long,
)

enum class DriverDeleteResult {
    DELETED,
    HAS_HISTORY,
    NOT_FOUND,
}

@Dao
interface PlannerDao {
    @Query("SELECT COUNT(*) FROM waha_drivers")
    suspend fun countWahaDrivers(): Long

    @Query("SELECT * FROM waha_drivers ORDER BY displayOrder, englishName, arabicName")
    fun observeWahaDrivers(): Flow<List<WahaDriverEntity>>

    @Query("SELECT * FROM rent_drivers ORDER BY displayOrder, englishName, arabicName")
    fun observeRentDrivers(): Flow<List<RentDriverEntity>>

    @Query(
        """
        SELECT
            d.id,
            d.wahaId,
            d.englishName,
            d.arabicName,
            d.phone,
            d.displayOrder,
            (SELECT COUNT(*) FROM waha_assignment_history h
                WHERE h.driverId = d.id AND h.date BETWEEN :startDate AND :endDate
                    AND h.dutyType = 'ON_DUTY') AS regularDutyDays,
            (SELECT COUNT(*) FROM waha_assignment_history h
                WHERE h.driverId = d.id AND h.date BETWEEN :startDate AND :endDate
                    AND h.dutyType = 'OVERTIME') AS overtimeDays,
            (SELECT COUNT(*) FROM waha_driver_leaves l
                WHERE l.driverId = d.id AND l.date BETWEEN :startDate AND :endDate) AS leaveDays,
            EXISTS(SELECT 1 FROM waha_driver_leaves l
                WHERE l.driverId = d.id AND l.date = :selectedDate) AS isOnLeave
        FROM waha_drivers d
        ORDER BY d.displayOrder, d.englishName, d.arabicName
        """,
    )
    fun observeWahaDriverDirectory(
        startDate: LocalDate,
        endDate: LocalDate,
        selectedDate: LocalDate,
    ): Flow<List<WahaDriverDirectoryEntry>>

    @Query(
        """
        SELECT
            d.id,
            d.englishName,
            d.arabicName,
            d.phone,
            d.carPlateNumber,
            d.displayOrder,
            (SELECT COUNT(*) FROM rent_assignment_history h
                WHERE h.driverId = d.id AND h.date BETWEEN :startDate AND :endDate
                    AND h.dutyStatus = 'ON_DUTY') AS onDutyDays,
            (SELECT COUNT(*) FROM rent_assignment_history h
                WHERE h.driverId = d.id AND h.date BETWEEN :startDate AND :endDate
                    AND h.dutyStatus = 'ON_DUTY' AND h.dutyType = 'INTERNAL') AS internalDutyDays,
            (SELECT COUNT(*) FROM rent_assignment_history h
                WHERE h.driverId = d.id AND h.date BETWEEN :startDate AND :endDate
                    AND h.dutyStatus = 'ON_DUTY' AND h.dutyType = 'BAGHDAD') AS baghdadDutyDays,
            (SELECT COUNT(*) FROM rent_assignment_history h
                WHERE h.driverId = d.id AND h.date BETWEEN :startDate AND :endDate
                    AND h.dutyStatus = 'ON_REST') AS onRestDays,
            (SELECT COUNT(*) FROM rent_assignment_history h
                WHERE h.driverId = d.id AND h.date BETWEEN :startDate AND :endDate
                    AND h.dutyStatus = 'ABSENT') AS absentDays
        FROM rent_drivers d
        ORDER BY d.displayOrder, d.englishName, d.arabicName
        """,
    )
    fun observeRentDriverDirectory(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<RentDriverDirectoryEntry>>

    @Query("SELECT * FROM waha_cars ORDER BY displayOrder, plateNumber")
    fun observeWahaCars(): Flow<List<WahaCarEntity>>

    @Query(
        """
        SELECT
            c.id,
            c.type,
            c.plateNumber,
            c.status,
            c.displayOrder,
            MAX(r.refillDate) AS lastFuelRefillDate
        FROM waha_cars c
        LEFT JOIN car_fuel_refills r ON r.carId = c.id
        GROUP BY c.id, c.type, c.plateNumber, c.status, c.displayOrder
        ORDER BY c.displayOrder, c.plateNumber
        """,
    )
    fun observeWahaCarDirectory(): Flow<List<WahaCarDirectoryEntry>>

    @Query(
        """
        SELECT * FROM waha_drivers
        WHERE id NOT IN (
            SELECT driverId FROM waha_driver_leaves WHERE date = :date
        )
        ORDER BY displayOrder, englishName, arabicName
        """,
    )
    fun observeAvailableWahaDrivers(date: LocalDate): Flow<List<WahaDriverEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM waha_driver_leaves WHERE driverId = :driverId AND date = :date)")
    suspend fun isWahaDriverOnLeave(driverId: Long, date: LocalDate): Boolean

    @Query("SELECT * FROM waha_driver_leaves WHERE date = :date ORDER BY driverId")
    fun observeWahaDriverLeaves(date: LocalDate): Flow<List<WahaDriverLeaveEntity>>

    @Query("SELECT * FROM waha_driver_leaves ORDER BY date DESC, driverId")
    fun observeAllWahaDriverLeaves(): Flow<List<WahaDriverLeaveEntity>>

    @Query(
        """
        SELECT * FROM waha_driver_leaves
        WHERE driverId = :driverId AND date BETWEEN :startDate AND :endDate
        ORDER BY date
        """,
    )
    fun observeWahaDriverLeaves(
        driverId: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<WahaDriverLeaveEntity>>

    @Query("SELECT * FROM planner_holidays WHERE date BETWEEN :startDate AND :endDate ORDER BY date")
    fun observeHolidays(startDate: LocalDate, endDate: LocalDate): Flow<List<PlannerHolidayEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM planner_holidays WHERE date = :date)")
    suspend fun isHoliday(date: LocalDate): Boolean

    @Query("SELECT * FROM car_fuel_refills WHERE carId = :carId ORDER BY refillDate DESC, id DESC")
    fun observeFuelRefills(carId: Long): Flow<List<CarFuelRefillEntity>>

    @Query(
        """
        SELECT
            r.id,
            r.carId,
            c.plateNumber AS carPlateNumber,
            c.type AS carType,
            r.refillDate
        FROM car_fuel_refills r
        INNER JOIN waha_cars c ON c.id = r.carId
        ORDER BY r.refillDate DESC, r.id DESC
        """,
    )
    fun observeAllFuelRefills(): Flow<List<FuelRefillDirectoryEntry>>

    @Query("SELECT MAX(refillDate) FROM car_fuel_refills WHERE carId = :carId")
    fun observeLatestFuelRefillDate(carId: Long): Flow<LocalDate?>

    @Query(
        """
        SELECT h.* FROM waha_assignment_history h
        LEFT JOIN waha_cars c ON c.id = h.carId
        WHERE h.date = :date
        ORDER BY COALESCE(c.displayOrder, 2147483647), h.carPlateSnapshot
        """,
    )
    fun observeWahaHistory(date: LocalDate): Flow<List<WahaAssignmentHistoryEntity>>

    @Query("SELECT * FROM waha_assignment_history WHERE driverId = :driverId AND date = :date LIMIT 1")
    suspend fun getWahaHistoryRecord(driverId: Long, date: LocalDate): WahaAssignmentHistoryEntity?

    @Query(
        """
        SELECT * FROM waha_assignment_history
        WHERE driverId = :driverId AND date BETWEEN :startDate AND :endDate
        ORDER BY date
        """,
    )
    suspend fun getWahaHistoryRecords(
        driverId: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): List<WahaAssignmentHistoryEntity>

    @Query(
        """
        SELECT h.* FROM rent_assignment_history h
        LEFT JOIN rent_drivers d ON d.id = h.driverId
        WHERE h.date = :date
        ORDER BY COALESCE(d.displayOrder, 2147483647), h.driverNameSnapshot
        """,
    )
    fun observeRentHistory(date: LocalDate): Flow<List<RentAssignmentHistoryEntity>>

    @Query(
        """
        SELECT DISTINCT substr(date, 1, 7) AS monthKey
        FROM rent_assignment_history
        ORDER BY monthKey DESC
        """,
    )
    fun observeRentHistoryMonthKeys(): Flow<List<String>>

    @Query(
        """
        SELECT
            date,
            SUM(wahaAssignments) AS wahaAssignments,
            SUM(wahaOvertime) AS wahaOvertime,
            SUM(rentOnDuty) AS rentOnDuty,
            SUM(rentOnRest) AS rentOnRest,
            SUM(rentAbsent) AS rentAbsent,
            SUM(rentBaghdad) AS rentBaghdad
        FROM (
            SELECT
                date,
                COUNT(*) AS wahaAssignments,
                SUM(CASE WHEN dutyType = 'OVERTIME' THEN 1 ELSE 0 END) AS wahaOvertime,
                0 AS rentOnDuty,
                0 AS rentOnRest,
                0 AS rentAbsent,
                0 AS rentBaghdad
            FROM waha_assignment_history
            GROUP BY date
            UNION ALL
            SELECT
                date,
                0 AS wahaAssignments,
                0 AS wahaOvertime,
                SUM(CASE WHEN dutyStatus = 'ON_DUTY' THEN 1 ELSE 0 END) AS rentOnDuty,
                SUM(CASE WHEN dutyStatus = 'ON_REST' THEN 1 ELSE 0 END) AS rentOnRest,
                SUM(CASE WHEN dutyStatus = 'ABSENT' THEN 1 ELSE 0 END) AS rentAbsent,
                SUM(CASE WHEN dutyStatus = 'ON_DUTY' AND dutyType = 'BAGHDAD' THEN 1 ELSE 0 END) AS rentBaghdad
            FROM rent_assignment_history
            GROUP BY date
        ) daily_records
        GROUP BY date
        ORDER BY date DESC
        """,
    )
    fun observeDailyHistorySummaries(): Flow<List<DailyHistorySummary>>

    @Query(
        """
        SELECT * FROM waha_assignment_history
        WHERE driverId = :driverId AND date BETWEEN :startDate AND :endDate
        ORDER BY date
        """,
    )
    fun observeWahaHistory(
        driverId: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<WahaAssignmentHistoryEntity>>

    @Query(
        """
        SELECT * FROM rent_assignment_history
        WHERE driverId = :driverId AND date BETWEEN :startDate AND :endDate
        ORDER BY date
        """,
    )
    fun observeRentHistory(
        driverId: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<RentAssignmentHistoryEntity>>

    @Query(
        """
        SELECT * FROM rent_assignment_history
        WHERE date BETWEEN :startDate AND :endDate
        ORDER BY date, driverNameSnapshot
        """,
    )
    fun observeRentHistory(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<RentAssignmentHistoryEntity>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN dutyType = 'ON_DUTY' THEN 1 ELSE 0 END), 0) AS regularDutyDays,
            COALESCE(SUM(CASE WHEN dutyType = 'OVERTIME' THEN 1 ELSE 0 END), 0) AS overtimeDays
        FROM waha_assignment_history
        WHERE driverId = :driverId AND date BETWEEN :startDate AND :endDate
        """,
    )
    fun observeWahaDutyTotals(
        driverId: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<WahaDutyTotals>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN dutyStatus IN ('ON_DUTY', 'ON_REST') THEN 1 ELSE 0 END), 0)
                AS countedAttendanceDays,
            COALESCE(SUM(CASE WHEN dutyStatus = 'ABSENT' THEN 1 ELSE 0 END), 0) AS absentDays,
            COALESCE(SUM(CASE WHEN dutyStatus = 'ON_DUTY' AND dutyType = 'BAGHDAD' THEN 1 ELSE 0 END), 0)
                AS baghdadDays
        FROM rent_assignment_history
        WHERE driverId = :driverId AND date BETWEEN :startDate AND :endDate
        """,
    )
    fun observeRentAttendanceTotals(
        driverId: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<RentAttendanceTotals>

    @Upsert
    suspend fun upsertWahaDriver(driver: WahaDriverEntity): Long

    @Upsert
    suspend fun upsertWahaDrivers(drivers: List<WahaDriverEntity>)

    @Upsert
    suspend fun upsertRentDriver(driver: RentDriverEntity): Long

    @Upsert
    suspend fun upsertRentDrivers(drivers: List<RentDriverEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM waha_drivers WHERE wahaId = :wahaId AND id != :excludingId)")
    suspend fun isWahaIdUsedByAnotherDriver(wahaId: String, excludingId: Long): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM rent_drivers WHERE carPlateNumber = :plateNumber AND id != :excludingId)")
    suspend fun isRentPlateUsedByAnotherDriver(plateNumber: String, excludingId: Long): Boolean

    @Query("SELECT COUNT(*) FROM waha_assignment_history WHERE driverId = :driverId")
    suspend fun countWahaDriverHistory(driverId: Long): Long

    @Query("SELECT COUNT(*) FROM waha_driver_leaves WHERE driverId = :driverId")
    suspend fun countWahaDriverLeaves(driverId: Long): Long

    @Query("SELECT COUNT(*) FROM rent_assignment_history WHERE driverId = :driverId")
    suspend fun countRentDriverHistory(driverId: Long): Long

    @Query("DELETE FROM waha_drivers WHERE id = :driverId")
    suspend fun deleteWahaDriverById(driverId: Long): Int

    @Query("DELETE FROM rent_drivers WHERE id = :driverId")
    suspend fun deleteRentDriverById(driverId: Long): Int

    @Upsert
    suspend fun upsertWahaCar(car: WahaCarEntity): Long

    @Upsert
    suspend fun upsertWahaCars(cars: List<WahaCarEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM waha_cars WHERE plateNumber = :plateNumber AND id != :excludingId)")
    suspend fun isWahaCarPlateUsedByAnotherCar(plateNumber: String, excludingId: Long): Boolean

    @Upsert
    suspend fun upsertFuelRefill(refill: CarFuelRefillEntity): Long

    @Upsert
    suspend fun upsertFuelRefills(refills: List<CarFuelRefillEntity>)

    @Upsert
    suspend fun upsertWahaDriverLeave(leave: WahaDriverLeaveEntity): Long

    @Upsert
    suspend fun upsertWahaDriverLeaves(leaves: List<WahaDriverLeaveEntity>)

    @Upsert
    suspend fun upsertHoliday(holiday: PlannerHolidayEntity): Long

    @Upsert
    suspend fun upsertHolidays(holidays: List<PlannerHolidayEntity>)

    @Query("SELECT * FROM planner_holidays ORDER BY date DESC")
    fun observeAllHolidays(): Flow<List<PlannerHolidayEntity>>

    @Query("DELETE FROM car_fuel_refills WHERE id = :refillId")
    suspend fun deleteFuelRefill(refillId: Long): Int

    @Query("DELETE FROM planner_holidays WHERE id = :holidayId")
    suspend fun deleteHoliday(holidayId: Long): Int

    @Upsert
    suspend fun upsertWahaHistory(records: List<WahaAssignmentHistoryEntity>)

    @Upsert
    suspend fun upsertRentHistory(records: List<RentAssignmentHistoryEntity>)

    @Query("DELETE FROM waha_driver_leaves WHERE driverId = :driverId AND date = :date")
    suspend fun deleteWahaDriverLeave(driverId: Long, date: LocalDate)

    @Query("DELETE FROM waha_assignment_history WHERE date = :date")
    suspend fun deleteWahaHistory(date: LocalDate)

    @Query("DELETE FROM rent_assignment_history WHERE date = :date")
    suspend fun deleteRentHistory(date: LocalDate)

    @Query("DELETE FROM waha_assignment_history WHERE id = :recordId")
    suspend fun deleteWahaHistoryRecord(recordId: Long): Int

    @Query("DELETE FROM rent_assignment_history WHERE id = :recordId")
    suspend fun deleteRentHistoryRecord(recordId: Long): Int

    @Query("DELETE FROM waha_assignment_history")
    suspend fun clearWahaHistory()

    @Query("DELETE FROM rent_assignment_history")
    suspend fun clearRentHistory()

    @Query("DELETE FROM car_fuel_refills")
    suspend fun clearFuelRefills()

    @Query("DELETE FROM waha_driver_leaves")
    suspend fun clearWahaDriverLeaves()

    @Query("DELETE FROM planner_holidays")
    suspend fun clearHolidays()

    @Query("DELETE FROM waha_cars")
    suspend fun clearWahaCars()

    @Query("DELETE FROM waha_drivers")
    suspend fun clearWahaDrivers()

    @Query("DELETE FROM rent_drivers")
    suspend fun clearRentDrivers()

    @Transaction
    suspend fun replaceRemoteCache(
        wahaDrivers: List<WahaDriverEntity>,
        rentDrivers: List<RentDriverEntity>,
        wahaCars: List<WahaCarEntity>,
        fuelRefills: List<CarFuelRefillEntity>,
        driverLeaves: List<WahaDriverLeaveEntity>,
        holidays: List<PlannerHolidayEntity>,
        wahaHistory: List<WahaAssignmentHistoryEntity>,
        rentHistory: List<RentAssignmentHistoryEntity>,
    ) {
        clearWahaHistory()
        clearRentHistory()
        clearFuelRefills()
        clearWahaDriverLeaves()
        clearHolidays()
        clearWahaCars()
        clearWahaDrivers()
        clearRentDrivers()

        if (wahaDrivers.isNotEmpty()) upsertWahaDrivers(wahaDrivers)
        if (rentDrivers.isNotEmpty()) upsertRentDrivers(rentDrivers)
        if (wahaCars.isNotEmpty()) upsertWahaCars(wahaCars)
        if (fuelRefills.isNotEmpty()) upsertFuelRefills(fuelRefills)
        if (driverLeaves.isNotEmpty()) upsertWahaDriverLeaves(driverLeaves)
        if (holidays.isNotEmpty()) upsertHolidays(holidays)
        if (wahaHistory.isNotEmpty()) upsertWahaHistory(wahaHistory)
        if (rentHistory.isNotEmpty()) upsertRentHistory(rentHistory)
    }

    @Transaction
    suspend fun deleteDailyHistory(date: LocalDate) {
        deleteWahaHistory(date)
        deleteRentHistory(date)
    }

    @Transaction
    suspend fun saveWahaHistoryRecord(record: WahaAssignmentHistoryEntity) {
        require(record.usedBy.isNotBlank()) { "Used by is required." }
        require(record.destination.isNotBlank()) { "Destination is required." }
        require(!isWahaDriverOnLeave(record.driverId, record.date)) {
            "The selected driver has approved leave on this date."
        }
        val holiday = isHoliday(record.date)
        val weekend = record.date.dayOfWeek == DayOfWeek.FRIDAY || record.date.dayOfWeek == DayOfWeek.SATURDAY
        require(!holiday || record.dutyType == WahaDutyType.OVERTIME) {
            "A government holiday accepts overtime only."
        }
        require(holiday || weekend || record.dutyType == WahaDutyType.ON_DUTY) {
            "A normal working date accepts regular duty only."
        }
        upsertWahaHistory(listOf(record.copy(usedBy = record.usedBy.trim(), destination = record.destination.trim())))
    }

    @Transaction
    suspend fun saveRentHistoryRecord(record: RentAssignmentHistoryEntity) {
        require(record.dutyStatus != RentDutyStatus.ON_DUTY || record.dutyType != null) {
            "An on-duty rent record requires a duty type."
        }
        require(record.dutyStatus != RentDutyStatus.ON_DUTY || !record.usedBy.isNullOrBlank()) {
            "Used by is required for an on-duty rent driver."
        }
        require(record.dutyStatus != RentDutyStatus.ON_DUTY || !record.destination.isNullOrBlank()) {
            "Destination is required for an on-duty rent driver."
        }
        upsertRentHistory(
            listOf(
                if (record.dutyStatus == RentDutyStatus.ON_DUTY) {
                    record.copy(usedBy = record.usedBy?.trim(), destination = record.destination?.trim())
                } else {
                    record.copy(usedBy = null, destination = null, dutyType = null)
                },
            ),
        )
    }

    @Transaction
    suspend fun saveWahaCar(car: WahaCarEntity): Long {
        require(car.plateNumber.isNotBlank()) { "Car plate number is required." }
        require(!isWahaCarPlateUsedByAnotherCar(car.plateNumber.trim(), car.id)) {
            "Car plate ${car.plateNumber.trim()} is already assigned to another Waha car."
        }
        return upsertWahaCar(car.copy(plateNumber = car.plateNumber.trim()))
    }

    @Transaction
    suspend fun recordFuelRefill(carId: Long, refillDate: LocalDate): Long {
        return upsertFuelRefill(CarFuelRefillEntity(carId = carId, refillDate = refillDate))
    }

    @Transaction
    suspend fun saveWahaDriver(driver: WahaDriverEntity): Long {
        require(driver.wahaId.isNotBlank()) { "Waha ID is required." }
        require(driver.englishName.isNotBlank()) { "English name is required." }
        require(driver.arabicName.isNotBlank()) { "Arabic name is required." }
        require(driver.phone.isNotBlank()) { "Phone number is required." }
        require(!isWahaIdUsedByAnotherDriver(driver.wahaId.trim(), driver.id)) {
            "Waha ID ${driver.wahaId.trim()} is already assigned to another driver."
        }
        return upsertWahaDriver(
            driver.copy(
                wahaId = driver.wahaId.trim(),
                englishName = driver.englishName.trim(),
                arabicName = driver.arabicName.trim(),
                phone = driver.phone.trim(),
            ),
        )
    }

    @Transaction
    suspend fun saveRentDriver(driver: RentDriverEntity): Long {
        require(driver.englishName.isNotBlank()) { "English name is required." }
        require(driver.arabicName.isNotBlank()) { "Arabic name is required." }
        require(driver.phone.isNotBlank()) { "Phone number is required." }
        require(driver.carPlateNumber.isNotBlank()) { "Car plate number is required." }
        require(!isRentPlateUsedByAnotherDriver(driver.carPlateNumber.trim(), driver.id)) {
            "Car plate ${driver.carPlateNumber.trim()} is already assigned to another rent driver."
        }
        return upsertRentDriver(
            driver.copy(
                englishName = driver.englishName.trim(),
                arabicName = driver.arabicName.trim(),
                phone = driver.phone.trim(),
                carPlateNumber = driver.carPlateNumber.trim(),
            ),
        )
    }

    @Transaction
    suspend fun deleteWahaDriverSafely(driverId: Long): DriverDeleteResult {
        if (countWahaDriverHistory(driverId) > 0 || countWahaDriverLeaves(driverId) > 0) {
            return DriverDeleteResult.HAS_HISTORY
        }
        return if (deleteWahaDriverById(driverId) == 1) DriverDeleteResult.DELETED else DriverDeleteResult.NOT_FOUND
    }

    @Transaction
    suspend fun deleteRentDriverSafely(driverId: Long): DriverDeleteResult {
        if (countRentDriverHistory(driverId) > 0) return DriverDeleteResult.HAS_HISTORY
        return if (deleteRentDriverById(driverId) == 1) DriverDeleteResult.DELETED else DriverDeleteResult.NOT_FOUND
    }

    @Transaction
    suspend fun replaceHistoryForDate(
        date: LocalDate,
        wahaRecords: List<WahaAssignmentHistoryEntity>,
        rentRecords: List<RentAssignmentHistoryEntity>,
    ) {
        require(wahaRecords.all { it.date == date }) { "Every Waha record must use the selected date." }
        require(rentRecords.all { it.date == date }) { "Every rental record must use the selected date." }
        require(wahaRecords.map { it.driverId }.distinct().size == wahaRecords.size) {
            "A Waha driver can only be assigned once per date."
        }
        require(wahaRecords.map { it.carId }.distinct().size == wahaRecords.size) {
            "A Waha car can only be assigned once per date."
        }
        require(rentRecords.map { it.driverId }.distinct().size == rentRecords.size) {
            "A rental driver can only have one record per date."
        }
        require(rentRecords.none { it.dutyStatus == RentDutyStatus.ON_DUTY && it.dutyType == null }) {
            "An on-duty rental record requires a duty type."
        }
        val isGovernmentHoliday = isHoliday(date)
        val isDefaultWeekend = date.dayOfWeek == DayOfWeek.FRIDAY || date.dayOfWeek == DayOfWeek.SATURDAY
        require(!isGovernmentHoliday || wahaRecords.all { it.dutyType == WahaDutyType.OVERTIME }) {
            "A government holiday accepts Waha overtime assignments only."
        }
        require(isGovernmentHoliday || isDefaultWeekend || wahaRecords.all { it.dutyType == WahaDutyType.ON_DUTY }) {
            "A normal working date accepts regular Waha assignments only."
        }

        deleteWahaHistory(date)
        deleteRentHistory(date)
        if (wahaRecords.isNotEmpty()) upsertWahaHistory(wahaRecords)
        if (rentRecords.isNotEmpty()) upsertRentHistory(rentRecords)
    }
}
