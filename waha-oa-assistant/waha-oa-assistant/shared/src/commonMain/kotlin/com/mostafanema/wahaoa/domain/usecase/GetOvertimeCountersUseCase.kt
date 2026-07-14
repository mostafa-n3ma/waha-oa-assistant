package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.OvertimeCounters
import com.mostafanema.wahaoa.domain.model.OvertimeDraft
import com.mostafanema.wahaoa.domain.repository.OvertimeRepository

class GetOvertimeCountersUseCase(private val repository: OvertimeRepository) {
    suspend operator fun invoke(draft: OvertimeDraft, employeeId: String): Result<OvertimeCounters> =
        repository.getCounters(draft, employeeId)
}
