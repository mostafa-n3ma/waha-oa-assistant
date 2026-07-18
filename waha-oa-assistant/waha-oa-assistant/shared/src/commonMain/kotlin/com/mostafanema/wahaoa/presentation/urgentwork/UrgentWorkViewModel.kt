package com.mostafanema.wahaoa.presentation.urgentwork

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.usecase.CreateUrgentWorkDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase
import com.mostafanema.wahaoa.util.toOaLocalDateOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UrgentWorkUiState(
    val employees: List<Employee> = emptyList(),
    val selectedEmployee: Employee? = null,
    val urgentDateText: String = "",
    val confirmation: DraftDocument? = null,
    val annex: DraftDocument? = null,
    val isLoadingEmployees: Boolean = true,
    val isCreating: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isSessionExpired: Boolean = false,
) {
    val hasDocumentDetails: Boolean
        get() = selectedEmployee != null && urgentDateText.toOaLocalDateOrNull() != null

    val canCreate: Boolean
        get() = hasDocumentDetails && confirmation != null && annex != null && !isCreating
}

class UrgentWorkViewModel(
    private val getEmployees: GetEmployeesUseCase,
    private val createUrgentWorkDraft: CreateUrgentWorkDraftUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UrgentWorkUiState())
    val uiState: StateFlow<UrgentWorkUiState> = _uiState.asStateFlow()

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
            UrgentWorkUiState(
                employees = current.employees,
                isLoadingEmployees = current.isLoadingEmployees,
            )
        }
    }

    fun selectEmployee(employee: Employee) {
        _uiState.update { it.copy(selectedEmployee = employee, errorMessage = null) }
    }

    fun setUrgentDate(value: String) {
        _uiState.update { it.copy(urgentDateText = value, errorMessage = null) }
    }

    fun selectConfirmation(fileName: String, bytes: ByteArray, isScanned: Boolean) {
        _uiState.update {
            it.copy(
                confirmation = DraftDocument(
                    fileName = it.resolveFileName(fileName, isScanned, UrgentDocumentType.CONFIRMATION),
                    bytes = bytes,
                ),
                annex = null,
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun selectAnnex(fileName: String, bytes: ByteArray, isScanned: Boolean) {
        _uiState.update {
            it.copy(
                annex = DraftDocument(
                    fileName = it.resolveFileName(fileName, isScanned, UrgentDocumentType.WORK_ORDER),
                    bytes = bytes,
                ),
                errorMessage = null,
                successMessage = null,
            )
        }
        createDraft()
    }

    fun createDraft() {
        val confirmation = _uiState.value.confirmation ?: return
        val annex = _uiState.value.annex ?: return
        if (_uiState.value.isCreating) return

        _uiState.update { it.copy(isCreating = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            createUrgentWorkDraft(confirmation, annex)
                .onSuccess { draft ->
                    _uiState.update {
                        it.copy(
                            isCreating = false,
                            successMessage = "Urgent-work draft ${draft.runId} is ready in OA.",
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isCreating = false,
                            errorMessage = error.message ?: "The urgent-work draft request failed.",
                            isSessionExpired = error is SessionExpiredException,
                        )
                    }
                }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}

internal enum class UrgentDocumentType(val fileNamePart: String) {
    CONFIRMATION("confirmation"),
    WORK_ORDER("workorder"),
}

private fun UrgentWorkUiState.resolveFileName(
    originalFileName: String,
    isScanned: Boolean,
    documentType: UrgentDocumentType,
): String {
    if (!isScanned) return originalFileName
    val employee = selectedEmployee ?: return originalFileName
    return urgentScanFileName(employee.name, urgentDateText, documentType) ?: originalFileName
}

internal fun urgentScanFileName(
    employeeName: String,
    oaDate: String,
    documentType: UrgentDocumentType,
): String? {
    val date = oaDate.toOaLocalDateOrNull() ?: return null
    val safeName = employeeName
        .replace(Regex("[\\\\/:*?\"<>|]"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
        .takeIf(String::isNotBlank)
        ?: return null
    val month = date.month.ordinal + 1
    return "$safeName ${documentType.fileNamePart} ${date.day}.$month.${date.year}.pdf"
}
