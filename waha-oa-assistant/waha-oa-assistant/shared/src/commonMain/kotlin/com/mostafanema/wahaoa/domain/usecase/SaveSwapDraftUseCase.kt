package com.mostafanema.wahaoa.domain.usecase
import com.mostafanema.wahaoa.domain.repository.SwapRepository
import com.mostafanema.wahaoa.domain.model.SwapDraftInput
class SaveSwapDraftUseCase(private val repository: SwapRepository) {
    suspend operator fun invoke(input: SwapDraftInput) = repository.saveDraft(input)
}
