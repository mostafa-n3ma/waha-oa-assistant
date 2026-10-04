package com.mostafanema.wahaoa.data.network

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.RuntimeCookieStore
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.http.Cookie
import io.ktor.http.Url
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class SessionCookiesStorage(
    private val sessionDataSource: CookieSessionDataSource,
) : CookiesStorage, RuntimeCookieStore {
    private var delegate = AcceptAllCookiesStorage()
    private val restoreMutex = Mutex()
    private var isRestored = false

    override suspend fun get(requestUrl: Url): List<Cookie> {
        restoreIfNeeded()
        return delegate.get(requestUrl)
    }

    override suspend fun addCookie(requestUrl: Url, cookie: Cookie) {
        restoreIfNeeded()
        delegate.addCookie(requestUrl, cookie)
    }

    override fun close() {
        delegate.close()
    }

    override suspend fun clearRuntimeCookies() {
        restoreMutex.withLock {
            delegate.close()
            delegate = AcceptAllCookiesStorage()
            isRestored = false
        }
    }

    private suspend fun restoreIfNeeded() {
        if (isRestored) return

        restoreMutex.withLock {
            if (isRestored) return@withLock

            sessionDataSource.getSession()?.cookies?.forEach { (name, value) ->
                delegate.addCookie(
                    requestUrl = Url(OaEndpoints.AUTHENTICATED_HOME),
                    cookie = Cookie(
                        name = name,
                        value = value,
                        domain = "oa.petroalwaha.com",
                        path = "/",
                    ),
                )
            }
            isRestored = true
        }
    }
}
