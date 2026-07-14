package com.mostafanema.wahaoa.presentation.urgentwork

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.usecase.CreateUrgentWorkDraftUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UrgentWorkUiState(
    val confirmation: DraftDocument? = null,
    val annex: DraftDocument? = null,
    val isCreating: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isSessionExpired: Boolean = false,
) {
    val canCreate: Boolean
        get() = confirmation != null && annex != null && !isCreating
}

class UrgentWorkViewModel(
    private val createUrgentWorkDraft: CreateUrgentWorkDraftUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UrgentWorkUiState())
    val uiState: StateFlow<UrgentWorkUiState> = _uiState.asStateFlow()

    fun startNewDraft() {
        _uiState.value = UrgentWorkUiState()
    }

    fun selectConfirmation(fileName: String, bytes: ByteArray) {
        _uiState.update {
            it.copy(
                confirmation = DraftDocument(fileName, bytes),
                annex = null,
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun selectAnnex(fileName: String, bytes: ByteArray) {
        _uiState.update {
            it.copy(
                annex = DraftDocument(fileName, bytes),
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
