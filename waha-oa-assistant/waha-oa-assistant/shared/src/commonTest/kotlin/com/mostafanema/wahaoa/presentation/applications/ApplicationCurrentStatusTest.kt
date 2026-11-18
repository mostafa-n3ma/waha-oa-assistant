package com.mostafanema.wahaoa.presentation.applications
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlin.test.Test
import kotlin.test.assertEquals
class ApplicationCurrentStatusTest {
    private val application = OaApplication(
        runId = "216234", processKeyId = "1", flowId = "127",
        processId = "1", flowProcess = "1", bucket = ApplicationBucket.TRACKING,
        workName = "Overtime", workStep = "Step1: Prepared by",
        currentStep = "Step3: Reviewed by HR Department", currentUser = "HR reviewer",
    )
    @Test fun displaysCurrentStepInsteadOfPreviouslyHandledStep() {
        assertEquals("In progress - Step3: Reviewed by HR Department", application.displayStatus())
    }
    @Test fun missingCurrentStepDoesNotMisrepresentHistoricalStep() {
        assertEquals("In progress", application.copy(currentStep = null).displayStatus())
    }
}
