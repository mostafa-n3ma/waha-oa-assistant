package com.mostafanema.wahaoa.presentation.login

import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.SavedAccount

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val verificationCode: String = "",
    val captchaImage: CaptchaImage? = null,
    val isCaptchaLoading: Boolean = false,
    val isLoggingIn: Boolean = false,
    val isLoggedIn: Boolean = false,
    val errorMessage: String? = null,
    val savedAccounts: List<SavedAccount> = emptyList(),
    val fillSavedPassword: Boolean = true,
    val supabaseEmail: String = "",
    val supabasePassword: String = "",
    val isSupabaseSignedIn: Boolean = false,
    val isSyncConfigured: Boolean = false,
    val isSyncingSession: Boolean = false,
    val syncMessage: String? = null,
) {
    val canSubmit: Boolean
        get() = username.isNotBlank() &&
            password.isNotBlank() &&
            verificationCode.isNotBlank() &&
            captchaImage != null &&
            !isCaptchaLoading &&
            !isLoggingIn
}
