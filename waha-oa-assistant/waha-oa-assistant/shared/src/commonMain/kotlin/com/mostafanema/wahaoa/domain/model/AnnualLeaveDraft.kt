package com.mostafanema.wahaoa.domain.model

import kotlinx.datetime.LocalDate

data class DraftDocument(
    val fileName: String,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is DraftDocument && fileName == other.fileName && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * fileName.hashCode() + bytes.contentHashCode()
}

data class AnnualLeaveDraft(
    val runId: String,
    val processKeyId: String,
    val runName: String,
    val applicationDate: LocalDate,
    val attachmentId: String,
    val attachmentName: String,
)

data class AnnualLeaveBalance(
    val availableBeforeRequest: Int,
    val usedThisYear: Int,
)

data class AnnualLeaveDraftInput(
    val draft: AnnualLeaveDraft,
    val document: DraftDocument,
    val employee: Employee,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val durationDays: Int,
    val remainingDays: Int,
)
