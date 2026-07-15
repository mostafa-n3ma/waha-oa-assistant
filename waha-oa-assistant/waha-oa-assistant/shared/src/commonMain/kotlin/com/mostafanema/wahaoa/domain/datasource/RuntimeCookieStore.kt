package com.mostafanema.wahaoa.domain.datasource

interface RuntimeCookieStore {
    suspend fun clearRuntimeCookies()
}
