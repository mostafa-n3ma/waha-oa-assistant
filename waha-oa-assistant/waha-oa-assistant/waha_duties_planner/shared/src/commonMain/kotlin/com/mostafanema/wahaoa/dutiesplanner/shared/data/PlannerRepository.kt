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
import kotlinx.datetime.LocalDate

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

    suspend fun saveFuelRefill(refill: CarFuelRefillEntity) = mutate { remote.saveFuelRefill(refill) }
    suspend fun recordFuelRefill(carId: Long, date: LocalDate) =
        saveFuelRefill(CarFuelRefillEntity(carId = carId, refillDate = date))
    suspend fun deleteFuelRefill(id: Long) = mutate { remote.deleteFuelRefill(id) }

    suspend fun saveDriverLeave(leave: WahaDriverLeaveEntity) = mutate { remote.saveDriverLeave(leave) }
    suspend fun deleteDriverLeave(driverId: Long, date: LocalDate) = mutate {
        remote.deleteDriverLeave(driverId, date)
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
    ) = mutate { remote.replaceDailyPlan(date, waha, rent) }

    suspend fun deleteDailyPlan(date: LocalDate) = replaceDailyPlan(date, emptyList(), emptyList())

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
