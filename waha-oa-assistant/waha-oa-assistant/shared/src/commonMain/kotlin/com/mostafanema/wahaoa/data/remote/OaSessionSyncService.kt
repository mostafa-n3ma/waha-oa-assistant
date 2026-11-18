package com.mostafanema.wahaoa.data.remote

import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.getPlatform
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** The planner and OA apps use the same project, but each maintains its own Supabase Auth login. */
class OaSessionSyncService : com.mostafanema.wahaoa.domain.datasource.ApplicationCacheRemoteDataSource {
    private val client = OaSupabaseBuildConfig.url.takeIf(String::isNotBlank)?.let { url ->
        OaSupabaseBuildConfig.publishableKey.takeIf(String::isNotBlank)?.let { key ->
            createSupabaseClient(url, key) {
                install(Auth)
                install(Postgrest)
                install(Realtime)
            }
        }
    }

    val isConfigured: Boolean get() = client != null

    internal suspend fun authenticatedClient(): io.github.jan.supabase.SupabaseClient {
        require(isSignedIn()) { "Connect session sync before using gateway tracking." }
        return requireNotNull(client)
    }

    suspend fun isSignedIn(): Boolean {
        val active = client ?: return false
        active.auth.awaitInitialization()
        return active.auth.sessionStatus.value is SessionStatus.Authenticated
    }

    suspend fun signIn(email: String, password: String) {
        val active = requireNotNull(client) { "Supabase is not configured for OA assistance." }
        require(email.isNotBlank() && password.isNotBlank()) { "Supabase email and password are required." }
        active.auth.awaitInitialization()
        active.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun fetch(username: String): CookieSession? {
        val active = client ?: return null
        if (!isSignedIn()) return null
        val cleanUsername = username.trim()
        if (cleanUsername.isEmpty()) return null
        val row = active.from("oa_session_sync").select {
            filter { eq("oa_username", cleanUsername) }
        }.decodeList<RemoteOaSession>().firstOrNull() ?: return null
        return row.cookies.takeIf(Map<String, String>::isNotEmpty)?.let {
            CookieSession(it, row.oaUsername)
        }
    }

    suspend fun publish(session: CookieSession) {
        val active = client ?: return
        if (!isSignedIn()) return
        val username = session.username?.takeIf(String::isNotBlank) ?: return
        val existing = active.from("oa_session_sync").select {
            filter { eq("oa_username", username) }
        }.decodeList<RemoteOaSession>().isNotEmpty()
        val value = OaSessionWrite(username, session.cookies)
        if (existing) {
            active.from("oa_session_sync").update(value) {
                filter { eq("oa_username", username) }
            }
        } else {
            active.from("oa_session_sync").insert(value)
        }
    }

    override suspend fun uploadCachedApplications(
        applications: List<OaApplication>, onProgress: (Int, Int) -> Unit,
    ) {
        val active = requireNotNull(client) { "Supabase is not configured for OA assistance." }
        require(isSignedIn()) { "Sign in to Supabase session sync before syncing to the server." }
        val owner = requireNotNull(active.auth.currentUserOrNull()?.id) { "Supabase sign-in is required." }
        val rows = applications.map { it.toRemoteCache(owner) }
        var uploaded = 0
        onProgress(uploaded, rows.size)
        for (batch in rows.chunked(100)) {
            active.from("oa_application_cache").upsert(batch) {
                onConflict = "owner_id,oa_username,run_id"
            }
            uploaded += batch.size
            onProgress(uploaded, rows.size)
        }
    }

    suspend fun balanceOwnerId(): String {
        val active = requireNotNull(client) { "Supabase is not configured." }
        require(isSignedIn()) { "Sign in to Supabase session sync before updating balances." }
        return requireNotNull(active.auth.currentUserOrNull()?.id)
    }

    suspend fun ensureBalanceCacheAvailable(ownerId: String) {
        check(balanceOwnerId() == ownerId) { "Supabase account changed." }
        requireNotNull(client).from("oa_tracking_balance_cache").select {
            filter { eq("owner_id", ownerId) }
            range(0, 0)
        }
    }

    suspend fun uploadEmployeeBalance(ownerId: String, balance: com.mostafanema.wahaoa.domain.model.EmployeeBalanceCache) {
        check(balanceOwnerId() == ownerId) { "Supabase account changed. Restart balance update." }
        requireNotNull(client).from("oa_tracking_balance_cache").upsert(EmployeeBalanceWrite(ownerId, balance.employeeId, balance.kind, balance.result, balance.checkedAt)) {
            onConflict = "owner_id,employee_id,balance_kind"
        }
    }

    suspend fun requestSubmission(application: OaApplication) {
        val active = requireNotNull(client) { "Supabase is not configured for OA assistance." }
        require(isSignedIn()) { "Connect session sync before requesting submission." }
        require(application.bucket == ApplicationBucket.TODO) { "Only OA drafts can be submitted." }
        require(application.flowId in setOf("114", "127", "165")) { "This application type cannot be submitted remotely." }
        val username = requireNotNull(application.sourceAccountUsername?.takeIf(String::isNotBlank)) {
            "The OA account for this draft is unknown. Refresh applications first."
        }
        active.from("oa_submission_requests").insert(
            OaSubmissionRequestWrite(username, getPlatform().name, application.runId, application.flowId),
        )
    }

    suspend fun listSubmissionRequests(): List<OaSubmissionRequest> {
        val active = requireNotNull(client) { "Supabase is not configured for OA assistance." }
        require(isSignedIn()) { "Connect session sync to see submission requests." }
        return active.from("oa_submission_requests").select {
            order("requested_at", Order.DESCENDING)
            range(0, 99)
        }.decodeList()
    }

    suspend fun claimNextSubmission(workerName: String): OaSubmissionRequest? {
        val active = client ?: return null
        if (!isSignedIn()) return null
        return active.postgrest.rpc("claim_next_oa_submission", buildJsonObject {
            put("p_worker_name", workerName)
        })
            .decodeList<OaSubmissionRequest>().firstOrNull()
    }

    /** Realtime is only a wake-up signal. The worker must fetch and claim pending rows. */
    suspend fun listenForNewSubmissionRequests(onChange: suspend () -> Unit) = coroutineScope {
        val active = requireNotNull(client) { "Supabase is not configured for OA assistance." }
        require(isSignedIn()) { "Connect session sync before listening for submissions." }
        val channel = active.channel("oa-submission-requests")
        val changes = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "oa_submission_requests"
        }
        val collector = launch { changes.collect { onChange() } }
        try {
            channel.subscribe(blockUntilSubscribed = true)
            onChange() // Catch requests inserted before the subscription became active.
            collector.join()
        } finally {
            collector.cancelAndJoin()
            active.realtime.removeChannel(channel)
        }
    }

    suspend fun finishSubmission(id: String, status: String, error: String?) {
        val active = requireNotNull(client)
        require(isSignedIn()) { "Supabase session expired before the request could be updated." }
        require(status in setOf("succeeded", "needs_review"))
        active.from("oa_submission_requests").update(
            OaSubmissionResultWrite(
                status = status,
                finishedAt = Clock.System.now().toString(),
                errorMessage = error?.take(1_000),
            ),
        ) {
            filter {
                eq("id", id)
                eq("status", "running")
            }
        }
    }
}

@Serializable
data class OaSubmissionRequest(
    val id: String,
    @SerialName("oa_username") val oaUsername: String,
    @SerialName("requested_by") val requestedBy: String,
    @SerialName("claimed_by") val claimedBy: String? = null,
    @SerialName("run_id") val runId: String,
    @SerialName("flow_id") val flowId: String,
    val status: String,
    @SerialName("requested_at") val requestedAt: String,
    @SerialName("claimed_at") val claimedAt: String? = null,
    @SerialName("finished_at") val finishedAt: String? = null,
    @SerialName("error_message") val errorMessage: String? = null,
)

@Serializable
private data class OaSubmissionRequestWrite(
    @SerialName("oa_username") val oaUsername: String,
    @SerialName("requested_by") val requestedBy: String,
    @SerialName("run_id") val runId: String,
    @SerialName("flow_id") val flowId: String,
)

@Serializable
private data class OaSubmissionResultWrite(
    val status: String,
    @SerialName("finished_at") val finishedAt: String,
    @SerialName("error_message") val errorMessage: String?,
)

@Serializable
private data class RemoteOaSession(
    @SerialName("oa_username") val oaUsername: String,
    val cookies: Map<String, String>,
)

@Serializable
private data class OaSessionWrite(
    @SerialName("oa_username") val oaUsername: String,
    val cookies: Map<String, String>,
)

@Serializable
private data class EmployeeBalanceWrite(
    @SerialName("owner_id") val ownerId: String,
    @SerialName("employee_id") val employeeId: String,
    @SerialName("balance_kind") val kind: String,
    val result: kotlinx.serialization.json.JsonObject,
    @SerialName("checked_at") val checkedAt: String,
)
