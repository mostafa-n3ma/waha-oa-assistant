package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.*
import com.mostafanema.wahaoa.domain.repository.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateAllEmployeesBalencesUseCaseTest {
    private class Cache : EmployeeBalanceCacheRepository {
        val rows = mutableListOf<EmployeeBalanceCache>()
        var completed: String? = "previous"
        var failUpload = false
        var batch: BalanceBatchState? = null
        override suspend fun beginBatch(scope: BalanceCacheScope, expectedKeys: Set<String>, restart: Boolean): BalanceBatchState {
            batch = BalanceBatchState(expectedKeys, if (restart) emptySet() else batch?.completedKeys ?: emptySet(), batch?.nextRequestAt)
            return batch!!
        }
        override suspend fun reserveRequest(scope: BalanceCacheScope, nextRequestAt: String) { batch = batch!!.copy(nextRequestAt = nextRequestAt) }
        override suspend fun pendingBatch() = batch
        override suspend fun prepare() = BalanceCacheScope("owner", "oa")
        override suspend fun saveAndUpload(scope: BalanceCacheScope, balance: EmployeeBalanceCache) {
            if (failUpload) error("Upload failed")
            rows += balance
            batch = batch?.let { it.copy(completedKeys = it.completedKeys + balanceCheckpointKey(balance.employeeId, balance.kind)) }
        }
        override suspend fun markCompleted(scope: BalanceCacheScope, checkedAt: String) { completed = checkedAt; batch = null }
        override suspend fun lastCompletedAt() = completed
    }
    private fun useCase(cache: Cache, dispatcher: CoroutineDispatcher, calls: MutableList<String>,
                        leaveError: Throwable? = null, delayMillis: Long = 500): UpdateAllEmployeesBalencesUseCase {
        val employees = object : EmployeeRepository {
            override suspend fun getEmployees() = listOf("1", "2").map { Employee(it, "Employee $it", "", "", "", "") }
        }
        val leaves = object : AnnualLeaveRepository {
            override suspend fun createDraft(document: DraftDocument): Result<AnnualLeaveDraft> = error("Not used")
            override suspend fun saveDraft(input: AnnualLeaveDraftInput): Result<Unit> = error("Not used")
            override suspend fun getBalance(employeeId: String, runId: String?): Result<AnnualLeaveBalance> {
                calls += "leave:$employeeId"
                return if (leaveError != null) Result.failure(leaveError) else Result.success(AnnualLeaveBalance(28, 2))
            }
        }
        val overtime = object : OvertimeRepository {
            override suspend fun createDraft(document: DraftDocument): Result<OvertimeDraft> = error("Not used")
            override suspend fun saveDraft(input: OvertimeDraftInput): Result<Unit> = error("Not used")
            override suspend fun getCounters(employeeId: String, runId: String?): Result<OvertimeCounters> {
                calls += "overtime:$employeeId"
                return Result.success(OvertimeCounters(4.0, 10.0, 130.0, ""))
            }
        }
        return UpdateAllEmployeesBalencesUseCase(GetEmployeesUseCase(employees), GetAnnualLeaveBalanceUseCase(leaves),
            GetOvertimeCountersUseCase(overtime), cache, dispatcher, delayMillis, { kotlin.time.Instant.fromEpochMilliseconds((dispatcher as TestDispatcher).scheduler.currentTime) })
    }
    @Test fun individualUpdateChecksOnlySelectedEmployeeWithoutStartingBatch() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>()
        val result = useCase(cache, StandardTestDispatcher(testScheduler), calls).updateEmployee(
            Employee("2", "Employee 2", "", "", "", "")) {}
        assertEquals(listOf("leave:2", "overtime:2"), calls)
        assertEquals(2, result.uploaded)
        assertNull(cache.batch)
        assertEquals("previous", cache.completed)
    }
    @Test fun sequentialDelayedChecksReportUploadsAndCompleteOnlyAtEnd() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>(); val progress = mutableListOf<BalanceUpdateProgress>()
        val result = useCase(cache, StandardTestDispatcher(testScheduler), calls)(onProgress = progress::add)
        assertEquals(listOf("leave:1", "overtime:1", "leave:2", "overtime:2"), calls)
        assertEquals(1500L, testScheduler.currentTime)
        assertEquals(4, result.uploaded); assertEquals(4, progress.last().completed)
        assertEquals(0, progress.last().failed); assertNotNull(result.completedAt)
        assertEquals(result.completedAt, cache.completed)
        assertEquals("0.0", cache.rows[1].result["remaining_year_hours"].toString())
    }
    @Test fun twentySecondDelayShowsCountdownAndDoesNotSendAnotherRequestEarly() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>(); val progress = mutableListOf<BalanceUpdateProgress>()
        val task = launch { useCase(cache, StandardTestDispatcher(testScheduler), calls, delayMillis = 20_000).invoke(onProgress = progress::add) }
        runCurrent(); assertEquals(listOf("leave:1"), calls)
        assertEquals(20, progress.last().waitingSeconds)
        advanceTimeBy(19_999); runCurrent(); assertEquals(listOf("leave:1"), calls)
        advanceTimeBy(1); runCurrent(); assertEquals(listOf("leave:1", "overtime:1"), calls)
        task.cancelAndJoin()
    }
    @Test fun partialFailuresKeepOldCompletionDateAndStillUploadOtherBalances() = runTest {
        val cache = Cache(); val progress = mutableListOf<BalanceUpdateProgress>()
        val result = useCase(cache, StandardTestDispatcher(testScheduler), mutableListOf(), IllegalStateException("OA failed"))(onProgress = progress::add)
        assertEquals(2, result.uploaded); assertEquals(2, result.failures.size)
        assertEquals("previous", cache.completed); assertNull(result.completedAt)
        assertTrue(cache.rows.all { it.kind == "overtime" }); assertEquals(2, progress.last().failed)
    }
    @Test fun failedUploadsAreNotCountedAsCachedSuccess() = runTest {
        val cache = Cache().apply { failUpload = true }
        val result = useCase(cache, StandardTestDispatcher(testScheduler), mutableListOf()).invoke {}
        assertEquals(0, result.uploaded); assertEquals(4, result.failures.size)
        assertEquals("previous", cache.completed); assertTrue(cache.rows.isEmpty())
    }
    @Test fun expiredSessionStopsTheBatchImmediately() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>()
        assertFailsWith<SessionExpiredException> {
            useCase(cache, StandardTestDispatcher(testScheduler), calls, SessionExpiredException()).invoke {}
        }
        assertEquals(listOf("leave:1"), calls); assertEquals("previous", cache.completed)
    }
    @Test fun accessDeniedStopsWithoutCheckingRemainingEmployees() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>()
        assertFailsWith<BalanceAccessDeniedException> {
            useCase(cache, StandardTestDispatcher(testScheduler), calls, BalanceAccessDeniedException()).invoke {}
        }
        assertEquals(listOf("leave:1"), calls); assertEquals("previous", cache.completed)
    }
    @Test fun retrySkipsSavedSuccessesAndRespectsReservedCooldown() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>(); val dispatcher = StandardTestDispatcher(testScheduler)
        val first = launch { useCase(cache, dispatcher, calls).invoke {} }
        runCurrent(); first.cancelAndJoin()
        assertEquals(listOf("leave:1"), calls)
        assertEquals(setOf("1:leave"), cache.batch!!.completedKeys)
        calls.clear()
        val result = useCase(cache, dispatcher, calls).invoke {}
        assertEquals(listOf("overtime:1", "leave:2", "overtime:2"), calls)
        assertEquals(1500L, testScheduler.currentTime)
        assertEquals(4, result.uploaded)
        assertNotNull(result.completedAt)
    }
    @Test fun restartIntentionallyChecksPreviouslyCompletedBalancesAgain() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>(); val dispatcher = StandardTestDispatcher(testScheduler)
        val first = launch { useCase(cache, dispatcher, calls).invoke {} }
        runCurrent(); first.cancelAndJoin(); calls.clear()
        useCase(cache, dispatcher, calls).invoke(restart = true) {}
        assertEquals(listOf("leave:1", "overtime:1", "leave:2", "overtime:2"), calls)
    }
    @Test fun cancellationDuringDelayPreventsFurtherChecks() = runTest {
        val cache = Cache(); val calls = mutableListOf<String>()
        val task = launch { useCase(cache, StandardTestDispatcher(testScheduler), calls).invoke {} }
        runCurrent(); task.cancelAndJoin()
        assertEquals(listOf("leave:1"), calls); assertEquals("previous", cache.completed)
    }
}
