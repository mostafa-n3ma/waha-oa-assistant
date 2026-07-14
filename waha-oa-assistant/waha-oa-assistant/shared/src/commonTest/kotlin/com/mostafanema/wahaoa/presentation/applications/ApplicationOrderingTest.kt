package com.mostafanema.wahaoa.presentation.applications

import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class ApplicationOrderingTest {
    @Test
    fun ordersNewestRunFirstWhenDatesAreMissing() {
        val applications = listOf(application("205100"), application("205999"), application("205540"))

        assertEquals(
            listOf("205999", "205540", "205100"),
            applications.newestFirst().map(OaApplication::runId),
        )
    }

    private fun application(runId: String) = OaApplication(
        runId = runId,
        processKeyId = "1",
        flowId = "114",
        processId = "1",
        flowProcess = "1",
        bucket = ApplicationBucket.TODO,
        workName = "Leave",
    )
}
