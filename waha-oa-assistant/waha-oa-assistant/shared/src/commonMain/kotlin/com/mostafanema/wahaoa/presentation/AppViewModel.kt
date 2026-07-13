package com.mostafanema.wahaoa.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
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
}

class AppViewModel(
    private val sessionDataSource: CookieSessionDataSource,
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _destination = MutableStateFlow(AppDestination.LOADING)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()
    private val _selectedApplicationType = MutableStateFlow(ApplicationType.LEAVE)
    val selectedApplicationType: StateFlow<ApplicationType> = _selectedApplicationType.asStateFlow()

    init {
        viewModelScope.launch {
            val hasSavedSession = !sessionDataSource.getSession()?.cookies.isNullOrEmpty()
            _destination.value = if (!hasSavedSession || !authRepository.isSessionValid()) {
                if (hasSavedSession) sessionDataSource.clearSession()
                AppDestination.LOGIN
            } else {
                AppDestination.HOME
            }
        }
    }

    fun onLoggedIn() {
        _destination.value = AppDestination.HOME
    }

    fun onSessionExpired() {
        viewModelScope.launch {
            sessionDataSource.clearSession()
            _destination.value = AppDestination.LOGIN
        }
    }

    fun openApplications(type: ApplicationType) {
        _selectedApplicationType.value = type
        _destination.value = AppDestination.APPLICATIONS
    }

    fun returnHome() {
        _destination.value = AppDestination.HOME
    }

    fun openAnnualLeave() {
        _destination.value = AppDestination.ANNUAL_LEAVE
    }

}
