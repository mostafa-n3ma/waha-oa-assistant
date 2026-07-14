package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.network.OaEndpoints
import com.mostafanema.wahaoa.data.parser.decodeOaHtml
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.model.UrgentWorkDraft
import com.mostafanema.wahaoa.domain.repository.UrgentWorkRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal class UrgentWorkRepositoryImpl(
    private val httpClient: HttpClient,
    private val json: Json,
) : UrgentWorkRepository {
    override suspend fun createDraft(
        confirmation: DraftDocument,
        annex: DraftDocument,
    ): Result<UrgentWorkDraft> = runCatching {
        require(confirmation.bytes.isNotEmpty()) { "The confirmation PDF is empty." }
        require(annex.bytes.isNotEmpty()) { "The annex PDF is empty." }

        val response = httpClient.submitFormWithBinaryData(
            url = OaEndpoints.CREATE_URGENT_WORK_DRAFT,
            formData = formData {
                append(
                    "createBeforeCustomScript",
                    "work_hr_local_flow_urgent_work_confirmation_before_callBack_,",
                )
                append(
                    "ATTACHMENT_maindoc_0",
                    confirmation.bytes,
                    pdfHeaders(confirmation.fileName.safePdfFileName()),
                )
                append(
                    "ATTACHMENT_annexdoc_0",
                    annex.bytes,
                    pdfHeaders(annex.fileName.safePdfFileName()),
                )
            },
        ) {
            header(
                HttpHeaders.Referrer,
                "${OaEndpoints.BASE_URL}/general/approve_center/new/index_handle_affairs.php",
            )
        }
        check(response.status.isSuccess()) {
            "Creating the urgent-work draft failed with HTTP ${response.status.value}."
        }

        val body = response.bodyAsText()
        body.throwIfSessionExpired()
        val status = body.resultValue("status")
        check(status == null || status == "1") {
            body.resultValue("msg") ?: "OA rejected the urgent-work draft."
        }
        val gotoUrl = body.resultValue("goto_url")
            ?: error("OA did not return the urgent-work draft URL.")
        val runId = RUN_ID_REGEX.find(gotoUrl)?.groupValues?.get(1)
            ?: error("OA did not return the urgent-work draft number.")
        UrgentWorkDraft(runId)
    }

    private fun String.resultValue(name: String): String? {
        val objectText = trim().takeIf { it.startsWith("{") }
            ?: Regex("\\{.*}", RegexOption.DOT_MATCHES_ALL).find(this)?.value
        val jsonValue = objectText?.let { text ->
            runCatching {
                (json.parseToJsonElement(text) as? JsonObject)
                    ?.get(name)
                    ?.let { it as? JsonPrimitive }
                    ?.contentOrNull
            }.getOrNull()
        }
        if (!jsonValue.isNullOrBlank()) return jsonValue
        return Regex(
            "['\"]${Regex.escape(name)}['\"]\\s*:\\s*['\"]([^'\"]+)['\"]",
            RegexOption.IGNORE_CASE,
        ).find(this)?.groupValues?.get(1)?.replace("\\/", "/")?.decodeOaHtml()
    }

    private companion object {
        val RUN_ID_REGEX = Regex("[?&]RUN_ID=(\\d+)", RegexOption.IGNORE_CASE)
    }
}

private fun pdfHeaders(fileName: String): Headers = Headers.build {
    append(HttpHeaders.ContentType, "application/pdf")
    append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
}

private fun String.safePdfFileName(): String {
    val base = substringBeforeLast('.', this)
        .replace(Regex("[\\\\/'\":*?<>|\\p{Cc}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "Urgent Work" }
    return "$base.pdf"
}

private fun String.throwIfSessionExpired() {
    if (
        contains("user not login", ignoreCase = true) ||
        contains("logincheck.php", ignoreCase = true) ||
        contains("authimg_waha.php", ignoreCase = true) ||
        contains("name=\"VERIFICATION\"", ignoreCase = true)
    ) {
        throw SessionExpiredException()
    }
}
