package com.mostafanema.wahaoa.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.*
import com.mostafanema.wahaoa.domain.repository.EmployeeBalanceCacheRepository
import kotlinx.serialization.json.Json

internal class DataStoreEmployeeBalanceCacheRepository(
    private val preferences: DataStore<Preferences>,
    private val sessions: CookieSessionDataSource,
    private val server: OaSessionSyncService,
    private val json: Json,
) : EmployeeBalanceCacheRepository {
    private val local = EmployeeBalancePreferences(preferences, json)
    override suspend fun prepare(): BalanceCacheScope = scope().also { server.ensureBalanceCacheAvailable(it.ownerId) }
    private suspend fun scope(): BalanceCacheScope {
        val owner = server.balanceOwnerId()
        val username = requireNotNull(sessions.getSession()?.username?.takeIf(String::isNotBlank)) { "Sign in to OA first." }
        return BalanceCacheScope(owner, username)
    }
    override suspend fun saveAndUpload(scope: BalanceCacheScope, balance: EmployeeBalanceCache) {
        check(sessions.getSession()?.username == scope.oaUsername) { "OA account changed. Restart balance update." }
        server.uploadEmployeeBalance(scope.ownerId, balance)
        local.successful(scope, balance)
    }
    override suspend fun beginBatch(scope: BalanceCacheScope, expectedKeys: Set<String>, restart: Boolean) = local.begin(scope, expectedKeys, restart)
    override suspend fun reserveRequest(scope: BalanceCacheScope, nextRequestAt: String) = local.reserve(scope, nextRequestAt)
    override suspend fun pendingBatch() = local.pending(scope())
    override suspend fun markCompleted(scope: BalanceCacheScope, checkedAt: String) = local.complete(scope, checkedAt)
    override suspend fun lastCompletedAt() = local.lastComplete(scope())
}
