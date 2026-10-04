package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import com.mostafanema.wahaoa.domain.repository.AuthRepository

class RestoreSharedOaSessionUseCase(
    private val sync: OaSessionSyncService,
    private val local: CookieSessionDataSource,
    private val runtimeCookies: RuntimeCookieStore,
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(username: String): Boolean {
        val session = sync.fetch(username) ?: return false
        runtimeCookies.clearRuntimeCookies()
        local.saveSession(session)
        if (auth.isSessionValid()) return true
        local.clearSession()
        runtimeCookies.clearRuntimeCookies()
        return false
    }
}
