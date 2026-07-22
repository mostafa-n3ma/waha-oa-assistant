package com.mostafanema.wahatimesheet.delivery

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.Base64

data class WahaGatewayStatus(
    val status: String,
    val accountName: String?,
    val accountId: String?,
)

data class WahaSendReceipt(
    val messageId: String?,
    val responseBody: String,
)

data class WahaAcknowledgement(
    val ack: Int,
    val name: String,
)

fun interface WahaApiKeyProvider {
    fun get(): String
}

class MacOsKeychainWahaApiKeyProvider(
    private val service: String = "com.mostafanema.wahatimesheet.waha-api-key",
    private val account: String = "local",
) : WahaApiKeyProvider {
    override fun get(): String {
        require(System.getProperty("os.name").contains("mac", ignoreCase = true)) {
            "The configured WAHA API key is stored in the macOS Keychain."
        }
        val process = ProcessBuilder(
            "/usr/bin/security",
            "find-generic-password",
            "-a",
            account,
            "-s",
            service,
            "-w",
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val exitCode = process.waitFor()
        require(exitCode == 0 && output.isNotBlank()) {
            "WAHA API key was not found in the macOS Keychain. Run the local WAHA setup first."
        }
        return output
    }
}

data class WahaHttpResponse(val statusCode: Int, val body: String)

fun interface WahaHttpTransport {
    fun request(method: String, path: String, apiKey: String, body: String?): WahaHttpResponse
}

class UrlConnectionWahaHttpTransport(
    baseUrl: String = "http://127.0.0.1:3000",
) : WahaHttpTransport {
    private val baseUri = URI.create(baseUrl.trimEnd('/'))

    override fun request(method: String, path: String, apiKey: String, body: String?): WahaHttpResponse {
        require(method == "GET" || method == "POST") { "Unsupported WAHA request method: $method" }
        val connection = baseUri.resolve(path).toURL().openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = method
            connection.connectTimeout = Duration.ofSeconds(5).toMillis().toInt()
            connection.readTimeout = Duration.ofSeconds(90).toMillis().toInt()
            connection.setRequestProperty("X-Api-Key", apiKey)
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Connection", "close")
            if (method == "POST") {
                val bytes = body.orEmpty().toByteArray(StandardCharsets.UTF_8)
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            WahaHttpResponse(statusCode, responseBody)
        } finally {
            connection.disconnect()
        }
    }
}

class WahaGatewayClient(
    private val apiKeyProvider: WahaApiKeyProvider = MacOsKeychainWahaApiKeyProvider(),
    private val transport: WahaHttpTransport = UrlConnectionWahaHttpTransport(),
    private val sessionName: String = "default",
) {
    private val apiKey: String by lazy(apiKeyProvider::get)

    fun sessionStatus(): WahaGatewayStatus {
        val response = transport.request("GET", "/api/sessions/$sessionName", apiKey, null)
        requireSuccess(response, "check the WhatsApp connection")
        return WahaGatewayStatus(
            status = response.body.jsonString("status") ?: "UNKNOWN",
            accountName = response.body.jsonString("pushName"),
            accountId = response.body.jsonString("id")?.substringBefore('@'),
        )
    }

    fun sendImage(phoneNumber: String, imageFile: File, caption: String): WahaSendReceipt {
        val phone = phoneNumber.filter(Char::isDigit)
        require(phone.length in 7..15 && !phone.startsWith('0')) {
            "WhatsApp number must use international format with country code."
        }
        require(imageFile.isFile) { "Image is missing: ${imageFile.absolutePath}" }
        require(imageFile.extension.equals("jpg", true) || imageFile.extension.equals("jpeg", true)) {
            "WAHA image delivery requires a JPG or JPEG file."
        }

        val encodedImage = Base64.getEncoder().encodeToString(Files.readAllBytes(imageFile.toPath()))
        val body = buildString {
            append("{\"session\":\"").append(sessionName.jsonEscaped()).append("\",")
            append("\"chatId\":\"").append(phone).append("@c.us\",")
            append("\"file\":{")
            append("\"mimetype\":\"image/jpeg\",")
            append("\"filename\":\"").append(imageFile.name.jsonEscaped()).append("\",")
            append("\"data\":\"").append(encodedImage).append("\"},")
            append("\"caption\":\"").append(caption.jsonEscaped()).append("\"}")
        }
        val response = transport.request("POST", "/api/sendImage", apiKey, body)
        requireSuccess(response, "send the image")
        return WahaSendReceipt(
            messageId = response.body.jsonString("id"),
            responseBody = response.body,
        )
    }

    fun awaitAcknowledgement(messageId: String?, timeoutSeconds: Long = 10): WahaAcknowledgement? {
        if (messageId.isNullOrBlank()) return null
        val encodedMessageId = URLEncoder.encode(messageId, StandardCharsets.UTF_8).replace("+", "%20")
        val deadline = System.nanoTime() + Duration.ofSeconds(timeoutSeconds).toNanos()
        while (System.nanoTime() < deadline) {
            val response = runCatching {
                transport.request(
                    "GET",
                    "/api/$sessionName/chats/all/messages/$encodedMessageId",
                    apiKey,
                    null,
                )
            }.getOrNull()
            if (response != null && response.statusCode in 200..299) {
                val ack = response.body.jsonInt("ack")
                val ackName = response.body.jsonString("ackName")
                if (ack != null && ack < 0) error("WhatsApp reported an acknowledgement error for message $messageId.")
                if (ack != null && ack >= 1) {
                    return WahaAcknowledgement(ack, ackName ?: ackNameFor(ack))
                }
            }
            Thread.sleep(500)
        }
        return null
    }

    private fun requireSuccess(response: WahaHttpResponse, action: String) {
        if (response.statusCode !in 200..299) {
            val details = response.body.replace(Regex("\\s+"), " ").take(500)
            error("WAHA could not $action (HTTP ${response.statusCode})${if (details.isBlank()) "." else ": $details"}")
        }
    }

    private fun String.jsonString(field: String): String? =
        Regex("\\\"${Regex.escape(field)}\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"")
            .find(this)
            ?.groupValues
            ?.get(1)
            ?.jsonUnescaped()

    private fun String.jsonInt(field: String): Int? =
        Regex("\\\"${Regex.escape(field)}\\\"\\s*:\\s*(-?\\d+)")
            .find(this)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()

    private fun ackNameFor(ack: Int): String = when (ack) {
        1 -> "SERVER"
        2 -> "DEVICE"
        3 -> "READ"
        4 -> "PLAYED"
        else -> "PENDING"
    }

    private fun String.jsonUnescaped(): String =
        replace("\\\\\"", "\"")
            .replace("\\\\\\\\", "\\")
            .replace("\\\\n", "\n")
            .replace("\\\\r", "\r")
            .replace("\\\\t", "\t")

    private fun String.jsonEscaped(): String = buildString(length) {
        this@jsonEscaped.forEach { character ->
            when (character) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (character.code < 0x20) {
                    append("\\u").append(character.code.toString(16).padStart(4, '0'))
                } else {
                    append(character)
                }
            }
        }
    }
}
