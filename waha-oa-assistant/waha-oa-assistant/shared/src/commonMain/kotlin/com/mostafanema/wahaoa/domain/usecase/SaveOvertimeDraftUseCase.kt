package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.OvertimeDraftInput
import com.mostafanema.wahaoa.domain.repository.OvertimeRepository

class SaveOvertimeDraftUseCase(private val repository: OvertimeRepository) {
    suspend operator fun invoke(input: OvertimeDraftInput): Result<Unit> = repository.saveDraft(input)
}
