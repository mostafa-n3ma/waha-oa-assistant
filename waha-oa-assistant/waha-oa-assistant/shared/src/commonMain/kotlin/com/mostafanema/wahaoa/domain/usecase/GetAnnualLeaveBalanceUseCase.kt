package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.AnnualLeaveBalance
import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraft
import com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository

class GetAnnualLeaveBalanceUseCase(
    private val repository: AnnualLeaveRepository,
) {
    suspend operator fun invoke(
        draft: AnnualLeaveDraft,
        employeeId: String,
    ): Result<AnnualLeaveBalance> = repository.getBalance(draft, employeeId)
}
