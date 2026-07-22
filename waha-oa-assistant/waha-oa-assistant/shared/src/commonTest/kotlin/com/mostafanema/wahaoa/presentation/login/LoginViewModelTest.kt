package com.mostafanema.wahaoa.presentation.login

import androidx.lifecycle.ViewModelStore
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.LoginRequest
import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.repository.SavedAccountRepository
import com.mostafanema.wahaoa.domain.usecase.LoginUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveSavedAccountsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    private val viewModelStore = ViewModelStore()

    @AfterTest
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun successfulLoginNavigationEventIsNotReplayedWhenLoginScreenReturns() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val accountRepository = LoginFakeSavedAccountRepository()
        val loginUseCase = LoginUseCase(
            authRepository = LoginFakeAuthRepository(),
            cookieSessionDataSource = LoginFakeSessionDataSource(),
            savedAccountRepository = accountRepository,
            runtimeCookieStore = LoginFakeRuntimeCookieStore(),
        )
        val viewModel = LoginViewModel(
            loginUseCase = loginUseCase,
            observeSavedAccountsUseCase = ObserveSavedAccountsUseCase(accountRepository),
        ).also { viewModelStore.put("login", it) }

        viewModel.prepareForLogin(prefillSavedAccount = false)
        viewModel.onUsernameChanged("first.account")
        viewModel.onPasswordChanged("password")
        viewModel.onVerificationCodeChanged("captcha")
        val navigation = async { viewModel.loginSuccessEvents.first() }

        viewModel.login()
        advanceUntilIdle()

        assertEquals("first.account", navigation.await())

        viewModel.prepareForLogin(prefillSavedAccount = false)
        advanceUntilIdle()

        val replayedEvent = withTimeoutOrNull(1) { viewModel.loginSuccessEvents.first() }
        assertNull(replayedEvent)
    }
}

private class LoginFakeAuthRepository : AuthRepository {
    override suspend fun getCaptcha(): Result<CaptchaImage> =
        Result.success(CaptchaImage(byteArrayOf(1, 2, 3)))

    override suspend fun login(request: LoginRequest): Result<CookieSession> =
        Result.success(CookieSession(mapOf("PHPSESSID" to "new-session")))

    override suspend fun isSessionValid(): Boolean = true
}

private class LoginFakeSessionDataSource : CookieSessionDataSource {
    private var session: CookieSession? = null

    override suspend fun getSession(): CookieSession? = session

    override suspend fun saveSession(session: CookieSession) {
        this.session = session
    }

    override suspend fun clearSession() {
        session = null
    }
}

private class LoginFakeRuntimeCookieStore : RuntimeCookieStore {
    override suspend fun clearRuntimeCookies() = Unit
}

private class LoginFakeSavedAccountRepository : SavedAccountRepository {
    private var accounts = emptyList<SavedAccount>()

    override fun observeAccounts(): Flow<List<SavedAccount>> = flowOf(accounts)

    override suspend fun saveAccount(account: SavedAccount) {
        accounts = listOf(account)
    }
}
