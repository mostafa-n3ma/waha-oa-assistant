package com.mostafanema.wahaoa.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mostafanema.wahaoa.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import okio.Path.Companion.toPath
import java.nio.file.Files
import kotlin.test.*

class EmployeeBalancePreferencesTest {
    @Test fun individualSuccessIsSavedWithoutBatchOrCompletionStamp() = runBlocking {
        val directory = Files.createTempDirectory("balance-individual-test")
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { directory.resolve("test.preferences_pb").toString().toPath() })
        try {
            val prefs = EmployeeBalancePreferences(store, Json)
            val account = BalanceCacheScope("owner1", "oa1")
            val balance = EmployeeBalanceCache("1", "leave", buildJsonObject { put("remaining_days", 28) }, "2026-10-12T12:00:00Z")
            prefs.successful(account, balance)
            assertNull(prefs.pending(account))
            assertNull(prefs.lastComplete(account))
            assertEquals(balance, Json.decodeFromString<EmployeeBalanceCache>(store.data.first()[stringPreferencesKey("employee_balance_owner1_oa1_1_leave")]!!))
        } finally { job.cancelAndJoin(); directory.toFile().deleteRecursively() }
    }

    @Test fun checkpointsSurviveReopeningAndAreIsolatedByAccounts() = runBlocking {
        val directory = Files.createTempDirectory("balance-checkpoint-test")
        val file = directory.resolve("test.preferences_pb").toString()
        val account = BalanceCacheScope("owner1", "oa1")
        val keys = setOf("1:leave", "1:overtime")
        var job = SupervisorJob()
        var store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { file.toPath() })
        try {
            var prefs = EmployeeBalancePreferences(store, Json)
            assertTrue(prefs.begin(account, keys, false).completedKeys.isEmpty())
            prefs.reserve(account, "2026-10-12T12:01:00Z")
            prefs.successful(account, EmployeeBalanceCache("1", "leave", buildJsonObject { put("remaining_days", 28) }, "2026-10-12T12:00:00Z"))
            job.cancelAndJoin()
            job = SupervisorJob()
            store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { file.toPath() })
            prefs = EmployeeBalancePreferences(store, Json)
            val restored = prefs.begin(account, keys, false)
            assertEquals(setOf("1:leave"), restored.completedKeys)
            assertEquals("2026-10-12T12:01:00Z", restored.nextRequestAt)
            assertNull(prefs.pending(BalanceCacheScope("owner2", "oa1")))
            assertNull(prefs.pending(BalanceCacheScope("owner1", "oa2")))
            assertNull(prefs.lastComplete(account))
            assertTrue(prefs.begin(account, keys, true).completedKeys.isEmpty())
            assertEquals("2026-10-12T12:01:00Z", prefs.pending(account)!!.nextRequestAt)
            prefs.complete(account, "2026-10-12T12:02:00Z")
            assertNull(prefs.pending(account))
            assertEquals("2026-10-12T12:02:00Z", prefs.lastComplete(account))
            assertTrue(prefs.begin(account, keys, false).completedKeys.isEmpty(), "A new full batch must not skip last batch's values")
        } finally { job.cancelAndJoin(); directory.toFile().deleteRecursively() }
    }
    @Test fun previousVersionPartialValuesBecomeCheckpoints() = runBlocking {
        val directory = Files.createTempDirectory("balance-legacy-test")
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { directory.resolve("test.preferences_pb").toString().toPath() })
        try {
            store.edit { values -> values[stringPreferencesKey("employee_balance_owner1_oa1_1_leave")] = Json.encodeToString(EmployeeBalanceCache("1", "leave", buildJsonObject {}, "2026-10-12T12:00:00Z")) }
            store.edit { values -> values[stringPreferencesKey("employee_balance_owner1_oa1_extra_2_overtime")] = Json.encodeToString(EmployeeBalanceCache("2", "overtime", buildJsonObject {}, "2026-10-12T12:00:00Z")) }
            val prefs = EmployeeBalancePreferences(store, Json)
            assertEquals(setOf("1:leave"), prefs.begin(BalanceCacheScope("owner1", "oa1"), setOf("1:leave", "1:overtime", "2:overtime"), false).completedKeys)
        } finally { job.cancelAndJoin(); directory.toFile().deleteRecursively() }
    }
}
