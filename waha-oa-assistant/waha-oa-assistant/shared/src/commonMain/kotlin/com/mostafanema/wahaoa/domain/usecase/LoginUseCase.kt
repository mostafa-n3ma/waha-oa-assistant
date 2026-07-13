package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.LoginRequest
import com.mostafanema.wahaoa.domain.repository.AuthRepository

class LoginUseCase(
    private val authRepository: AuthRepository,
    private val cookieSessionDataSource: CookieSessionDataSource,
) {
    suspend fun getCaptcha(): Result<CaptchaImage> = authRepository.getCaptcha()

    suspend operator fun invoke(
        username: String,
        password: String,
        verificationCode: String,
    ): Result<CookieSession> {
        val request = LoginRequest(
            username = username.trim(),
            password = password,
            verificationCode = verificationCode.trim(),
        )
        validate(request)?.let { return Result.failure(it) }

        return authRepository.login(request).fold(
            onSuccess = { session ->
                runCatching {
                    cookieSessionDataSource.saveSession(session)
                    session
                }
            },
            onFailure = { error -> Result.failure(error) },
        )
    }

    private fun validate(request: LoginRequest): IllegalArgumentException? = when {
        request.username.isBlank() -> IllegalArgumentException("Username is required.")
        request.password.isBlank() -> IllegalArgumentException("Password is required.")
        request.verificationCode.isBlank() -> IllegalArgumentException("Verification code is required.")
        else -> null
    }
}
