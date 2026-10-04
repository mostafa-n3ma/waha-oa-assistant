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
            is SavedValueTarget.WahaUser -> updateWahaUser(
                target.carId,
                appendSavedValue(uiState.wahaCars.firstOrNull { it.carId == target.carId }?.usedBy, cleanValue),
            )
            is SavedValueTarget.WahaDestination -> updateWahaDestination(
                target.carId,
                appendSavedValue(uiState.wahaCars.firstOrNull { it.carId == target.carId }?.destination, cleanValue),
            )
            is SavedValueTarget.RentUser -> updateRentUser(
                target.driverId,
                appendSavedValue(uiState.rentDrivers.firstOrNull { it.driverId == target.driverId }?.usedBy, cleanValue),
            )
            is SavedValueTarget.RentDestination -> updateRentDestination(
                target.driverId,
                appendSavedValue(uiState.rentDrivers.firstOrNull { it.driverId == target.driverId }?.destination, cleanValue),
            )
        }
    }

    fun updateSavedValues(users: List<String>, destinations: List<String>) {
        uiState = uiState.copy(
            savedUsers = users,
            savedDestinations = destinations,
        )
    }

    fun importWhatsAppRequests(text: String): Int {
        val parsed = parseWhatsAppRequests(text)
        val existingKeys = uiState.requests.mapTo(mutableSetOf()) { it.requestKey() }
        var nextId = (uiState.requests.maxOfOrNull { it.id } ?: 0) + 1
        val newRequests = parsed
            .filter { existingKeys.add(it.requestKey()) }
            .map { request -> request.copy(id = nextId++) }
        if (newRequests.isNotEmpty()) {
            uiState = uiState.copy(requests = uiState.requests + newRequests)
        }
        return newRequests.size
    }

    fun toggleRequest(requestId: Int) {
        uiState = uiState.copy(
            requests = uiState.requests.map { request ->
                if (request.id == requestId) request.copy(isCompleted = !request.isCompleted) else request
            },
        )
    }

    fun deleteRequest(requestId: Int) {
        uiState = uiState.copy(requests = uiState.requests.filterNot { it.id == requestId })
    }

    fun clearCompletedRequests() {
        uiState = uiState.copy(requests = uiState.requests.filterNot(PlannerRequestItem::isCompleted))
    }

    fun clearAllRequests() {
        uiState = uiState.copy(requests = emptyList())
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
        val previousById = uiState.drivers.associateBy { it.id }
        val currentByWahaId = drivers.associateBy { it.wahaId }
        uiState = uiState.copy(
            drivers = drivers,
            wahaCars = uiState.wahaCars.map { car ->
                val previousWahaId = car.driverId?.let(previousById::get)?.wahaId
                val currentDriver = previousWahaId?.let(currentByWahaId::get)
                car.copy(
                    driverId = currentDriver?.takeUnless { it.isOnLeave }?.id,
                    usedBy = car.usedBy.takeIf { currentDriver?.isOnLeave != true },
                    destination = car.destination.takeIf { currentDriver?.isOnLeave != true },
                )
            },
        )
    }

    fun updateRentDrivers(drivers: List<RentDriverEntity>) {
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
        uiState = uiState.copy(
            wahaCars = cars.map { car ->
                val previous = uiState.wahaCars.firstOrNull { it.carId == car.id }
                    ?: uiState.wahaCars.firstOrNull { it.plateNumber == car.plateNumber }
                WahaPlanItem(
                    carId = car.id,
                    plateNumber = car.plateNumber,
                    carType = car.type,
                    carStatus = car.status,
                    displayOrder = car.displayOrder,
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

private fun appendSavedValue(existing: String?, newValue: String): String =
    (existing.orEmpty().split(',').map(String::trim).filter(String::isNotEmpty) + newValue)
        .distinct()
        .joinToString(", ")

internal fun parseWhatsAppRequests(text: String): List<PlannerRequestItem> {
    val header = Regex("^\\s*\\[[^]]+]\\s*(.+?):\\s*(.*)$")
    val requests = mutableListOf<PlannerRequestItem>()
    var requester: String? = null
    val messageLines = mutableListOf<String>()

    fun finishRequest() {
        val name = requester?.trim()?.removePrefix("~")?.trim().orEmpty()
        val message = messageLines.joinToString("\n").trim()
        if (name.isNotEmpty() && message.isNotEmpty()) {
            requests += PlannerRequestItem(
                id = 0,
                requesterName = name,
                message = message,
            )
        }
        requester = null
        messageLines.clear()
    }

    text
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace('\u2028', '\n')
        .replace('\u2029', '\n')
        .lineSequence()
        .forEach { rawLine ->
        val line = rawLine.withoutDirectionControls()
        val match = header.matchEntire(line)
        if (match != null) {
            finishRequest()
            requester = match.groupValues[1]
            messageLines += match.groupValues[2].trim()
        } else if (requester != null && (line.isNotBlank() || messageLines.lastOrNull()?.isNotBlank() == true)) {
            messageLines += line.trim()
        }
    }
    finishRequest()
    return requests
}

private fun String.withoutDirectionControls(): String = filterNot { character ->
    character == '\u200E' || character == '\u200F' ||
        character in '\u202A'..'\u202E' ||
        character in '\u2066'..'\u2069' ||
        character == '\uFEFF'
}

private fun PlannerRequestItem.requestKey(): String =
    "${requesterName.trim().lowercase()}|${message.trim().lowercase()}"

fun emptyDailyPlannerState(planDate: LocalDate): DailyPlannerUiState {
    val period = planDate.toPlannerTimesheetPeriod()
    return DailyPlannerUiState(
        planDate = planDate,
        periodStart = period.start,
        periodEnd = period.endInclusive,
        periodDay = (planDate.toEpochDays() - period.start.toEpochDays() + 1).toInt(),
        drivers = emptyList(),
        wahaCars = emptyList(),
        rentDrivers = emptyList(),
        savedUsers = emptyList(),
        savedDestinations = emptyList(),
    )
}

private fun List<String>.toReadableList(): String = when (size) {
    0 -> "No fields are"
    1 -> "${first().replaceFirstChar { it.uppercase() }} is"
    else -> "${dropLast(1).joinToString(", ") { it.replaceFirstChar(Char::uppercase) }} and ${last()} are"
}
