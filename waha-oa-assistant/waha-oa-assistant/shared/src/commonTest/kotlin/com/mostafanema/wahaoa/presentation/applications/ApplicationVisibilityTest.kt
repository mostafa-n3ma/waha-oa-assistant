package com.mostafanema.wahaoa.presentation.applications

import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationActivityPeriod
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.util.DatePeriod
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApplicationVisibilityTest {
    private val period = DatePeriod(
        start = LocalDate(2026, 6, 26),
        endInclusive = LocalDate(2026, 7, 25),
    )

    @Test
    fun unnamedTodoDraftIsVisibleWithoutActivityDates() {
        val draft = application(bucket = ApplicationBucket.TODO, workName = "")

        assertTrue(draft.isVisibleFor(ApplicationType.LEAVE, period))
    }

    @Test
    fun undatedCompletedApplicationRemainsOutsidePeriodList() {
        val completed = application(bucket = ApplicationBucket.HAVE_DONE, workName = "Annual leave")

        assertFalse(completed.isVisibleFor(ApplicationType.LEAVE, period))
    }

    @Test
    fun completedSwapOutsideCurrentPeriodIsHidden() {
        val swap = swap(ApplicationBucket.HAVE_DONE,
            ApplicationActivityPeriod(LocalDate(2026, 6, 1), LocalDate(2026, 6, 3)),
            ApplicationActivityPeriod(LocalDate(2026, 7, 26), LocalDate(2026, 7, 28)))
        // The gap between separate work/rest periods must not count as activity.
        assertFalse(swap.isVisibleFor(ApplicationType.SWAP, period))
    }

    @Test
    fun swapIsVisibleWhenEitherWorkOrRestPeriodTouchesBoundary() {
        for (bucket in listOf(ApplicationBucket.TRACKING, ApplicationBucket.HAVE_DONE)) {
            for (date in listOf(period.start, period.endInclusive)) {
                assertTrue(swap(bucket, ApplicationActivityPeriod(date))
                    .isVisibleFor(ApplicationType.SWAP, period))
                assertTrue(swap(bucket,
                    ApplicationActivityPeriod(LocalDate(2026, 6, 1)),
                    ApplicationActivityPeriod(date)).isVisibleFor(ApplicationType.SWAP, period))
            }
        }
    }

    @Test
    fun undatedSwapDraftRemainsVisibleLikeLeaveDrafts() {
        assertTrue(swap(ApplicationBucket.TODO).isVisibleFor(ApplicationType.SWAP, period))
        assertFalse(swap(ApplicationBucket.HAVE_DONE).isVisibleFor(ApplicationType.SWAP, period))
        assertFalse(swap(ApplicationBucket.TODO).isVisibleFor(ApplicationType.LEAVE, period))
    }

    private fun swap(bucket: ApplicationBucket, vararg periods: ApplicationActivityPeriod) =
        application(bucket, "Swap").copy(flowId = ApplicationType.SWAP.flowId,
            type = ApplicationType.SWAP, activityPeriods = periods.toList())

    private fun application(
        bucket: ApplicationBucket,
        workName: String,
    ) = OaApplication(
        runId = "205999",
        processKeyId = "27299999",
        flowId = ApplicationType.LEAVE.flowId,
        processId = "1",
        flowProcess = "1",
        bucket = bucket,
        workName = workName,
    )
}
