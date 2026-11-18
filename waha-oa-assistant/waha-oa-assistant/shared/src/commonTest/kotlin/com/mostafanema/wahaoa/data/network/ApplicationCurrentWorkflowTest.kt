package com.mostafanema.wahaoa.data.network

import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class ApplicationCurrentWorkflowTest {
    @Test fun gridSeparatesHistoricalStepFromCurrentStepAndHandlers() {
        val client = HttpClient()
        try {
            val source = OaApplicationRemoteDataSource(client, Json)
            val row = Json.parseToJsonElement("""{"cell":["216234","","127","","123","1","Overtime","Doing","Mostafa","SE","Step1: Prepared by","2026/10/09","<span>HR reviewer</span>","Step3: Reviewed by HR Department","Agree",""]}""")
            val application = with(source) { row.toApplication(ApplicationBucket.HAVE_DONE) }!!
            assertEquals("Step1: Prepared by", application.workStep)
            assertEquals("Step3: Reviewed by HR Department", application.currentStep)
            assertEquals("HR reviewer", application.currentUser)
            assertEquals(ApplicationBucket.TRACKING, application.bucket)
        } finally {
            client.close()
        }
    }

    @Test fun capturedTrackingResponseUsesNamedWorkflowFieldsAndFullTooltipHandlers() {
        val client = HttpClient()
        try {
            val source = OaApplicationRemoteDataSource(client, Json)
            val row = Json.parseToJsonElement("""{"run_id":"216255","flow_id":"178","id":"216255","flow_status":"<font color='green'>Doing</font>","run_name":"<a href=\"javascript:view_work('', '216255', '', '178', '', '')\">Swap application</a>","current_work_step":"<a>Step2: Approved by User Dept. Section Head</a>","user_name":"<span title='Reviewer A<br>Reviewer B'>Reviewer A...</span>"}""")
            val application = with(source) { row.toApplication(ApplicationBucket.TRACKING) }!!
            assertEquals("Step2: Approved by User Dept. Section Head", application.currentStep)
            assertEquals("Reviewer A Reviewer B", application.currentUser)
            assertEquals("Doing", application.flowStatus)
            assertEquals("", application.processKeyId)
            assertEquals("1", application.processId)
            assertEquals("Swap application", application.workName)
        } finally { client.close() }
    }

    @Test fun namedCurrentFieldsAreCleanedAndPreferredOverGridValues() {
        val client = HttpClient()
        try {
            val source = OaApplicationRemoteDataSource(client, Json)
            val row = Json.parseToJsonElement("""{"RUN_ID":"216234","FLOW_ID":"127","current_step":"<b>Step3: HR</b>","current_user":"<span>Reviewer</span>"}""")
            val application = with(source) { row.toApplication(ApplicationBucket.TRACKING) }!!
            assertEquals("Step3: HR", application.currentStep)
            assertEquals("Reviewer", application.currentUser)
        } finally {
            client.close()
        }
    }
}
