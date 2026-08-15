package com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarType
import kotlinx.datetime.LocalDate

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
