package com.mostafanema.wahaoa.data.remote

import com.mostafanema.wahaoa.domain.gateway.GatewayDevice
import com.mostafanema.wahaoa.domain.gateway.GatewayHealth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import kotlin.time.Clock

class GatewayDeviceService(private val sessions: OaSessionSyncService) {
    suspend fun report(id: String, name: String, version: String, health: GatewayHealth): GatewayDevice? {
        val client = sessions.authenticatedClient()
        return client.postgrest.rpc("report_gateway_heartbeat", buildJsonObject {
            put("p_device_id", id)
            put("p_name", name.take(80))
            put("p_app_version", version.take(80))
            put("p_checks_age_seconds", health.checkedAt?.let {
                (Clock.System.now() - it).inWholeSeconds.coerceIn(0, 86_400)
            }?.let(::JsonPrimitive) ?: JsonNull)
            put("p_waha_reachable", health.wahaReachable?.let(::JsonPrimitive) ?: JsonNull)
            put("p_oa_session_ready", health.oaSessionReady?.let(::JsonPrimitive) ?: JsonNull)
            put("p_executor_ready", health.executorReady?.let(::JsonPrimitive) ?: JsonNull)
            put("p_oa_username", health.oaUsername?.let(::JsonPrimitive) ?: JsonNull)
            put("p_busy", health.busy)
            put("p_last_error_code", health.errorCode?.take(80)?.let(::JsonPrimitive) ?: JsonNull)
        }).decodeList<GatewayDevice>().singleOrNull()
    }

    suspend fun listDevices(): List<GatewayDevice> =
        sessions.authenticatedClient().from("gateway_devices").select().decodeList()

    suspend fun setEnabled(id: String, enabled: Boolean) {
        sessions.authenticatedClient().from("gateway_devices").update(buildJsonObject {
            put("enabled", enabled)
        }) { filter { eq("id", id) } }
    }

    /** Refresh via SELECT on every notification and subscription recovery; RLS scopes rows. */
    suspend fun listenForDeviceChanges(onChange: suspend () -> Unit) =
        listen("oa-gateway-devices", listOf("gateway_devices"), onChange)

    /** Session contents stay in the existing session service; never log Realtime payloads. */
    suspend fun listenForWorkOrSessionChanges(onChange: suspend () -> Unit) =
        listen("oa-gateway-wakeup", listOf("oa_submission_requests", "oa_session_sync"), onChange)

    private suspend fun listen(name: String, tables: List<String>, onChange: suspend () -> Unit): Unit = coroutineScope {
        val client = sessions.authenticatedClient()
        val channel = client.channel(name)
        val collectors = tables.map { tableName ->
            val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = tableName
            }
            launch { changes.collect { onChange() } }
        }
        try {
            channel.subscribe(blockUntilSubscribed = true)
            onChange()
            awaitCancellation()
        } finally {
            collectors.forEach { it.cancelAndJoin() }
            client.realtime.removeChannel(channel)
        }
    }
}
