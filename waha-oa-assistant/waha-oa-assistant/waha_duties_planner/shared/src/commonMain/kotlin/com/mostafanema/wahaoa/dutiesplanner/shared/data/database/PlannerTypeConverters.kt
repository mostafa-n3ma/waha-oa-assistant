package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import androidx.room.TypeConverter
import kotlinx.datetime.LocalDate

class PlannerTypeConverters {
    @TypeConverter
    fun localDateToString(value: LocalDate): String = value.toString()

    @TypeConverter
    fun stringToLocalDate(value: String): LocalDate = LocalDate.parse(value)

    @TypeConverter
    fun wahaCarTypeToString(value: WahaCarType): String = value.name

    @TypeConverter
    fun stringToWahaCarType(value: String): WahaCarType = WahaCarType.valueOf(value)

    @TypeConverter
    fun wahaCarStatusToString(value: WahaCarStatus): String = value.name

    @TypeConverter
    fun stringToWahaCarStatus(value: String): WahaCarStatus = WahaCarStatus.valueOf(value)

    @TypeConverter
    fun wahaDutyTypeToString(value: WahaDutyType): String = value.name

    @TypeConverter
    fun stringToWahaDutyType(value: String): WahaDutyType = WahaDutyType.valueOf(value)

    @TypeConverter
    fun rentDutyStatusToString(value: RentDutyStatus): String = value.name

    @TypeConverter
    fun stringToRentDutyStatus(value: String): RentDutyStatus = RentDutyStatus.valueOf(value)

    @TypeConverter
    fun rentDutyTypeToString(value: RentDutyType?): String? = value?.name

    @TypeConverter
    fun stringToRentDutyType(value: String?): RentDutyType? = value?.let(RentDutyType::valueOf)
}
