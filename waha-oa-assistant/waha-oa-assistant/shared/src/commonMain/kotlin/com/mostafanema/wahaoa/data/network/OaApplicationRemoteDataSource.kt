package com.mostafanema.wahaoa.data.network

import com.mostafanema.wahaoa.domain.datasource.ApplicationPage
import com.mostafanema.wahaoa.data.parser.oaAttribute
import com.mostafanema.wahaoa.data.parser.parseSwapDetails
import com.mostafanema.wahaoa.data.parser.swapField
import com.mostafanema.wahaoa.data.parser.attachmentFileNames
import com.mostafanema.wahaoa.data.parser.elementTextById
import com.mostafanema.wahaoa.domain.datasource.ApplicationRemoteDataSource
import com.mostafanema.wahaoa.domain.model.ApplicationActivityPeriod
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.util.AppLog
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

internal class OaApplicationRemoteDataSource(
    private val httpClient: HttpClient,
    private val json: Json,
) : ApplicationRemoteDataSource {
    override suspend fun fetchPage(
        bucket: ApplicationBucket,
        page: Int,
        pageSize: Int,
    ): ApplicationPage {
        AppLog.debug("List", "Requesting ${bucket.displayName} page $page ($pageSize rows per page)")
        val response = requestApplicationPage(bucket, page, pageSize)
        check(response.status.isSuccess()) {
            "${bucket.displayName} list request failed with HTTP ${response.status.value}."
        }

        val raw = response.bodyAsText()
        AppLog.debug(
            "List",
            "${bucket.displayName} page $page returned HTTP ${response.status.value}, " +
                "content-type=${response.headers[HttpHeaders.ContentType]}, bytes=${raw.length}",
        )
        if (raw.isHtmlResponse()) {
            if (raw.isOaLoginPage()) throw SessionExpiredException()
            error("${bucket.displayName} returned an HTML page instead of application data.")
        }
        val root = json.parseToJsonElement(raw) as? JsonObject
            ?: error("The OA application list was not a JSON object.")
        val items = (root["rows"] as? JsonArray).orEmpty()
            .mapNotNull { it.toApplication(bucket) }

        val result = ApplicationPage(
            items = items,
            page = root.intValue("page") ?: page,
            totalPages = (root.intValue("total") ?: 1).coerceAtLeast(1),
        )
        AppLog.debug(
            "List",
            "Parsed ${result.items.size} ${bucket.displayName} rows; " +
                "page ${result.page}/${result.totalPages}",
        )
        return result
    }

    private suspend fun requestApplicationPage(
        bucket: ApplicationBucket,
        page: Int,
        pageSize: Int,
    ) = run {
        var response = submitApplicationPage(bucket, page, pageSize)
        repeat(MAX_LIST_ATTEMPTS - 1) { retry ->
            if (response.status !in TRANSIENT_LIST_STATUSES) return@run response
            val delayMillis = INITIAL_RETRY_DELAY_MILLIS * (1L shl retry)
            AppLog.debug(
                "List",
                "${bucket.displayName} page $page returned HTTP ${response.status.value}; " +
                    "retrying in ${delayMillis}ms (${retry + 2}/$MAX_LIST_ATTEMPTS)",
            )
            delay(delayMillis)
            response = submitApplicationPage(bucket, page, pageSize)
        }
        response
    }

    private suspend fun submitApplicationPage(
        bucket: ApplicationBucket,
        page: Int,
        pageSize: Int,
    ) = httpClient.submitForm(
        url = listUrl(bucket),
        formParameters = Parameters.build {
            append("_search", "false")
            append("nd", Clock.System.now().toEpochMilliseconds().toString())
            append("rows", pageSize.toString())
            append("page", page.toString())
            append("sidx", if (bucket == ApplicationBucket.TRACKING) "" else "prcs_time")
            append("sord", "desc")
        },
    ) {
        header(HttpHeaders.Accept, "application/json, text/javascript, */*; q=0.01")
        header("X-Requested-With", "XMLHttpRequest")
        header(HttpHeaders.Origin, OaEndpoints.BASE_URL)
        header(HttpHeaders.Referrer, listReferer(bucket))
    }

    override suspend fun fetchDetails(application: OaApplication): OaApplication {
        val response = httpClient.get(OaEndpoints.APPLICATION_DETAILS) {
            url {
                parameters.append("RUN_ID", application.runId)
                parameters.append("FLOW_ID", application.flowId)
                parameters.append("FLOW_VIEW", "1,2,4,3,9,10")
                parameters.append("READ_CONTENT", "")
                parameters.append("PRCS_ID", application.processId)
                parameters.append("FLOW_PRCS", application.flowProcess)
                parameters.append("PRCS_KEY_ID", application.processKeyId)
                parameters.append("archive_time", "")
                parameters.append("CHILD_RUN", "0")
                parameters.append("is_doc_attachment", "0")
            }
        }
        check(response.status.isSuccess()) {
            "Application details request failed with HTTP ${response.status.value}."
        }

        val html = response.bodyAsText()
        if (html.isOaLoginPage()) throw SessionExpiredException()
        return when (application.type) {
            ApplicationType.LEAVE -> parseLeave(application, html)
            ApplicationType.OVERTIME -> parseOvertime(application, html)
            ApplicationType.URGENT_WORK -> parseUrgentWork(application, html)
            ApplicationType.SWAP -> parseSwap(application, html)
            ApplicationType.OTHER -> application.copy(
                attachmentFileNames = html.attachmentFileNames(),
                rawDetails = html,
            )
        }
    }

    override suspend fun deleteDraft(application: OaApplication) {
        check(application.bucket == ApplicationBucket.TODO) {
            "Only applications in To do can be deleted."
        }
        val deleteParams = application.deleteDraftParameters(json)
        val response = httpClient.get(OaEndpoints.DELETE_APPLICATION_DRAFT) {
            url {
                parameters.append("RUN_ID_STR", deleteParams.runId)
                parameters.append("FLOW_ID", deleteParams.flowId)
                parameters.append("BEGIN_DEPT", deleteParams.beginDepartmentId)
                parameters.append("PRCS_ID", deleteParams.processId)
                parameters.append("FLOW_PRCS", deleteParams.flowProcess)
            }
            header(HttpHeaders.Accept, "*/*")
            header("X-Requested-With", "XMLHttpRequest")
            header(HttpHeaders.Referrer, listReferer(ApplicationBucket.TODO))
        }
        check(response.status.isSuccess()) {
            "Deleting draft ${application.runId} failed with HTTP ${response.status.value}."
        }
        val body = response.bodyAsText()
        if (body.isOaLoginPage()) throw SessionExpiredException()
        check(!body.isHtmlResponse()) {
            "OA returned an unexpected page while deleting draft ${application.runId}."
        }
        check(body.trim().isEmpty() || body.trim() == application.runId) {
            "OA did not confirm that draft ${application.runId} was deleted."
        }
    }

    private fun listUrl(bucket: ApplicationBucket): String = when (bucket) {
        ApplicationBucket.TRACKING ->
            "${OaEndpoints.TRACKING_LIST}?flow_id=$TARGET_FLOW_IDS&flow_status=1&run_name="
        ApplicationBucket.TODO ->
            "${OaEndpoints.APPLICATION_LIST}?action=list_mywork&pageType=todo&searchType=adv" +
                "&flow_id=&run_name=&leader_flow_id=&leader_prcs_flag=&flow_set=$TARGET_FLOW_IDS" +
                "&toread=&search_begin_user=&is_overdue=&op_id=&op_time="
        ApplicationBucket.HAVE_DONE ->
            "${OaEndpoints.APPLICATION_LIST}?action=list_mywork&pageType=settles&searchType=adv" +
                "&flow_id=&run_name=&flow_set=$TARGET_FLOW_IDS&toread=&search_begin_user=" +
                "&flow_status=&begin_time=&end_time=&my_operation=&op_id=&op_time="
    }

    private fun listReferer(bucket: ApplicationBucket): String = when (bucket) {
        ApplicationBucket.TODO -> "${OaEndpoints.BASE_URL}/general/approve_center/list/todo.php"
        ApplicationBucket.TRACKING ->
            "${OaEndpoints.BASE_URL}/general/approve_center/list/tracking.php?sort_id=5"
        ApplicationBucket.HAVE_DONE ->
            "${OaEndpoints.BASE_URL}/general/approve_center/list/settles.php?sort_id=5"
    }

    internal fun JsonElement.toApplication(bucket: ApplicationBucket): OaApplication? {
        val rawObject = this as? JsonObject ?: return null
        val cells = rawObject["cell"] as? JsonArray
        val operationHtml = rawObject.stringValue("opration", "operation_html")
            ?: cells?.stringAt(15)
            ?: rawObject.stringValue("run_name").orEmpty()
        val operationIds = VIEW_WORK_REGEX.find(operationHtml)?.groupValues

        fun field(vararg names: String): String? = rawObject.stringValue(*names)
        val runId = field("RUN_ID", "run_id")
            ?: operationIds?.getOrNull(1)
            ?: cells?.stringAt(0)
            ?: return null
        val flowId = field("FLOW_ID", "flow_id")
            ?: operationIds?.getOrNull(3)
            ?: cells?.stringAt(2)
            ?: return null
        val flowStatus = (field("FLOW_STATUS", "flow_status") ?: cells?.stringAt(7))?.cleanText()

        return OaApplication(
            runId = runId.cleanText(),
            processKeyId = (
                field("PRCS_KEY_ID", "prcs_key_id")
                    ?: operationIds?.getOrNull(2)
                    ?: field("id").takeIf { cells != null }
                    ?: cells?.stringAt(4)
                ).orEmpty().cleanText(),
            flowId = flowId.cleanText(),
            processId = (
                field("PRCS_ID", "prcs_id")
                    ?: operationIds?.getOrNull(4)
                ).orEmpty().cleanText().ifBlank { "1" },
            flowProcess = (
                field("FLOW_PRCS", "flow_prcs")
                    ?: operationIds?.getOrNull(5)
                ).orEmpty().cleanText().ifBlank { "1" },
            bucket = normalizeLifecycleBucket(bucket, flowStatus),
            workName = (
                field("WORK_NAME", "work_name", "RUN_NAME", "run_name")
                    ?: cells?.stringAt(6)
                ).orEmpty().cleanText(),
            flowStatus = flowStatus,
            sponsor = field("SPONSOR", "sponsor", "BEGIN_USER_NAME")
                ?: cells?.stringAt(8)?.cleanText(),
            sponsorDepartment = field("SPONSOR_DEPT", "sponsor_dept", "BEGIN_DEPT_NAME")
                ?: cells?.stringAt(9)?.cleanText(),
            workStep = field("WORK_STEP", "work_step") ?: cells?.stringAt(10)?.cleanText(),
            currentUser = (field("CURRENT_USER", "current_user", "user_name")
                ?: cells?.stringAt(12))?.let { it.oaAttribute("title") ?: it }?.cleanText()?.takeIf(String::isNotBlank),
            currentStep = (field("CURRENT_STEP", "current_step", "current_work_step")
                ?: cells?.stringAt(13))?.cleanText()?.takeIf(String::isNotBlank),
            completedTime = field("COMPLETED_TIME", "completed_time", "PRCS_TIME")
                ?: cells?.stringAt(11)?.cleanText(),
            operation = field("MY_OPERATION", "my_operation") ?: cells?.stringAt(14)?.cleanText(),
            rawMetadata = rawObject.toString(),
        )
    }

    private fun parseLeave(application: OaApplication, html: String): OaApplication {
        val start = html.formValue("DATA_5").toOaDateOrNull()
        val end = html.formValue("DATA_6").toOaDateOrNull()
        val periods = if (start != null) {
            listOf(ApplicationActivityPeriod(start, end ?: start))
        } else {
            emptyList()
        }
        return application.copy(
            employeeId = html.formValue("DATA_37").ifBlank { application.employeeId.orEmpty() }
                .ifBlank { null },
            employeeName = html.elementTextById("DATA_37_name").orEmpty().ifBlank {
                application.employeeName.orEmpty()
            }.ifBlank { null },
            applicationDate = html.formValue("DATA_15").toOaDateOrNull(),
            activityPeriods = periods,
            attachmentFileNames = html.attachmentFileNames(),
            rawDetails = html,
        )
    }

    private fun parseOvertime(application: OaApplication, html: String): OaApplication {
        val rows = html.formValue("DATA_13")
        val periods = OVERTIME_DATE_REGEX.findAll(rows).mapNotNull { match ->
            match.value.toOaDateOrNull()?.let(::ApplicationActivityPeriod)
        }.toList()
        return application.copy(
            employeeId = html.formValue("DATA_37").ifBlank { application.employeeId.orEmpty() }
                .ifBlank { null },
            employeeName = html.elementTextById("DATA_37_name").orEmpty().ifBlank {
                application.employeeName.orEmpty()
            }.ifBlank { null },
            applicationDate = html.formValue("DATA_18").toOaDateOrNull(),
            activityPeriods = periods,
            attachmentFileNames = html.attachmentFileNames(),
            rawDetails = html,
        )
    }

    internal fun parseSwap(application: OaApplication, html: String): OaApplication {
        val details = parseSwapDetails(html)
        val periods = listOfNotNull(
            details.workStart?.let { ApplicationActivityPeriod(it, details.workEnd ?: it) },
            details.restStart?.let { ApplicationActivityPeriod(it, details.restEnd ?: it) },
        )
        return application.copy(
            employeeId = html.swapField("DATA_1").ifBlank { null },
            employeeName = html.elementTextById("DATA_1_name"),
            applicationDate = html.swapField("DATA_5").toOaDateOrNull(),
            activityPeriods = periods, swapDetails = details,
            attachmentFileNames = html.attachmentFileNames(), rawDetails = html,
        )
    }

    private fun parseUrgentWork(application: OaApplication, html: String): OaApplication {
        return application.copy(
            activityPeriods = urgentWorkActivityPeriods(application, html),
            attachmentFileNames = html.attachmentFileNames(),
            rawDetails = html,
        )
    }

    private companion object {
        const val MAX_LIST_ATTEMPTS = 5
        const val INITIAL_RETRY_DELAY_MILLIS = 500L
        const val TARGET_FLOW_IDS =
            "26,27,29,30,40,41,60,91,113,114,115,126,127,128,129,130,131,132," +
                "136,133,137,165,169,175,178,"
        val VIEW_WORK_REGEX = Regex(
            "view_work\\([^,]*,\\s*['\"]?(\\d+)['\"]?,\\s*['\"]?(\\d*)['\"]?," +
                "\\s*['\"]?(\\d+)['\"]?,\\s*['\"]?(\\d*)['\"]?,\\s*['\"]?(\\d*)['\"]?",
            RegexOption.IGNORE_CASE,
        )
        val OVERTIME_DATE_REGEX = Regex("\\d{4}/\\d{1,2}/\\d{1,2}")
        val TRANSIENT_LIST_STATUSES = setOf(
            HttpStatusCode.BadGateway,
            HttpStatusCode.ServiceUnavailable,
            HttpStatusCode.GatewayTimeout,
        )
    }
}

internal fun urgentWorkActivityPeriods(
    application: OaApplication,
    html: String,
): List<ApplicationActivityPeriod> {
    val fallbackDate = application.completedTime.orEmpty().firstOaDateOrNull()
        ?: application.workName.firstOaDateOrNull()
    val fallbackYear = fallbackDate?.year
    val attachmentPeriods = URGENT_PDF_DATE_REGEX.findAll(html).mapNotNull { match ->
        val day = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
        val month = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
        val capturedYear = match.groupValues[3].toIntOrNull()
        val year = when {
            capturedYear == null -> fallbackYear
            capturedYear < 100 -> 2000 + capturedYear
            else -> capturedYear
        } ?: return@mapNotNull null
        runCatching { ApplicationActivityPeriod(LocalDate(year, month, day)) }.getOrNull()
    }.distinct().toList()

    return attachmentPeriods.ifEmpty {
        fallbackDate?.let { listOf(ApplicationActivityPeriod(it)) }.orEmpty()
    }
}

private val URGENT_PDF_DATE_REGEX = Regex(
    "(?:^|\\D)(\\d{1,2})[.\\-/](\\d{1,2})(?:[.\\-/](\\d{2,4}))?[^<>\"']{0,30}\\.pdf",
    RegexOption.IGNORE_CASE,
)

private val OA_FULL_DATE_REGEX = Regex("(\\d{4})[./-](\\d{1,2})[./-](\\d{1,2})")

private fun String.firstOaDateOrNull(): LocalDate? {
    val groups = OA_FULL_DATE_REGEX.find(this)?.groupValues ?: return null
    return runCatching {
        LocalDate.parse(
            "${groups[1]}-${groups[2].padStart(2, '0')}-${groups[3].padStart(2, '0')}",
        )
    }.getOrNull()
}

internal fun normalizeLifecycleBucket(
    sourceBucket: ApplicationBucket,
    flowStatus: String?,
): ApplicationBucket = when {
    flowStatus.isFinishedFlowStatus() -> ApplicationBucket.HAVE_DONE
    sourceBucket == ApplicationBucket.TODO -> ApplicationBucket.TODO
    else -> ApplicationBucket.TRACKING
}

private fun String?.isFinishedFlowStatus(): Boolean {
    val normalized = this?.trim()?.lowercase().orEmpty()
    return normalized == "finished" ||
        normalized == "completed" ||
        normalized == "complete"
}

internal data class DeleteDraftParameters(
    val runId: String,
    val flowId: String,
    val beginDepartmentId: String,
    val processId: String,
    val flowProcess: String,
)

internal fun OaApplication.deleteDraftParameters(json: Json): DeleteDraftParameters {
    val raw = rawMetadata?.let {
        runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull()
    }
    val cells = raw?.get("cell") as? JsonArray
    val deleteControl = cells
        ?.firstNotNullOfOrNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(DELETE_RUN_REGEX::containsMatchIn) }
        ?: rawMetadata.orEmpty()
    val captured = DELETE_RUN_REGEX.find(deleteControl)?.groupValues
    fun field(vararg names: String): String? = raw?.stringValue(*names)

    val departmentId = captured?.getOrNull(3)
        ?: field("BEGIN_DEPT", "begin_dept", "SPONSOR_DEPT_ID", "sponsor_dept_id")
        ?: error("The OA draft row does not contain its department ID. Refresh applications and try again.")

    return DeleteDraftParameters(
        runId = captured?.getOrNull(1) ?: runId,
        flowId = captured?.getOrNull(2) ?: flowId,
        beginDepartmentId = departmentId,
        processId = captured?.getOrNull(4) ?: processId,
        flowProcess = captured?.getOrNull(5) ?: flowProcess,
    )
}

private val ApplicationBucket.displayName: String
    get() = when (this) {
        ApplicationBucket.TODO -> "Todo"
        ApplicationBucket.TRACKING -> "Tracking"
        ApplicationBucket.HAVE_DONE -> "Have Done"
    }

private fun String.isHtmlResponse(): Boolean = trimStart().startsWith("<")

private fun String.isOaLoginPage(): Boolean =
    contains("<title>user not login", ignoreCase = true) ||
        contains("user not login", ignoreCase = true) ||
    contains("logincheck.php", ignoreCase = true) ||
        contains("authimg_waha.php", ignoreCase = true) ||
        contains("name=\"VERIFICATION\"", ignoreCase = true)

private fun JsonObject.intValue(name: String): Int? =
    (this[name] as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }

private fun JsonObject.stringValue(vararg names: String): String? {
    val byLowercase = entries.associate { it.key.lowercase() to it.value }
    return names.firstNotNullOfOrNull { name ->
        (byLowercase[name.lowercase()] as? JsonPrimitive)?.contentOrNull
    }
}

private fun JsonArray.stringAt(index: Int): String? =
    (getOrNull(index) as? JsonPrimitive)?.contentOrNull

private fun String.formValue(name: String): String {
    val escapedName = Regex.escape(name)
    val inputTag = Regex(
        "<input\\b[^>]*\\bname\\s*=\\s*(['\"])$escapedName\\1[^>]*>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    ).find(this)?.value
    if (inputTag != null) {
        return Regex(
            "\\bvalue\\s*=\\s*(['\"])(.*?)\\1",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ).find(inputTag)?.groupValues?.get(2).orEmpty().decodeHtml()
    }

    return Regex(
        "<textarea\\b[^>]*\\bname\\s*=\\s*(['\"])$escapedName\\1[^>]*>(.*?)</textarea>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    ).find(this)?.groupValues?.get(2).orEmpty().decodeHtml()
}

private fun String.cleanText(): String = replace(Regex("<[^>]+>"), " ")
    .decodeHtml()
    .replace(Regex("\\s+"), " ")
    .trim()

private fun String.decodeHtml(): String = this
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")

private fun String.toOaDateOrNull(): LocalDate? = runCatching {
    LocalDate.parse(trim().replace('/', '-'))
}.getOrNull()

private val DELETE_RUN_REGEX = Regex(
    "delete_run\\(\\s*['\"]?(\\d+)['\"]?\\s*,\\s*['\"]?(\\d+)['\"]?\\s*," +
        "\\s*['\"]?(\\d+)['\"]?\\s*,\\s*['\"]?(\\d+)['\"]?\\s*," +
        "\\s*['\"]?(\\d+)['\"]?\\s*\\)",
    RegexOption.IGNORE_CASE,
)
