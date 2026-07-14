package com.mostafanema.wahaoa.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.DashboardSummary
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.usecase.ObserveDashboardUseCase
import com.mostafanema.wahaoa.domain.usecase.SyncApplicationsUseCase
import com.mostafanema.wahaoa.util.toTimesheetPeriod
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class HomeViewModel(
    observeDashboard: ObserveDashboardUseCase,
    private val syncApplications: SyncApplicationsUseCase,
) : ViewModel() {
    private val period = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
        .toTimesheetPeriod()
    private val _uiState = MutableStateFlow(HomeUiState(DashboardSummary(period)))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeDashboard(period).collect { summary ->
                _uiState.update { it.copy(summary = summary) }
            }
        }
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isRefreshing = true, refreshMessage = null, errorMessage = null)
            }
            syncApplications { progress ->
                _uiState.update { it.copy(syncProgress = progress) }
            }.fold(
                onSuccess = { result ->
                    val changes = buildList {
                        if (result.discoveredCount > 0) add("${result.discoveredCount} added")
                        if (result.removedCount > 0) add("${result.removedCount} removed")
                        if (result.enrichedCount > 0) add("${result.enrichedCount} details completed")
                    }
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            syncProgress = null,
                            refreshMessage = changes.takeIf { values -> values.isNotEmpty() }
                                ?.joinToString(prefix = "Applications synced: ", separator = ", ", postfix = ".")
                                ?: "Applications are up to date.",
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            syncProgress = null,
                            errorMessage = error.message ?: "Could not refresh applications.",
                            isSessionExpired = error is SessionExpiredException,
                        )
                    }
                },
            )
        }
    }
}
