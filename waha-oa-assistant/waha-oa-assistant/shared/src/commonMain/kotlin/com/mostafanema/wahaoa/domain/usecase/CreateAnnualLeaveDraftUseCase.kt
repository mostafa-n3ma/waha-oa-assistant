package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraft
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository

class CreateAnnualLeaveDraftUseCase(
    private val repository: AnnualLeaveRepository,
) {
    suspend operator fun invoke(document: DraftDocument): Result<AnnualLeaveDraft> =
        repository.createDraft(document)
}
