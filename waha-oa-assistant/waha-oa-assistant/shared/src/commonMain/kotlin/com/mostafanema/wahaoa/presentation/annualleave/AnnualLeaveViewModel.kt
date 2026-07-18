package com.mostafanema.wahaoa.presentation.annualleave

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.AnnualLeaveBalance
import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraft
import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraftInput
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.usecase.CreateAnnualLeaveDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.GetAnnualLeaveBalanceUseCase
import com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase
import com.mostafanema.wahaoa.domain.usecase.SaveAnnualLeaveDraftUseCase
import com.mostafanema.wahaoa.util.annualLeaveDuration
import com.mostafanema.wahaoa.util.toOaLocalDateOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnnualLeaveUiState(
    val employees: List<Employee> = emptyList(),
    val document: DraftDocument? = null,
    val draft: AnnualLeaveDraft? = null,
    val selectedEmployee: Employee? = null,
    val startDateText: String = "",
    val endDateText: String = "",
    val balance: AnnualLeaveBalance? = null,
    val isLoadingEmployees: Boolean = true,
    val isCreatingDraft: Boolean = false,
    val isCheckingBalance: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isSessionExpired: Boolean = false,
) {
    val durationDays: Int?
        get() {
            val start = startDateText.toOaLocalDateOrNull() ?: return null
            val end = endDateText.toOaLocalDateOrNull() ?: return null
            return annualLeaveDuration(start, end)
        }

    val remainingAfterRequest: Int?
        get() = balance?.availableBeforeRequest?.let { available ->
            durationDays?.let { available - it }
        }

    val canSave: Boolean
        get() = draft != null && document != null && selectedEmployee != null &&
            durationDays != null && remainingAfterRequest != null && !isSaving
}

class AnnualLeaveViewModel(
    private val getEmployees: GetEmployeesUseCase,
    private val createDraft: CreateAnnualLeaveDraftUseCase,
    private val getBalance: GetAnnualLeaveBalanceUseCase,
    private val saveDraft: SaveAnnualLeaveDraftUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AnnualLeaveUiState())
    val uiState: StateFlow<AnnualLeaveUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { getEmployees() }
                .onSuccess { employees ->
                    _uiState.update { it.copy(employees = employees, isLoadingEmployees = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingEmployees = false,
                            errorMessage = error.message ?: "Could not load the employee archive.",
                        )
                    }
                }
        }
    }

    fun startNewDraft() {
        _uiState.update { current ->
            AnnualLeaveUiState(
                employees = current.employees,
                isLoadingEmployees = current.isLoadingEmployees,
            )
        }
    }

    fun selectDocument(fileName: String, bytes: ByteArray) {
        val document = DraftDocument(fileName, bytes)
        _uiState.update {
            it.copy(
                document = document,
                draft = null,
                errorMessage = null,
                successMessage = null,
                isCreatingDraft = true,
            )
        }
        viewModelScope.launch {
            createDraft(document)
                .onSuccess { draft ->
                    _uiState.update { it.copy(draft = draft, isCreatingDraft = false) }
                    refreshBalanceIfReady()
                }
                .onFailure { error -> handleFailure(error, creatingDraft = true) }
        }
    }

    fun selectEmployee(employee: Employee) {
        _uiState.update {
            it.copy(selectedEmployee = employee, balance = null, errorMessage = null)
        }
        refreshBalanceIfReady()
    }

    fun setStartDate(value: String) {
        _uiState.update {
            it.copy(
                startDateText = value,
                balance = null,
                errorMessage = null,
                successMessage = null,
            )
        }
        refreshBalanceIfReady()
    }

    fun setEndDate(value: String) {
        _uiState.update {
            it.copy(
                endDateText = value,
                balance = null,
                errorMessage = null,
                successMessage = null,
            )
        }
        refreshBalanceIfReady()
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun save() {
        val state = _uiState.value
        val draft = state.draft ?: return
        val document = state.document ?: return
        val employee = state.selectedEmployee ?: return
        val startDate = state.startDateText.toOaLocalDateOrNull() ?: return
        val endDate = state.endDateText.toOaLocalDateOrNull() ?: return
        val duration = state.durationDays ?: return
        val remaining = state.remainingAfterRequest ?: return

        _uiState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            saveDraft(
                AnnualLeaveDraftInput(
                    draft = draft,
                    document = document,
                    employee = employee,
                    startDate = startDate,
                    endDate = endDate,
                    durationDays = duration,
                    remainingDays = remaining,
                ),
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        successMessage = "Annual leave draft ${draft.runId} is ready in OA.",
                    )
                }
            }.onFailure { error -> handleFailure(error, saving = true) }
        }
    }

    private fun refreshBalanceIfReady() {
        val draft = _uiState.value.draft ?: return
        val employee = _uiState.value.selectedEmployee ?: return
        if (_uiState.value.durationDays == null) return
        _uiState.update { it.copy(isCheckingBalance = true, errorMessage = null) }
        viewModelScope.launch {
            getBalance(employee.id, draft.runId)
                .onSuccess { balance ->
                    _uiState.update { it.copy(balance = balance, isCheckingBalance = false) }
                }
                .onFailure { error -> handleFailure(error, checkingBalance = true) }
        }
    }

    private fun handleFailure(
        error: Throwable,
        creatingDraft: Boolean = false,
        checkingBalance: Boolean = false,
        saving: Boolean = false,
    ) {
        _uiState.update {
            it.copy(
                isCreatingDraft = if (creatingDraft) false else it.isCreatingDraft,
                isCheckingBalance = if (checkingBalance) false else it.isCheckingBalance,
                isSaving = if (saving) false else it.isSaving,
                errorMessage = error.message ?: "The OA request failed.",
                isSessionExpired = error is SessionExpiredException,
            )
        }
    }
}
