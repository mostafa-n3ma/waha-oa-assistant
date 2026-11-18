package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.network.OaEndpoints
import com.mostafanema.wahaoa.domain.model.PendingSwapDraftException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.*

class SwapHttpFlowTest {
    @Test fun oaRelativeAndLegacyRedirectsResolveToTheHttpsDraftPage() {
        val query = "?RUN_ID=216255&FLOW_ID=178"
        val expected = OaEndpoints.BASE_URL + "/general/approve_center/list/input_form/" + query
        assertEquals(expected, resolveSwapDraftUrl("../list/input_form/" + query))
        assertEquals(expected, resolveSwapDraftUrl("/general/approve_center/new/../list/input_form/" + query))
        assertEquals(expected, resolveSwapDraftUrl("http://oa.petroalwaha.com/general/approve_center/list/input_form/" + query))
        assertFailsWith<IllegalArgumentException> { resolveSwapDraftUrl("https://example.com/general/approve_center/list/input_form/" + query) }
    }

    @Test fun redirectFailureRetainsAllocatedDraftAndResumeNeverCallsCreationAgain() = runTest {
        var creates = 0
        var wrapperRequests = 0
        val engine = MockEngine { request ->
            assertFalse(request.headers[HttpHeaders.Referrer].isNullOrBlank())
            when (request.url.encodedPath) {
                "/general/approve_center/new/edit.php" -> {
                    creates++
                    respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location,
                        "../list/input_form/?RUN_ID=216255&FLOW_ID=178&AUTO_NEW=1"))
                }
                "/general/approve_center/list/input_form/" -> {
                    wrapperRequests++
                    if (wrapperRequests == 1) respond("Forbidden", HttpStatusCode.Forbidden)
                    else respond("""<iframe src="work_handle.php?run_id=216255&flow_id=178&prcs_key_id=27495003"></iframe>""")
                }
                "/general/approve_center/list/input_form/work_handle.php" -> respond("""<input type=hidden name=FLOW_ID value=178><input name=PRCS_KEY_ID value=27495003><input name=RUN_NAME value="Swap draft"><input name=DATA_5 value="2026/10/10"><input name=DATA_3 value="SE Dept.">""")
                else -> error("Unexpected request ${request.url.encodedPath}")
            }
        }
        val client = HttpClient(engine) { followRedirects = true }
        try {
            val repository = SwapRepositoryImpl(client, Json)
            val failed = repository.createDraft().exceptionOrNull()
            assertIs<PendingSwapDraftException>(failed)
            assertEquals("216255", failed.runId)
            assertTrue(failed.message.orEmpty().contains("HTTP 403"))
            val draft = repository.resumeDraft(failed.wrapperUrl).getOrThrow()
            assertEquals("216255", draft.runId)
            assertEquals("27495003", draft.processKeyId)
            assertEquals("SE Dept.", draft.formDefaults["DATA_3"])
            assertEquals(1, creates)
        } finally { client.close() }
    }
}
