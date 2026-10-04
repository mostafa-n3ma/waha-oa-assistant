package com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner

import androidx.compose.runtime.Immutable
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.allowedDutyTypes
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.wahaDutyDateRule
import kotlinx.datetime.LocalDate

@Immutable
data class PlannerDriver(
    val id: Long,
    val wahaId: String,
    val englishName: String,
    val arabicName: String,
    val regularDutyDays: Int,
    val overtimeDays: Int,
    val currentStreakDays: Int,
    val isOnLeave: Boolean = false,
)

@Immutable
data class WahaPlanItem(
    val carId: Long,
    val plateNumber: String,
    val carType: WahaCarType,
    val carStatus: WahaCarStatus,
    val driverId: Long? = null,
    val usedBy: String? = null,
    val destination: String? = null,
    val dutyType: WahaDutyType = WahaDutyType.ON_DUTY,
    val lastFuelRefillDate: LocalDate? = null,
    val displayOrder: Int = 0,
) {
    val isRepairTransfer: Boolean
        get() = carStatus == WahaCarStatus.BROKEN && driverId != null

    val canBePlanned: Boolean
        get() = carStatus != WahaCarStatus.IN_REPAIR
}

@Immutable
data class RentPlanItem(
    val driverId: Long,
    val englishName: String,
    val arabicName: String,
    val carPlateNumber: String,
    val dutyStatus: RentDutyStatus,
    val dutyType: RentDutyType? = null,
    val usedBy: String? = null,
    val destination: String? = null,
)

@Immutable
data class DailyPlannerUiState(
    val planDate: LocalDate,
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val periodDay: Int,
    val drivers: List<PlannerDriver>,
    val wahaCars: List<WahaPlanItem>,
    val rentDrivers: List<RentPlanItem>,
    val savedUsers: List<String>,
    val savedDestinations: List<String>,
    val holidays: List<PlannerHoliday> = emptyList(),
    val requests: List<PlannerRequestItem> = emptyList(),
) {
    val allowedWahaDutyTypes: Set<WahaDutyType>
        get() = planDate.wahaDutyDateRule(holidays.mapTo(mutableSetOf()) { it.date }).allowedDutyTypes()
}

@Immutable
data class PlannerHoliday(
    val date: LocalDate,
    val name: String,
)

@Immutable
data class PlannerValidationIssue(
    val title: String,
    val description: String,
)

@Immutable
data class PlannerRequestItem(
    val id: Int,
    val requesterName: String,
    val message: String,
    val isCompleted: Boolean = false,
)

enum class PlannerSection {
    WAHA,
    RENT,
}

enum class SavedValueKind {
    USER,
    DESTINATION,
}

sealed interface SavedValueTarget {
    val kind: SavedValueKind

    data class WahaUser(val carId: Long) : SavedValueTarget {
        override val kind = SavedValueKind.USER
    }

    data class WahaDestination(val carId: Long) : SavedValueTarget {
        override val kind = SavedValueKind.DESTINATION
    }

    data class RentUser(val driverId: Long) : SavedValueTarget {
        override val kind = SavedValueKind.USER
    }

    data class RentDestination(val driverId: Long) : SavedValueTarget {
        override val kind = SavedValueKind.DESTINATION
    }
}

fun DailyPlannerUiState.availableDriversFor(carId: Long): List<PlannerDriver> {
    val currentDriverId = wahaCars.firstOrNull { it.carId == carId }?.driverId
    val assignedElsewhere = wahaCars
        .asSequence()
        .filter { it.carId != carId }
        .mapNotNull { it.driverId }
        .toSet()

    return drivers.filter { driver ->
        !driver.isOnLeave && (driver.id == currentDriverId || driver.id !in assignedElsewhere)
    }
}

fun DailyPlannerUiState.driversForSelector(carId: Long): List<PlannerDriver> {
    val currentDriverId = wahaCars.firstOrNull { it.carId == carId }?.driverId
    val assignedElsewhere = wahaCars.asSequence()
        .filter { it.carId != carId }
        .mapNotNull { it.driverId }
        .toSet()
    return drivers.filter { it.id == currentDriverId || it.id !in assignedElsewhere }
}

fun WahaCarType.displayName(): String = when (this) {
    WahaCarType.LAND_CRUISER -> "Land Cruiser"
    WahaCarType.FORD -> "Ford"
    WahaCarType.PICKUP -> "Pickup"
    WahaCarType.BULLETPROOF_PICKUP -> "Bulletproof pickup"
}

fun WahaDutyType.displayName(): String = when (this) {
    WahaDutyType.ON_DUTY -> "On duty"
    WahaDutyType.OVERTIME -> "Overtime"
}

fun RentDutyType.displayName(): String = when (this) {
    RentDutyType.INTERNAL -> "Internal"
    RentDutyType.BAGHDAD -> "Baghdad"
}

fun RentDutyStatus.displayName(): String = when (this) {
    RentDutyStatus.ON_DUTY -> "Duty"
    RentDutyStatus.ON_REST -> "Rest"
    RentDutyStatus.ABSENT -> "Absent"
}
