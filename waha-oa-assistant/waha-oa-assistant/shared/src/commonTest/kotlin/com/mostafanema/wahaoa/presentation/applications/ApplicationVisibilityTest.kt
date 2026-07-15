package com.mostafanema.wahaoa.presentation.applications

import com.mostafanema.wahaoa.domain.model.ApplicationBucket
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
