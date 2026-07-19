package com.mostafanema.wahaoa.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.model.ApplicationType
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
    OVERTIME_ABILITY,
    EVENT_EXPORT,
    URGENT_WORK,
    SIGNED_FORMS_TODO,
}

class AppViewModel(
    private val sessionDataSource: CookieSessionDataSource,
    private val authRepository: AuthRepository,
    private val runtimeCookieStore: RuntimeCookieStore,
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

    init {
        viewModelScope.launch {
            val session = sessionDataSource.getSession()
            val hasSavedSession = !session?.cookies.isNullOrEmpty()
            _destination.value = if (!hasSavedSession || !authRepository.isSessionValid()) {
                if (hasSavedSession) {
                    sessionDataSource.clearSession()
                    runtimeCookieStore.clearRuntimeCookies()
                }
                AppDestination.LOGIN
            } else {
                _activeUsername.value = session.username
                AppDestination.HOME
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
        _destination.value = AppDestination.HOME
    }

    fun onDraftCreated() {
        _dashboardRefreshVersion.value++
        _destination.value = AppDestination.HOME
    }

    fun openAnnualLeave() {
        _destination.value = AppDestination.ANNUAL_LEAVE
    }

    fun openOvertime() {
        _destination.value = AppDestination.OVERTIME
    }

    fun openOvertimeAbility() {
        _destination.value = AppDestination.OVERTIME_ABILITY
    }

    fun openEventExport() {
        _destination.value = AppDestination.EVENT_EXPORT
    }

    fun openUrgentWork() {
        _destination.value = AppDestination.URGENT_WORK
    }

    fun openSignedFormsTodo() {
        _destination.value = AppDestination.SIGNED_FORMS_TODO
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
