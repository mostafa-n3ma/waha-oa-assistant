package com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.toPlannerTimesheetPeriod
import kotlinx.datetime.LocalDate

@Stable
class DailyPlannerState(initialState: DailyPlannerUiState) {
    var uiState by mutableStateOf(initialState)
        private set

    fun assignWahaDriver(carId: Long, driverId: Long?) {
        uiState = uiState.copy(
            wahaCars = uiState.wahaCars.map { item ->
                if (item.carId == carId) {
                    item.copy(
                        driverId = driverId,
                        dutyType = uiState.allowedWahaDutyTypes.firstOrNull { it == WahaDutyType.ON_DUTY }
                            ?: WahaDutyType.OVERTIME,
                    )
                } else {
                    item
                }
            },
        )
    }

    fun updateWahaUser(carId: Long, user: String?) {
        uiState = uiState.copy(
            wahaCars = uiState.wahaCars.map { item ->
                if (item.carId == carId && item.carStatus == WahaCarStatus.ACTIVE) {
                    item.copy(usedBy = user)
                } else {
                    item
                }
            },
        )
    }

    fun updateWahaDestination(carId: Long, destination: String?) {
        uiState = uiState.copy(
            wahaCars = uiState.wahaCars.map { item ->
                if (item.carId == carId) item.copy(destination = destination) else item
            },
        )
    }

    fun updateWahaDutyType(carId: Long, dutyType: WahaDutyType) {
        if (dutyType !in uiState.allowedWahaDutyTypes) return
        uiState = uiState.copy(
            wahaCars = uiState.wahaCars.map { item ->
                if (item.carId == carId) item.copy(dutyType = dutyType) else item
            },
        )
    }

    fun updateWahaCarStatus(carId: Long, status: WahaCarStatus) {
        uiState = uiState.copy(
            wahaCars = uiState.wahaCars.map { item ->
                if (item.carId != carId) return@map item

                item.copy(
                    carStatus = status,
                    driverId = if (status == WahaCarStatus.IN_REPAIR) null else item.driverId,
                    usedBy = if (status == WahaCarStatus.ACTIVE) item.usedBy else null,
                    destination = when (status) {
                        WahaCarStatus.ACTIVE -> item.destination
                        WahaCarStatus.BROKEN -> "Repair shop"
                        WahaCarStatus.IN_REPAIR -> null
                    },
                )
            },
        )
    }

    fun updateRentStatus(driverId: Long, status: RentDutyStatus) {
        uiState = uiState.copy(
            rentDrivers = uiState.rentDrivers.map { item ->
                if (item.driverId != driverId) return@map item
                if (status == RentDutyStatus.ON_DUTY) {
                    item.copy(
                        dutyStatus = status,
                        dutyType = item.dutyType ?: RentDutyType.INTERNAL,
                    )
                } else {
                    item.copy(
                        dutyStatus = status,
                        dutyType = null,
                        usedBy = null,
                        destination = null,
                    )
                }
            },
        )
    }

    fun updateRentDutyType(driverId: Long, dutyType: RentDutyType) {
        updateRent(driverId) { it.copy(dutyType = dutyType) }
    }

    fun updateRentUser(driverId: Long, user: String?) {
        updateRent(driverId) { it.copy(usedBy = user) }
    }

    fun updateRentDestination(driverId: Long, destination: String?) {
        updateRent(driverId) { it.copy(destination = destination) }
    }

    fun saveNewValue(target: SavedValueTarget, value: String) {
        val cleanValue = value.trim()
        if (cleanValue.isEmpty()) return

        uiState = when (target.kind) {
            SavedValueKind.USER -> uiState.copy(savedUsers = (uiState.savedUsers + cleanValue).distinct())
            SavedValueKind.DESTINATION -> uiState.copy(
                savedDestinations = (uiState.savedDestinations + cleanValue).distinct(),
            )
        }

        when (target) {
            is SavedValueTarget.WahaUser -> updateWahaUser(target.carId, cleanValue)
            is SavedValueTarget.WahaDestination -> updateWahaDestination(target.carId, cleanValue)
            is SavedValueTarget.RentUser -> updateRentUser(target.driverId, cleanValue)
            is SavedValueTarget.RentDestination -> updateRentDestination(target.driverId, cleanValue)
        }
    }

    fun updateSavedValues(users: List<String>, destinations: List<String>) {
        uiState = uiState.copy(
            savedUsers = users,
            savedDestinations = destinations,
        )
    }

    fun updateHolidays(holidays: List<PlannerHoliday>) {
        uiState = uiState.copy(holidays = holidays)
        val allowedDutyTypes = uiState.allowedWahaDutyTypes
        val defaultDutyType = allowedDutyTypes.firstOrNull { it == WahaDutyType.ON_DUTY }
            ?: WahaDutyType.OVERTIME
        uiState = uiState.copy(
            wahaCars = uiState.wahaCars.map { item ->
                if (item.dutyType in allowedDutyTypes) item else item.copy(dutyType = defaultDutyType)
            },
        )
    }

    fun updateDrivers(drivers: List<PlannerDriver>) {
        if (drivers.isEmpty()) return
        val previousById = uiState.drivers.associateBy { it.id }
        val currentByWahaId = drivers.associateBy { it.wahaId }
        uiState = uiState.copy(
            drivers = drivers,
            wahaCars = uiState.wahaCars.map { car ->
                val previousWahaId = car.driverId?.let(previousById::get)?.wahaId
                car.copy(driverId = previousWahaId?.let(currentByWahaId::get)?.id)
            },
        )
    }

    fun updateRentDrivers(drivers: List<RentDriverEntity>) {
        if (drivers.isEmpty()) return
        val previousById = uiState.rentDrivers.associateBy { it.driverId }
        uiState = uiState.copy(
            rentDrivers = drivers.map { driver ->
                val previous = previousById[driver.id]
                RentPlanItem(
                    driverId = driver.id,
                    englishName = driver.englishName,
                    arabicName = driver.arabicName,
                    carPlateNumber = driver.carPlateNumber,
                    dutyStatus = previous?.dutyStatus ?: RentDutyStatus.ON_REST,
                    dutyType = previous?.dutyType,
                    usedBy = previous?.usedBy,
                    destination = previous?.destination,
                )
            },
        )
    }

    fun loadHistoryPlan(
        date: LocalDate,
        wahaHistory: List<WahaAssignmentHistoryEntity>,
        rentHistory: List<RentAssignmentHistoryEntity>,
    ) {
        val period = date.toPlannerTimesheetPeriod()
        val wahaByCar = wahaHistory.associateBy { it.carId }
        val rentByDriver = rentHistory.associateBy { it.driverId }
        uiState = uiState.copy(
            planDate = date,
            periodStart = period.start,
            periodEnd = period.endInclusive,
            periodDay = (date.toEpochDays() - period.start.toEpochDays() + 1).toInt(),
            wahaCars = uiState.wahaCars.map { car ->
                val record = wahaByCar[car.carId]
                car.copy(
                    driverId = record?.driverId,
                    usedBy = record?.usedBy,
                    destination = record?.destination,
                    dutyType = record?.dutyType ?: WahaDutyType.ON_DUTY,
                )
            },
            rentDrivers = uiState.rentDrivers.map { driver ->
                val record = rentByDriver[driver.driverId]
                driver.copy(
                    dutyStatus = record?.dutyStatus ?: RentDutyStatus.ON_REST,
                    dutyType = record?.dutyType,
                    usedBy = record?.usedBy,
                    destination = record?.destination,
                )
            },
        )
    }

    fun buildWahaHistoryRecords(): List<WahaAssignmentHistoryEntity> {
        val driversById = uiState.drivers.associateBy { it.id }
        return uiState.wahaCars.mapNotNull { car ->
            val driver = car.driverId?.let(driversById::get) ?: return@mapNotNull null
            WahaAssignmentHistoryEntity(
                driverId = driver.id,
                driverWahaIdSnapshot = driver.wahaId,
                driverNameSnapshot = driver.englishName,
                date = uiState.planDate,
                carId = car.carId,
                carPlateSnapshot = car.plateNumber,
                carTypeSnapshot = car.carType,
                usedBy = car.usedBy.orEmpty(),
                destination = car.destination.orEmpty(),
                dutyType = car.dutyType,
            )
        }
    }

    fun buildRentHistoryRecords(): List<RentAssignmentHistoryEntity> = uiState.rentDrivers.map { driver ->
        RentAssignmentHistoryEntity(
            driverId = driver.driverId,
            driverNameSnapshot = driver.englishName,
            carPlateSnapshot = driver.carPlateNumber,
            date = uiState.planDate,
            usedBy = driver.usedBy,
            destination = driver.destination,
            dutyStatus = driver.dutyStatus,
            dutyType = driver.dutyType,
        )
    }

    fun updateCars(cars: List<WahaCarDirectoryEntry>) {
        if (cars.isEmpty()) return
        uiState = uiState.copy(
            wahaCars = cars.map { car ->
                val previous = uiState.wahaCars.firstOrNull { it.carId == car.id }
                    ?: uiState.wahaCars.firstOrNull { it.plateNumber == car.plateNumber }
                WahaPlanItem(
                    carId = car.id,
                    plateNumber = car.plateNumber,
                    carType = car.type,
                    carStatus = car.status,
                    driverId = if (car.status == WahaCarStatus.IN_REPAIR) null else previous?.driverId,
                    usedBy = if (car.status == WahaCarStatus.ACTIVE) previous?.usedBy else null,
                    destination = when (car.status) {
                        WahaCarStatus.ACTIVE -> previous?.destination
                        WahaCarStatus.BROKEN -> "Repair shop"
                        WahaCarStatus.IN_REPAIR -> null
                    },
                    dutyType = previous?.dutyType ?: WahaDutyType.ON_DUTY,
                    lastFuelRefillDate = car.lastFuelRefillDate,
                )
            },
        )
    }

    fun validateForSave(): List<PlannerValidationIssue> = buildList {
        uiState.wahaCars
            .filter { it.carStatus == WahaCarStatus.ACTIVE && it.driverId != null }
            .forEach { car ->
                val missingFields = buildList {
                    if (car.usedBy.isNullOrBlank()) add("used by")
                    if (car.destination.isNullOrBlank()) add("destination")
                }
                if (missingFields.isNotEmpty()) {
                    val driverName = uiState.drivers
                        .firstOrNull { it.id == car.driverId }
                        ?.englishName
                        ?: "the selected driver"
                    add(
                        PlannerValidationIssue(
                            title = "Waha car ${car.plateNumber}",
                            description = "${missingFields.toReadableList()} required because $driverName is assigned to this car.",
                        ),
                    )
                }
            }

        uiState.wahaCars
            .filter { it.driverId != null && it.dutyType !in uiState.allowedWahaDutyTypes }
            .forEach { car ->
                add(
                    PlannerValidationIssue(
                        title = "Waha car ${car.plateNumber}",
                        description = if (WahaDutyType.OVERTIME in uiState.allowedWahaDutyTypes) {
                            "This date is a government holiday and accepts overtime assignments only."
                        } else {
                            "Overtime cannot replace a regular assignment on this normal working date."
                        },
                    ),
                )
            }

        uiState.rentDrivers
            .filter { it.dutyStatus == RentDutyStatus.ON_DUTY }
            .forEach { driver ->
                val missingFields = buildList {
                    if (driver.usedBy.isNullOrBlank()) add("used by")
                    if (driver.destination.isNullOrBlank()) add("destination")
                }
                if (missingFields.isNotEmpty()) {
                    add(
                        PlannerValidationIssue(
                            title = "Rent driver ${driver.englishName}",
                            description = "${missingFields.toReadableList()} required while this driver is On duty.",
                        ),
                    )
                }
            }
    }

    private fun updateRent(driverId: Long, transform: (RentPlanItem) -> RentPlanItem) {
        uiState = uiState.copy(
            rentDrivers = uiState.rentDrivers.map { item ->
                if (item.driverId == driverId && item.dutyStatus == RentDutyStatus.ON_DUTY) {
                    transform(item)
                } else {
                    item
                }
            },
        )
    }
}

private fun List<String>.toReadableList(): String = when (size) {
    0 -> "No fields are"
    1 -> "${first().replaceFirstChar { it.uppercase() }} is"
    else -> "${dropLast(1).joinToString(", ") { it.replaceFirstChar(Char::uppercase) }} and ${last()} are"
}

fun sampleDailyPlannerState(): DailyPlannerUiState {
    val drivers = listOf(
        PlannerDriver(1, "1310", "Adel Khayoon Meraid", "عادل خيون", 7, 1, 2),
        PlannerDriver(2, "1321", "Saleem Rasheed Amais", "سليم رشيد", 8, 0, 1),
        PlannerDriver(3, "1316", "Humood Hassoon Humood", "حمود حسون", 7, 1, 0),
        PlannerDriver(4, "1314", "Haider Sahib Lafta", "حيدر صاحب", 7, 0, 1),
        PlannerDriver(5, "1320", "Mahdy Abbas Younes", "مهدي عباس", 8, 1, 1),
        PlannerDriver(6, "1318", "Mohannad Latif Alwan", "مهند لطيف", 7, 1, 1),
        PlannerDriver(7, "1312", "Qasim Sagban Mohammed", "قاسم صكبان", 6, 0, 0),
        PlannerDriver(8, "1319", "Alaa Mohsen Abdul Hu", "علاء محسن", 7, 0, 0),
        PlannerDriver(9, "1317", "Kareem Obaid Arwan", "كريم عبيد", 7, 0, 0),
        PlannerDriver(10, "1315", "Hadi Sayir Gawam", "هادي ساير", 7, 1, 0, isOnLeave = true),
    )

    return DailyPlannerUiState(
        planDate = LocalDate(2026, 8, 15),
        periodStart = LocalDate(2026, 7, 26),
        periodEnd = LocalDate(2026, 8, 25),
        periodDay = 21,
        drivers = drivers,
        wahaCars = listOf(
            WahaPlanItem(1, "147", WahaCarType.LAND_CRUISER, WahaCarStatus.ACTIVE, 1, "Wang, Yousry", "CPF", lastFuelRefillDate = LocalDate(2026, 8, 12)),
            WahaPlanItem(2, "148", WahaCarType.LAND_CRUISER, WahaCarStatus.ACTIVE, 2, "Civil", "CPF / 2:00", lastFuelRefillDate = LocalDate(2026, 8, 11)),
            WahaPlanItem(3, "410", WahaCarType.PICKUP, WahaCarStatus.ACTIVE, 3, "Ali Thamir, Lab", "CPF", lastFuelRefillDate = LocalDate(2026, 8, 10)),
            WahaPlanItem(4, "477", WahaCarType.PICKUP, WahaCarStatus.ACTIVE, 4, "PCM", "FSF", lastFuelRefillDate = LocalDate(2026, 8, 9)),
            WahaPlanItem(5, "3615", WahaCarType.BULLETPROOF_PICKUP, WahaCarStatus.ACTIVE, 5, "H H H", "FSF", lastFuelRefillDate = LocalDate(2026, 8, 8)),
            WahaPlanItem(6, "3620", WahaCarType.FORD, WahaCarStatus.ACTIVE, 6, "CRT / Maintenance", "FSF", lastFuelRefillDate = LocalDate(2026, 8, 7)),
            WahaPlanItem(7, "3275", WahaCarType.FORD, WahaCarStatus.ACTIVE, lastFuelRefillDate = LocalDate(2026, 8, 6)),
            WahaPlanItem(8, "3270", WahaCarType.FORD, WahaCarStatus.ACTIVE, lastFuelRefillDate = LocalDate(2026, 8, 5)),
            WahaPlanItem(9, "3612", WahaCarType.FORD, WahaCarStatus.IN_REPAIR, lastFuelRefillDate = LocalDate(2026, 8, 2)),
            WahaPlanItem(10, "3616", WahaCarType.FORD, WahaCarStatus.BROKEN, 7, destination = "Repair shop", lastFuelRefillDate = LocalDate(2026, 8, 1)),
        ),
        rentDrivers = listOf(
            RentPlanItem(1, "Abbas Adnan", "عباس عدنان", "91645", RentDutyStatus.ON_REST),
            RentPlanItem(2, "Saif Raheem", "سيف رحيم", "202343", RentDutyStatus.ON_REST),
            RentPlanItem(3, "Alaa Naji", "علاء ناجي", "31882", RentDutyStatus.ON_DUTY, RentDutyType.INTERNAL, "CRT / Maintenance", "FSF"),
            RentPlanItem(4, "Waleed Yaser", "وليد ياسر", "32781", RentDutyStatus.ON_DUTY, RentDutyType.INTERNAL, "Mutar", "FSF"),
            RentPlanItem(5, "Hadi Saleh", "هادي صالح", "34181", RentDutyStatus.ON_DUTY, RentDutyType.INTERNAL, "Weam", "FSF"),
        ),
        savedUsers = listOf("Wang, Yousry", "Civil", "PCM", "Ali Thamir, Lab", "H H H", "CRT / Maintenance", "Mutar", "Weam"),
        savedDestinations = listOf("CPF", "CPF / 2:00", "FSF", "OGM1", "OGM11", "Repair shop", "Authorized service center"),
    )
}
