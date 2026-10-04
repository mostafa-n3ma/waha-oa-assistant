package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.datetime.LocalDate

@Entity(
    tableName = "waha_drivers",
    indices = [Index(value = ["wahaId"], unique = true)],
)
data class WahaDriverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wahaId: String,
    val englishName: String,
    val arabicName: String,
    val phone: String,
    val displayOrder: Int = 0,
)

@Entity(tableName = "rent_drivers")
data class RentDriverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val englishName: String,
    val arabicName: String,
    val phone: String,
    val carPlateNumber: String,
    val displayOrder: Int = 0,
)

@Entity(
    tableName = "waha_cars",
    indices = [Index(value = ["plateNumber"], unique = true)],
)
data class WahaCarEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: WahaCarType,
    val plateNumber: String,
    val status: WahaCarStatus,
    val displayOrder: Int = 0,
)

@Entity(
    tableName = "car_fuel_refills",
    foreignKeys = [
        ForeignKey(
            entity = WahaCarEntity::class,
            parentColumns = ["id"],
            childColumns = ["carId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("carId"), Index(value = ["carId", "refillDate"])],
)
data class CarFuelRefillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val carId: Long,
    val refillDate: LocalDate,
)

@Entity(
    tableName = "waha_driver_leaves",
    foreignKeys = [
        ForeignKey(
            entity = WahaDriverEntity::class,
            parentColumns = ["id"],
            childColumns = ["driverId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("driverId"),
        Index(value = ["driverId", "date"], unique = true),
        Index("date"),
    ],
)
data class WahaDriverLeaveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: Long,
    val date: LocalDate,
)

@Entity(
    tableName = "planner_holidays",
    indices = [Index(value = ["date"], unique = true)],
)
data class PlannerHolidayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val name: String,
)

@Entity(
    tableName = "waha_assignment_history",
    foreignKeys = [
        ForeignKey(
            entity = WahaDriverEntity::class,
            parentColumns = ["id"],
            childColumns = ["driverId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = WahaCarEntity::class,
            parentColumns = ["id"],
            childColumns = ["carId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("driverId"),
        Index("carId"),
        Index("date"),
        Index(value = ["driverId", "date"], unique = true),
        // Legacy Google Sheet history contains a few same-car/day corrections.
        // Supabase enforces uniqueness for newly created, non-legacy records.
        Index(value = ["carId", "date"]),
    ],
)
data class WahaAssignmentHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: Long,
    val driverWahaIdSnapshot: String,
    val driverNameSnapshot: String,
    val date: LocalDate,
    val carId: Long,
    val carPlateSnapshot: String,
    val carTypeSnapshot: WahaCarType,
    val usedBy: String,
    val destination: String,
    val dutyType: WahaDutyType,
)

@Entity(
    tableName = "rent_assignment_history",
    foreignKeys = [
        ForeignKey(
            entity = RentDriverEntity::class,
            parentColumns = ["id"],
            childColumns = ["driverId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("driverId"),
        Index("date"),
        Index(value = ["driverId", "date"], unique = true),
    ],
)
data class RentAssignmentHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val driverId: Long,
    val driverNameSnapshot: String,
    val carPlateSnapshot: String,
    val date: LocalDate,
    val usedBy: String?,
    val destination: String?,
    val dutyStatus: RentDutyStatus,
    val dutyType: RentDutyType?,
)
