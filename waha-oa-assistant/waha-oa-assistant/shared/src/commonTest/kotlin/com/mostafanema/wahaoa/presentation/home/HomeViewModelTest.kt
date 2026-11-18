package com.mostafanema.wahaoa.presentation.home

import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.domain.datasource.ApplicationCacheRemoteDataSource
import com.mostafanema.wahaoa.domain.usecase.SyncCachedApplicationsUseCase
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.assertEquals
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
    private fun createHome(
        local: RefreshCache,
        refresh: suspend () -> Result<ApplicationSyncResult>,
        upload: suspend (List<OaApplication>) -> Unit,
        balances: com.mostafanema.wahaoa.domain.usecase.UpdateAllEmployeesBalencesUseCase? = null,
    ): HomeViewModel {
        val repository = object : ApplicationRepository {
            override fun observeApplications() = local.observeAll()
            override suspend fun syncApplications(onProgress: (ApplicationSyncProgress) -> Unit) = refresh()
            override suspend fun deleteDraft(application: OaApplication) = Result.success(Unit)
        }
        val remote = object : ApplicationCacheRemoteDataSource {
            override suspend fun uploadCachedApplications(applications: List<OaApplication>, onProgress: (Int, Int) -> Unit) {
                upload(applications)
                onProgress(applications.size, applications.size)
            }
        }
        return HomeViewModel(ObserveDashboardUseCase(repository), SyncApplicationsUseCase(repository),
            SyncCachedApplicationsUseCase(local, remote), balances).also { viewModelStore.put("home", it) }
    }

    @Test fun successfulRefreshUploadsTheNewCacheAndAllowsManualRetry() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val local = RefreshCache()
        val calls = mutableListOf<String>()
        val home = createHome(local, {
            calls += "refresh"
            local.rows.value = listOf(cachedApplication("new"))
            Result.success(ApplicationSyncResult(1, 0, 0))
        }, { rows -> calls += "upload:${rows.single().runId}" })
        advanceUntilIdle()
        assertEquals(listOf("refresh", "upload:new"), calls)
        assertFalse(home.uiState.value.isRefreshing)
        assertFalse(home.uiState.value.isUploading)
        assertNull(home.uiState.value.serverSyncError)
        home.syncToServer()
        advanceUntilIdle()
        assertEquals(listOf("refresh", "upload:new", "upload:new"), calls)
    }

    @Test fun failedRefreshDoesNotUploadStaleCache() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        var uploaded = false
        val home = createHome(RefreshCache(), { Result.failure(IllegalStateException("OA unavailable")) }, { uploaded = true })
        advanceUntilIdle()
        assertFalse(uploaded)
        assertEquals("OA unavailable", home.uiState.value.errorMessage)
    }

    @Test fun uploadFailurePreservesSuccessfulRefreshAndSupportsRetry() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        var fail = true
        val home = createHome(RefreshCache(), { Result.success(ApplicationSyncResult(0, 0, 0)) }, {
            if (fail) error("Supabase unavailable")
        })
        advanceUntilIdle()
        assertNull(home.uiState.value.errorMessage)
        assertEquals("Applications are up to date.", home.uiState.value.refreshMessage)
        assertTrue(home.uiState.value.serverSyncError!!.contains("Supabase unavailable"))
        fail = false
        home.syncToServer()
        advanceUntilIdle()
        assertNull(home.uiState.value.serverSyncError)
    }

    @Test fun signOutCancelsAutomaticUploadAndDuplicateActionsAreIgnored() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        var refreshes = 0
        var uploads = 0
        var cancelled = false
        val home = createHome(RefreshCache(), {
            refreshes++
            Result.success(ApplicationSyncResult(0, 0, 0))
        }, {
            uploads++
            try { awaitCancellation() } finally { cancelled = true }
        })
        assertTrue(home.uiState.value.isUploading)
        home.refresh()
        home.syncToServer()
        assertEquals(1, refreshes)
        assertEquals(1, uploads)
        var ready = false
        home.cancelRefreshAndSignOut { ready = true }
        advanceUntilIdle()
        assertTrue(cancelled)
        assertTrue(ready)
        assertFalse(home.uiState.value.isRefreshing)
        assertFalse(home.uiState.value.isUploading)
    }

    @Test fun expiredRefreshIsConsumedBeforeLoginAndDoesNotRepeatAfterRefresh() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        var expired = true
        val home = createHome(RefreshCache(), {
            if (expired) Result.failure(com.mostafanema.wahaoa.domain.model.SessionExpiredException())
            else Result.success(ApplicationSyncResult(0,0,0))
        }, {})
        assertTrue(home.uiState.value.isSessionExpired)
        var atLogin = false
        home.cancelRefreshAndSignOut { assertFalse(home.uiState.value.isSessionExpired); atLogin = true }
        advanceUntilIdle(); assertTrue(atLogin)
        expired = false; home.refresh(); advanceUntilIdle()
        assertFalse(home.uiState.value.isSessionExpired)
    }

    @Test fun balanceFailuresStayOnDashboardAndAllowRetry() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        for (error in listOf(com.mostafanema.wahaoa.domain.model.SessionExpiredException(), com.mostafanema.wahaoa.domain.model.BalanceAccessDeniedException())) {
            val cache = object : com.mostafanema.wahaoa.domain.repository.EmployeeBalanceCacheRepository {
                override suspend fun beginBatch(scope: com.mostafanema.wahaoa.domain.model.BalanceCacheScope, expectedKeys: Set<String>, restart: Boolean) = com.mostafanema.wahaoa.domain.model.BalanceBatchState(expectedKeys)
                override suspend fun reserveRequest(scope: com.mostafanema.wahaoa.domain.model.BalanceCacheScope, nextRequestAt: String) = Unit
                override suspend fun prepare(): com.mostafanema.wahaoa.domain.model.BalanceCacheScope = throw error
                override suspend fun saveAndUpload(scope: com.mostafanema.wahaoa.domain.model.BalanceCacheScope, balance: com.mostafanema.wahaoa.domain.model.EmployeeBalanceCache) = Unit
                override suspend fun markCompleted(scope: com.mostafanema.wahaoa.domain.model.BalanceCacheScope, checkedAt: String) = Unit
                override suspend fun lastCompletedAt() = "previous"
            }
            val employees = object : com.mostafanema.wahaoa.domain.repository.EmployeeRepository {
                override suspend fun getEmployees() = emptyList<com.mostafanema.wahaoa.domain.model.Employee>()
            }
            val leaves = object : com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository {
                override suspend fun createDraft(document: com.mostafanema.wahaoa.domain.model.DraftDocument): Result<com.mostafanema.wahaoa.domain.model.AnnualLeaveDraft> = error("Unused")
                override suspend fun saveDraft(input: com.mostafanema.wahaoa.domain.model.AnnualLeaveDraftInput): Result<Unit> = error("Unused")
                override suspend fun getBalance(employeeId: String, runId: String?): Result<com.mostafanema.wahaoa.domain.model.AnnualLeaveBalance> = error("Unused")
            }
            val overtime = object : com.mostafanema.wahaoa.domain.repository.OvertimeRepository {
                override suspend fun createDraft(document: com.mostafanema.wahaoa.domain.model.DraftDocument): Result<com.mostafanema.wahaoa.domain.model.OvertimeDraft> = error("Unused")
                override suspend fun saveDraft(input: com.mostafanema.wahaoa.domain.model.OvertimeDraftInput): Result<Unit> = error("Unused")
                override suspend fun getCounters(employeeId: String, runId: String?): Result<com.mostafanema.wahaoa.domain.model.OvertimeCounters> = error("Unused")
            }
            val updater = com.mostafanema.wahaoa.domain.usecase.UpdateAllEmployeesBalencesUseCase(
                com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase(employees),
                com.mostafanema.wahaoa.domain.usecase.GetAnnualLeaveBalanceUseCase(leaves),
                com.mostafanema.wahaoa.domain.usecase.GetOvertimeCountersUseCase(overtime), cache, UnconfinedTestDispatcher(testScheduler))
            val home = createHome(RefreshCache(), { Result.success(ApplicationSyncResult(0,0,0)) }, {}, updater)
            repeat(2) {
                home.updateEmployeesBalances(); advanceUntilIdle()
                assertFalse(home.uiState.value.isSessionExpired)
                assertFalse(home.uiState.value.isUpdatingBalances)
                assertTrue(home.uiState.value.balanceError!!.contains("Balance update stopped"))
                assertEquals("previous", home.uiState.value.lastBalanceCacheAt)
            }
        }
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

private fun cachedApplication(runId: String) = OaApplication(
    runId, "", "127", "", "", bucket = ApplicationBucket.TODO,
    workName = "Overtime", sourceAccountUsername = "oa-account",
)

private class RefreshCache : ApplicationLocalDataSource {
    val rows = MutableStateFlow(listOf(cachedApplication("old")))
    override fun observeAll() = rows
    override suspend fun removeMalformedLegacyRows(): Int = error("Unexpected cache mutation")
    override suspend fun repairMissingEmployeeNames(): Int = error("Unexpected cache mutation")
    override suspend fun resetUrgentDetailsMissingPeriods(): Int = error("Unexpected cache mutation")
    override suspend fun assignUnownedApplications(accountUsername: String): Int = error("Unexpected cache mutation")
    override suspend fun getRunIds(accountUsername: String): Set<String> = error("Unexpected OA fetch")
    override suspend fun getIncomplete(accountUsername: String): List<OaApplication> = error("Unexpected OA fetch")
    override suspend fun upsertMetadata(applications: List<OaApplication>) = error("Unexpected cache mutation")
    override suspend fun upsertDetails(application: OaApplication) = error("Unexpected cache mutation")
    override suspend fun markDetailsFailed(runId: String) = error("Unexpected cache mutation")
    override suspend fun delete(runId: String) = error("Unexpected cache mutation")
    override suspend fun reconcileRunIds(accountUsername: String, remoteRunIds: Set<String>): Int = error("Unexpected cache mutation")
    override suspend fun clear() = error("Unexpected cache mutation")
}
