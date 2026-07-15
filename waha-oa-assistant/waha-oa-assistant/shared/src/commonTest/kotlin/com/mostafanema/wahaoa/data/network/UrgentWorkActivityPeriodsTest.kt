package com.mostafanema.wahaoa.data.network

import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class UrgentWorkActivityPeriodsTest {
    @Test
    fun finishedWorkflowIsCompletedEvenWhenReturnedByTracking() {
        assertEquals(
            ApplicationBucket.HAVE_DONE,
            normalizeLifecycleBucket(ApplicationBucket.TRACKING, "Finished"),
        )
    }

    @Test
    fun haveDoneStepRemainsInProgressWhileWorkflowIsDoing() {
        assertEquals(
            ApplicationBucket.TRACKING,
            normalizeLifecycleBucket(ApplicationBucket.HAVE_DONE, "Doing"),
        )
    }

    @Test
    fun usesCompletionDateWhenAttachmentNameHasNoDate() {
        val application = urgentApplication(completedTime = "2026-07-14 09:35:00")

        val periods = urgentWorkActivityPeriods(
            application,
            "<span>Urgent Confirmation.pdf</span><span>Work Order Annex.pdf</span>",
        )

        assertEquals(listOf(LocalDate(2026, 7, 14)), periods.map { it.start })
    }

    @Test
    fun attachmentDateStillTakesPriorityOverCompletionDate() {
        val application = urgentApplication(completedTime = "2026-07-14 09:35:00")

        val periods = urgentWorkActivityPeriods(
            application,
            "<span>Urgent Confirmation 12.7.pdf</span>",
        )

        assertEquals(listOf(LocalDate(2026, 7, 12)), periods.map { it.start })
    }

    private fun urgentApplication(completedTime: String) = OaApplication(
        runId = "165001",
        processKeyId = "1",
        flowId = "165",
        processId = "1",
        flowProcess = "1",
        bucket = ApplicationBucket.HAVE_DONE,
        workName = "Urgent Work",
        completedTime = completedTime,
    )
}
