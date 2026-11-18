package com.mostafanema.wahaoa.domain.gateway

import kotlinx.serialization.json.Json
import kotlin.test.*
import kotlin.time.Instant
import kotlin.time.Duration.Companion.seconds

class GatewayDeviceTest {
    private val now = Instant.parse("2026-11-17T10:00:00Z")
    private fun ready() = GatewayDevice(
        id = "device", name = "Office laptop", enabled = true, appVersion = "1.0.0",
        lastSeenAt = now, checksAt = now, wahaReachable = true,
        oaSessionReady = true, executorReady = true, oaUsername = "employee",
    )

    @Test fun presenceExpiresEvenWhenLastReadinessWasSuccessful() {
        assertTrue(ready().isOnline(now + 59.seconds))
        assertFalse(ready().isOnline(now + 60.seconds))
        assertFalse(ready().isOnline(now - 1.seconds))
        assertFalse(ready().copy(enabled = false).isOnline(now))
    }

    @Test fun submissionRequiresFreshChecksAndTheCorrectAccount() {
        assertTrue(ready().canSubmitFor("EMPLOYEE", now))
        assertFalse(ready().canSubmitFor("someone-else", now))
        assertFalse(ready().copy(executorReady = null).canSubmitFor("employee", now))
        assertFalse(ready().copy(oaSessionReady = false).canSubmitFor("employee", now))
        assertFalse(ready().copy(wahaReachable = false).canSubmitFor("employee", now))
        assertFalse(ready().copy(busy = true).canSubmitFor("employee", now))
        assertFalse(ready().copy(checksAt = now - 90.seconds).canSubmitFor("employee", now))
    }

    @Test fun serverPayloadWithUnverifiedReadinessDoesNotAppearReady() {
        val device = Json { ignoreUnknownKeys = true }.decodeFromString<GatewayDevice>("""
            {"id":"device","owner_id":"owner","name":"Office laptop","enabled":true,
             "app_version":"1.0.0","last_seen_at":"2026-11-17T10:00:00+00:00"}
        """.trimIndent())
        assertTrue(device.isOnline(now))
        assertFalse(device.canSubmitFor("employee", now))
    }
}
