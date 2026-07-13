package com.mostafanema.wahaoa.domain.datasource

import com.mostafanema.wahaoa.domain.model.CookieSession

interface CookieSessionDataSource {
    suspend fun getSession(): CookieSession?

    suspend fun saveSession(session: CookieSession)

    suspend fun clearSession()
}
