package com.mostafanema.wahaoa.domain.usecase
import com.mostafanema.wahaoa.domain.repository.SwapRepository
import com.mostafanema.wahaoa.domain.model.SwapDraftInput
class CreateSwapDraftUseCase(private val repository: SwapRepository) {
    suspend fun resume(wrapperUrl: String) = repository.resumeDraft(wrapperUrl)
    suspend operator fun invoke() = repository.createDraft()
}
