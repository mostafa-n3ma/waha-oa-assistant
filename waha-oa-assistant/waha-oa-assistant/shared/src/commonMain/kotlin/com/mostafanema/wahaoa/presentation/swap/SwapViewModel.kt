package com.mostafanema.wahaoa.presentation.swap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.PendingSwapDraftException
import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.model.SwapDraft
import com.mostafanema.wahaoa.domain.model.SwapDraftInput
import com.mostafanema.wahaoa.domain.usecase.CreateSwapDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase
import com.mostafanema.wahaoa.domain.usecase.SaveSwapDraftUseCase
import com.mostafanema.wahaoa.util.swapDateError
import com.mostafanema.wahaoa.util.toOaLocalDateOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SwapUiState(
    val employees: List<Employee> = emptyList(), val selectedEmployee: Employee? = null,
    val position: String = "", val workStart: String = "", val workEnd: String = "",
    val restStart: String = "", val restEnd: String = "", val location: String = "",
    val reason: String = "", val assignment: String = "", val employeeConfirmed: Boolean = false,
    val draft: SwapDraft? = null, val pendingDraftUrl: String? = null, val isLoadingEmployees: Boolean = true,
    val isSaving: Boolean = false, val errorMessage: String? = null,
    val successMessage: String? = null, val isSessionExpired: Boolean = false,
) {
    val dateError: String?
        get() {
            val ws = workStart.toOaLocalDateOrNull() ?: return null
            val we = workEnd.toOaLocalDateOrNull() ?: return null
            val rs = restStart.toOaLocalDateOrNull() ?: return null
            val re = restEnd.toOaLocalDateOrNull() ?: return null
            return swapDateError(ws, we, rs, re)
        }
    val swappedDays: Int?
        get() {
            val start = workStart.toOaLocalDateOrNull() ?: return null
            val end = workEnd.toOaLocalDateOrNull() ?: return null
            return (end.toEpochDays() - start.toEpochDays() + 1).takeIf { it > 0 }?.toInt()
        }
    val canSave: Boolean
        get() = !isSaving && successMessage == null && selectedEmployee != null && position.isNotBlank() &&
            listOf(workStart, workEnd, restStart, restEnd).all { it.toOaLocalDateOrNull() != null } &&
            dateError == null && location.isNotBlank() && reason.isNotBlank() && assignment.isNotBlank() && employeeConfirmed
}

class SwapViewModel(
    private val getEmployees: GetEmployeesUseCase,
    private val createDraft: CreateSwapDraftUseCase,
    private val saveDraft: SaveSwapDraftUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SwapUiState())
    val uiState = _uiState.asStateFlow()
    init {
        viewModelScope.launch {
            try {
                val employees = getEmployees()
                _uiState.update { it.copy(employees = employees, isLoadingEmployees = false) }
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                _uiState.update { it.copy(isLoadingEmployees = false, isSessionExpired = error is SessionExpiredException, errorMessage = error.message ?: "Could not load employees.") }
            }
        }
    }
    fun startNewDraft() {
        if (_uiState.value.isSaving) return
        _uiState.update { SwapUiState(employees = it.employees, isLoadingEmployees = it.isLoadingEmployees) }
    }
    private fun edit(block: (SwapUiState) -> SwapUiState) {
        _uiState.update { if (it.isSaving) it else block(it).copy(errorMessage = null, successMessage = null) }
    }
    fun selectEmployee(employee: Employee) = edit { it.copy(selectedEmployee = employee, position = employee.position) }
    fun setPosition(value: String) = edit { it.copy(position = value) }
    fun setWorkStart(value: String) = edit { it.copy(workStart = value) }
    fun setWorkEnd(value: String) = edit { it.copy(workEnd = value) }
    fun setRestStart(value: String) = edit { it.copy(restStart = value) }
    fun setRestEnd(value: String) = edit { it.copy(restEnd = value) }
    fun setLocation(value: String) = edit { it.copy(location = value) }
    fun setReason(value: String) = edit { it.copy(reason = value) }
    fun setAssignment(value: String) = edit { it.copy(assignment = value) }
    fun setConfirmed(value: Boolean) = edit { it.copy(employeeConfirmed = value) }
    fun clearMessages() = _uiState.update { it.copy(errorMessage = null, successMessage = null) }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                // Keep the draft after a failed save so Retry saves it rather than creating another.
                val draft = state.draft ?: (state.pendingDraftUrl?.let { createDraft.resume(it) } ?: createDraft()).getOrThrow().also { created ->
                    _uiState.update { it.copy(draft = created, pendingDraftUrl = null) }
                }
                saveDraft(SwapDraftInput(
                    draft, checkNotNull(state.selectedEmployee), state.position,
                    checkNotNull(state.workStart.toOaLocalDateOrNull()), checkNotNull(state.workEnd.toOaLocalDateOrNull()),
                    checkNotNull(state.restStart.toOaLocalDateOrNull()), checkNotNull(state.restEnd.toOaLocalDateOrNull()),
                    state.location, state.reason, state.assignment, state.employeeConfirmed,
                )).getOrThrow()
                _uiState.update { it.copy(successMessage = "Swap draft ${draft.runId} saved in OA.") }
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                _uiState.update { it.copy(errorMessage = error.message ?: "Could not save the swap draft.", isSessionExpired = error is SessionExpiredException,
                    pendingDraftUrl = (error as? PendingSwapDraftException)?.wrapperUrl ?: it.pendingDraftUrl) }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }
}
