package com.mostafanema.wahatimesheet.delivery

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WahaGatewayLiveSmokeTest {
    @Test
    fun `reads paired localhost session when live test is enabled`() {
        if (System.getenv("WAHA_LIVE_TEST") != "1") return

        val status = WahaGatewayClient().sessionStatus()

        assertEquals("WORKING", status.status)
        assertTrue(!status.accountId.isNullOrBlank())
    }
}
