package com.mostafanema.wahaoa.presentation.home

import com.mostafanema.wahaoa.domain.model.DashboardSummary
import com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress

data class HomeUiState(
    val summary: DashboardSummary,
    val isRefreshing: Boolean = false,
    val syncProgress: ApplicationSyncProgress? = null,
    val refreshMessage: String? = null,
    val errorMessage: String? = null,
    val isSessionExpired: Boolean = false,
)
