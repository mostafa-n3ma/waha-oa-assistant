package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.data.network.OaEndpoints
import com.mostafanema.wahaoa.domain.model.CaptchaImage
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.model.LoginRequest
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.request.get
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlin.io.encoding.Base64

internal class AuthRepositoryImpl(
    private val httpClient: HttpClient,
    private val cookieStorage: CookiesStorage,
) : AuthRepository {
    override suspend fun getCaptcha(): Result<CaptchaImage> = runCatching {
        val response = httpClient.get(OaEndpoints.CAPTCHA) {
            headers.append(HttpHeaders.Accept, "image/png,image/*;q=0.8,*/*;q=0.5")
        }
        check(response.status.isSuccess()) {
            "CAPTCHA request failed with HTTP ${response.status.value}."
        }

        val bytes = response.body<ByteArray>()
        check(bytes.isNotEmpty()) { "The OA server returned an empty CAPTCHA image." }
        CaptchaImage(
            bytes = bytes,
            contentType = response.headers[HttpHeaders.ContentType] ?: "image/png",
        )
    }

    override suspend fun login(request: LoginRequest): Result<CookieSession> = runCatching {
        val response = httpClient.submitForm(
            url = OaEndpoints.LOGIN,
            formParameters = Parameters.build {
                append("UNAME", request.username)
                append("PASSWORD", Base64.Default.encode(request.password.encodeToByteArray()))
                append("VERIFICATION", request.verificationCode)
                append("LANGUAGE", "en")
                append("encode_type", "1")
                append("oa_admin", "")
            },
        )
        check(response.status.isSuccess()) {
            "Login request failed with HTTP ${response.status.value}."
        }

        val responseHtml = response.bodyAsText()
        if (!responseHtml.contains("general/index.php", ignoreCase = true)) {
            throw OaAuthenticationException("The username, password, or CAPTCHA was rejected.")
        }

        val homeResponse = httpClient.get(OaEndpoints.AUTHENTICATED_HOME)
        check(homeResponse.status.isSuccess()) {
            "Authenticated OA page failed with HTTP ${homeResponse.status.value}."
        }

        val cookies = cookieStorage
            .get(Url(OaEndpoints.AUTHENTICATED_HOME))
            .associate { cookie -> cookie.name to cookie.value }
        check(cookies.isNotEmpty()) { "The OA server did not return an authenticated session." }
        CookieSession(cookies = cookies, username = request.username)
    }

    override suspend fun isSessionValid(): Boolean = runCatching {
        val response = httpClient.get(OaEndpoints.AUTHENTICATED_HOME)
        if (!response.status.isSuccess()) return@runCatching false
        val html = response.bodyAsText()
        !html.isOaLoginPage()
    }.getOrDefault(false)
}

private fun String.isOaLoginPage(): Boolean =
    contains("<title>user not login", ignoreCase = true) ||
        contains("user not login", ignoreCase = true) ||
    contains("logincheck.php", ignoreCase = true) ||
        contains("authimg_waha.php", ignoreCase = true) ||
        contains("name=\"VERIFICATION\"", ignoreCase = true)

class OaAuthenticationException(message: String) : Exception(message)
