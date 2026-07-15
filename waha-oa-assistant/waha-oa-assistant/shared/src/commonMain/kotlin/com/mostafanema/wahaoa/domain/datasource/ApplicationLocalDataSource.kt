package com.mostafanema.wahaoa.domain.datasource

import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.coroutines.flow.Flow

interface ApplicationLocalDataSource {
    fun observeAll(): Flow<List<OaApplication>>
    suspend fun removeMalformedLegacyRows(): Int
    suspend fun repairMissingEmployeeNames(): Int
    suspend fun resetUrgentDetailsMissingPeriods(): Int
    suspend fun assignUnownedApplications(accountUsername: String): Int
    suspend fun getRunIds(accountUsername: String): Set<String>
    suspend fun getIncomplete(accountUsername: String): List<OaApplication>
    suspend fun upsertMetadata(applications: List<OaApplication>)
    suspend fun upsertDetails(application: OaApplication)
    suspend fun markDetailsFailed(runId: String)
    suspend fun delete(runId: String)
    suspend fun reconcileRunIds(accountUsername: String, remoteRunIds: Set<String>): Int
    suspend fun clear()
}
