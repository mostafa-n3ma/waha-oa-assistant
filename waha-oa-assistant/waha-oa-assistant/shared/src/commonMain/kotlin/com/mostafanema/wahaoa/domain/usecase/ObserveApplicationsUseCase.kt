package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import kotlinx.coroutines.flow.Flow

class ObserveApplicationsUseCase(
    private val repository: ApplicationRepository,
) {
    operator fun invoke(): Flow<List<OaApplication>> = repository.observeApplications()
}
