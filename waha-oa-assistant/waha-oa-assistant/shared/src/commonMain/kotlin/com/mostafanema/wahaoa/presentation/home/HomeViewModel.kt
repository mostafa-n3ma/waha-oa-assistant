package com.mostafanema.wahaoa.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.DashboardSummary
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.usecase.ObserveDashboardUseCase
import com.mostafanema.wahaoa.domain.usecase.SyncApplicationsUseCase
import com.mostafanema.wahaoa.util.toTimesheetPeriod
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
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
    private var refreshJob: Job? = null
    private var signOutJob: Job? = null

    init {
        viewModelScope.launch {
            observeDashboard(period).collect { summary ->
                _uiState.update { it.copy(summary = summary) }
            }
        }
        refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    refreshMessage = null,
                    errorMessage = null,
                    isSessionExpired = false,
                )
            }
            try {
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
                                refreshMessage = changes.takeIf { values -> values.isNotEmpty() }
                                    ?.joinToString(
                                        prefix = "Applications synced: ",
                                        separator = ", ",
                                        postfix = ".",
                                    )
                                    ?: "Applications are up to date.",
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                errorMessage = error.message ?: "Could not refresh applications.",
                                isSessionExpired = error is SessionExpiredException,
                            )
                        }
                    },
                )
            } catch (error: CancellationException) {
                throw error
            } finally {
                _uiState.update { it.copy(isRefreshing = false, syncProgress = null) }
                refreshJob = null
            }
        }
    }

    fun cancelRefreshAndSignOut(onReady: () -> Unit) {
        if (signOutJob?.isActive == true) return
        signOutJob = viewModelScope.launch {
            refreshJob?.cancelAndJoin()
            refreshJob = null
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    syncProgress = null,
                    refreshMessage = null,
                    errorMessage = null,
                    isSessionExpired = false,
                )
            }
            onReady()
            signOutJob = null
        }
    }
}
