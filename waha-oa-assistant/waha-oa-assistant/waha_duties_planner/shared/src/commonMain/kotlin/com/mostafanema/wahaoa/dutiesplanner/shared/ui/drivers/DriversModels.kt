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

data class DriverEditorDraft(
    val category: DriverCategory,
    val id: Long = 0,
    val wahaId: String = "",
    val englishName: String = "",
    val arabicName: String = "",
    val phone: String = "",
    val carPlateNumber: String = "",
    val displayOrder: Int = 0,
)

enum class DriverDetailSection {
    OVERVIEW,
    ATTENDANCE,
    DUTIES,
}
