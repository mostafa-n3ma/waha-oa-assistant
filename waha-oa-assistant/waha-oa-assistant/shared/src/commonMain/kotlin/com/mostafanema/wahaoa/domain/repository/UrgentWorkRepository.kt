package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.UrgentWorkDraft

interface UrgentWorkRepository {
    suspend fun createDraft(
        confirmation: DraftDocument,
        annex: DraftDocument,
    ): Result<UrgentWorkDraft>
}
