package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.*

interface EmployeeBalanceCacheRepository {
    suspend fun prepare(): BalanceCacheScope
    suspend fun beginBatch(scope: BalanceCacheScope, expectedKeys: Set<String>, restart: Boolean): BalanceBatchState
    suspend fun reserveRequest(scope: BalanceCacheScope, nextRequestAt: String)
    suspend fun pendingBatch(): BalanceBatchState? = null
    suspend fun saveAndUpload(scope: BalanceCacheScope, balance: EmployeeBalanceCache)
    suspend fun markCompleted(scope: BalanceCacheScope, checkedAt: String)
    suspend fun lastCompletedAt(): String?
}
