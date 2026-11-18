package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.SwapDraft
import com.mostafanema.wahaoa.domain.model.SwapDraftInput

interface SwapRepository {
    suspend fun createDraft(): Result<SwapDraft>
    suspend fun resumeDraft(wrapperUrl: String): Result<SwapDraft> = Result.failure(IllegalStateException("Draft recovery is unavailable."))
    suspend fun saveDraft(input: SwapDraftInput): Result<Unit>
}
