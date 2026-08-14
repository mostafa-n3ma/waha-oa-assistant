package com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers

enum class DriverCategory {
    WAHA,
    RENT,
}

data class DriverSelection(
    val category: DriverCategory,
    val id: Long,
    val wahaId: String? = null,
)

enum class DriverDetailSection {
    OVERVIEW,
    ATTENDANCE,
    DUTIES,
}
