package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.network.OaEndpoints
import com.mostafanema.wahaoa.data.parser.decodeOaHtml
import com.mostafanema.wahaoa.data.parser.formValueByName
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.OvertimeCounters
import com.mostafanema.wahaoa.domain.model.OvertimeDraft
import com.mostafanema.wahaoa.domain.model.OvertimeDraftInput
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.repository.OvertimeRepository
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
import kotlin.time.Clock

internal class OvertimeRepositoryImpl(
    private val httpClient: HttpClient,
    private val json: Json,
) : OvertimeRepository {
    override suspend fun createDraft(document: DraftDocument): Result<OvertimeDraft> = runCatching {
        require(document.bytes.isNotEmpty()) { "The selected PDF is empty." }
        val safeName = document.fileName.safeOvertimePdfName()
        val response = httpClient.submitFormWithBinaryData(
            url = OaEndpoints.CREATE_OVERTIME_DRAFT,
            formData = formData {
                append("is_others_overtime", "1")
                append(
                    "createBeforeCustomScript",
                    "work_hr_overtime_application_form_before_callBack_,",
                )
                append("ATTACHMENT_maindoc_0", document.bytes, overtimePdfHeaders(safeName))
            },
        ) {
            header(
                HttpHeaders.Referrer,
                "${OaEndpoints.BASE_URL}/general/approve_center/new/index_handle_affairs.php",
            )
        }
        check(response.status.isSuccess()) {
            "Creating the overtime draft failed with HTTP ${response.status.value}."
        }
        val createBody = response.bodyAsText()
        createBody.throwIfOvertimeSessionExpired()
        val gotoUrl = createBody.overtimeCreateResultValue("goto_url")
            ?: error("OA did not return the new overtime draft URL.")
        val status = createBody.overtimeCreateResultValue("status")
        check(status == null || status == "1") { "OA rejected the overtime draft." }
        val runId = RUN_ID_REGEX.find(gotoUrl)?.groupValues?.get(1)
            ?: error("OA did not return the new overtime draft number.")

        val wrapperUrl = gotoUrl.toOvertimeAbsoluteUrl()
        val wrapperResponse = httpClient.get(wrapperUrl)
        check(wrapperResponse.status.isSuccess()) {
            "Loading the new overtime draft failed with HTTP ${wrapperResponse.status.value}."
        }
        val wrapperHtml = wrapperResponse.bodyAsText()
        wrapperHtml.throwIfOvertimeSessionExpired()
        val workUrl = wrapperHtml.findOvertimeWorkFormUrl(runId)
        val workResponse = httpClient.get(workUrl)
        check(workResponse.status.isSuccess()) {
            "Loading the overtime form failed with HTTP ${workResponse.status.value}: $workUrl"
        }
        val workHtml = workResponse.bodyAsText()
        workHtml.throwIfOvertimeSessionExpired()

        val processKeyId = workHtml.formValueByName("PRCS_KEY_ID")
            .ifBlank { PRCS_KEY_REGEX.find(workUrl)?.groupValues?.get(1).orEmpty() }
        val runName = workHtml.formValueByName("RUN_NAME")
            .ifBlank { workHtml.formValueByName("Symbol") }
        require(processKeyId.isNotBlank()) { "OA did not return the overtime process key." }
        require(runName.isNotBlank()) { "OA did not return the overtime draft name." }

        OvertimeDraft(
            runId = runId,
            processKeyId = processKeyId,
            runName = runName,
            applicationDate = workHtml.formValueByName("DATA_18").toOvertimeDateOrNull()
                ?: overtimeCurrentDate(),
            attachmentId = workHtml.formValueByName("ATTACHMENT_ID_OLD"),
            attachmentName = workHtml.formValueByName("ATTACHMENT_NAME_OLD")
                .ifBlank { "$safeName*" },
        )
    }

    override suspend fun getCounters(
        employeeId: String,
        runId: String?,
    ): Result<OvertimeCounters> = runCatching {
        val response = httpClient.submitForm(
            url = OaEndpoints.OVERTIME_COUNTERS,
            formParameters = Parameters.build {
                append("employees_name_id", employeeId)
                append("flow_id", FLOW_ID)
                append("run_id", runId.orEmpty())
            },
        )
        if (response.status.value == 401) throw SessionExpiredException()
        if (response.status.value == 403) throw com.mostafanema.wahaoa.domain.model.BalanceAccessDeniedException()
        check(response.status.isSuccess()) {
            "Overtime history check failed with HTTP ${response.status.value}."
        }
        val body = response.bodyAsText()
        body.throwIfOvertimeSessionExpired()
        val root = json.parseToJsonElement(body) as? JsonObject
            ?: error("OA returned invalid overtime history data.")
        OvertimeCounters(
            currentMonthHours = root.overtimeDouble("this_month_overtime_hour"),
            last90DaysHours = root.overtimeDouble("this_90_day_overtime_hour"),
            currentYearHours = root.overtimeDouble("this_year_overtime_hour"),
            responsibleDepartmentLeader = root.overtimeString("responsible_dept_leader").orEmpty(),
        )
    }

    override suspend fun saveDraft(input: OvertimeDraftInput): Result<Unit> = runCatching {
        val operation = recordOvertimeOperation(input.draft)
        val response = httpClient.submitFormWithBinaryData(
            url = OaEndpoints.SAVE_APPLICATION_DRAFT,
            formData = formData {
                overtimeWorkflowFields(input, operation).forEach { (name, value) ->
                    append(name, value)
                }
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
                        overtimePdfHeaders(input.document.fileName.safeOvertimePdfName()),
                    )
                }
            },
        )
        check(response.status.isSuccess()) {
            "Saving the overtime draft failed with HTTP ${response.status.value}."
        }
        val body = response.bodyAsText()
        body.throwIfOvertimeSessionExpired()
        check(
            body.contains("Save success", ignoreCase = true) ||
                OVERTIME_SAVE_SUCCESS_REGEX.containsMatchIn(body),
        ) { "OA did not confirm that the overtime draft was saved." }
    }

    private suspend fun recordOvertimeOperation(draft: OvertimeDraft): OvertimeOperationTime {
        val response = httpClient.submitForm(
            url = OaEndpoints.RECORD_OPERATION_TIME,
            formParameters = Parameters.build {
                append("flow_id", FLOW_ID)
                append("run_id", draft.runId)
                append("flow_prcs", FLOW_PROCESS)
                append("prcs_id", PROCESS_ID)
                append("op_flag", "1")
            },
        )
        if (!response.status.isSuccess()) return OvertimeOperationTime()
        val body = response.bodyAsText()
        if (body.isOvertimeLoginPage()) throw SessionExpiredException()
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
        return OvertimeOperationTime(
            id = root?.overtimeString("op_id").orEmpty(),
            time = root?.overtimeString("op_time").orEmpty(),
        )
    }

    private fun overtimeWorkflowFields(
        input: OvertimeDraftInput,
        operation: OvertimeOperationTime,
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
        "DATA_19" to "",
        "DATA_36" to "1",
        "DATA_16" to "SE Dept.",
        "DATA_16_ID" to input.employee.departmentId,
        "DATA_17" to input.position,
        "DATA_18" to input.draft.applicationDate.toOvertimeOaDate(),
        "DATA_26" to input.counters.currentMonthHours.overtimeNumber(),
        "DATA_28" to input.counters.last90DaysHours.overtimeNumber(),
        "DATA_30" to input.counters.currentYearHours.overtimeNumber(),
        "TD_HTML_EDITOR_BPM_LIST_VIEW_DATA_13" to serializeOvertimeRow(
            date = input.overtimeDate,
            fromTime = input.fromTime,
            toTime = input.toTime,
            durationHours = input.durationHours,
            description = input.description,
        ),
        "FLOW_AUTO_NUM" to "0",
        "ATTACH_PRIV" to "1",
        "ATTACHMENT_ID_OLD" to input.draft.attachmentId,
        "ATTACHMENT_NAME_OLD" to input.draft.attachmentName,
        "TD_HTML_EDITOR_CONTENT" to "",
    )

    private companion object {
        const val FLOW_ID = "127"
        const val PROCESS_ID = "1"
        const val FLOW_PROCESS = "1"
        val RUN_ID_REGEX = Regex("[?&]RUN_ID=(\\d+)", RegexOption.IGNORE_CASE)
        val PRCS_KEY_REGEX = Regex("[?&]prcs_key_id=(\\d+)", RegexOption.IGNORE_CASE)
        val SIGNATURE_FIELDS =
            listOf("DATA_20", "DATA_41", "DATA_21", "DATA_22", "DATA_23", "DATA_24")
    }
}

private data class OvertimeOperationTime(val id: String = "", val time: String = "")

private val OVERTIME_WORK_FORM_REGEX = Regex(
    "(?:src\\s*=\\s*['\"])?([^'\"<>\\s]*work_handle\\.php\\?[^'\"<>\\s]+)",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val OVERTIME_SAVE_SUCCESS_REGEX = Regex(
    "status['\"]?\\s*[:=]\\s*['\"]update",
    RegexOption.IGNORE_CASE,
)

private fun overtimePdfHeaders(fileName: String): Headers = Headers.build {
    append(HttpHeaders.ContentType, "application/pdf")
    append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
}

private fun String.safeOvertimePdfName(): String {
    val base = substringBeforeLast('.', this)
        .replace(Regex("[\\\\/'\":*?<>|\\p{Cc}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "Overtime" }
    return "$base.pdf"
}

private fun String.overtimeCreateResultValue(name: String): String? {
    val objectText = trim().takeIf { it.startsWith("{") }
        ?: Regex("\\{.*}", RegexOption.DOT_MATCHES_ALL).find(this)?.value
    val direct = objectText?.let {
        runCatching {
            (Json { isLenient = true }.parseToJsonElement(it) as? JsonObject)
                ?.overtimeString(name)
        }.getOrNull()
    }
    if (!direct.isNullOrBlank()) return direct
    return Regex(
        "['\"]${Regex.escape(name)}['\"]\\s*:\\s*['\"]([^'\"]+)['\"]",
        RegexOption.IGNORE_CASE,
    ).find(this)?.groupValues?.get(1)?.replace("\\/", "/")?.decodeOaHtml()
}

private fun String.toOvertimeAbsoluteUrl(): String = when {
    startsWith("http://") || startsWith("https://") -> this
    startsWith("/") -> OaEndpoints.BASE_URL + this
    else -> "${OaEndpoints.BASE_URL}/$this"
}

private fun String.findOvertimeWorkFormUrl(runId: String): String {
    val candidate = OVERTIME_WORK_FORM_REGEX.find(this)?.groupValues?.get(1)
        ?.replace("\\/", "/")
        ?.decodeOaHtml()
    if (!candidate.isNullOrBlank()) return resolveOaWorkFormUrl(candidate)

    val processKeyId = Regex(
        "(?:prcs_key_id|PRCS_KEY_ID)[^0-9]{0,20}(\\d+)",
        RegexOption.IGNORE_CASE,
    ).find(this)?.groupValues?.get(1)
        ?: error("OA did not expose the editable overtime form.")
    return "${OaEndpoints.BASE_URL}/general/approve_center/list/input_form/work_handle.php" +
        "?actionType=handle&menu_flag=&run_id=$runId&prcs_key_id=$processKeyId" +
        "&flow_id=127&prcs_id=1&flow_prcs=1&AUTO_NEW=1"
}

private fun String.throwIfOvertimeSessionExpired() {
    if (isOvertimeLoginPage()) throw SessionExpiredException()
}

private fun String.isOvertimeLoginPage(): Boolean =
    contains("user not login", ignoreCase = true) ||
        contains("logincheck.php", ignoreCase = true) ||
        contains("authimg_waha.php", ignoreCase = true) ||
        contains("name=\"VERIFICATION\"", ignoreCase = true)

private fun JsonObject.overtimeString(name: String): String? =
    (this[name] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.overtimeDouble(name: String): Double =
    overtimeString(name)?.toDoubleOrNull() ?: error("OA did not return $name.")

private fun String.toOvertimeDateOrNull(): LocalDate? = runCatching {
    LocalDate.parse(trim().replace('/', '-'))
}.getOrNull()

private fun LocalDate.toOvertimeOaDate(): String = toString().replace('-', '/')

private fun overtimeCurrentDate(): LocalDate = Clock.System.now()
    .toLocalDateTime(TimeZone.currentSystemDefault())
    .date

internal fun serializeOvertimeRow(
    date: LocalDate,
    fromTime: String,
    toTime: String,
    durationHours: Double,
    description: String,
): String =
    "${date.toOvertimeOaDate()}`$fromTime`$toTime`" +
        "${durationHours.overtimeNumber()}`${description.replace('`', '\'').trim()}`"

private fun Double.overtimeNumber(): String =
    if (this % 1.0 == 0.0) toInt().toString() else toString()
