package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.AnnualLeaveBalance
import com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository

class GetAnnualLeaveBalanceUseCase(
    private val repository: AnnualLeaveRepository,
) {
    suspend operator fun invoke(
        employeeId: String,
        runId: String? = null,
    ): Result<AnnualLeaveBalance> = repository.getBalance(employeeId, runId)
}
