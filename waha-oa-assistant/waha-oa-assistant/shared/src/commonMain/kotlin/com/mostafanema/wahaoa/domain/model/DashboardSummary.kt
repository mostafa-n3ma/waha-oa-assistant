package com.mostafanema.wahaoa.domain.model

import com.mostafanema.wahaoa.util.DatePeriod

data class DashboardSummary(
    val period: DatePeriod,
    val leaveCount: Int = 0,
    val overtimeCount: Int = 0,
    val urgentWorkCount: Int = 0,
    val swapCount: Int = 0,
)

data class ApplicationSyncResult(
    val discoveredCount: Int,
    val enrichedCount: Int,
    val failedDetailCount: Int,
    val removedCount: Int = 0,
)

data class ApplicationSyncProgress(
    val label: String,
    val completed: Int,
    val total: Int?,
) {
    val fraction: Float?
        get() = total?.takeIf { it > 0 }?.let { completed.toFloat() / it }
}
