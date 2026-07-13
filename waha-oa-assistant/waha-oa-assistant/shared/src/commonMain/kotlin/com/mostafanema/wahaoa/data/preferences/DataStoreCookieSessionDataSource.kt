package com.mostafanema.wahaoa.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.CookieSession
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal class DataStoreCookieSessionDataSource(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
) : CookieSessionDataSource {
    override suspend fun getSession(): CookieSession? {
        val encodedCookies = dataStore.data.first()[SESSION_COOKIES] ?: return null
        return runCatching {
            CookieSession(json.decodeFromString<Map<String, String>>(encodedCookies))
        }.getOrNull()
    }

    override suspend fun saveSession(session: CookieSession) {
        val encodedCookies = json.encodeToString(session.cookies)
        dataStore.edit { preferences ->
            preferences[SESSION_COOKIES] = encodedCookies
        }
    }

    override suspend fun clearSession() {
        dataStore.edit { preferences ->
            preferences.remove(SESSION_COOKIES)
        }
    }

    private companion object {
        val SESSION_COOKIES = stringPreferencesKey("authenticated_cookie_session")
    }
}
