package com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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

    private companion object {
        val SavedUsersKey = stringSetPreferencesKey("saved_users")
        val SavedDestinationsKey = stringSetPreferencesKey("saved_destinations")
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
