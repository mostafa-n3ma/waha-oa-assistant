package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.OvertimeDraft
import com.mostafanema.wahaoa.domain.repository.OvertimeRepository

class CreateOvertimeDraftUseCase(private val repository: OvertimeRepository) {
    suspend operator fun invoke(document: DraftDocument): Result<OvertimeDraft> =
        repository.createDraft(document)
}
