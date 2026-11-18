package com.mostafanema.wahaoa.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class EmployeeBalanceCache(val employeeId: String, val kind: String, val result: JsonObject, val checkedAt: String)
data class BalanceCacheScope(val ownerId: String, val oaUsername: String)
data class BalanceUpdateProgress(val completed: Int, val total: Int, val uploaded: Int, val failed: Int, val employeeName: String, val waitingSeconds: Int = 0)
data class BalanceUpdateResult(val uploaded: Int, val total: Int, val failures: List<String>, val completedAt: String?)

@Serializable
data class BalanceBatchState(
    val expectedKeys: Set<String> = emptySet(),
    val completedKeys: Set<String> = emptySet(),
    val nextRequestAt: String? = null,
)
fun balanceCheckpointKey(employeeId: String, kind: String) = "$employeeId:$kind"
