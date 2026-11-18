package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.network.OaEndpoints
import com.mostafanema.wahaoa.data.parser.decodeOaHtml
import com.mostafanema.wahaoa.data.parser.swapField
import com.mostafanema.wahaoa.data.parser.swapFormDefaults
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.model.PendingSwapDraftException
import com.mostafanema.wahaoa.domain.model.SwapDraft
import com.mostafanema.wahaoa.domain.model.SwapDraftInput
import com.mostafanema.wahaoa.domain.repository.SwapRepository
import com.mostafanema.wahaoa.util.AppLog
import com.mostafanema.wahaoa.util.swapDateError
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.takeFrom
import io.ktor.http.encodedPath
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal class SwapRepositoryImpl(
    private val httpClient: HttpClient,
    private val json: Json,
) : SwapRepository {
    // Separate the mutating GET from its redirect, which can fail after OA allocated RUN_ID.
    private val creationClient = httpClient.config { followRedirects = false }

    override suspend fun createDraft(): Result<SwapDraft> = swapResult {
        AppLog.debug("Swap", "CREATE GET ${OaEndpoints.CREATE_SWAP_DRAFT.substringBefore('?')}")
        val response = creationClient.get(OaEndpoints.CREATE_SWAP_DRAFT) {
            swapBrowserHeaders("${OaEndpoints.BASE_URL}/general/approve_center/new/index_handle_affairs.php")
        }
        AppLog.debug("Swap", "CREATE response HTTP ${response.status.value}; content-type=${response.headers[HttpHeaders.ContentType]}")
        if (response.status.value !in 300..399) {
            error("Creating the swap draft returned HTTP ${response.status.value}. Check To do before creating another draft.")
        }
        val location = response.headers[HttpHeaders.Location] ?: error("OA did not return the created draft location. Check To do.")
        AppLog.debug("Swap", "CREATE Location=${location.substringBefore('?')}; query keys=${location.substringAfter('?', "").split('&').map { it.substringBefore('=') }}")
        val wrapperUrl = resolveSwapDraftUrl(location)
        resumeDraft(wrapperUrl).getOrThrow()
    }

    override suspend fun resumeDraft(wrapperUrl: String): Result<SwapDraft> = swapResult {
        AppLog.debug("Swap", "RESUME destination=${wrapperUrl.substringBefore('?')}")
        val resolvedUrl = resolveSwapDraftUrl(wrapperUrl)
        val url = Url(resolvedUrl)
        val runId = Regex("[?&]RUN_ID=(\\d+)", RegexOption.IGNORE_CASE).find(resolvedUrl)?.groupValues?.get(1)
            ?: error("OA did not return the created draft ID. Check To do.")
        try {
            loadDraft(resolvedUrl, runId)
        } catch (error: CancellationException) { throw error }
        catch (error: SessionExpiredException) { throw error }
        catch (error: Exception) { throw PendingSwapDraftException(resolvedUrl, runId, error) }
    }

    private suspend fun loadDraft(wrapperUrl: String, runId: String): SwapDraft {
        AppLog.debug("Swap", "LOAD wrapper run=$runId path=${Url(wrapperUrl).encodedPath}")
        val response = httpClient.get(wrapperUrl) {
            swapBrowserHeaders(OaEndpoints.CREATE_SWAP_DRAFT)
        }
        AppLog.debug("Swap", "LOAD wrapper run=$runId HTTP ${response.status.value}")
        check(response.status.isSuccess()) { "Draft page returned HTTP ${response.status.value}" }
        val wrapperHtml = response.bodyAsText().checkSwapSession()
        val workUrl = swapWorkFormUrl(wrapperHtml, runId)
        AppLog.debug("Swap", "LOAD form run=$runId path=${Url(workUrl).encodedPath}")
        val formResponse = httpClient.get(workUrl) { swapBrowserHeaders(wrapperUrl) }
        AppLog.debug("Swap", "LOAD form run=$runId HTTP ${formResponse.status.value}")
        check(formResponse.status.isSuccess()) { "Could not load swap draft $runId. Check To do before creating another draft." }
        val html = formResponse.bodyAsText().checkSwapSession()
        val defaults = html.swapFormDefaults() + ("DATA_3" to html.swapField("DATA_3"))
        val key = html.swapField("PRCS_KEY_ID").ifBlank {
            Regex("[?&]prcs_key_id=(\\d+)", RegexOption.IGNORE_CASE).find(workUrl)?.groupValues?.get(1).orEmpty()
        }
        val name = html.swapField("RUN_NAME").ifBlank { html.swapField("Symbol") }
        require(key.isNotBlank() && name.isNotBlank()) { "Swap draft $runId exists, but OA returned incomplete identifiers. Check To do." }
        require(defaults["FLOW_ID"] == "178") { "OA returned an unexpected form for draft $runId." }
        AppLog.debug("Swap", "FORM parsed run=$runId flow=${defaults["FLOW_ID"]} processKeyPresent=${key.isNotBlank()} namePresent=${name.isNotBlank()}")
        return SwapDraft(runId, key, name, parseSwapDate(html.swapField("DATA_5")), workUrl, defaults)
    }

    override suspend fun saveDraft(input: SwapDraftInput): Result<Unit> = swapResult {
        require(input.employeeConfirmed) { "Confirm the employee declaration before saving." }
        require(input.employee.id.toLongOrNull() != null) { "Choose a valid employee." }
        require(input.position.isNotBlank() && input.location.isNotBlank() && input.reason.isNotBlank() && input.assignment.isNotBlank()) {
            "Position, work location, reason and assignment are required."
        }
        swapDateError(input.workStart, input.workEnd, input.restStart, input.restEnd)?.let { error(it) }
        AppLog.debug("Swap", "VALIDATE POST run=${input.draft.runId} path=${Url(OaEndpoints.SWAP_VALIDATION).encodedPath}")
        val validation = httpClient.submitForm(OaEndpoints.SWAP_VALIDATION, Parameters.build {
            append("run_id", input.draft.runId)
            append("hr_user_id", input.employee.id)
        }) {
            swapBrowserHeaders(input.draft.workFormUrl, ajax = true)
            header(HttpHeaders.Origin, OaEndpoints.BASE_URL)
        }
        AppLog.debug("Swap", "VALIDATE run=${input.draft.runId} HTTP ${validation.status.value}")
        check(validation.status.isSuccess()) { "Validating swap dates failed with HTTP ${validation.status.value}." }
        validateSwapResponse(input, json.parseToJsonElement(validation.bodyAsText().checkSwapSession()) as? JsonObject
            ?: error("OA returned invalid swap validation data."))
        AppLog.debug("Swap", "SAVE POST run=${input.draft.runId} flow=178; attachments=none")
        val response = httpClient.submitFormWithBinaryData(
            url = OaEndpoints.SAVE_APPLICATION_DRAFT,
            formData = formData {
                swapWorkflowFields(input).forEach { (name, value) -> append(name, value) }
                // OA's checked visible checkbox and hidden mirror are both sent.
                append("DATA_15", "I confirm")
            },
        ) {
            swapBrowserHeaders(input.draft.workFormUrl)
            header(HttpHeaders.Origin, OaEndpoints.BASE_URL)
        }
        AppLog.debug("Swap", "SAVE run=${input.draft.runId} HTTP ${response.status.value}")
        check(response.status.isSuccess()) { "Saving swap draft ${input.draft.runId} failed with HTTP ${response.status.value}." }
        checkSwapSaveResponse(response.bodyAsText().checkSwapSession(), input.draft.runId)
        AppLog.debug("Swap", "SAVE confirmed run=${input.draft.runId}")
    }
}

internal fun swapWorkflowFields(input: SwapDraftInput): Map<String, String> =
    input.draft.formDefaults.toMutableMap().apply {
        putAll(mapOf(
            "RUN_ID" to input.draft.runId, "RUN_NAME" to input.draft.runName,
            "Symbol" to input.draft.runName, "run_name_old" to input.draft.runName,
            "FLOW_ID" to "178", "PRCS_ID" to "1", "FLOW_PRCS" to "1",
            "PRCS_KEY_ID" to input.draft.processKeyId, "AUTO_NEW" to "1", "SAVE_FLAG" to "1",
            "target" to "parent", "callback" to "turnCallback", "PRCS_TO" to "", "PRCS_CHOOSE" to "",
            "action_flag" to "", "onekey_next_flag" to "0", "one_key_distribute_flag" to "0",
            "op_id" to "", "op_time" to "", "SIGN_FLAG" to "", "sign_object" to "0",
            "DATA_1" to input.employee.id, "DATA_2" to input.employee.employeeCode,
            "DATA_4" to input.position.trim(), "DATA_5" to input.draft.applicationDate.oaSwapDate(),
            "DATA_6" to input.workStart.oaSwapDate(), "DATA_7" to input.workEnd.oaSwapDate(),
            "DATA_8" to input.restStart.oaSwapDate(), "DATA_9" to input.restEnd.oaSwapDate(),
            "DATA_10" to (input.workEnd.toEpochDays() - input.workStart.toEpochDays() + 1).toString(),
            "DATA_11" to input.location.trim(), "DATA_12" to input.reason.trim(), "DATA_13" to input.assignment.trim(),
            "DATA_14" to "", "ATTACHMENT_ID_OLD_DATA_14" to "", "ATTACHMENT_NAME_OLD_DATA_14" to "",
            "DATA_15" to "I confirm", "DATA_16" to "",
        ))
        // Blank draft signatures only; this operation never signs or advances a workflow.
        for (number in 18..22) {
            put("DATA_$number", "")
            put("WEBSIGN_DATE_DATA_$number", "")
            put("WEBSIGN_ENGLISH_NAME_DATA_$number", "")
            put("WEBSIGN_BE_DEPUTE_DATA_$number", "0")
            put("WEBSIGN_BE_DEPUTE_USER_DATA_$number", "")
        }
    }

internal fun validateSwapResponse(input: SwapDraftInput, root: JsonObject) {
    fun JsonObject.text(name: String) = this[name]?.jsonPrimitive?.contentOrNull
    check(root.text("status") == "1") { root.text("message") ?: "OA could not validate this swap." }
    val today = parseSwapDate(root.text("today").orEmpty())
    swapDateError(input.workStart, input.workEnd, input.restStart, input.restEnd, today)?.let { error(it) }
    val ranges = root["ranges"] as? JsonArray ?: error("OA did not return existing swap periods.")
    for (element in ranges) {
        val record = element as? JsonObject ?: error("OA returned invalid existing swap data.")
        if (record.text("run_id") == input.draft.runId) continue
        val workStart = parseSwapDate(record.text("work_start_date").orEmpty())
        val workEnd = parseSwapDate(record.text("work_end_date").orEmpty())
        val restStart = parseSwapDate(record.text("rest_start_date").orEmpty())
        val restEnd = parseSwapDate(record.text("rest_end_date").orEmpty())
        for ((start, end) in listOf(workStart to workEnd, restStart to restEnd)) {
            require(end >= start) { "OA returned invalid existing swap dates." }
            if ((input.workStart <= end && start <= input.workEnd) || (input.restStart <= end && start <= input.restEnd)) {
                error("This employee already has an approving or approved swap covering these dates.")
            }
        }
    }
}

internal fun checkSwapSaveResponse(body: String, runId: String) {
    val callback = Regex("""callback\s*\(\s*(\{[^\n]*\})\s*\)""").find(body)?.groupValues?.get(1)
        ?: error("OA did not confirm that swap draft $runId was saved.")
    val result = Json.parseToJsonElement(callback) as? JsonObject ?: error("Invalid OA save response.")
    check(result["status"]?.jsonPrimitive?.contentOrNull == "update" &&
        result["msg"]?.jsonPrimitive?.contentOrNull == "Save success" &&
        result["runId"]?.jsonPrimitive?.contentOrNull == runId) {
        result["msg"]?.jsonPrimitive?.contentOrNull ?: "OA did not confirm the swap draft save."
    }
}

internal fun swapWorkFormUrl(html: String, runId: String): String {
    val path = Regex("""(?:src\s*=\s*['"])?([^'"<>\s]*work_handle\.php\?[^'"<>\s]+)""", RegexOption.IGNORE_CASE)
        .find(html)?.groupValues?.get(1)?.decodeOaHtml()?.replace("\\/", "/")
        ?: error("Swap draft $runId exists, but OA did not return its editable form. Check To do.")
    val absolute = when {
        path.startsWith("https://") -> path
        path.startsWith("/") -> OaEndpoints.BASE_URL + path
        path.startsWith("work_handle.php") -> "${OaEndpoints.BASE_URL}/general/approve_center/list/input_form/$path"
        else -> error("Unexpected OA form URL.")
    }
    val url = Url(absolute)
    require(url.host == Url(OaEndpoints.BASE_URL).host && url.protocol.name == "https" &&
        url.parameters["run_id"] == runId && url.parameters["flow_id"] == "178") { "OA returned an unexpected swap form URL." }
    return absolute
}

private fun parseSwapDate(value: String): LocalDate = runCatching { LocalDate.parse(value.replace('/', '-')) }
    .getOrElse { error("OA returned an invalid swap date.") }
private fun LocalDate.oaSwapDate() = toString().replace('-', '/')
private fun String.checkSwapSession(): String {
    if (contains("user not login", true) || contains("logincheck.php", true) || contains("authimg_waha.php", true)) throw SessionExpiredException()
    return this
}
private suspend fun <T> swapResult(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    AppLog.debug("Swap", "FAILED ${error::class.simpleName}")
    Result.failure(error)
}

private fun HttpRequestBuilder.swapBrowserHeaders(referer: String, ajax: Boolean = false) {
    header(HttpHeaders.Referrer, referer)
    header(HttpHeaders.UserAgent, "Mozilla/5.0")
    header(HttpHeaders.Accept, if (ajax) "application/json, text/javascript, */*; q=0.01" else "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
    if (ajax) header("X-Requested-With", "XMLHttpRequest")
}

internal fun resolveSwapDraftUrl(location: String): String {
    val builder = URLBuilder(OaEndpoints.CREATE_SWAP_DRAFT.substringBefore('?')).takeFrom(location.trim().decodeOaHtml())
    val pathParts = mutableListOf<String>()
    for (part in builder.encodedPath.split('/')) {
        when (part) {
            "", "." -> Unit
            ".." -> if (pathParts.isNotEmpty()) pathParts.removeAt(pathParts.lastIndex)
            else -> pathParts.add(part)
        }
    }
    val path = "/" + pathParts.joinToString("/")
    val expected = Url(OaEndpoints.BASE_URL)
    require(builder.host.equals(expected.host, ignoreCase = true) &&
        builder.protocol.name in setOf("https", "http") &&
        builder.user.isNullOrEmpty() && builder.password.isNullOrEmpty() &&
        (path == "/general/approve_center/list/input_form" || path.startsWith("/general/approve_center/list/input_form/"))) {
        "Unexpected swap draft URL (host=${builder.host}, path=$path). Check To do before creating another draft."
    }
    // OA sometimes returns legacy HTTP links. Always use the configured HTTPS origin.
    builder.protocol = expected.protocol
    builder.port = expected.port
    builder.encodedPath = path + if (builder.encodedPath.endsWith('/')) "/" else ""
    return builder.buildString()
}
