package com.mostafanema.wahaoa.presentation.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.domain.usecase.DeleteApplicationDraftUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveApplicationsUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveSavedAccountsUseCase
import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ApplicationDeleteEvent {
    data class Success(val runId: String) : ApplicationDeleteEvent
    data class Failure(val message: String) : ApplicationDeleteEvent
    data object SessionExpired : ApplicationDeleteEvent
}

sealed interface SubmissionRequestEvent {
    data class Queued(val runId: String) : SubmissionRequestEvent
    data class Failed(val message: String) : SubmissionRequestEvent
}

class ApplicationsViewModel(
    observeApplications: ObserveApplicationsUseCase,
    observeSavedAccounts: ObserveSavedAccountsUseCase,
    private val deleteApplicationDraft: DeleteApplicationDraftUseCase,
    private val sessionSync: OaSessionSyncService? = null,
) : ViewModel() {
    val applications: StateFlow<List<OaApplication>> = observeApplications()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val savedAccounts: StateFlow<List<SavedAccount>> = observeSavedAccounts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _deletingRunId = MutableStateFlow<String?>(null)
    val deletingRunId: StateFlow<String?> = _deletingRunId.asStateFlow()

    private val _deleteEvents = MutableSharedFlow<ApplicationDeleteEvent>()
    val deleteEvents: SharedFlow<ApplicationDeleteEvent> = _deleteEvents.asSharedFlow()

    private val _requestingRunId = MutableStateFlow<String?>(null)
    val requestingRunId: StateFlow<String?> = _requestingRunId.asStateFlow()
    private val _submissionEvents = MutableSharedFlow<SubmissionRequestEvent>()
    val submissionEvents: SharedFlow<SubmissionRequestEvent> = _submissionEvents.asSharedFlow()

    fun requestSubmission(application: OaApplication) {
        if (_requestingRunId.value != null) return
        viewModelScope.launch {
            _requestingRunId.value = application.runId
            runCatching { requireNotNull(sessionSync).requestSubmission(application) }
                .onSuccess { _submissionEvents.emit(SubmissionRequestEvent.Queued(application.runId)) }
                .onFailure { error ->
                    _submissionEvents.emit(
                        SubmissionRequestEvent.Failed(error.message ?: "Could not queue OA submission."),
                    )
                }
            _requestingRunId.value = null
        }
    }

    fun deleteDraft(application: OaApplication) {
        if (_deletingRunId.value != null) return
        viewModelScope.launch {
            _deletingRunId.value = application.runId
            deleteApplicationDraft(application).fold(
                onSuccess = {
                    _deleteEvents.emit(ApplicationDeleteEvent.Success(application.runId))
                },
                onFailure = { error ->
                    if (error is SessionExpiredException) {
                        _deleteEvents.emit(ApplicationDeleteEvent.SessionExpired)
                    } else {
                        _deleteEvents.emit(
                            ApplicationDeleteEvent.Failure(
                                error.message ?: "Deleting draft ${application.runId} failed.",
                            ),
                        )
                    }
                },
            )
            _deletingRunId.value = null
        }
    }
}
