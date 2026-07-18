package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.OvertimeCounters
import com.mostafanema.wahaoa.domain.model.OvertimeDraft
import com.mostafanema.wahaoa.domain.model.OvertimeDraftInput

interface OvertimeRepository {
    suspend fun createDraft(document: DraftDocument): Result<OvertimeDraft>

    suspend fun getCounters(
        employeeId: String,
        runId: String? = null,
    ): Result<OvertimeCounters>

    suspend fun saveDraft(input: OvertimeDraftInput): Result<Unit>
}
