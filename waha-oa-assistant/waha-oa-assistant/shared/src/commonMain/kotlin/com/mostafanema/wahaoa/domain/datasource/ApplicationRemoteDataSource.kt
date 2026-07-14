package com.mostafanema.wahaoa.domain.datasource

import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.OaApplication

data class ApplicationPage(
    val items: List<OaApplication>,
    val page: Int,
    val totalPages: Int,
)

interface ApplicationRemoteDataSource {
    suspend fun fetchPage(
        bucket: ApplicationBucket,
        page: Int,
        pageSize: Int,
    ): ApplicationPage

    suspend fun fetchDetails(application: OaApplication): OaApplication

    suspend fun deleteDraft(application: OaApplication)
}
