package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.ApplicationSyncResult
import com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.coroutines.flow.Flow

interface ApplicationRepository {
    fun observeApplications(): Flow<List<OaApplication>>
    suspend fun syncApplications(
        onProgress: (ApplicationSyncProgress) -> Unit = {},
    ): Result<ApplicationSyncResult>

    suspend fun deleteDraft(application: OaApplication): Result<Unit>
}
