package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.domain.datasource.ApplicationCacheRemoteDataSource
import kotlinx.coroutines.flow.first

data class CacheUploadResult(val uploaded: Int, val skipped: Int)

class SyncCachedApplicationsUseCase(
    private val local: ApplicationLocalDataSource,
    private val remote: ApplicationCacheRemoteDataSource,
) {
    suspend operator fun invoke(onProgress: (Int, Int) -> Unit = { _, _ -> }): CacheUploadResult {
        // Snapshot only the local cache; never call OA or alter its refresh lifecycle.
        val snapshot = local.observeAll().first()
        val owned = snapshot.filter { !it.sourceAccountUsername.isNullOrBlank() }
        if (owned.isNotEmpty()) remote.uploadCachedApplications(owned, onProgress)
        return CacheUploadResult(owned.size, snapshot.size - owned.size)
    }
}
