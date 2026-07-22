package com.mostafanema.wahaoa.presentation.home

import androidx.lifecycle.ViewModelStore
import com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress
import com.mostafanema.wahaoa.domain.model.ApplicationSyncResult
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import com.mostafanema.wahaoa.domain.usecase.ObserveDashboardUseCase
import com.mostafanema.wahaoa.domain.usecase.SyncApplicationsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val viewModelStore = ViewModelStore()

    @AfterTest
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun signOutCancelsApplicationSyncBeforeContinuing() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val repository = CancellingApplicationRepository()
        val viewModel = HomeViewModel(
            observeDashboard = ObserveDashboardUseCase(repository),
            syncApplications = SyncApplicationsUseCase(repository),
        ).also { viewModelStore.put("home", it) }
        var signOutContinued = false

        assertTrue(repository.syncStarted)
        assertTrue(viewModel.uiState.value.isRefreshing)

        viewModel.cancelRefreshAndSignOut { signOutContinued = true }
        advanceUntilIdle()

        assertTrue(repository.syncCancelled)
        assertTrue(signOutContinued)
        assertFalse(viewModel.uiState.value.isRefreshing)
        assertNull(viewModel.uiState.value.syncProgress)
    }
}

private class CancellingApplicationRepository : ApplicationRepository {
    var syncStarted = false
    var syncCancelled = false

    override fun observeApplications(): Flow<List<OaApplication>> = flowOf(emptyList())

    override suspend fun syncApplications(
        onProgress: (ApplicationSyncProgress) -> Unit,
    ): Result<ApplicationSyncResult> {
        syncStarted = true
        return try {
            awaitCancellation()
        } finally {
            syncCancelled = true
        }
    }

    override suspend fun deleteDraft(application: OaApplication): Result<Unit> =
        Result.success(Unit)
}
