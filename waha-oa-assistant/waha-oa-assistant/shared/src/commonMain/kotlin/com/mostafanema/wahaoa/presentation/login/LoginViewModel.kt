package com.mostafanema.wahaoa.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.usecase.LoginUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(
    private val loginUseCase: LoginUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        refreshCaptcha()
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

            loginUseCase(
                username = state.username,
                password = state.password,
                verificationCode = state.verificationCode,
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            password = "",
                            isLoggingIn = false,
                            isLoggedIn = true,
                        )
                    }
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
