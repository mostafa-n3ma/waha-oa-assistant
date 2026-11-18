package com.mostafanema.wahaoa.presentation.home

import com.mostafanema.wahaoa.domain.model.DashboardSummary
import com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress

data class HomeUiState(
    val summary: DashboardSummary,
    val balanceEmployees: List<com.mostafanema.wahaoa.domain.model.Employee> = emptyList(),
    val isLoadingBalanceEmployees: Boolean = false,
    val updatingEmployeeId: String? = null,
    val employeeBalanceMessages: Map<String, String> = emptyMap(),
    val hasPendingBalanceUpdate: Boolean = false,
    val isUpdatingBalances: Boolean = false,
    val balanceProgress: com.mostafanema.wahaoa.domain.model.BalanceUpdateProgress? = null,
    val balanceMessage: String? = null,
    val balanceError: String? = null,
    val lastBalanceCacheAt: String? = null,
    val isUploading: Boolean = false,
    val uploadProgress: String? = null,
    val serverSyncMessage: String? = null,
    val serverSyncError: String? = null,
    val isRefreshing: Boolean = false,
    val syncProgress: ApplicationSyncProgress? = null,
    val refreshMessage: String? = null,
    val errorMessage: String? = null,
    val isSessionExpired: Boolean = false,
)
