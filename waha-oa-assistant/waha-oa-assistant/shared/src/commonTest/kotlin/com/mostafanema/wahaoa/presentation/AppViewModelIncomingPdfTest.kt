package com.mostafanema.wahaoa.presentation

import androidx.lifecycle.ViewModelStore
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.LoginRequest
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingDraftType
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfInbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelIncomingPdfTest {
    private val viewModelStores = mutableListOf<ViewModelStore>()

    @AfterTest
    fun tearDown() {
        viewModelStores.forEach(ViewModelStore::clear)
        viewModelStores.clear()
        IncomingPdfInbox.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun importedPdfIsRetainedThroughLoginAndRoutesToSelectedDraft() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val bytes = "%PDF-1.7\nform".encodeToByteArray()
        val viewModel = createViewModel(
            sessionDataSource = FakeSessionDataSource(),
            authRepository = FakeAuthRepository(),
        )

        IncomingPdfInbox.receive("Overtime.pdf", bytes)
        advanceUntilIdle()

        assertEquals(AppDestination.LOGIN, viewModel.destination.value)
        assertEquals("Overtime.pdf", assertNotNull(viewModel.incomingPdf.value).fileName)

        viewModel.onLoggedIn("mostafa.n3ma")
        viewModel.useIncomingPdf(IncomingDraftType.OVERTIME)

        assertEquals(AppDestination.OVERTIME, viewModel.destination.value)
        assertNull(viewModel.incomingPdf.value)
        val document = assertNotNull(viewModel.draftDocument.value)
        assertEquals("Overtime.pdf", document.fileName)
        assertContentEquals(bytes, document.bytes)
    }

    @Test
    fun returningHomeClearsImportedDraftDocument() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val viewModel = createViewModel(
            sessionDataSource = FakeSessionDataSource(
                CookieSession(mapOf("PHPSESSID" to "session"), "mostafa.n3ma"),
            ),
            authRepository = FakeAuthRepository(isSessionValid = true),
        )

        IncomingPdfInbox.receive("Leave.pdf", "%PDF-1.7".encodeToByteArray())
        advanceUntilIdle()
        viewModel.useIncomingPdf(IncomingDraftType.ANNUAL_LEAVE)
        viewModel.returnHome()

        assertEquals(AppDestination.HOME, viewModel.destination.value)
        assertNull(viewModel.draftDocument.value)
    }

    @Test
    fun startupFailureFallsBackToLoginInsteadOfLoadingForever() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val viewModel = createViewModel(
            sessionDataSource = FakeSessionDataSource(
                readFailure = LinkageError("Missing packaged runtime module"),
            ),
            authRepository = FakeAuthRepository(),
        )

        advanceUntilIdle()

        assertEquals(AppDestination.LOGIN, viewModel.destination.value)
    }

    private fun createViewModel(
        sessionDataSource: CookieSessionDataSource,
        authRepository: AuthRepository,
    ): AppViewModel {
        val viewModel = AppViewModel(
            sessionDataSource = sessionDataSource,
            authRepository = authRepository,
            runtimeCookieStore = FakeRuntimeCookieStore(),
        )
        ViewModelStore().also { store ->
            store.put("app", viewModel)
            viewModelStores += store
        }
        return viewModel
    }
}

private class FakeSessionDataSource(
    private var session: CookieSession? = null,
    private val readFailure: Throwable? = null,
) : CookieSessionDataSource {
    override suspend fun getSession(): CookieSession? {
        readFailure?.let { throw it }
        return session
    }
    override suspend fun saveSession(session: CookieSession) {
        this.session = session
    }
    override suspend fun clearSession() {
        session = null
    }
}

private class FakeAuthRepository(
    private val isSessionValid: Boolean = false,
) : AuthRepository {
    override suspend fun getCaptcha(): Result<CaptchaImage> = error("Not used")
    override suspend fun login(request: LoginRequest): Result<CookieSession> = error("Not used")
    override suspend fun isSessionValid(): Boolean = isSessionValid
}

private class FakeRuntimeCookieStore : RuntimeCookieStore {
    override suspend fun clearRuntimeCookies() = Unit
}
