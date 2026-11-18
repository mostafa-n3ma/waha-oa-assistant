package com.mostafanema.wahaoa.domain.model

import kotlinx.datetime.LocalDate

enum class ApplicationType(val flowId: String) {
    LEAVE("114"),
    OVERTIME("127"),
    URGENT_WORK("165"),
    SWAP("178"),
    OTHER(""),
    ;

    companion object {
        fun fromFlowId(flowId: String): ApplicationType =
            entries.firstOrNull { it.flowId == flowId } ?: OTHER
    }
}

enum class ApplicationBucket {
    TODO,
    TRACKING,
    HAVE_DONE,
}

enum class ApplicationDetailsState {
    METADATA_ONLY,
    COMPLETE,
    FAILED,
}

data class ApplicationActivityPeriod(
    val start: LocalDate,
    val endInclusive: LocalDate = start,
)

data class OaApplication(
    val runId: String,
    val processKeyId: String,
    val flowId: String,
    val processId: String,
    val flowProcess: String,
    val type: ApplicationType = ApplicationType.fromFlowId(flowId),
    val bucket: ApplicationBucket,
    val workName: String,
    val flowStatus: String? = null,
    val sponsor: String? = null,
    val sourceAccountUsername: String? = null,
    val sponsorDepartment: String? = null,
    val workStep: String? = null,
    val currentStep: String? = null,
    val currentUser: String? = null,
    val completedTime: String? = null,
    val operation: String? = null,
    val employeeId: String? = null,
    val employeeName: String? = null,
    val applicationDate: LocalDate? = null,
    val activityPeriods: List<ApplicationActivityPeriod> = emptyList(),
    val attachmentFileNames: List<String> = emptyList(),
    val detailsState: ApplicationDetailsState = ApplicationDetailsState.METADATA_ONLY,
    val rawMetadata: String? = null,
    val rawDetails: String? = null,
    val swapDetails: SwapApplicationDetails? = null,
)
