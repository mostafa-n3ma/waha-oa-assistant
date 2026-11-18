package com.mostafanema.wahaoa.domain.datasource

import com.mostafanema.wahaoa.domain.model.OaApplication

interface ApplicationCacheRemoteDataSource {
    suspend fun uploadCachedApplications(applications: List<OaApplication>, onProgress: (Int, Int) -> Unit)
}
