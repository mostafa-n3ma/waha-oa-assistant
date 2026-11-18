package com.mostafanema.wahaoa.dutiesplanner.shared.data

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.CarFuelRefillEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.DriverDeleteResult
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerHolidayEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverLeaveEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.remote.PlannerRemoteSynchronizer
import com.mostafanema.wahaoa.dutiesplanner.shared.data.remote.PlannerSupabaseService
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.toCalendarMonthPeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus

class PlannerRepository(
    val dao: PlannerDao,
    private val remote: PlannerSupabaseService,
    private val synchronizer: PlannerRemoteSynchronizer,
) {
    suspend fun refresh() = synchronizer.refreshLocalCache()

    suspend fun saveWahaDriver(driver: WahaDriverEntity) = mutate {
        require(driver.wahaId.isNotBlank()) { "Waha ID is required." }
        require(driver.englishName.isNotBlank()) { "English name is required." }
        require(driver.arabicName.isNotBlank()) { "Arabic name is required." }
        require(driver.phone.isNotBlank()) { "Phone number is required." }
        remote.saveWahaDriver(
            driver.copy(
                wahaId = driver.wahaId.trim(),
                englishName = driver.englishName.trim(),
                arabicName = driver.arabicName.trim(),
                phone = driver.phone.trim(),
            ),
        )
    }

    suspend fun saveRentDriver(driver: RentDriverEntity) = mutate {
        require(driver.englishName.isNotBlank()) { "English name is required." }
        require(driver.arabicName.isNotBlank()) { "Arabic name is required." }
        require(driver.phone.isNotBlank()) { "Phone number is required." }
        require(driver.carPlateNumber.isNotBlank()) { "Car plate number is required." }
        remote.saveRentDriver(
            driver.copy(
                englishName = driver.englishName.trim(),
                arabicName = driver.arabicName.trim(),
                phone = driver.phone.trim(),
                carPlateNumber = driver.carPlateNumber.trim(),
            ),
        )
    }

    suspend fun saveWahaDriverOrder(drivers: List<WahaDriverEntity>) = mutate {
        remote.saveWahaDriverOrder(drivers.mapIndexed { index, driver -> driver.copy(displayOrder = index) })
    }

    suspend fun saveRentDriverOrder(drivers: List<RentDriverEntity>) = mutate {
        remote.saveRentDriverOrder(drivers.mapIndexed { index, driver -> driver.copy(displayOrder = index) })
    }

    suspend fun deleteWahaDriver(driverId: Long): DriverDeleteResult {
        if (dao.countWahaDriverHistory(driverId) > 0 || dao.countWahaDriverLeaves(driverId) > 0) {
            return DriverDeleteResult.HAS_HISTORY
        }
        remote.deleteWahaDriver(driverId)
        refresh()
        return DriverDeleteResult.DELETED
    }

    suspend fun deleteRentDriver(driverId: Long): DriverDeleteResult {
        if (dao.countRentDriverHistory(driverId) > 0) return DriverDeleteResult.HAS_HISTORY
        remote.deleteRentDriver(driverId)
        refresh()
        return DriverDeleteResult.DELETED
    }

    suspend fun saveWahaCar(car: WahaCarEntity) = mutate {
        require(car.plateNumber.isNotBlank()) { "Car plate number is required." }
        remote.saveWahaCar(car.copy(plateNumber = car.plateNumber.trim()))
    }

    suspend fun saveWahaCarOrder(cars: List<WahaCarEntity>) = mutate {
        remote.saveWahaCarOrder(cars.mapIndexed { index, car -> car.copy(displayOrder = index) })
    }

    suspend fun saveFuelRefill(refill: CarFuelRefillEntity) = mutate { remote.saveFuelRefill(refill) }
    suspend fun recordFuelRefill(carId: Long, date: LocalDate) =
        saveFuelRefill(CarFuelRefillEntity(carId = carId, refillDate = date))
    suspend fun deleteFuelRefill(id: Long) = mutate { remote.deleteFuelRefill(id) }

    suspend fun saveDriverLeave(leave: WahaDriverLeaveEntity) {
        require(dao.getWahaHistoryRecord(leave.driverId, leave.date) == null) {
            "This driver already has a duty on the selected date. Remove that duty before registering leave."
        }
        require(!dao.isWahaDriverOnLeave(leave.driverId, leave.date)) {
            "Leave is already registered for this driver on the selected date."
        }
        mutate { remote.saveDriverLeave(leave) }
    }


    suspend fun saveDriverLeavePeriod(driverId: Long, startDate: LocalDate, endDate: LocalDate) {
        require(startDate <= endDate) { "Leave end date cannot be before the start date." }
        val conflictingDuties = dao.getWahaHistoryRecords(driverId, startDate, endDate)
        require(conflictingDuties.isEmpty()) {
            val dates = conflictingDuties.joinToString(", ") { it.date.toString() }
            "This driver already has saved duties on: $dates. Remove those duties before registering the leave period."
        }
        val leaveDays = buildList {
            var date = startDate
            while (date <= endDate) {
                add(WahaDriverLeaveEntity(driverId = driverId, date = date))
                date = date.plus(1, DateTimeUnit.DAY)
            }
        }
        mutate { remote.saveDriverLeaves(leaveDays) }
    }
    suspend fun replaceDriverLeavePeriod(
        driverId: Long, originalStart: LocalDate, originalEnd: LocalDate,
        start: LocalDate?, end: LocalDate?,
    ) = mutate {
        require(originalStart <= originalEnd) { "Invalid original leave period." }
        require((start == null) == (end == null)) { "Both leave dates are required." }
        if (start != null && end != null) {
            require(start <= end) { "Leave end date cannot be before the start date." }
            require(dao.getWahaHistoryRecords(driverId, start, end).isEmpty()) {
                "This driver has saved duties in the selected period. Remove those duties before registering leave."
            }
        }
        remote.replaceDriverLeavePeriod(driverId, originalStart, originalEnd, start, end)
    }

    suspend fun deleteDriverLeave(driverId: Long, date: LocalDate) = mutate {
        remote.deleteDriverLeave(driverId, date)
    }


    suspend fun registerWahaOvertime(driverId: Long, date: LocalDate) {
        val isAllowedDay = dao.isHoliday(date) ||
            date.dayOfWeek == DayOfWeek.FRIDAY || date.dayOfWeek == DayOfWeek.SATURDAY
        require(isAllowedDay) { "Overtime can only be registered on Friday, Saturday, or a government holiday." }
        val existing = dao.getWahaHistoryRecord(driverId, date)
            ?: error("No Waha duty exists for this driver on the selected date. Add the duty from the daily planner first.")
        mutate { remote.saveWahaHistory(existing.copy(dutyType = com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType.OVERTIME)) }
    }

    suspend fun saveHoliday(holiday: PlannerHolidayEntity) = mutate {
        require(holiday.name.isNotBlank()) { "Holiday name is required." }
        remote.saveHoliday(holiday.copy(name = holiday.name.trim()))
    }
    suspend fun deleteHoliday(id: Long) = mutate { remote.deleteHoliday(id) }

    suspend fun saveWahaHistory(record: WahaAssignmentHistoryEntity) = mutate {
        require(record.usedBy.isNotBlank()) { "Used by is required." }
        require(record.destination.isNotBlank()) { "Destination is required." }
        remote.saveWahaHistory(record.copy(usedBy = record.usedBy.trim(), destination = record.destination.trim()))
    }

    suspend fun saveRentHistory(record: RentAssignmentHistoryEntity) = mutate {
        remote.saveRentHistory(record)
    }

    suspend fun deleteWahaHistory(id: Long) = mutate { remote.deleteWahaHistory(id) }
    suspend fun deleteRentHistory(id: Long) = mutate { remote.deleteRentHistory(id) }

    suspend fun replaceDailyPlan(
        date: LocalDate,
        waha: List<WahaAssignmentHistoryEntity>,
        rent: List<RentAssignmentHistoryEntity>,
    ) {
        remote.replaceDailyPlan(date, waha, rent)

        // A full snapshot fetched immediately after a write can briefly lag behind the
        // verified date-specific response. Cache the exact server-confirmed plan instead,
        // including its remote row IDs, so History and Preview cannot open with stale rows.
        val (savedWaha, savedRent) = remote.fetchDailyPlan(date)
        dao.replaceHistoryForDate(date, savedWaha, savedRent)
    }

    suspend fun deleteDailyPlan(date: LocalDate) = replaceDailyPlan(date, emptyList(), emptyList())

    suspend fun deleteHistoryPeriod(startDate: LocalDate, endDate: LocalDate) = mutate {
        require(startDate.day == 1 && startDate.toCalendarMonthPeriod().endInclusive == endDate) {
            "Only one complete calendar month can be deleted at a time."
        }
        remote.deleteHistoryMonth(startDate)
    }

    suspend fun moveDailyPlanDate(fromDate: LocalDate, toDate: LocalDate) {
        require(fromDate != toDate) { "Choose a different date for this plan." }
        mutate { remote.moveDailyPlanDate(fromDate, toDate) }
    }

    suspend fun addSavedUser(value: String) = mutate { remote.addSavedUser(value) }
    suspend fun addSavedDestination(value: String) = mutate { remote.addSavedDestination(value) }
    suspend fun updateSavedUser(previousValue: String, newValue: String) = mutate {
        remote.updateSavedUser(previousValue, newValue)
    }
    suspend fun updateSavedDestination(previousValue: String, newValue: String) = mutate {
        remote.updateSavedDestination(previousValue, newValue)
    }
    suspend fun deleteSavedUser(value: String) = mutate { remote.deleteSavedUser(value) }
    suspend fun deleteSavedDestination(value: String) = mutate { remote.deleteSavedDestination(value) }

    private suspend inline fun mutate(crossinline operation: suspend () -> Unit) {
        operation()
        refresh()
    }
}
