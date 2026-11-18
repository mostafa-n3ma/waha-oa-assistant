package com.mostafanema.wahaoa.data.network

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.*
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class GatewayOaHealthProbeTest {
    private val local = object : CookieSessionDataSource {
        override suspend fun getSession() = CookieSession(mapOf("session" to "test"), "employee")
        override suspend fun saveSession(session: CookieSession) = error("Probe must not replace sessions")
        override suspend fun clearSession() = error("Probe must not clear sessions")
    }

    @Test fun captivePortalIsNotReportedAsWahaAndDoesNotValidateSession() = runTest {
        val client = client("<html>Internet login</html>".encodeToByteArray())
        try {
            val result = GatewayOaHealthProbe(client, local, auth { error("Must not check OA login") }).check()
            assertEquals(false, result.wahaReachable)
            assertEquals(false, result.oaSessionReady)
            assertEquals("WAHA_UNREACHABLE", result.errorCode)
        } finally { client.close() }
    }

    @Test fun reachableOaWithExpiredSessionWaitsWithoutClearingSavedCookies() = runTest {
        val client = client(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))
        try {
            val result = GatewayOaHealthProbe(client, local, auth { false }).check()
            assertEquals(true, result.wahaReachable)
            assertEquals(false, result.oaSessionReady)
            assertNull(result.executorReady)
            assertEquals("WAITING_FOR_OA_SESSION", result.errorCode)
        } finally { client.close() }
    }

    @Test fun cancellationIsNotConvertedToAnOfflineDevice() = runTest {
        val client = HttpClient(MockEngine { throw CancellationException("Stopped") }) { install(HttpTimeout) }
        try {
            assertFailsWith<CancellationException> {
                GatewayOaHealthProbe(client, local, auth { true }).check()
            }
        } finally { client.close() }
    }

    private fun client(bytes: ByteArray) = HttpClient(MockEngine {
        respond(bytes, HttpStatusCode.OK)
    }) { install(HttpTimeout) }

    private fun auth(validate: suspend () -> Boolean) = object : AuthRepository {
        override suspend fun getCaptcha(): Result<CaptchaImage> = error("Must not initiate sign-in")
        override suspend fun login(request: LoginRequest): Result<CookieSession> = error("Must not sign in")
        override suspend fun isSessionValid() = validate()
    }
}
