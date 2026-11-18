package com.mostafanema.wahaoa.domain.gateway

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant
import kotlin.time.Duration.Companion.seconds

@Serializable
data class GatewayDevice(
    val id: String,
    val name: String,
    val enabled: Boolean,
    @SerialName("app_version") val appVersion: String,
    @SerialName("last_seen_at") val lastSeenAt: Instant,
    @SerialName("checks_at") val checksAt: Instant? = null,
    @SerialName("waha_reachable") val wahaReachable: Boolean? = null,
    @SerialName("oa_session_ready") val oaSessionReady: Boolean? = null,
    @SerialName("executor_ready") val executorReady: Boolean? = null,
    @SerialName("oa_username") val oaUsername: String? = null,
    val busy: Boolean = false,
    @SerialName("last_error_code") val lastErrorCode: String? = null,
) {
    // Supply a server-aligned time when available. Reject future timestamps too.
    fun isOnline(now: Instant): Boolean = enabled && (now - lastSeenAt).let {
        it >= 0.seconds && it < 60.seconds
    }

    fun canSubmitFor(username: String, now: Instant): Boolean =
        isOnline(now) && !busy && wahaReachable == true && oaSessionReady == true &&
            executorReady == true && !username.isBlank() &&
            oaUsername?.equals(username, ignoreCase = true) == true &&
            checksAt?.let { (now - it) >= 0.seconds && (now - it) < 90.seconds } == true
}

/** Null means untested, never a successful connection or login. */
data class GatewayHealth(
    val checkedAt: Instant? = null,
    val wahaReachable: Boolean? = null,
    val oaSessionReady: Boolean? = null,
    val executorReady: Boolean? = null,
    val oaUsername: String? = null,
    val busy: Boolean = false,
    val errorCode: String? = null,
)
