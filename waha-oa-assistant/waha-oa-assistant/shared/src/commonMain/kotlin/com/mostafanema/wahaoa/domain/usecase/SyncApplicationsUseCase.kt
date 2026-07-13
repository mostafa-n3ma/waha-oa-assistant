package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.ApplicationSyncResult
import com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository

class SyncApplicationsUseCase(
    private val repository: ApplicationRepository,
) {
    suspend operator fun invoke(
        onProgress: (ApplicationSyncProgress) -> Unit = {},
    ): Result<ApplicationSyncResult> = repository.syncApplications(onProgress)
}
