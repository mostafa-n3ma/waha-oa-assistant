package com.mostafanema.wahaoa.domain.model

import kotlinx.datetime.LocalDate

data class OvertimeDraft(
    val runId: String,
    val processKeyId: String,
    val runName: String,
    val applicationDate: LocalDate,
    val attachmentId: String,
    val attachmentName: String,
)

data class OvertimeCounters(
    val currentMonthHours: Double,
    val last90DaysHours: Double,
    val currentYearHours: Double,
    val responsibleDepartmentLeader: String,
)

data class OvertimeDraftInput(
    val draft: OvertimeDraft,
    val document: DraftDocument,
    val employee: Employee,
    val position: String,
    val overtimeDate: LocalDate,
    val fromTime: String,
    val toTime: String,
    val durationHours: Double,
    val description: String,
    val counters: OvertimeCounters,
)
