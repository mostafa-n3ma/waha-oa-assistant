package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.ApplicationActivityPeriod
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationSyncResult
import com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import com.mostafanema.wahaoa.util.toTimesheetPeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class ObserveDashboardUseCaseTest {
    @Test
    fun countsByActivityDateInsteadOfApplicationDate() = runTest {
        val applications = listOf(
            application("1", ApplicationType.LEAVE, LocalDate(2026, 6, 26)),
            application("2", ApplicationType.OVERTIME, LocalDate(2026, 7, 25)),
            application("3", ApplicationType.URGENT_WORK, LocalDate(2026, 7, 26)),
            application("4", ApplicationType.LEAVE, LocalDate(2026, 6, 1), LocalDate(2026, 6, 30)),
        )
        val useCase = ObserveDashboardUseCase(FakeRepository(applications))

        val summary = useCase(LocalDate(2026, 7, 13).toTimesheetPeriod()).first()

        assertEquals(2, summary.leaveCount)
        assertEquals(1, summary.overtimeCount)
        assertEquals(0, summary.urgentWorkCount)
    }

    private fun application(
        runId: String,
        type: ApplicationType,
        start: LocalDate,
        end: LocalDate = start,
    ) = OaApplication(
        runId = runId,
        processKeyId = runId,
        flowId = type.flowId,
        processId = "1",
        flowProcess = "1",
        bucket = ApplicationBucket.HAVE_DONE,
        workName = type.name,
        applicationDate = LocalDate(2026, 7, 13),
        activityPeriods = listOf(ApplicationActivityPeriod(start, end)),
    )

    private class FakeRepository(
        private val applications: List<OaApplication>,
    ) : ApplicationRepository {
        override fun observeApplications(): Flow<List<OaApplication>> = flowOf(applications)
        override suspend fun syncApplications(
            onProgress: (ApplicationSyncProgress) -> Unit,
        ): Result<ApplicationSyncResult> =
            Result.success(ApplicationSyncResult(0, 0, 0))

        override suspend fun deleteDraft(application: OaApplication): Result<Unit> =
            Result.success(Unit)
    }
}
