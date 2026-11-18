package com.mostafanema.wahaoa.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.mostafanema.wahaoa.domain.model.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Instant

/** Checkpoints and successful values are committed in one preferences transaction. */
internal class EmployeeBalancePreferences(private val preferences: DataStore<Preferences>, private val json: Json) {
    suspend fun begin(scope: BalanceCacheScope, expected: Set<String>, restart: Boolean): BalanceBatchState {
        var batch = BalanceBatchState()
        preferences.edit { values ->
            val old = values[journalKey(scope)]?.let { json.decodeFromString<BalanceBatchState>(it) }
            val successes = when {
                restart -> emptySet()
                old != null -> old.completedKeys
                else -> {
                    // Preserve successes from an interrupted batch made by the previous app version.
                    val lastComplete = values[completionKey(scope)]?.let(Instant::parse)
                    values.asMap().filterKeys { it.name.startsWith(valuePrefix(scope)) }.mapNotNull { (key, value) ->
                        val balance = (value as? String)?.let { runCatching { json.decodeFromString<EmployeeBalanceCache>(it) }.getOrNull() }
                        balance?.takeIf { key.name == valuePrefix(scope) + "${it.employeeId}_${it.kind}" }
                    }.filter { lastComplete == null || Instant.parse(it.checkedAt) > lastComplete }
                        .map { balanceCheckpointKey(it.employeeId, it.kind) }.toSet()
                }
            }
            batch = BalanceBatchState(expected, successes.intersect(expected), old?.nextRequestAt ?: values[cooldownKey(scope)])
            values[journalKey(scope)] = json.encodeToString(batch)
        }
        return batch
    }
    suspend fun reserve(scope: BalanceCacheScope, next: String) {
        preferences.edit { values ->
            val batch = values[journalKey(scope)]?.let { json.decodeFromString<BalanceBatchState>(it) } ?: error("Balance batch is missing")
            values[journalKey(scope)] = json.encodeToString(batch.copy(nextRequestAt = next))
            values[cooldownKey(scope)] = next
        }
    }
    suspend fun successful(scope: BalanceCacheScope, balance: EmployeeBalanceCache) {
        preferences.edit { values ->
            val batch = values[journalKey(scope)]?.let { json.decodeFromString<BalanceBatchState>(it) }
            values[stringPreferencesKey(valuePrefix(scope) + "${balance.employeeId}_${balance.kind}")] = json.encodeToString(balance)
            if (batch != null) values[journalKey(scope)] = json.encodeToString(batch.copy(completedKeys = batch.completedKeys + balanceCheckpointKey(balance.employeeId, balance.kind)))
        }
    }
    suspend fun complete(scope: BalanceCacheScope, stamp: String) {
        preferences.edit { values ->
            values[completionKey(scope)] = stamp
            values.remove(journalKey(scope))
        }
    }
    suspend fun pending(scope: BalanceCacheScope): BalanceBatchState? = preferences.data.first()[journalKey(scope)]?.let { json.decodeFromString(it) }
    suspend fun lastComplete(scope: BalanceCacheScope): String? = preferences.data.first()[completionKey(scope)]
    private fun valuePrefix(scope: BalanceCacheScope) = "employee_balance_${scope.ownerId}_${scope.oaUsername}_"
    private fun cooldownKey(scope: BalanceCacheScope) = stringPreferencesKey("employee_balance_next_request_${scope.ownerId}_${scope.oaUsername}")
    private fun journalKey(scope: BalanceCacheScope) = stringPreferencesKey("employee_balance_progress_${scope.ownerId}_${scope.oaUsername}")
    private fun completionKey(scope: BalanceCacheScope) = stringPreferencesKey("employee_balance_batch_${scope.ownerId}_${scope.oaUsername}")
}
