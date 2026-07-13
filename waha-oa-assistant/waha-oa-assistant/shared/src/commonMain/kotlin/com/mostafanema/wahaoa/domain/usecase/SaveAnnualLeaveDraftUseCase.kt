package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraftInput
import com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository

class SaveAnnualLeaveDraftUseCase(
    private val repository: AnnualLeaveRepository,
) {
    suspend operator fun invoke(input: AnnualLeaveDraftInput): Result<Unit> =
        repository.saveDraft(input)
}
