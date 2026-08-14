package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

enum class WahaCarType {
    LAND_CRUISER,
    FORD,
    PICKUP,
    BULLETPROOF_PICKUP,
}

enum class WahaCarStatus {
    ACTIVE,
    BROKEN,
    IN_REPAIR,
}

enum class WahaDutyType {
    ON_DUTY,
    OVERTIME,
}

enum class RentDutyStatus {
    ON_DUTY,
    ON_REST,
    ABSENT,
}

enum class RentDutyType {
    INTERNAL,
    BAGHDAD,
}
