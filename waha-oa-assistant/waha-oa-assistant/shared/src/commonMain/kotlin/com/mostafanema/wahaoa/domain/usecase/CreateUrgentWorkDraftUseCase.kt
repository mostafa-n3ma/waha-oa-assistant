package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.UrgentWorkDraft
import com.mostafanema.wahaoa.domain.repository.UrgentWorkRepository

class CreateUrgentWorkDraftUseCase(
    private val repository: UrgentWorkRepository,
) {
    suspend operator fun invoke(
        confirmation: DraftDocument,
        annex: DraftDocument,
    ): Result<UrgentWorkDraft> = repository.createDraft(confirmation, annex)
}
