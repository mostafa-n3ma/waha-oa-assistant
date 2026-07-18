package com.mostafanema.wahaoa.presentation.overtime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.model.OvertimeCounters
import com.mostafanema.wahaoa.domain.model.OvertimeDraft
import com.mostafanema.wahaoa.domain.model.OvertimeDraftInput
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.usecase.CreateOvertimeDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase
import com.mostafanema.wahaoa.domain.usecase.GetOvertimeCountersUseCase
import com.mostafanema.wahaoa.domain.usecase.SaveOvertimeDraftUseCase
import com.mostafanema.wahaoa.util.overtimeDurationHours
import com.mostafanema.wahaoa.util.toOaLocalDateOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OvertimeUiState(
    val employees: List<Employee> = emptyList(),
    val document: DraftDocument? = null,
    val draft: OvertimeDraft? = null,
    val selectedEmployee: Employee? = null,
    val position: String = "",
    val overtimeDateText: String = "",
    val fromTime: String = "",
    val toTime: String = "",
    val description: String = "",
    val counters: OvertimeCounters? = null,
    val isLoadingEmployees: Boolean = true,
    val isCreatingDraft: Boolean = false,
    val isCheckingCounters: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isSessionExpired: Boolean = false,
) {
    val durationHours: Double?
        get() = overtimeDurationHours(fromTime, toTime)

    val limitMessage: String?
        get() = when {
            counters == null -> null
            counters.last90DaysHours >= 40 ->
                "This employee has reached the 40-hour limit within 90 days."
            counters.currentYearHours >= 120 ->
                "This employee has reached the 120-hour yearly limit."
            else -> null
        }

    val canSave: Boolean
        get() = draft != null && document != null && selectedEmployee != null &&
            position.isNotBlank() && overtimeDateText.toOaLocalDateOrNull() != null &&
            durationHours != null && description.isNotBlank() && counters != null &&
            limitMessage == null && !isSaving && !isCheckingCounters
}

class OvertimeViewModel(
    private val getEmployees: GetEmployeesUseCase,
    private val createDraft: CreateOvertimeDraftUseCase,
    private val getCounters: GetOvertimeCountersUseCase,
    private val saveDraft: SaveOvertimeDraftUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OvertimeUiState())
    val uiState: StateFlow<OvertimeUiState> = _uiState.asStateFlow()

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
            OvertimeUiState(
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
                isCreatingDraft = true,
                errorMessage = null,
                successMessage = null,
            )
        }
        viewModelScope.launch {
            createDraft(document)
                .onSuccess { draft ->
                    _uiState.update { it.copy(draft = draft, isCreatingDraft = false) }
                    refreshCountersIfReady()
                }
                .onFailure { error -> handleFailure(error, creatingDraft = true) }
        }
    }

    fun selectEmployee(employee: Employee) {
        _uiState.update {
            it.copy(
                selectedEmployee = employee,
                position = employee.position,
                counters = null,
                errorMessage = null,
            )
        }
        refreshCountersIfReady()
    }

    fun setPosition(value: String) = _uiState.update { it.copy(position = value) }

    fun setOvertimeDate(value: String) = _uiState.update { it.copy(overtimeDateText = value) }

    fun setFromTime(value: String) = _uiState.update { it.copy(fromTime = value) }

    fun setToTime(value: String) = _uiState.update { it.copy(toTime = value) }

    fun setDescription(value: String) = _uiState.update { it.copy(description = value) }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun save() {
        val state = _uiState.value
        val draft = state.draft ?: return
        val document = state.document ?: return
        val employee = state.selectedEmployee ?: return
        val overtimeDate = state.overtimeDateText.toOaLocalDateOrNull() ?: return
        val duration = state.durationHours ?: return
        val counters = state.counters ?: return
        if (!state.canSave) return

        _uiState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            saveDraft(
                OvertimeDraftInput(
                    draft = draft,
                    document = document,
                    employee = employee,
                    position = state.position.trim(),
                    overtimeDate = overtimeDate,
                    fromTime = state.fromTime,
                    toTime = state.toTime,
                    durationHours = duration,
                    description = state.description.trim(),
                    counters = counters,
                ),
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        successMessage = "Overtime draft ${draft.runId} is ready in OA.",
                    )
                }
            }.onFailure { error -> handleFailure(error, saving = true) }
        }
    }

    private fun refreshCountersIfReady() {
        val draft = _uiState.value.draft ?: return
        val employee = _uiState.value.selectedEmployee ?: return
        _uiState.update { it.copy(isCheckingCounters = true, errorMessage = null) }
        viewModelScope.launch {
            getCounters(employee.id, draft.runId)
                .onSuccess { counters ->
                    _uiState.update { it.copy(counters = counters, isCheckingCounters = false) }
                }
                .onFailure { error -> handleFailure(error, checkingCounters = true) }
        }
    }

    private fun handleFailure(
        error: Throwable,
        creatingDraft: Boolean = false,
        checkingCounters: Boolean = false,
        saving: Boolean = false,
    ) {
        _uiState.update {
            it.copy(
                isCreatingDraft = if (creatingDraft) false else it.isCreatingDraft,
                isCheckingCounters = if (checkingCounters) false else it.isCheckingCounters,
                isSaving = if (saving) false else it.isSaving,
                errorMessage = error.message ?: "The OA overtime request failed.",
                isSessionExpired = error is SessionExpiredException,
            )
        }
    }
}
