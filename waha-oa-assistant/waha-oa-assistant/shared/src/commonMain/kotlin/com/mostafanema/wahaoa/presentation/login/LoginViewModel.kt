package com.mostafanema.wahaoa.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.domain.usecase.LoginUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveSavedAccountsUseCase
import com.mostafanema.wahaoa.domain.usecase.RestoreSharedOaSessionUseCase
import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class LoginViewModel(
    private val loginUseCase: LoginUseCase,
    observeSavedAccountsUseCase: ObserveSavedAccountsUseCase,
    private val sessionSync: OaSessionSyncService? = null,
    private val restoreSharedSession: RestoreSharedOaSessionUseCase? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()
    private val _loginSuccessEvents = Channel<String>(Channel.BUFFERED)
    val loginSuccessEvents = _loginSuccessEvents.receiveAsFlow()

    private var prefillRecentAccount = true

    init {
        viewModelScope.launch {
            observeSavedAccountsUseCase().collect { accounts ->
                _uiState.update { state ->
                    val recent = accounts.firstOrNull()
                    val shouldPrefill = prefillRecentAccount && state.username.isBlank()
                    state.copy(
                        savedAccounts = accounts,
                        username = if (shouldPrefill) recent?.username.orEmpty() else state.username,
                        password = if (shouldPrefill && state.fillSavedPassword) {
                            recent?.password.orEmpty()
                        } else {
                            state.password
                        },
                    )
                }
            }
        }
    }

    fun prepareForLogin(prefillSavedAccount: Boolean) {
        prefillRecentAccount = prefillSavedAccount
        val recent = _uiState.value.savedAccounts.firstOrNull()
        _uiState.update { state ->
            state.copy(
                username = if (prefillSavedAccount) recent?.username.orEmpty() else "",
                password = if (prefillSavedAccount && state.fillSavedPassword) {
                    recent?.password.orEmpty()
                } else {
                    ""
                },
                verificationCode = "",
                captchaImage = null,
                isLoggingIn = false,
                isLoggedIn = false,
                errorMessage = null,
            )
        }
        viewModelScope.launch {
            val signedIn = runCatching { sessionSync?.isSignedIn() == true }.getOrDefault(false)
            _uiState.update {
                it.copy(isSupabaseSignedIn = signedIn, isSyncConfigured = sessionSync?.isConfigured == true)
            }
            if (!signedIn || !trySharedSession(_uiState.value.username)) refreshCaptcha()
        }
    }

    fun onSupabaseEmailChanged(value: String) {
        _uiState.update { it.copy(supabaseEmail = value, syncMessage = null) }
    }

    fun onSupabasePasswordChanged(value: String) {
        _uiState.update { it.copy(supabasePassword = value, syncMessage = null) }
    }

    fun signInToSync() {
        val service = sessionSync ?: return
        val state = _uiState.value
        if (state.isSyncingSession) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingSession = true, syncMessage = null) }
            runCatching { service.signIn(state.supabaseEmail, state.supabasePassword) }
                .onSuccess {
                    _uiState.update {
                        it.copy(isSupabaseSignedIn = true, supabasePassword = "", isSyncingSession = false)
                    }
                    trySharedSession(_uiState.value.username)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSyncingSession = false, syncMessage = error.displayMessage("Supabase sign-in failed."))
                    }
                }
        }
    }

    fun useSharedSession() {
        viewModelScope.launch { trySharedSession(_uiState.value.username) }
    }

    private suspend fun trySharedSession(username: String): Boolean {
        val restore = restoreSharedSession ?: return false
        if (username.isBlank()) return false
        _uiState.update { it.copy(isSyncingSession = true, syncMessage = null) }
        val result = runCatching { restore(username) }
        _uiState.update {
            it.copy(
                isSyncingSession = false,
                syncMessage = when {
                    result.isFailure -> result.exceptionOrNull()?.displayMessage("Could not fetch the shared session.")
                    result.getOrNull() == false -> "No valid shared OA session for this account. Use CAPTCHA login."
                    else -> null
                },
            )
        }
        if (result.getOrDefault(false)) {
            _loginSuccessEvents.send(username.trim())
            return true
        }
        return false
    }

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onVerificationCodeChanged(value: String) {
        _uiState.update { it.copy(verificationCode = value, errorMessage = null) }
    }

    fun onSavedAccountSelected(account: SavedAccount) {
        prefillRecentAccount = false
        _uiState.update {
            it.copy(
                username = account.username,
                password = if (it.fillSavedPassword) account.password else "",
                verificationCode = "",
                errorMessage = null,
            )
        }
    }

    fun onFillSavedPasswordChanged(enabled: Boolean) {
        _uiState.update { state ->
            val savedPassword = state.savedAccounts
                .firstOrNull { it.username.equals(state.username, ignoreCase = true) }
                ?.password
                .orEmpty()
            state.copy(
                fillSavedPassword = enabled,
                password = if (enabled) savedPassword else "",
                errorMessage = null,
            )
        }
    }

    fun refreshCaptcha() {
        if (_uiState.value.isCaptchaLoading) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    captchaImage = null,
                    verificationCode = "",
                    isCaptchaLoading = true,
                    errorMessage = null,
                )
            }

            loginUseCase.getCaptcha().fold(
                onSuccess = { captcha ->
                    _uiState.update {
                        it.copy(captchaImage = captcha, isCaptchaLoading = false)
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isCaptchaLoading = false,
                            errorMessage = error.displayMessage("Could not load the CAPTCHA."),
                        )
                    }
                },
            )
        }
    }

    fun login() {
        val state = _uiState.value
        if (!state.canSubmit) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, errorMessage = null) }

            val result = runCatching {
                withTimeout(40_000) {
                    loginUseCase(
                        username = state.username,
                        password = state.password,
                        verificationCode = state.verificationCode,
                    )
                }
            }.fold(
                onSuccess = { it },
                onFailure = { Result.failure(it) },
            )
            result.fold(
                onSuccess = {
                    val username = state.username.trim()
                    _uiState.update {
                        it.copy(
                            password = "",
                            isLoggingIn = false,
                            isLoggedIn = true,
                        )
                    }
                    _loginSuccessEvents.send(username)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            errorMessage = error.displayMessage("Login failed."),
                        )
                    }
                },
            )
        }
    }

    private fun Throwable.displayMessage(fallback: String): String =
        message?.takeIf(String::isNotBlank) ?: fallback
}
