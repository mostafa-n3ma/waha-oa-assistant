package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.LoginRequest
import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.repository.SavedAccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LoginUseCaseTest {
    @Test
    fun captchaIsLoadedFromRepository() = runTest {
        val captcha = CaptchaImage(byteArrayOf(1, 2, 3))
        val repository = FakeAuthRepository(captchaResult = Result.success(captcha))
        val useCase = LoginUseCase(
            repository,
            FakeCookieSessionDataSource(),
            FakeSavedAccountRepository(),
            FakeRuntimeCookieStore(),
        )

        val result = useCase.getCaptcha()

        assertTrue(result.isSuccess)
        assertContentEquals(captcha.bytes, result.getOrThrow().bytes)
    }

    @Test
    fun successfulLoginSavesCookieSession() = runTest {
        val session = CookieSession(mapOf("PHPSESSID" to "session-value"))
        val repository = FakeAuthRepository(loginResult = Result.success(session))
        val sessionDataSource = FakeCookieSessionDataSource()
        val accountRepository = FakeSavedAccountRepository()
        val useCase = LoginUseCase(repository, sessionDataSource, accountRepository, FakeRuntimeCookieStore())

        val result = useCase(
            username = " mostafa.n3ma ",
            password = "password",
            verificationCode = " 45hw ",
        )

        assertEquals("mostafa.n3ma", result.getOrThrow().username)
        assertEquals("mostafa.n3ma", sessionDataSource.session?.username)
        assertEquals("mostafa.n3ma", accountRepository.savedAccount?.username)
        assertEquals("password", accountRepository.savedAccount?.password)
        assertEquals("mostafa.n3ma", repository.lastLoginRequest?.username)
        assertEquals("45hw", repository.lastLoginRequest?.verificationCode)
    }

    @Test
    fun failedLoginDoesNotReplaceSavedSession() = runTest {
        val repository = FakeAuthRepository(
            loginResult = Result.failure(IllegalStateException("Invalid CAPTCHA")),
        )
        val sessionDataSource = FakeCookieSessionDataSource()
        val useCase = LoginUseCase(
            repository,
            sessionDataSource,
            FakeSavedAccountRepository(),
            FakeRuntimeCookieStore(),
        )

        val result = useCase("user", "password", "wrong")

        assertTrue(result.isFailure)
        assertNull(sessionDataSource.session)
    }

    @Test
    fun blankInputFailsBeforeCallingRepository() = runTest {
        val repository = FakeAuthRepository()
        val useCase = LoginUseCase(
            repository,
            FakeCookieSessionDataSource(),
            FakeSavedAccountRepository(),
            FakeRuntimeCookieStore(),
        )

        val result = useCase("", "password", "code")

        assertIs<IllegalArgumentException>(result.exceptionOrNull())
        assertNull(repository.lastLoginRequest)
    }
}

private class FakeRuntimeCookieStore : RuntimeCookieStore {
    override suspend fun clearRuntimeCookies() = Unit
}

private class FakeSavedAccountRepository : SavedAccountRepository {
    var savedAccount: SavedAccount? = null

    override fun observeAccounts(): Flow<List<SavedAccount>> = flowOf(emptyList())

    override suspend fun saveAccount(account: SavedAccount) {
        savedAccount = account
    }
}

private class FakeAuthRepository(
    private val captchaResult: Result<CaptchaImage> = Result.success(CaptchaImage(byteArrayOf(1))),
    private val loginResult: Result<CookieSession> = Result.failure(IllegalStateException("Not configured")),
) : AuthRepository {
    var lastLoginRequest: LoginRequest? = null

    override suspend fun getCaptcha(): Result<CaptchaImage> = captchaResult

    override suspend fun login(request: LoginRequest): Result<CookieSession> {
        lastLoginRequest = request
        return loginResult
    }

    override suspend fun isSessionValid(): Boolean = true
}

private class FakeCookieSessionDataSource : CookieSessionDataSource {
    var session: CookieSession? = null

    override suspend fun getSession(): CookieSession? = session

    override suspend fun saveSession(session: CookieSession) {
        this.session = session
    }

    override suspend fun clearSession() {
        session = null
    }
}
