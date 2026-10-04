package com.mostafanema.wahaoa.dutiesplanner.shared.data.remote

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.CarFuelRefillEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerHolidayEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverLeaveEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class PlannerRemoteSnapshot(
    val wahaDrivers: List<WahaDriverEntity>,
    val rentDrivers: List<RentDriverEntity>,
    val wahaCars: List<WahaCarEntity>,
    val fuelRefills: List<CarFuelRefillEntity>,
    val driverLeaves: List<WahaDriverLeaveEntity>,
    val holidays: List<PlannerHolidayEntity>,
    val wahaHistory: List<WahaAssignmentHistoryEntity>,
    val rentHistory: List<RentAssignmentHistoryEntity>,
    val savedUsers: List<String>,
    val savedDestinations: List<String>,
)

@Serializable
internal data class RemoteWahaDriver(
    val id: Long,
    @SerialName("waha_id") val wahaId: String,
    @SerialName("english_name") val englishName: String,
    @SerialName("arabic_name") val arabicName: String,
    val phone: String,
    @SerialName("display_order") val displayOrder: Int = 0,
) {
    fun toEntity() = WahaDriverEntity(id, wahaId, englishName, arabicName, phone, displayOrder)
}

@Serializable
internal data class RemoteRentDriver(
    val id: Long,
    @SerialName("english_name") val englishName: String,
    @SerialName("arabic_name") val arabicName: String,
    val phone: String,
    @SerialName("car_plate_number") val carPlateNumber: String,
    @SerialName("display_order") val displayOrder: Int = 0,
) {
    fun toEntity() = RentDriverEntity(id, englishName, arabicName, phone, carPlateNumber, displayOrder)
}

@Serializable
internal data class RemoteWahaCar(
    val id: Long,
    val type: WahaCarType,
    @SerialName("plate_number") val plateNumber: String,
    val status: WahaCarStatus,
    @SerialName("display_order") val displayOrder: Int = 0,
) {
    fun toEntity() = WahaCarEntity(id, type, plateNumber, status, displayOrder)
}

@Serializable
internal data class RemoteFuelRefill(
    val id: Long,
    @SerialName("car_id") val carId: Long,
    @SerialName("refill_date") val refillDate: String,
) {
    fun toEntity() = CarFuelRefillEntity(id, carId, LocalDate.parse(refillDate))
}

@Serializable
internal data class RemoteDriverLeave(
    val id: Long,
    @SerialName("driver_id") val driverId: Long,
    val date: String,
) {
    fun toEntity() = WahaDriverLeaveEntity(id, driverId, LocalDate.parse(date))
}

@Serializable
internal data class RemoteHoliday(
    val id: Long,
    val date: String,
    val name: String,
) {
    fun toEntity() = PlannerHolidayEntity(id, LocalDate.parse(date), name)
}

@Serializable
internal data class RemoteWahaHistory(
    val id: Long,
    @SerialName("driver_id") val driverId: Long,
    @SerialName("driver_waha_id_snapshot") val driverWahaIdSnapshot: String,
    @SerialName("driver_name_snapshot") val driverNameSnapshot: String,
    val date: String,
    @SerialName("car_id") val carId: Long,
    @SerialName("car_plate_snapshot") val carPlateSnapshot: String,
    @SerialName("car_type_snapshot") val carTypeSnapshot: WahaCarType,
    @SerialName("used_by") val usedBy: String,
    val destination: String,
    @SerialName("duty_type") val dutyType: WahaDutyType,
) {
    fun toEntity() = WahaAssignmentHistoryEntity(
        id = id,
        driverId = driverId,
        driverWahaIdSnapshot = driverWahaIdSnapshot,
        driverNameSnapshot = driverNameSnapshot,
        date = LocalDate.parse(date),
        carId = carId,
        carPlateSnapshot = carPlateSnapshot,
        carTypeSnapshot = carTypeSnapshot,
        usedBy = usedBy,
        destination = destination,
        dutyType = dutyType,
    )
}

@Serializable
internal data class RemoteRentHistory(
    val id: Long,
    @SerialName("driver_id") val driverId: Long,
    @SerialName("driver_name_snapshot") val driverNameSnapshot: String,
    @SerialName("car_plate_snapshot") val carPlateSnapshot: String,
    val date: String,
    @SerialName("used_by") val usedBy: String?,
    val destination: String?,
    @SerialName("duty_status") val dutyStatus: RentDutyStatus,
    @SerialName("duty_type") val dutyType: RentDutyType?,
) {
    fun toEntity() = RentAssignmentHistoryEntity(
        id = id,
        driverId = driverId,
        driverNameSnapshot = driverNameSnapshot,
        carPlateSnapshot = carPlateSnapshot,
        date = LocalDate.parse(date),
        usedBy = usedBy,
        destination = destination,
        dutyStatus = dutyStatus,
        dutyType = dutyType,
    )
}

@Serializable
internal data class RemoteSavedValue(
    val id: Long,
    val value: String,
)

@Serializable
internal data class WahaDriverWrite(
    @SerialName("waha_id") val wahaId: String,
    @SerialName("english_name") val englishName: String,
    @SerialName("arabic_name") val arabicName: String,
    val phone: String,
    @SerialName("display_order") val displayOrder: Int,
)

@Serializable
internal data class RentDriverWrite(
    @SerialName("english_name") val englishName: String,
    @SerialName("arabic_name") val arabicName: String,
    val phone: String,
    @SerialName("car_plate_number") val carPlateNumber: String,
    @SerialName("display_order") val displayOrder: Int,
)

@Serializable
internal data class WahaCarWrite(
    val type: WahaCarType,
    @SerialName("plate_number") val plateNumber: String,
    val status: WahaCarStatus,
    @SerialName("display_order") val displayOrder: Int,
)

@Serializable
internal data class FuelRefillWrite(
    @SerialName("car_id") val carId: Long,
    @SerialName("refill_date") val refillDate: String,
)

@Serializable
internal data class DriverLeaveWrite(
    @SerialName("driver_id") val driverId: Long,
    val date: String,
)

@Serializable
internal data class HolidayWrite(
    val date: String,
    val name: String,
)

@Serializable
internal data class WahaHistoryWrite(
    @SerialName("driver_id") val driverId: Long,
    @SerialName("driver_waha_id_snapshot") val driverWahaIdSnapshot: String,
    @SerialName("driver_name_snapshot") val driverNameSnapshot: String,
    val date: String? = null,
    @SerialName("car_id") val carId: Long,
    @SerialName("car_plate_snapshot") val carPlateSnapshot: String,
    @SerialName("car_type_snapshot") val carTypeSnapshot: WahaCarType,
    @SerialName("used_by") val usedBy: String,
    val destination: String,
    @SerialName("duty_type") val dutyType: WahaDutyType,
)

@Serializable
internal data class RentHistoryWrite(
    @SerialName("driver_id") val driverId: Long,
    @SerialName("driver_name_snapshot") val driverNameSnapshot: String,
    @SerialName("car_plate_snapshot") val carPlateSnapshot: String,
    val date: String? = null,
    @SerialName("used_by") val usedBy: String?,
    val destination: String?,
    @SerialName("duty_status") val dutyStatus: RentDutyStatus,
    @SerialName("duty_type") val dutyType: RentDutyType?,
)

@Serializable
internal data class SavedValueWrite(val value: String)

@Serializable
internal data class ReplaceDailyPlanParameters(
    @SerialName("p_date") val date: String,
    @SerialName("p_waha") val waha: List<WahaHistoryWrite>,
    @SerialName("p_rent") val rent: List<RentHistoryWrite>,
)

@Serializable
internal data class MoveDailyPlanDateParameters(
    @SerialName("p_from_date") val fromDate: String,
    @SerialName("p_to_date") val toDate: String,
)

@Serializable
internal data class DeleteHistoryMonthParameters(
    @SerialName("p_month_start") val monthStart: String,
)

internal fun WahaDriverEntity.toRemoteWrite() = WahaDriverWrite(wahaId, englishName, arabicName, phone, displayOrder)
internal fun RentDriverEntity.toRemoteWrite() = RentDriverWrite(englishName, arabicName, phone, carPlateNumber, displayOrder)
internal fun WahaCarEntity.toRemoteWrite() = WahaCarWrite(type, plateNumber, status, displayOrder)
internal fun CarFuelRefillEntity.toRemoteWrite() = FuelRefillWrite(carId, refillDate.toString())
internal fun WahaDriverLeaveEntity.toRemoteWrite() = DriverLeaveWrite(driverId, date.toString())
internal fun PlannerHolidayEntity.toRemoteWrite() = HolidayWrite(date.toString(), name)
internal fun WahaAssignmentHistoryEntity.toRemoteWrite(includeDate: Boolean = true) = WahaHistoryWrite(
    driverId = driverId,
    driverWahaIdSnapshot = driverWahaIdSnapshot,
    driverNameSnapshot = driverNameSnapshot,
    date = date.toString().takeIf { includeDate },
    carId = carId,
    carPlateSnapshot = carPlateSnapshot,
    carTypeSnapshot = carTypeSnapshot,
    usedBy = usedBy,
    destination = destination,
    dutyType = dutyType,
)
internal fun RentAssignmentHistoryEntity.toRemoteWrite(includeDate: Boolean = true) = RentHistoryWrite(
    driverId = driverId,
    driverNameSnapshot = driverNameSnapshot,
    carPlateSnapshot = carPlateSnapshot,
    date = date.toString().takeIf { includeDate },
    usedBy = usedBy,
    destination = destination,
    dutyStatus = dutyStatus,
    dutyType = dutyType,
)
