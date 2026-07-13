package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.AnnualLeaveBalance
import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraft
import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraftInput
import com.mostafanema.wahaoa.domain.model.DraftDocument

interface AnnualLeaveRepository {
    suspend fun createDraft(document: DraftDocument): Result<AnnualLeaveDraft>

    suspend fun getBalance(draft: AnnualLeaveDraft, employeeId: String): Result<AnnualLeaveBalance>

    suspend fun saveDraft(input: AnnualLeaveDraftInput): Result<Unit>
}
