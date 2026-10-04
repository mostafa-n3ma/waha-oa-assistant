package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.LoginRequest
import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.repository.SavedAccountRepository
import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import kotlinx.coroutines.withTimeout
import kotlin.time.Clock

class LoginUseCase(
    private val authRepository: AuthRepository,
    private val cookieSessionDataSource: CookieSessionDataSource,
    private val savedAccountRepository: SavedAccountRepository,
    private val runtimeCookieStore: RuntimeCookieStore,
    private val sessionSync: OaSessionSyncService? = null,
) {
    suspend fun getCaptcha(): Result<CaptchaImage> = runCatching {
        // A CAPTCHA belongs to the server-side session that requested it. Always
        // start a fresh session so switching OA accounts cannot reuse old cookies.
        cookieSessionDataSource.clearSession()
        runtimeCookieStore.clearRuntimeCookies()
        authRepository.getCaptcha().getOrThrow()
    }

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
                    val authenticatedSession = CookieSession(
                        cookies = session.cookies,
                        username = request.username,
                    )
                    cookieSessionDataSource.saveSession(authenticatedSession)
                    savedAccountRepository.saveAccount(
                        SavedAccount(
                            username = request.username,
                            password = request.password,
                            lastUsedAt = Clock.System.now().toEpochMilliseconds(),
                        ),
                    )
                    runCatching { withTimeout(3_000) { sessionSync?.publish(authenticatedSession) } }
                    authenticatedSession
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
