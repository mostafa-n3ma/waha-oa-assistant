package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository

class DeleteApplicationDraftUseCase(
    private val repository: ApplicationRepository,
) {
    suspend operator fun invoke(application: OaApplication): Result<Unit> =
        repository.deleteDraft(application)
}
