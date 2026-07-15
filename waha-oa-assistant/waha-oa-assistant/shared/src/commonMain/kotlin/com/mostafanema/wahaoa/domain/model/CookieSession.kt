package com.mostafanema.wahaoa.domain.model

class CookieSession(
    cookies: Map<String, String>,
    username: String? = null,
) {
    val cookies: Map<String, String> = cookies.toMap()
    val username: String? = username?.trim()?.takeIf(String::isNotBlank)

    init {
        require(this.cookies.isNotEmpty()) { "A cookie session cannot be empty." }
        require(this.cookies.keys.none(String::isBlank)) { "Cookie names cannot be blank." }
    }

    override fun toString(): String =
        "CookieSession(username=$username, cookieNames=${cookies.keys.sorted()})"
}
