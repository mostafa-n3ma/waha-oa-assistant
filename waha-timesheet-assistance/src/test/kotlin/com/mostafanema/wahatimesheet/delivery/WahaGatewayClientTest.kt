package com.mostafanema.wahatimesheet.delivery

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WahaGatewayClientTest {
    @Test
    fun `reads working session status`() {
        val requests = mutableListOf<CapturedRequest>()
        val client = clientWith(
            response = WahaHttpResponse(
                200,
                """{"name":"default","status":"WORKING","me":{"id":"9647701234567@c.us","pushName":"Test Account"}}""",
            ),
            requests = requests,
        )

        val status = client.sessionStatus()

        assertEquals("WORKING", status.status)
        assertEquals("Test Account", status.accountName)
        assertEquals("9647701234567", status.accountId)
        assertEquals(CapturedRequest("GET", "/api/sessions/default", "test-key", null), requests.single())
    }

    @Test
    fun `sends jpeg bytes and caption to localhost api payload`() {
        val image = File(createTempDirectory("waha-image-test").toFile(), "Employee report.jpg")
            .apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val requests = mutableListOf<CapturedRequest>()
        val client = clientWith(
            response = WahaHttpResponse(201, """{"id":"true_9647700000001@c.us_ABC"}"""),
            requests = requests,
        )

        val receipt = client.sendImage("+964 770 000 0001", image, "Review \"today\"\nThank you")

        assertEquals("true_9647700000001@c.us_ABC", receipt.messageId)
        val request = requests.single()
        assertEquals("POST", request.method)
        assertEquals("/api/sendImage", request.path)
        assertTrue(request.body.orEmpty().contains("\"chatId\":\"9647700000001@c.us\""))
        assertTrue(request.body.orEmpty().contains("\"filename\":\"Employee report.jpg\""))
        assertTrue(request.body.orEmpty().contains("\"data\":\"AQID\""))
        assertTrue(request.body.orEmpty().contains("\"caption\":\"Review \\\"today\\\"\\nThank you\""))
    }

    @Test
    fun `reports gateway error without treating it as sent`() {
        val image = File(createTempDirectory("waha-image-error-test").toFile(), "report.jpg")
            .apply { writeBytes(byteArrayOf(1)) }
        val client = clientWith(WahaHttpResponse(422, """{"message":"Session is not WORKING"}"""))

        val failure = assertFailsWith<IllegalStateException> {
            client.sendImage("9647700000001", image, "Review")
        }

        assertTrue(failure.message.orEmpty().contains("HTTP 422"))
        assertTrue(failure.message.orEmpty().contains("Session is not WORKING"))
    }

    @Test
    fun `waits for WhatsApp server acknowledgement before continuing`() {
        val requests = mutableListOf<CapturedRequest>()
        val client = WahaGatewayClient(
            apiKeyProvider = WahaApiKeyProvider { "test-key" },
            transport = WahaHttpTransport { method, path, apiKey, body ->
                requests += CapturedRequest(method, path, apiKey, body)
                WahaHttpResponse(200, """{"id":"true_9647700000001@c.us_ABC","ack":1,"ackName":"SERVER"}""")
            },
        )

        val acknowledgement = client.awaitAcknowledgement("true_9647700000001@c.us_ABC", timeoutSeconds = 1)

        assertEquals(1, acknowledgement?.ack)
        assertEquals("SERVER", acknowledgement?.name)
        assertEquals(
            "/api/default/chats/all/messages/true_9647700000001%40c.us_ABC",
            requests.single().path,
        )
    }

    private fun clientWith(
        response: WahaHttpResponse,
        requests: MutableList<CapturedRequest> = mutableListOf(),
    ): WahaGatewayClient = WahaGatewayClient(
        apiKeyProvider = WahaApiKeyProvider { "test-key" },
        transport = WahaHttpTransport { method, path, apiKey, body ->
            requests += CapturedRequest(method, path, apiKey, body)
            response
        },
    )

    private data class CapturedRequest(
        val method: String,
        val path: String,
        val apiKey: String,
        val body: String?,
    )
}
