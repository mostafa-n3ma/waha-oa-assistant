package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.datasource.ApplicationPage
import com.mostafanema.wahaoa.domain.datasource.ApplicationRemoteDataSource
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationDetailsState
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.CookieSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ApplicationRepositoryImplTest {
    @Test
    fun syncFetchesEveryPageAndOnlyEnrichesIncompleteItems() = runTest {
        val cached = application("10").copy(detailsState = ApplicationDetailsState.COMPLETE)
        val local = FakeLocalDataSource(mutableListOf(cached))
        val remote = FakeRemoteDataSource(
            pages = mapOf(
                1 to listOf(application("12"), application("11")),
                2 to listOf(application("10"), application("9")),
                3 to listOf(application("8")),
            ),
        )
        val repository = ApplicationRepositoryImpl(local, remote, FakeCookieSessionDataSource())

        val result = repository.syncApplications().getOrThrow()

        assertEquals(4, result.discoveredCount)
        assertEquals(listOf(1, 2, 3), remote.requestedPages.distinct())
        assertEquals(setOf("8", "9", "11", "12"), remote.requestedDetails.toSet())
        assertEquals(0, result.removedCount)
    }

    @Test
    fun syncRemovesCachedApplicationsMissingFromOa() = runTest {
        val local = FakeLocalDataSource(
            mutableListOf(
                application("10").copy(detailsState = ApplicationDetailsState.COMPLETE),
                application("deleted").copy(detailsState = ApplicationDetailsState.COMPLETE),
            ),
        )
        val remote = FakeRemoteDataSource(pages = mapOf(1 to listOf(application("10"))))

        val result = ApplicationRepositoryImpl(
            local,
            remote,
            FakeCookieSessionDataSource(),
        ).syncApplications().getOrThrow()

        assertEquals(1, result.removedCount)
        assertEquals(setOf("10"), local.getRunIds("test.account"))
    }

    @Test
    fun completedRowWinsWhenOaAlsoReturnsTheRunInAnEarlierBucket() {
        val run = application("165001").copy(flowId = "165")

        val selected = listOf(
            run.copy(bucket = ApplicationBucket.TRACKING),
            run.copy(bucket = ApplicationBucket.HAVE_DONE),
            run.copy(bucket = ApplicationBucket.TODO),
        ).preferMostAdvancedBucket().single()

        assertEquals(ApplicationBucket.HAVE_DONE, selected.bucket)
    }

    @Test
    fun trackingCurrentWorkflowSurvivesDuplicateHistoricalEntry() {
        val run = application("216234").copy(bucket = ApplicationBucket.TRACKING)
        val selected = listOf(
            run.copy(currentStep = "Step3: Reviewed by HR Department", currentUser = "HR reviewer"),
            run.copy(workStep = "Step1: Prepared by"),
        ).preferMostAdvancedBucket().single()
        assertEquals("Step3: Reviewed by HR Department", selected.currentStep)
        assertEquals("HR reviewer", selected.currentUser)
    }

    @Test
    fun syncKeepsApplicationsCachedByAnotherAccount() = runTest {
        val teammate = application("teammate-run").copy(
            sourceAccountUsername = "team.account",
            detailsState = ApplicationDetailsState.COMPLETE,
        )
        val staleCurrent = application("stale-current").copy(
            sourceAccountUsername = "test.account",
            detailsState = ApplicationDetailsState.COMPLETE,
        )
        val local = FakeLocalDataSource(mutableListOf(teammate, staleCurrent))
        val remote = FakeRemoteDataSource(pages = mapOf(1 to listOf(application("current-run"))))

        ApplicationRepositoryImpl(
            local,
            remote,
            FakeCookieSessionDataSource(),
        ).syncApplications().getOrThrow()

        assertEquals(setOf("teammate-run", "current-run"), local.allRunIds())
    }

    @Test
    fun cancelledSyncDoesNotMarkApplicationDetailsAsFailed() = runTest {
        val local = FakeLocalDataSource(mutableListOf())
        val remote = FakeRemoteDataSource(
            pages = mapOf(1 to listOf(application("cancelled-run"))),
            blockDetails = true,
        )
        val repository = ApplicationRepositoryImpl(local, remote, FakeCookieSessionDataSource())

        val sync = async { repository.syncApplications() }
        runCurrent()
        assertTrue(remote.detailStarted)

        sync.cancelAndJoin()

        assertEquals(emptyList(), local.failedDetails)
    }

    private fun application(runId: String) = OaApplication(
        runId = runId,
        processKeyId = runId,
        flowId = "127",
        processId = "1",
        flowProcess = "1",
        bucket = ApplicationBucket.HAVE_DONE,
        workName = "Overtime $runId",
    )

    private class FakeLocalDataSource(
        private val cache: MutableList<OaApplication>,
    ) : ApplicationLocalDataSource {
        val failedDetails = mutableListOf<String>()

        override fun observeAll(): Flow<List<OaApplication>> = flowOf(cache)
        override suspend fun removeMalformedLegacyRows(): Int = 0
        override suspend fun repairMissingEmployeeNames(): Int = 0
        override suspend fun resetUrgentDetailsMissingPeriods(): Int = 0
        override suspend fun assignUnownedApplications(accountUsername: String): Int {
            var assigned = 0
            cache.indices.forEach { index ->
                if (cache[index].sourceAccountUsername == null) {
                    cache[index] = cache[index].copy(sourceAccountUsername = accountUsername)
                    assigned++
                }
            }
            return assigned
        }
        override suspend fun getRunIds(accountUsername: String): Set<String> =
            cache.filter { it.sourceAccountUsername == accountUsername }
                .mapTo(mutableSetOf(), OaApplication::runId)
        override suspend fun getIncomplete(accountUsername: String): List<OaApplication> =
            cache.filter {
                it.sourceAccountUsername == accountUsername &&
                    it.detailsState != ApplicationDetailsState.COMPLETE
            }

        override suspend fun upsertMetadata(applications: List<OaApplication>) {
            applications.forEach { incoming ->
                val index = cache.indexOfFirst { it.runId == incoming.runId }
                if (index < 0) {
                    cache += incoming
                } else {
                    val existing = cache[index]
                    cache[index] = if (existing.detailsState == ApplicationDetailsState.COMPLETE) {
                        existing.copy(
                            bucket = incoming.bucket,
                            sourceAccountUsername = incoming.sourceAccountUsername,
                        )
                    } else {
                        incoming
                    }
                }
            }
        }

        override suspend fun upsertDetails(application: OaApplication) {
            val index = cache.indexOfFirst { it.runId == application.runId }
            cache[index] = application
        }

        override suspend fun markDetailsFailed(runId: String) {
            failedDetails += runId
        }
        override suspend fun delete(runId: String) {
            cache.removeAll { it.runId == runId }
        }

        override suspend fun reconcileRunIds(
            accountUsername: String,
            remoteRunIds: Set<String>,
        ): Int {
            val previousSize = cache.size
            cache.removeAll {
                it.sourceAccountUsername == accountUsername && it.runId !in remoteRunIds
            }
            return previousSize - cache.size
        }

        override suspend fun clear() {
            cache.clear()
        }

        fun allRunIds(): Set<String> = cache.mapTo(mutableSetOf(), OaApplication::runId)
    }

    private class FakeCookieSessionDataSource : CookieSessionDataSource {
        override suspend fun getSession(): CookieSession = CookieSession(
            cookies = mapOf("PHPSESSID" to "test"),
            username = "test.account",
        )

        override suspend fun saveSession(session: CookieSession) = Unit
        override suspend fun clearSession() = Unit
    }

    private class FakeRemoteDataSource(
        private val pages: Map<Int, List<OaApplication>>,
        private val blockDetails: Boolean = false,
    ) : ApplicationRemoteDataSource {
        val requestedPages = mutableListOf<Int>()
        val requestedDetails = mutableListOf<String>()
        var detailStarted = false

        override suspend fun fetchPage(
            bucket: ApplicationBucket,
            page: Int,
            pageSize: Int,
        ): ApplicationPage {
            requestedPages += page
            return ApplicationPage(pages[page].orEmpty(), page, pages.size)
        }

        override suspend fun fetchDetails(application: OaApplication): OaApplication {
            requestedDetails += application.runId
            detailStarted = true
            if (blockDetails) awaitCancellation()
            return application.copy(detailsState = ApplicationDetailsState.COMPLETE)
        }

        override suspend fun deleteDraft(application: OaApplication) = Unit
    }
}
