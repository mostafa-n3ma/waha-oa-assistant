package com.mostafanema.wahaoa.domain.model

import kotlinx.datetime.LocalDate

data class BiometricEmployee(
    val id: String,
    val name: String,
)

enum class TimesheetEventType {
    ANNUAL_LEAVE,
    SICK_LEAVE,
    OVERTIME,
    URGENT_PLAN,
}

data class TimesheetEvent(
    val employeeId: String,
    val employeeName: String,
    val type: TimesheetEventType,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val sourceApplicationId: String,
) {
    val durationDays: Int
        get() = (endDate.toEpochDays() - startDate.toEpochDays() + 1).toInt()
}

data class TimesheetEventExport(
    val events: List<TimesheetEvent>,
    val skippedApplications: List<TimesheetEventExportIssue>,
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val csv: String,
)

data class TimesheetEventExportIssue(
    val applicationId: String,
    val reason: String,
)
