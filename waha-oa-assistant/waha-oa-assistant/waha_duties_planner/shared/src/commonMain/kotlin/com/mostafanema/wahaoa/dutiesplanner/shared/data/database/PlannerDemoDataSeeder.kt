package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import kotlinx.datetime.LocalDate

/** Temporary first-run data until the existing Google Sheet import/sync is connected. */
suspend fun PlannerDao.seedPlannerDemoDataIfEmpty() {
    if (countWahaDrivers() > 0) return

    val wahaDrivers = listOf(
        Triple("1310", "Adel Khayoon Meraid", "عادل خيون"),
        Triple("1321", "Saleem Rasheed Amais", "سليم رشيد"),
        Triple("1316", "Humood Hassoon Humood", "حمود حسون"),
        Triple("1314", "Haider Sahib Lafta", "حيدر صاحب"),
        Triple("1320", "Mahdy Abbas Younes", "مهدي عباس"),
        Triple("1318", "Mohannad Latif Alwan", "مهند لطيف"),
        Triple("1312", "Qasim Sagban Mohammed", "قاسم صكبان"),
        Triple("1319", "Alaa Mohsen Abdul Hu", "علاء محسن"),
        Triple("1317", "Kareem Obaid Arwan", "كريم عبيد"),
        Triple("1315", "Hadi Sayir Gawam", "هادي ساير"),
    )
    val driverIds = wahaDrivers.mapIndexed { index, driver ->
        upsertWahaDriver(
            WahaDriverEntity(
                wahaId = driver.first,
                englishName = driver.second,
                arabicName = driver.third,
                phone = "+964 7XX XXX ${index.toString().padStart(4, '0')}",
            ),
        )
    }

    val carData = listOf(
        Triple("147", WahaCarType.LAND_CRUISER, WahaCarStatus.ACTIVE),
        Triple("148", WahaCarType.LAND_CRUISER, WahaCarStatus.ACTIVE),
        Triple("410", WahaCarType.PICKUP, WahaCarStatus.ACTIVE),
        Triple("477", WahaCarType.PICKUP, WahaCarStatus.ACTIVE),
        Triple("3615", WahaCarType.BULLETPROOF_PICKUP, WahaCarStatus.ACTIVE),
        Triple("3620", WahaCarType.FORD, WahaCarStatus.ACTIVE),
        Triple("3275", WahaCarType.FORD, WahaCarStatus.ACTIVE),
        Triple("3270", WahaCarType.FORD, WahaCarStatus.ACTIVE),
        Triple("3612", WahaCarType.FORD, WahaCarStatus.IN_REPAIR),
        Triple("3616", WahaCarType.FORD, WahaCarStatus.BROKEN),
    )
    val carIds = carData.map { car ->
        upsertWahaCar(
            WahaCarEntity(
                plateNumber = car.first,
                type = car.second,
                status = car.third,
            ),
        )
    }

    val rentDrivers = listOf(
        listOf("Abbas Adnan", "عباس عدنان", "91645"),
        listOf("Saif Raheem", "سيف رحيم", "202343"),
        listOf("Alaa Naji", "علاء ناجي", "31882"),
        listOf("Waleed Yaser", "وليد ياسر", "32781"),
        listOf("Hadi Saleh", "هادي صالح", "34181"),
    )
    val rentDriverIds = rentDrivers.mapIndexed { index, driver ->
        upsertRentDriver(
            RentDriverEntity(
                englishName = driver[0],
                arabicName = driver[1],
                carPlateNumber = driver[2],
                phone = "+964 7XX XXX ${(index + 20).toString().padStart(4, '0')}",
            ),
        )
    }

    val periodDates = (LocalDate(2026, 7, 26).toEpochDays()..LocalDate(2026, 8, 15).toEpochDays())
        .map(LocalDate::fromEpochDays)
    val regularCounts = listOf(7, 8, 7, 7, 8, 7, 6, 7, 7, 7)
    val users = listOf("Wang, Yousry", "Civil", "Ali Thamir, Lab", "PCM", "H H H")
    val destinations = listOf("CPF", "FSF", "OGM1", "OGM11")
    val wahaHistory = buildList {
        driverIds.forEachIndexed { index, driverId ->
            periodDates.take(regularCounts[index]).forEachIndexed { dayIndex, date ->
                add(
                    WahaAssignmentHistoryEntity(
                        driverId = driverId,
                        driverWahaIdSnapshot = wahaDrivers[index].first,
                        driverNameSnapshot = wahaDrivers[index].second,
                        date = date,
                        carId = carIds[index],
                        carPlateSnapshot = carData[index].first,
                        carTypeSnapshot = carData[index].second,
                        usedBy = users[(index + dayIndex) % users.size],
                        destination = destinations[(index + dayIndex) % destinations.size],
                        dutyType = WahaDutyType.ON_DUTY,
                    ),
                )
            }
            if (index in setOf(0, 2, 4, 5)) {
                add(
                    WahaAssignmentHistoryEntity(
                        driverId = driverId,
                        driverWahaIdSnapshot = wahaDrivers[index].first,
                        driverNameSnapshot = wahaDrivers[index].second,
                        date = LocalDate(2026, 8, 15),
                        carId = carIds[index],
                        carPlateSnapshot = carData[index].first,
                        carTypeSnapshot = carData[index].second,
                        usedBy = users[index % users.size],
                        destination = destinations[index % destinations.size],
                        dutyType = WahaDutyType.OVERTIME,
                    ),
                )
            }
        }
    }
    upsertWahaHistory(wahaHistory)
    upsertWahaDriverLeave(
        WahaDriverLeaveEntity(
            driverId = driverIds.last(),
            date = LocalDate(2026, 8, 15),
        ),
    )

    val rentHistory = buildList {
        rentDriverIds.forEachIndexed { driverIndex, driverId ->
            periodDates.takeLast(15).forEachIndexed { dayIndex, date ->
                val status = when {
                    dayIndex == 4 && driverIndex == 1 -> RentDutyStatus.ABSENT
                    (dayIndex + driverIndex) % 6 == 0 -> RentDutyStatus.ON_REST
                    else -> RentDutyStatus.ON_DUTY
                }
                add(
                    RentAssignmentHistoryEntity(
                        driverId = driverId,
                        driverNameSnapshot = rentDrivers[driverIndex][0],
                        carPlateSnapshot = rentDrivers[driverIndex][2],
                        date = date,
                        usedBy = if (status == RentDutyStatus.ON_DUTY) users[(dayIndex + driverIndex) % users.size] else null,
                        destination = if (status == RentDutyStatus.ON_DUTY) destinations[(dayIndex + driverIndex) % destinations.size] else null,
                        dutyStatus = status,
                        dutyType = if (status == RentDutyStatus.ON_DUTY) {
                            if ((dayIndex + driverIndex) % 7 == 0) RentDutyType.BAGHDAD else RentDutyType.INTERNAL
                        } else {
                            null
                        },
                    ),
                )
            }
        }
    }
    upsertRentHistory(rentHistory)
}
