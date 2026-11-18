package com.mostafanema.wahaoa.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.usecase.RestoreSharedOaSessionUseCase
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingDraftType
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdf
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfEvent
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfInbox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AppDestination {
    LOADING,
    LOGIN,
    HOME,
    APPLICATIONS,
    ANNUAL_LEAVE,
    OVERTIME,
    SWAP,
    OVERTIME_ABILITY,
    EVENT_EXPORT,
    URGENT_WORK,
    SIGNED_FORMS_TODO,
    SUBMISSION_REQUESTS,
}

class AppViewModel(
    private val sessionDataSource: CookieSessionDataSource,
    private val authRepository: AuthRepository,
    private val runtimeCookieStore: RuntimeCookieStore,
    private val restoreSharedSession: RestoreSharedOaSessionUseCase? = null,
) : ViewModel() {
    private val _destination = MutableStateFlow(AppDestination.LOADING)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()
    private val _selectedApplicationType = MutableStateFlow(ApplicationType.LEAVE)
    val selectedApplicationType: StateFlow<ApplicationType> = _selectedApplicationType.asStateFlow()
    private val _dashboardRefreshVersion = MutableStateFlow(0L)
    val dashboardRefreshVersion: StateFlow<Long> = _dashboardRefreshVersion.asStateFlow()
    private val _activeUsername = MutableStateFlow<String?>(null)
    val activeUsername: StateFlow<String?> = _activeUsername.asStateFlow()
    private val _prefillSavedAccount = MutableStateFlow(true)
    val prefillSavedAccount: StateFlow<Boolean> = _prefillSavedAccount.asStateFlow()
    private val _incomingPdf = MutableStateFlow<IncomingPdf?>(null)
    val incomingPdf: StateFlow<IncomingPdf?> = _incomingPdf.asStateFlow()
    private val _incomingPdfError = MutableStateFlow<String?>(null)
    val incomingPdfError: StateFlow<String?> = _incomingPdfError.asStateFlow()
    private val _draftDocument = MutableStateFlow<DraftDocument?>(null)
    val draftDocument: StateFlow<DraftDocument?> = _draftDocument.asStateFlow()

    init {
        viewModelScope.launch {
            IncomingPdfInbox.event.collect { event ->
                when (event) {
                    is IncomingPdfEvent.Received -> _incomingPdf.value = event.document
                    is IncomingPdfEvent.Rejected -> _incomingPdfError.value = event.message
                    null -> Unit
                }
            }
        }
        viewModelScope.launch {
            _destination.value = runCatching {
                val session = sessionDataSource.getSession()
                val hasSavedSession = !session?.cookies.isNullOrEmpty()
                val localValid = hasSavedSession && authRepository.isSessionValid()
                val restored = if (!localValid && !session?.username.isNullOrBlank()) {
                    runCatching { restoreSharedSession?.invoke(checkNotNull(session.username)) == true }
                        .getOrDefault(false)
                } else false
                if (!localValid && !restored) {
                    if (hasSavedSession) {
                        sessionDataSource.clearSession()
                        runtimeCookieStore.clearRuntimeCookies()
                    }
                    AppDestination.LOGIN
                } else {
                    _activeUsername.value = sessionDataSource.getSession()?.username
                    AppDestination.HOME
                }
            }.getOrElse {
                _activeUsername.value = null
                runCatching { runtimeCookieStore.clearRuntimeCookies() }
                AppDestination.LOGIN
            }
        }
    }

    fun onLoggedIn(username: String) {
        _activeUsername.value = username
        _dashboardRefreshVersion.value++
        _destination.value = AppDestination.HOME
    }

    fun onSessionExpired() {
        endSession(prefillSavedAccount = true)
    }

    fun signOut() {
        endSession(prefillSavedAccount = false)
    }

    fun openApplications(type: ApplicationType) {
        _selectedApplicationType.value = type
        _destination.value = AppDestination.APPLICATIONS
    }

    fun returnHome() {
        _draftDocument.value = null
        _destination.value = AppDestination.HOME
    }

    fun onDraftCreated() {
        _draftDocument.value = null
        _dashboardRefreshVersion.value++
        _destination.value = AppDestination.HOME
    }

    fun openAnnualLeave() {
        _draftDocument.value = null
        _destination.value = AppDestination.ANNUAL_LEAVE
    }

    fun openOvertime() {
        _draftDocument.value = null
        _destination.value = AppDestination.OVERTIME
    }

    fun openSwap() {
        _draftDocument.value = null
        _destination.value = AppDestination.SWAP
    }

    fun openOvertimeAbility() {
        _destination.value = AppDestination.OVERTIME_ABILITY
    }

    fun openEventExport() {
        _destination.value = AppDestination.EVENT_EXPORT
    }

    fun openUrgentWork() {
        _draftDocument.value = null
        _destination.value = AppDestination.URGENT_WORK
    }

    fun openSignedFormsTodo() {
        _destination.value = AppDestination.SIGNED_FORMS_TODO
    }

    fun openSubmissionRequests() {
        _destination.value = AppDestination.SUBMISSION_REQUESTS
    }

    fun useIncomingPdf(type: IncomingDraftType) {
        val incoming = _incomingPdf.value ?: return
        _draftDocument.value = DraftDocument(incoming.fileName, incoming.bytes)
        _incomingPdf.value = null
        consumeIncomingPdfEvent()
        _destination.value = when (type) {
            IncomingDraftType.ANNUAL_LEAVE -> AppDestination.ANNUAL_LEAVE
            IncomingDraftType.OVERTIME -> AppDestination.OVERTIME
            IncomingDraftType.URGENT_WORK -> AppDestination.URGENT_WORK
        }
    }

    fun dismissIncomingPdf() {
        _incomingPdf.value = null
        consumeIncomingPdfEvent()
    }

    fun dismissIncomingPdfError() {
        _incomingPdfError.value = null
        consumeIncomingPdfEvent()
    }

    private fun consumeIncomingPdfEvent() {
        IncomingPdfInbox.event.value?.let(IncomingPdfInbox::consume)
    }

    private fun endSession(prefillSavedAccount: Boolean) {
        viewModelScope.launch {
            _destination.value = AppDestination.LOADING
            sessionDataSource.clearSession()
            runtimeCookieStore.clearRuntimeCookies()
            _activeUsername.value = null
            _prefillSavedAccount.value = prefillSavedAccount
            _destination.value = AppDestination.LOGIN
        }
    }
}
