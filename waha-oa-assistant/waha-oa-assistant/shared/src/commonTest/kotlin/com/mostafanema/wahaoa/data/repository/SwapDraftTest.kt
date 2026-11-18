package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.parser.parseSwapDetails
import com.mostafanema.wahaoa.data.parser.swapFormDefaults
import com.mostafanema.wahaoa.domain.model.*
import com.mostafanema.wahaoa.util.swapDateError
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.*

class SwapDraftTest {
    private fun input() = SwapDraftInput(
        SwapDraft("216255", "27495003", "Swap application", LocalDate(2026, 10, 10), "", mapOf("DATA_3" to "SE Dept.")),
        Employee("608", "Employee", "E123", "", "18", "Engineer"), "Engineer",
        LocalDate(2026, 10, 16), LocalDate(2026, 10, 16), LocalDate(2026, 10, 11), LocalDate(2026, 10, 11),
        "Office", "Reason", "Assignment", true,
    )

    @Test fun capturedSavePayloadUsesSwapFieldsAndDoesNotAdvanceOrSign() {
        val fields = swapWorkflowFields(input())
        assertEquals("178", fields["FLOW_ID"])
        assertEquals("608", fields["DATA_1"])
        assertEquals("E123", fields["DATA_2"])
        assertEquals("SE Dept.", fields["DATA_3"])
        assertEquals("2026/10/16", fields["DATA_6"])
        assertEquals("2026/10/11", fields["DATA_8"])
        assertEquals("1", fields["DATA_10"])
        assertEquals("I confirm", fields["DATA_15"])
        assertEquals("", fields["DATA_16"])
        assertEquals("", fields["PRCS_TO"])
        assertEquals("", fields["action_flag"])
        assertEquals("1", fields["SAVE_FLAG"])
        assertTrue((18..22).all { fields["DATA_$it"].isNullOrEmpty() })
        assertEquals("", fields["DATA_14"])
    }

    @Test fun serverValidationRejectsExpiredAndConflictingPeriods() {
        val valid = Json.parseToJsonElement("""{"status":1,"today":"2026/10/10","ranges":[]}""").jsonObject
        validateSwapResponse(input(), valid)
        val expired = Json.parseToJsonElement("""{"status":1,"today":"2026/10/11","ranges":[]}""").jsonObject
        assertFailsWith<IllegalStateException> { validateSwapResponse(input(), expired) }
        val overlap = Json.parseToJsonElement("""{"status":1,"today":"2026/10/10","ranges":[{"work_start_date":"2026/10/16","work_end_date":"2026/10/16","rest_start_date":"2026/10/12","rest_end_date":"2026/10/12"}]}""").jsonObject
        assertFailsWith<IllegalStateException> { validateSwapResponse(input(), overlap) }
        assertFailsWith<IllegalStateException> { validateSwapResponse(input(), Json.parseToJsonElement("""{"status":1,"today":"2026/10/10"}""").jsonObject) }
    }

    @Test fun dateRulesAllowRestBeforeWorkAndRejectWeekdayWorkOrUnequalPeriods() {
        val i = input()
        assertNull(swapDateError(i.workStart, i.workEnd, i.restStart, i.restEnd))
        assertNotNull(swapDateError(LocalDate(2026,10,15), LocalDate(2026,10,15), i.restStart, i.restEnd))
        assertNotNull(swapDateError(i.workStart, LocalDate(2026,10,17), i.restStart, i.restEnd))
        assertNotNull(swapDateError(i.workStart, i.workEnd, LocalDate(2026,10,17), LocalDate(2026,10,17)))
    }

    @Test fun parserKeepsWorkAndRestDatesSeparateAndReadsTextAreas() {
        val details = parseSwapDetails("""<input name=DATA_6 value="2026/10/16"><input value='2026/10/17' name='DATA_7'><input name=DATA_8 value="2026/10/11"><input name=DATA_9 value="2026/10/12"><input name=DATA_10 value=2><input name=DATA_11 value="Office &amp; site"><textarea name="DATA_12">Reason &amp; details</textarea><textarea name="DATA_13">Assignment</textarea>""")
        assertEquals(LocalDate(2026,10,16), details.workStart)
        assertEquals(LocalDate(2026,10,12), details.restEnd)
        assertEquals(2, details.swappedDays)
        assertEquals("Office & site", details.location)
        assertEquals("Reason & details", details.reason)
        assertEquals("Assignment", details.assignment)
        assertEquals("178", """<input type=hidden name=FLOW_ID value=178>""".swapFormDefaults()["FLOW_ID"])
    }

    @Test fun saveRequiresPositiveConfirmationForTheSameDraft() {
        checkSwapSaveResponse("""<script>var callback = parent['turnCallback'];callback({"status":"update","msg":"Save success","runId":"216255"});</script>""", "216255")
        assertFailsWith<IllegalStateException> { checkSwapSaveResponse("HTTP 200", "216255") }
        assertFailsWith<IllegalStateException> { checkSwapSaveResponse("""callback({"status":"update","msg":"Save success","runId":"999"});""", "216255") }
    }

    @Test fun formUrlMustBelongToTheCreatedSwapOnOa() {
        val url = swapWorkFormUrl("""<iframe src="work_handle.php?run_id=216255&amp;flow_id=178&amp;prcs_key_id=27495003"></iframe>""", "216255")
        assertTrue(url.contains("run_id=216255&flow_id=178"))
        assertFailsWith<IllegalArgumentException> { swapWorkFormUrl("""<iframe src="https://example.com/work_handle.php?run_id=216255&flow_id=178"></iframe>""", "216255") }
    }
}
