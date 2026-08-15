package com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

const val PLANNER_PREFERENCES_FILE_NAME = "waha_duties_planner.preferences_pb"

data class PlannerSavedValues(
    val users: List<String>,
    val destinations: List<String>,
)

class PlannerSavedValuesStore internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val scope: CoroutineScope,
) {
    val values: Flow<PlannerSavedValues> = dataStore.data.map { preferences ->
        PlannerSavedValues(
            users = preferences[SavedUsersKey].orEmpty().sorted(),
            destinations = preferences[SavedDestinationsKey].orEmpty().sorted(),
        )
    }

    suspend fun addUser(value: String) {
        addValue(SavedUsersKey, value)
    }

    suspend fun addDestination(value: String) {
        addValue(SavedDestinationsKey, value)
    }

    suspend fun ensureDefaults(users: Collection<String>, destinations: Collection<String>) {
        dataStore.edit { preferences ->
            if (preferences[DefaultsInitializedKey] == true) return@edit
            preferences[SavedUsersKey] = preferences[SavedUsersKey].orEmpty() + users.cleanValues()
            preferences[SavedDestinationsKey] =
                preferences[SavedDestinationsKey].orEmpty() + destinations.cleanValues()
            preferences[DefaultsInitializedKey] = true
        }
    }

    suspend fun replaceAll(users: Collection<String>, destinations: Collection<String>) {
        dataStore.edit { preferences ->
            preferences[SavedUsersKey] = users.cleanValues()
            preferences[SavedDestinationsKey] = destinations.cleanValues()
            preferences[DefaultsInitializedKey] = true
        }
    }

    suspend fun updateUser(previousValue: String, newValue: String) {
        updateValue(SavedUsersKey, previousValue, newValue)
    }

    suspend fun updateDestination(previousValue: String, newValue: String) {
        updateValue(SavedDestinationsKey, previousValue, newValue)
    }

    suspend fun deleteUser(value: String) {
        deleteValue(SavedUsersKey, value)
    }

    suspend fun deleteDestination(value: String) {
        deleteValue(SavedDestinationsKey, value)
    }

    fun close() {
        scope.cancel()
    }

    private suspend fun addValue(key: Preferences.Key<Set<String>>, value: String) {
        val cleanValue = value.trim()
        if (cleanValue.isEmpty()) return
        dataStore.edit { preferences ->
            preferences[key] = preferences[key].orEmpty() + cleanValue
        }
    }

    private suspend fun updateValue(
        key: Preferences.Key<Set<String>>,
        previousValue: String,
        newValue: String,
    ) {
        val cleanPrevious = previousValue.trim()
        val cleanNew = newValue.trim()
        require(cleanNew.isNotEmpty()) { "The value cannot be empty." }
        dataStore.edit { preferences ->
            preferences[key] = (preferences[key].orEmpty() - cleanPrevious) + cleanNew
        }
    }

    private suspend fun deleteValue(key: Preferences.Key<Set<String>>, value: String) {
        dataStore.edit { preferences ->
            preferences[key] = preferences[key].orEmpty() - value.trim()
        }
    }

    private fun Collection<String>.cleanValues(): Set<String> =
        map(String::trim).filter(String::isNotEmpty).toSet()

    private companion object {
        val SavedUsersKey = stringSetPreferencesKey("saved_users")
        val SavedDestinationsKey = stringSetPreferencesKey("saved_destinations")
        val DefaultsInitializedKey = booleanPreferencesKey("defaults_initialized")
    }
}

fun createPlannerSavedValuesStore(filePath: String): PlannerSavedValuesStore {
    val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    return PlannerSavedValuesStore(
        PreferenceDataStoreFactory.createWithPath(
            scope = scope,
            produceFile = { filePath.toPath() },
        ),
        scope = scope,
    )
}
