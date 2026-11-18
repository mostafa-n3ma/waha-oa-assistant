package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.*
import com.mostafanema.wahaoa.domain.repository.EmployeeBalanceCacheRepository
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.Duration.Companion.milliseconds

/** Explicit batch only: never called by application refresh or draft creation. */
class UpdateAllEmployeesBalencesUseCase(
    private val employees: GetEmployeesUseCase,
    private val leaves: GetAnnualLeaveBalanceUseCase,
    private val overtime: GetOvertimeCountersUseCase,
    private val cache: EmployeeBalanceCacheRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val requestDelayMillis: Long = 20_000,
    private val now: () -> Instant = { Clock.System.now() },
) {
    suspend fun lastCompletedAt(): String? = withContext(dispatcher) { cache.lastCompletedAt() }

    suspend fun pendingBatch(): BalanceBatchState? = withContext(dispatcher) { cache.pendingBatch() }

    suspend operator fun invoke(restart: Boolean = false, onProgress: (BalanceUpdateProgress) -> Unit): BalanceUpdateResult = withContext(dispatcher) {
        val scope = cache.prepare() // Fail before sending any OA requests if server sync is unavailable.
        val all = employees().distinctBy { it.id }
        require(all.isNotEmpty()) { "No employees found." }
        val total = all.size * 2
        val expectedKeys = all.flatMap { employee -> listOf("leave", "overtime").map { balanceCheckpointKey(employee.id, it) } }.toSet()
        val batch = cache.beginBatch(scope, expectedKeys, restart)
        var completed = batch.completedKeys.size
        var uploaded = completed
        var nextRequestAt = batch.nextRequestAt?.let(Instant::parse)
        val failures = mutableListOf<String>()
        onProgress(BalanceUpdateProgress(completed, total, uploaded, 0, ""))
        for (employee in all) for (kind in listOf("leave", "overtime")) {
            if (balanceCheckpointKey(employee.id, kind) in batch.completedKeys) continue
            ensureActive()
            var waitMillis = nextRequestAt?.let { (it - now()).inWholeMilliseconds.coerceAtLeast(0) } ?: 0
            while (waitMillis > 0) {
                onProgress(BalanceUpdateProgress(completed, total, uploaded, failures.size, employee.name, ((waitMillis + 999) / 1000).toInt()))
                val step = minOf(waitMillis, 1000)
                delay(step)
                waitMillis -= step
            }
            onProgress(BalanceUpdateProgress(completed, total, uploaded, failures.size, employee.name))
            // Reserve the next permitted time before the request, including failures or app termination.
            nextRequestAt = now() + requestDelayMillis.milliseconds
            cache.reserveRequest(scope, nextRequestAt.toString())
            try {
                updateBalance(scope, employee, kind)
                uploaded++
            } catch (error: CancellationException) { throw error
            } catch (error: BalanceAccessDeniedException) { onProgress(BalanceUpdateProgress(completed + 1, total, uploaded, failures.size + 1, employee.name)); throw error
            } catch (error: SessionExpiredException) { onProgress(BalanceUpdateProgress(completed + 1, total, uploaded, failures.size + 1, employee.name)); throw error
            } catch (error: Exception) {
                failures += "${employee.name} ($kind): ${error.message ?: "Update failed"}"
            } finally {
                // Leave the configured delay after the response; cancellation already has the pre-call reservation.
                if (currentCoroutineContext().isActive) {
                    nextRequestAt = now() + requestDelayMillis.milliseconds
                    cache.reserveRequest(scope, nextRequestAt.toString())
                }
            }
            completed++
            onProgress(BalanceUpdateProgress(completed, total, uploaded, failures.size, employee.name))
        }
        val completedAt = if (failures.isEmpty()) now().toString().also { cache.markCompleted(scope, it) } else null
        BalanceUpdateResult(uploaded, total, failures, completedAt)
    }
    suspend fun getEmployees(): List<Employee> = withContext(dispatcher) { employees().distinctBy { it.id }.sortedBy { it.name } }

    suspend fun updateEmployee(employee: Employee, onProgress: (BalanceUpdateProgress) -> Unit): BalanceUpdateResult = withContext(dispatcher) {
        val scope = cache.prepare()
        val failures = mutableListOf<String>()
        var uploaded = 0
        for ((index, kind) in listOf("leave", "overtime").withIndex()) {
            ensureActive()
            onProgress(BalanceUpdateProgress(index, 2, uploaded, failures.size, employee.name))
            try {
                updateBalance(scope, employee, kind)
                uploaded++
            } catch (error: CancellationException) { throw error
            } catch (error: BalanceAccessDeniedException) { throw error
            } catch (error: SessionExpiredException) { throw error
            } catch (error: Exception) {
                failures += "${employee.name} ($kind): ${error.message ?: "Update failed"}"
            }
            onProgress(BalanceUpdateProgress(index + 1, 2, uploaded, failures.size, employee.name))
        }
        BalanceUpdateResult(uploaded, 2, failures, null)
    }

    private suspend fun updateBalance(scope: BalanceCacheScope, employee: Employee, kind: String) {
        val values = if (kind == "leave") {
            val balance = leaves(employee.id).getOrThrow()
            buildJsonObject {
                put("remaining_days", balance.availableBeforeRequest)
                put("used_this_year", balance.usedThisYear)
            }
        } else {
            val counters = overtime(employee.id).getOrThrow()
            buildJsonObject {
                put("month_hours", counters.currentMonthHours)
                put("last_90_days_hours", counters.last90DaysHours)
                put("year_hours", counters.currentYearHours)
                put("remaining_90_days_hours", (40 - counters.last90DaysHours).coerceAtLeast(0.0))
                put("remaining_year_hours", (120 - counters.currentYearHours).coerceAtLeast(0.0))
            }
        }
        val checkedAt = now().toString()
        val result = buildJsonObject { put("kind", kind); put("checked_at", checkedAt); values.forEach { (key, value) -> put(key, value) } }
        cache.saveAndUpload(scope, EmployeeBalanceCache(employee.id, kind, result, checkedAt))
    }

}
