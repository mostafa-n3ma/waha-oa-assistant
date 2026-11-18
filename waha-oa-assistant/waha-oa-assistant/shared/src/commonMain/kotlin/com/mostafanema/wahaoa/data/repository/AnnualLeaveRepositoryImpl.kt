package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.network.OaEndpoints
import com.mostafanema.wahaoa.data.parser.decodeOaHtml
import com.mostafanema.wahaoa.data.parser.formValueByName
import com.mostafanema.wahaoa.domain.model.AnnualLeaveBalance
import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraft
import com.mostafanema.wahaoa.domain.model.AnnualLeaveDraftInput
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.repository.AnnualLeaveRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.time.Clock

internal class AnnualLeaveRepositoryImpl(
    private val httpClient: HttpClient,
    private val json: Json,
) : AnnualLeaveRepository {
    override suspend fun createDraft(document: DraftDocument): Result<AnnualLeaveDraft> = runCatching {
        require(document.bytes.isNotEmpty()) { "The selected PDF is empty." }
        val safeName = document.fileName.safePdfFileName()
        val response = httpClient.submitFormWithBinaryData(
            url = OaEndpoints.CREATE_ANNUAL_LEAVE_DRAFT,
            formData = formData {
                append("is_others_leave", "1")
                append(
                    "createBeforeCustomScript",
                    "work_hr_local_flow_leave_before_callBack_,",
                )
                append("ATTACHMENT_maindoc_0", document.bytes, pdfHeaders(safeName))
            },
        ) {
            header(HttpHeaders.Referrer, "${OaEndpoints.BASE_URL}/general/approve_center/new/index_handle_affairs.php")
        }
        check(response.status.isSuccess()) {
            "Creating the annual leave draft failed with HTTP ${response.status.value}."
        }
        val createBody = response.bodyAsText()
        createBody.throwIfSessionExpired()
        val gotoUrl = createBody.createResultValue("goto_url")
            ?: error("OA did not return the new draft URL.")
        val status = createBody.createResultValue("status")
        check(status == null || status == "1") { "OA rejected the annual leave draft." }
        val runId = RUN_ID_REGEX.find(gotoUrl)?.groupValues?.get(1)
            ?: error("OA did not return the new draft number.")

        val wrapperUrl = gotoUrl.toAbsoluteOaUrl()
        val wrapperResponse = httpClient.get(wrapperUrl)
        check(wrapperResponse.status.isSuccess()) {
            "Loading the new draft failed with HTTP ${wrapperResponse.status.value}."
        }
        val wrapperHtml = wrapperResponse.bodyAsText()
        wrapperHtml.throwIfSessionExpired()
        val workUrl = wrapperHtml.findWorkFormUrl(runId)
        val workResponse = httpClient.get(workUrl)
        check(workResponse.status.isSuccess()) {
            "Loading the annual leave form failed with HTTP ${workResponse.status.value}: $workUrl"
        }
        val workHtml = workResponse.bodyAsText()
        workHtml.throwIfSessionExpired()

        val processKeyId = workHtml.formValueByName("PRCS_KEY_ID")
            .ifBlank { PRCS_KEY_REGEX.find(workUrl)?.groupValues?.get(1).orEmpty() }
        val runName = workHtml.formValueByName("RUN_NAME")
            .ifBlank { workHtml.formValueByName("Symbol") }
        require(processKeyId.isNotBlank()) { "OA did not return the draft process key." }
        require(runName.isNotBlank()) { "OA did not return the draft name." }

        AnnualLeaveDraft(
            runId = runId,
            processKeyId = processKeyId,
            runName = runName,
            applicationDate = workHtml.formValueByName("DATA_15").toOaDateOrNull()
                ?: currentDate(),
            attachmentId = workHtml.formValueByName("ATTACHMENT_ID_OLD"),
            attachmentName = workHtml.formValueByName("ATTACHMENT_NAME_OLD")
                .ifBlank { "$safeName*" },
        )
    }

    override suspend fun getBalance(
        employeeId: String,
        runId: String?,
    ): Result<AnnualLeaveBalance> = runCatching {
        val response = httpClient.submitForm(
            url = OaEndpoints.ANNUAL_LEAVE_BALANCE,
            formParameters = Parameters.build {
                append("employees_name_id", employeeId)
                append("run_id", runId.orEmpty())
            },
        )
        if (response.status.value == 401) throw SessionExpiredException()
        if (response.status.value == 403) throw com.mostafanema.wahaoa.domain.model.BalanceAccessDeniedException()
        check(response.status.isSuccess()) {
            "Annual leave balance check failed with HTTP ${response.status.value}."
        }
        val body = response.bodyAsText()
        body.throwIfSessionExpired()
        val root = json.parseToJsonElement(body) as? JsonObject
            ?: error("OA returned an invalid annual leave balance.")
        AnnualLeaveBalance(
            availableBeforeRequest = root.intValue("remaining_annual_leave"),
            usedThisYear = root.intValue("this_year_annual_leave"),
        )
    }

    override suspend fun saveDraft(input: AnnualLeaveDraftInput): Result<Unit> = runCatching {
        val operation = recordOperation(input.draft)
        val response = httpClient.submitFormWithBinaryData(
            url = OaEndpoints.SAVE_APPLICATION_DRAFT,
            formData = formData {
                workflowFields(input, operation).forEach { (name, value) -> append(name, value) }
                SIGNATURE_FIELDS.forEach { item ->
                    append("WEBSIGN_DATE_$item", "")
                    append("WEBSIGN_ENGLISH_NAME_$item", "")
                    append("WEBSIGN_BE_DEPUTE_$item", "0")
                    append("WEBSIGN_BE_DEPUTE_USER_$item", "")
                    append(item, "")
                }
                if (input.draft.attachmentId.isBlank()) {
                    append(
                        "ATTACHMENT_0",
                        input.document.bytes,
                        pdfHeaders(input.document.fileName.safePdfFileName()),
                    )
                }
            },
        )
        check(response.status.isSuccess()) {
            "Saving the annual leave draft failed with HTTP ${response.status.value}."
        }
        val body = response.bodyAsText()
        body.throwIfSessionExpired()
        check(
            body.contains("Save success", ignoreCase = true) ||
                SAVE_SUCCESS_REGEX.containsMatchIn(body),
        ) { "OA did not confirm that the annual leave draft was saved." }
    }

    private suspend fun recordOperation(draft: AnnualLeaveDraft): OperationTime {
        val response = httpClient.submitForm(
            url = OaEndpoints.RECORD_OPERATION_TIME,
            formParameters = Parameters.build {
                append("flow_id", FLOW_ID)
                append("run_id", draft.runId)
                append("flow_prcs", FLOW_PROCESS)
                append("prcs_id", PROCESS_ID)
                append("op_flag", "3")
            },
        )
        if (!response.status.isSuccess()) return OperationTime()
        val body = response.bodyAsText()
        if (body.isOaLoginPage()) throw SessionExpiredException()
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
        return OperationTime(
            id = root?.stringValue("op_id").orEmpty(),
            time = root?.stringValue("op_time").orEmpty(),
        )
    }

    private fun workflowFields(
        input: AnnualLeaveDraftInput,
        operation: OperationTime,
    ): Map<String, String> = linkedMapOf(
        "PRCS_TO" to "",
        "webtype" to "Waha OA Assistant",
        "PRCS_CHOOSE" to "",
        "RUN_PRCS_NAME" to "",
        "next_prcs_num" to "",
        "info_str" to "",
        "Symbol" to input.draft.runName,
        "run_name_old" to input.draft.runName,
        "target" to "parent",
        "callback" to "turnCallback",
        "over_sign" to "",
        "next_prcs_id" to "",
        "counter_singn" to "",
        "AUTO_NEW" to "1",
        "SAVE_FLAG" to "1",
        "FLOW_TYPE" to "1",
        "EDIT_MODE" to "",
        "RUN_ID" to input.draft.runId,
        "RUN_NAME" to input.draft.runName,
        "FLOW_ID" to FLOW_ID,
        "PRCS_ID" to PROCESS_ID,
        "FLOW_PRCS" to FLOW_PROCESS,
        "ITEM_ID_MAX" to "",
        "MENU_FLAG" to "",
        "HIDDEN_STR" to "",
        "READ_ONLY_STR" to "",
        "TOP_FLAG_OLD" to "0",
        "BACK_CONTENT" to "",
        "FLOW_PRCS_LAST" to "",
        "PRCS_KEY_ID" to input.draft.processKeyId,
        "work_level" to "0",
        "work_level_old" to "",
        "getdata_search" to "",
        "sign_object" to "0",
        "onekey_next_flag" to "0",
        "action_flag" to "",
        "one_key_distribute_flag" to "0",
        "ui_type" to "",
        "op_id" to operation.id,
        "op_time" to operation.time,
        "DATA_37" to input.employee.id,
        "DATA_16" to "",
        "DATA_2" to input.employee.idCardNumber,
        "DATA_3" to "SE Dept.",
        "DATA_3_ID" to input.employee.departmentId,
        "DATA_15" to input.draft.applicationDate.toOaDate(),
        "DATA_7" to "Annual Leave",
        "DATA_5" to input.startDate.toOaDate(),
        "DATA_6" to input.endDate.toOaDate(),
        "DATA_4" to input.durationDays.toString(),
        "DATA_8" to input.remainingDays.toString(),
        "FLOW_AUTO_NUM" to "0",
        "ATTACH_PRIV" to "1",
        "ATTACHMENT_ID_OLD" to input.draft.attachmentId,
        "ATTACHMENT_NAME_OLD" to input.draft.attachmentName,
        "TD_HTML_EDITOR_CONTENT" to "",
    )

    private companion object {
        const val FLOW_ID = "114"
        const val PROCESS_ID = "1"
        const val FLOW_PROCESS = "1"
        val RUN_ID_REGEX = Regex("[?&]RUN_ID=(\\d+)", RegexOption.IGNORE_CASE)
        val PRCS_KEY_REGEX = Regex("[?&]prcs_key_id=(\\d+)", RegexOption.IGNORE_CASE)
        val SIGNATURE_FIELDS = listOf("DATA_9", "DATA_38", "DATA_10", "DATA_11", "DATA_12")
    }
}

private data class OperationTime(val id: String = "", val time: String = "")

private val WORK_FORM_REGEX = Regex(
    "(?:src\\s*=\\s*['\"])?([^'\"<>\\s]*work_handle\\.php\\?[^'\"<>\\s]+)",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val SAVE_SUCCESS_REGEX = Regex(
    "status['\"]?\\s*[:=]\\s*['\"]update",
    RegexOption.IGNORE_CASE,
)

private fun pdfHeaders(fileName: String): Headers = Headers.build {
    append(HttpHeaders.ContentType, "application/pdf")
    append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
}

private fun String.safePdfFileName(): String {
    val base = substringBeforeLast('.', this)
        .replace(Regex("[\\\\/'\":*?<>|\\p{Cc}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "Annual Leave" }
    return "$base.pdf"
}

private fun String.createResultValue(name: String): String? {
    val direct = runCatching { jsonObjectValue(name) }.getOrNull()
    if (!direct.isNullOrBlank()) return direct
    return Regex(
        "['\"]${Regex.escape(name)}['\"]\\s*:\\s*['\"]([^'\"]+)['\"]",
        RegexOption.IGNORE_CASE,
    ).find(this)?.groupValues?.get(1)?.replace("\\/", "/")?.decodeOaHtml()
}

private fun String.jsonObjectValue(name: String): String? {
    val objectText = trim().takeIf { it.startsWith("{") }
        ?: Regex("\\{.*}", RegexOption.DOT_MATCHES_ALL).find(this)?.value
        ?: return null
    return (Json { isLenient = true }.parseToJsonElement(objectText) as? JsonObject)
        ?.stringValue(name)
}

private fun String.toAbsoluteOaUrl(): String = when {
    startsWith("http://") || startsWith("https://") -> this
    startsWith("/") -> OaEndpoints.BASE_URL + this
    else -> "${OaEndpoints.BASE_URL}/$this"
}

private fun String.findWorkFormUrl(runId: String): String {
    val candidate = WORK_FORM_REGEX.find(this)?.groupValues?.get(1)
        ?.replace("\\/", "/")
        ?.decodeOaHtml()
    if (!candidate.isNullOrBlank()) return resolveOaWorkFormUrl(candidate)

    val processKeyId = Regex(
        "(?:prcs_key_id|PRCS_KEY_ID)[^0-9]{0,20}(\\d+)",
        RegexOption.IGNORE_CASE,
    ).find(this)?.groupValues?.get(1)
        ?: error("OA did not expose the editable annual leave form.")
    return "${OaEndpoints.BASE_URL}/general/approve_center/list/input_form/work_handle.php" +
        "?actionType=handle&menu_flag=&run_id=$runId&prcs_key_id=$processKeyId" +
        "&flow_id=114&prcs_id=1&flow_prcs=1&AUTO_NEW=1"
}

internal fun resolveOaWorkFormUrl(candidate: String): String {
    val decoded = candidate.replace("\\/", "/").decodeOaHtml().trim()
    return when {
        decoded.startsWith("http://") || decoded.startsWith("https://") -> decoded
        decoded.startsWith("/") -> OaEndpoints.BASE_URL + decoded
        decoded.startsWith("general/approve_center/") ->
            "${OaEndpoints.BASE_URL}/$decoded"
        decoded.startsWith("input_form/") ->
            "${OaEndpoints.BASE_URL}/general/approve_center/list/$decoded"
        else ->
            "${OaEndpoints.BASE_URL}/general/approve_center/list/input_form/" +
                decoded.removePrefix("./")
    }
}

private fun String.throwIfSessionExpired() {
    if (isOaLoginPage()) throw SessionExpiredException()
}

private fun String.isOaLoginPage(): Boolean =
    contains("user not login", ignoreCase = true) ||
        contains("logincheck.php", ignoreCase = true) ||
        contains("authimg_waha.php", ignoreCase = true) ||
        contains("name=\"VERIFICATION\"", ignoreCase = true)

private fun JsonObject.stringValue(name: String): String? =
    (this[name] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.intValue(name: String): Int =
    (this[name] as? JsonPrimitive)?.let {
        it.intOrNull ?: it.contentOrNull?.toDoubleOrNull()?.toInt()
    }
        ?: error("OA did not return $name.")

private fun LocalDate.toOaDate(): String = toString().replace('-', '/')

private fun String.toOaDateOrNull(): LocalDate? = runCatching {
    LocalDate.parse(trim().replace('/', '-'))
}.getOrNull()

private fun currentDate(): LocalDate = Clock.System.now()
    .toLocalDateTime(TimeZone.currentSystemDefault())
    .date
