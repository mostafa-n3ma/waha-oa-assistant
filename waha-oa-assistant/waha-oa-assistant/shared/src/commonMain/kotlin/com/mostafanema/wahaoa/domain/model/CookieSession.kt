package com.mostafanema.wahaoa.domain.model

class CookieSession(cookies: Map<String, String>) {
    val cookies: Map<String, String> = cookies.toMap()

    init {
        require(this.cookies.isNotEmpty()) { "A cookie session cannot be empty." }
        require(this.cookies.keys.none(String::isBlank)) { "Cookie names cannot be blank." }
    }

    override fun toString(): String =
        "CookieSession(cookieNames=${cookies.keys.sorted()})"
}
