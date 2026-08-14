package com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences

import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

class PlannerSavedValuesStoreTest {
    @Test
    fun addedValuesArePersistedByDataStore() = runBlocking {
        val directory = Files.createTempDirectory("planner-preferences-test")
        val store = createPlannerSavedValuesStore(
            directory.resolve(PLANNER_PREFERENCES_FILE_NAME).toString(),
        )

        try {
            store.addUser("New Team")
            store.addDestination("New Yard")

            val result = withTimeout(5_000) { store.values.first() }
            assertEquals(listOf("New Team"), result.users)
            assertEquals(listOf("New Yard"), result.destinations)
        } finally {
            store.close()
        }
    }
}
