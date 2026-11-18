package com.mostafanema.wahaoa.domain.model

import kotlinx.datetime.LocalDate

data class SwapDraft(
    val runId: String,
    val processKeyId: String,
    val runName: String,
    val applicationDate: LocalDate,
    val workFormUrl: String,
    val formDefaults: Map<String, String>,
)

data class SwapDraftInput(
    val draft: SwapDraft,
    val employee: Employee,
    val position: String,
    val workStart: LocalDate,
    val workEnd: LocalDate,
    val restStart: LocalDate,
    val restEnd: LocalDate,
    val location: String,
    val reason: String,
    val assignment: String,
    val employeeConfirmed: Boolean,
)

data class SwapApplicationDetails(
    val workStart: LocalDate?, val workEnd: LocalDate?,
    val restStart: LocalDate?, val restEnd: LocalDate?,
    val swappedDays: Int?, val location: String,
    val reason: String, val assignment: String,
)

class PendingSwapDraftException(
    val wrapperUrl: String,
    val runId: String,
    cause: Exception,
) : Exception("OA created swap draft $runId, but loading its form failed: ${cause.message}. Retry will reuse this draft.", cause)
