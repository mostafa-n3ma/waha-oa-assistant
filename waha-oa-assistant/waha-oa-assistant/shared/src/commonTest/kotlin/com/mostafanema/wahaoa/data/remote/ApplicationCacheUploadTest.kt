package com.mostafanema.wahaoa.data.remote

import com.mostafanema.wahaoa.domain.datasource.*
import com.mostafanema.wahaoa.domain.model.*
import com.mostafanema.wahaoa.domain.usecase.SyncCachedApplicationsUseCase
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

class ApplicationCacheUploadTest {
    private fun application(account: String?) = OaApplication(
        "216255", "27495003", "178", "1", "1", bucket = ApplicationBucket.TRACKING,
        workName = "Swap", sourceAccountUsername = account, employeeId = "608", employeeName = "Employee",
        currentStep = "Step2: Section Head", currentUser = "Reviewer", detailsState = ApplicationDetailsState.COMPLETE,
        activityPeriods = listOf(ApplicationActivityPeriod(LocalDate(2026,10,16))),
        rawDetails = "secret signature HTML", rawMetadata = "raw OA HTML",
        swapDetails = SwapApplicationDetails(LocalDate(2026,10,16), LocalDate(2026,10,16), LocalDate(2026,10,11), LocalDate(2026,10,11), 1, "Office", "Reason", "Assignment"),
    )

    @Test fun normalizedUploadContainsWorkflowAndSwapDataButNoRawHtml() {
        val row = application("account").toRemoteCache("owner")
        val encoded = Json.encodeToString(row)
        assertEquals("owner", row.ownerId)
        assertTrue(encoded.contains("Step2: Section Head"))
        assertTrue(encoded.contains("Reviewer"))
        assertTrue(encoded.contains("rest_start"))
        assertFalse(encoded.contains("secret signature"))
        assertFalse(encoded.contains("raw OA HTML"))
    }

    @Test fun manualSyncUsesLocalSnapshotAndSkipsUnownedRecords() = runTest {
        val local = object : ApplicationLocalDataSource {
            override fun observeAll() = flowOf(listOf(application("account"), application(null)))
            override suspend fun removeMalformedLegacyRows(): Int = error("Must not refresh")
            override suspend fun repairMissingEmployeeNames(): Int = error("Must not refresh")
            override suspend fun resetUrgentDetailsMissingPeriods(): Int = error("Must not refresh")
            override suspend fun assignUnownedApplications(accountUsername: String): Int = error("Must not mutate cache")
            override suspend fun getRunIds(accountUsername: String): Set<String> = error("Must not refresh")
            override suspend fun getIncomplete(accountUsername: String): List<OaApplication> = error("Must not refresh")
            override suspend fun upsertMetadata(applications: List<OaApplication>) = error("Must not mutate cache")
            override suspend fun upsertDetails(application: OaApplication) = error("Must not mutate cache")
            override suspend fun markDetailsFailed(runId: String) = error("Must not mutate cache")
            override suspend fun delete(runId: String) = error("Must not delete")
            override suspend fun reconcileRunIds(accountUsername: String, remoteRunIds: Set<String>): Int = error("Must not reconcile")
            override suspend fun clear() = error("Must not clear")
        }
        var uploaded = emptyList<OaApplication>()
        val remote = object : ApplicationCacheRemoteDataSource {
            override suspend fun uploadCachedApplications(applications: List<OaApplication>, onProgress: (Int, Int) -> Unit) {
                uploaded = applications
                onProgress(applications.size, applications.size)
            }
        }
        val result = SyncCachedApplicationsUseCase(local, remote)()
        assertEquals(1, result.uploaded)
        assertEquals(1, result.skipped)
        assertEquals("account", uploaded.single().sourceAccountUsername)
    }
}
