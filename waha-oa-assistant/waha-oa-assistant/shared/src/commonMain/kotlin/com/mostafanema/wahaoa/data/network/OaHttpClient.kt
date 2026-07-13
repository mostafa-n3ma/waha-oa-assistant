package com.mostafanema.wahaoa.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal fun createOaHttpClient(
    engine: HttpClientEngine,
    cookieStorage: CookiesStorage,
    json: Json,
): HttpClient = HttpClient(engine) {
    expectSuccess = false
    followRedirects = true

    install(HttpCookies) {
        storage = cookieStorage
    }
    install(ContentNegotiation) {
        json(json)
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 30_000
        connectTimeoutMillis = 20_000
        socketTimeoutMillis = 30_000
    }
}
