package com.mostafanema.wahaoa.presentation.home

import com.mostafanema.wahaoa.domain.usecase.SyncCachedApplicationsUseCase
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
    private val syncCachedApplications: SyncCachedApplicationsUseCase? = null,
    private val updateAllBalances: com.mostafanema.wahaoa.domain.usecase.UpdateAllEmployeesBalencesUseCase? = null,
) : ViewModel() {
    private val period = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
        .toTimesheetPeriod()
    private val _uiState = MutableStateFlow(HomeUiState(DashboardSummary(period)))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private var refreshJob: Job? = null
    private var balanceJob: Job? = null
    private var uploadJob: Job? = null
    private var signOutJob: Job? = null

    init {
        viewModelScope.launch {
            observeDashboard(period).collect { summary ->
                _uiState.update { it.copy(summary = summary) }
            }
        }
        viewModelScope.launch {
            try {
                val stamp = updateAllBalances?.lastCompletedAt()
                val pending = updateAllBalances?.pendingBatch()
                _uiState.update { it.copy(lastBalanceCacheAt = stamp, hasPendingBalanceUpdate = pending != null,
                    balanceProgress = pending?.let { batch -> com.mostafanema.wahaoa.domain.model.BalanceUpdateProgress(batch.completedKeys.size, batch.expectedKeys.size, batch.completedKeys.size, 0, "") }) }
            }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) { /* No server login yet; load the timestamp when the action runs. */ }
        }
        refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true || _uiState.value.isUploading || _uiState.value.isUpdatingBalances) return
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
                        uploadCachedApplications()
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

    fun syncToServer() {
        if (_uiState.value.isUploading || _uiState.value.isRefreshing || _uiState.value.isUpdatingBalances) return
        _uiState.update { it.copy(isUploading = true, serverSyncMessage = null, serverSyncError = null) }
        uploadJob = viewModelScope.launch {
            try { uploadCachedApplications() }
            finally { uploadJob = null }
        }
    }

    fun loadBalanceEmployees() {
        if (_uiState.value.isLoadingBalanceEmployees) return
        _uiState.update { it.copy(isLoadingBalanceEmployees = true, balanceError = null) }
        viewModelScope.launch {
            try {
                val employees = requireNotNull(updateAllBalances).getEmployees()
                _uiState.update { it.copy(balanceEmployees = employees) }
            } catch (error: CancellationException) { throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(balanceError = error.message ?: "Could not load employees.", isSessionExpired = error is SessionExpiredException) }
            } finally { _uiState.update { it.copy(isLoadingBalanceEmployees = false) } }
        }
    }

    fun updateEmployeeBalance(employee: com.mostafanema.wahaoa.domain.model.Employee) {
        if (_uiState.value.isUpdatingBalances || _uiState.value.isRefreshing || _uiState.value.isUploading) return
        _uiState.update { it.copy(isUpdatingBalances = true, updatingEmployeeId = employee.id, balanceProgress = null, balanceError = null, balanceMessage = null) }
        balanceJob = viewModelScope.launch {
            try {
                val result = requireNotNull(updateAllBalances).updateEmployee(employee) { progress ->
                    _uiState.update { it.copy(balanceProgress = progress) }
                }
                val message = if (result.failures.isEmpty()) "Leave and overtime updated" else result.failures.joinToString("\n")
                _uiState.update { it.copy(employeeBalanceMessages = it.employeeBalanceMessages + (employee.id to message)) }
            } catch (error: CancellationException) { throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(balanceError = error.message ?: "Update failed.", isSessionExpired = error is SessionExpiredException) }
            } finally {
                _uiState.update { it.copy(isUpdatingBalances = false, updatingEmployeeId = null, balanceProgress = null) }
                balanceJob = null
            }
        }
    }

    fun updateEmployeesBalances(restart: Boolean = false) {
        if (_uiState.value.isUpdatingBalances || _uiState.value.isRefreshing || _uiState.value.isUploading) return
        _uiState.update { it.copy(isUpdatingBalances = true, balanceProgress = null, balanceMessage = null, balanceError = null, isSessionExpired = false) }
        balanceJob = viewModelScope.launch {
            try {
                val useCase = requireNotNull(updateAllBalances) { "Balance update is unavailable." }
                val last = useCase.lastCompletedAt()
                _uiState.update { it.copy(lastBalanceCacheAt = last) }
                val result = useCase(restart) { progress -> _uiState.update { it.copy(balanceProgress = progress, hasPendingBalanceUpdate = true) } }
                _uiState.update { it.copy(
                    lastBalanceCacheAt = result.completedAt ?: it.lastBalanceCacheAt,
                    hasPendingBalanceUpdate = result.completedAt == null,
                    balanceMessage = "${result.uploaded} / ${result.total} balances cached and uploaded.",
                    balanceError = result.failures.takeIf { failures -> failures.isNotEmpty() }?.joinToString("\n", prefix = "Some balances were not updated. Previous values were kept.\n"),
                ) }
            } catch (error: CancellationException) { throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(balanceMessage = it.balanceProgress?.let { progress -> "${progress.uploaded} / ${progress.total} balances cached and uploaded before stopping." }, balanceError = "Balance update stopped. Progress was saved; Update all will resume unfinished checks. ${error.message ?: "Please retry."}") }
            } finally {
                _uiState.update { it.copy(isUpdatingBalances = false) }
                balanceJob = null
            }
        }
    }

    fun pauseBalances() {
        val job = balanceJob ?: return
        viewModelScope.launch {
            job.cancelAndJoin()
            _uiState.update { it.copy(balanceMessage = "Balance update paused. Progress was saved; resume when ready.") }
        }
    }

    private suspend fun uploadCachedApplications() {
        _uiState.update { it.copy(isUploading = true, serverSyncMessage = null, serverSyncError = null) }
        try {
            val useCase = requireNotNull(syncCachedApplications) { "Server sync is unavailable." }
            val result = useCase { completed, total ->
                _uiState.update { it.copy(uploadProgress = "$completed / $total applications uploaded") }
            }
            val message = if (result.uploaded == 0 && result.skipped == 0) {
                "No cached applications to upload."
            } else {
                "${result.uploaded} cached applications synced to server." +
                    if (result.skipped > 0) " ${result.skipped} skipped because their OA account is unknown. Refresh OA first." else ""
            }
            _uiState.update { it.copy(serverSyncMessage = message) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            _uiState.update {
                it.copy(serverSyncError = "Server sync failed. Some batches may already be uploaded; retry is safe. ${error.message ?: "Please try again."}")
            }
        } finally {
            _uiState.update { it.copy(isUploading = false, uploadProgress = null) }
        }
    }

    fun cancelRefreshAndSignOut(onReady: () -> Unit) {
        if (signOutJob?.isActive == true) return
        signOutJob = viewModelScope.launch {
            balanceJob?.cancelAndJoin()
            uploadJob?.cancelAndJoin()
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
