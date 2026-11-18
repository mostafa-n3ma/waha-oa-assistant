package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.DashboardSummary
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import com.mostafanema.wahaoa.util.DatePeriod
import com.mostafanema.wahaoa.util.AppLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ObserveDashboardUseCase(
    private val repository: ApplicationRepository,
) {
    operator fun invoke(period: DatePeriod): Flow<DashboardSummary> =
        repository.observeApplications().map { applications ->
            fun count(type: ApplicationType): Int = applications.count { application ->
                application.type == type && application.activityPeriods.any { activity ->
                    period.overlaps(activity.start, activity.endInclusive)
                }
            }

            DashboardSummary(
                period = period,
                leaveCount = count(ApplicationType.LEAVE),
                overtimeCount = count(ApplicationType.OVERTIME),
                urgentWorkCount = count(ApplicationType.URGENT_WORK),
                swapCount = applications.count { it.type == ApplicationType.SWAP },
            ).also { summary ->
                AppLog.debug(
                    "Dashboard",
                    "period=${period.start}..${period.endInclusive}, cached=${applications.size}, " +
                        "leave=${summary.leaveCount}, overtime=${summary.overtimeCount}, " +
                        "urgent=${summary.urgentWorkCount}",
                )
            }
        }
}
