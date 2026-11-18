package com.mostafanema.wahaoa.data.network

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.gateway.GatewayHealth
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock

/** Read-only checks. Never creates a login, clears cookies, or executes an OA action. */
class GatewayOaHealthProbe(
    private val client: HttpClient,
    private val sessions: CookieSessionDataSource,
    private val auth: AuthRepository,
) {
    suspend fun check(): GatewayHealth {
        val username = sessions.getSession()?.username
        val reachable = try {
            val response = client.get(OaEndpoints.CAPTCHA) {
                timeout { requestTimeoutMillis = 5_000; connectTimeoutMillis = 5_000 }
            }
            val bytes = response.body<ByteArray>()
            // A captive-portal HTML response is not an OA connection.
            response.status.isSuccess() && response.call.request.url.host == "oa.petroalwaha.com" &&
                bytes.isImageHeader()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        val valid = if (reachable && !username.isNullOrBlank()) {
            withTimeoutOrNull(10_000) { auth.isSessionValid() } == true
        } else false
        return GatewayHealth(
            checkedAt = Clock.System.now(), wahaReachable = reachable,
            oaSessionReady = valid, oaUsername = username,
            // IE interactive readiness is verified in the gateway executor phase.
            executorReady = null,
            errorCode = when {
                !reachable -> "WAHA_UNREACHABLE"
                !valid -> "WAITING_FOR_OA_SESSION"
                else -> null
            },
        )
    }
}

private fun ByteArray.isImageHeader(): Boolean =
    take(8).map { it.toInt() and 0xff } == listOf(137, 80, 78, 71, 13, 10, 26, 10) ||
        (size >= 3 && this[0] == 0xff.toByte() && this[1] == 0xd8.toByte() && this[2] == 0xff.toByte()) ||
        (size >= 6 && decodeToString(0, 6) in setOf("GIF87a", "GIF89a"))
