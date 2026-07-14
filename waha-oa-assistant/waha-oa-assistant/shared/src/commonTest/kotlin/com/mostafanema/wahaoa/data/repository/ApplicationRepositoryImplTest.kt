package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.domain.datasource.ApplicationPage
import com.mostafanema.wahaoa.domain.datasource.ApplicationRemoteDataSource
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationDetailsState
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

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
        val repository = ApplicationRepositoryImpl(local, remote)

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

        val result = ApplicationRepositoryImpl(local, remote).syncApplications().getOrThrow()

        assertEquals(1, result.removedCount)
        assertEquals(setOf("10"), local.getRunIds())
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
        override fun observeAll(): Flow<List<OaApplication>> = flowOf(cache)
        override suspend fun removeMalformedLegacyRows(): Int = 0
        override suspend fun repairMissingEmployeeNames(): Int = 0
        override suspend fun getRunIds(): Set<String> = cache.mapTo(mutableSetOf(), OaApplication::runId)
        override suspend fun getIncomplete(): List<OaApplication> =
            cache.filter { it.detailsState != ApplicationDetailsState.COMPLETE }

        override suspend fun upsertMetadata(applications: List<OaApplication>) {
            applications.forEach { incoming ->
                val index = cache.indexOfFirst { it.runId == incoming.runId }
                if (index < 0) cache += incoming
            }
        }

        override suspend fun upsertDetails(application: OaApplication) {
            val index = cache.indexOfFirst { it.runId == application.runId }
            cache[index] = application
        }

        override suspend fun markDetailsFailed(runId: String) = Unit
        override suspend fun delete(runId: String) {
            cache.removeAll { it.runId == runId }
        }

        override suspend fun reconcileRunIds(remoteRunIds: Set<String>): Int {
            val previousSize = cache.size
            cache.removeAll { it.runId !in remoteRunIds }
            return previousSize - cache.size
        }
    }

    private class FakeRemoteDataSource(
        private val pages: Map<Int, List<OaApplication>>,
    ) : ApplicationRemoteDataSource {
        val requestedPages = mutableListOf<Int>()
        val requestedDetails = mutableListOf<String>()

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
            return application.copy(detailsState = ApplicationDetailsState.COMPLETE)
        }

        override suspend fun deleteDraft(application: OaApplication) = Unit
    }
}
