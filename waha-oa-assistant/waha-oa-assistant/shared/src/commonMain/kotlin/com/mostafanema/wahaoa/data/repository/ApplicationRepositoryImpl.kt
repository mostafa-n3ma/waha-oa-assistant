package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.domain.datasource.ApplicationRemoteDataSource
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationDetailsState
import com.mostafanema.wahaoa.domain.model.ApplicationSyncResult
import com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import com.mostafanema.wahaoa.util.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

internal class ApplicationRepositoryImpl(
    private val localDataSource: ApplicationLocalDataSource,
    private val remoteDataSource: ApplicationRemoteDataSource,
    private val sessionDataSource: CookieSessionDataSource,
) : ApplicationRepository {
    override fun observeApplications(): Flow<List<OaApplication>> = localDataSource.observeAll()

    override suspend fun deleteDraft(application: OaApplication): Result<Unit> = runCatching {
        remoteDataSource.deleteDraft(application)
        localDataSource.delete(application.runId)
        AppLog.debug("Delete", "Deleted draft run=${application.runId}, flow=${application.flowId}")
    }

    override suspend fun syncApplications(
        onProgress: (ApplicationSyncProgress) -> Unit,
    ): Result<ApplicationSyncResult> = runCatching {
        val accountUsername = sessionDataSource.getSession()?.username
            ?: error("The active OA session does not identify its account. Sign in again.")
        localDataSource.assignUnownedApplications(accountUsername)
        val removedRows = localDataSource.removeMalformedLegacyRows()
        if (removedRows > 0) {
            AppLog.debug("Cache", "Removed $removedRows rows created with the old incorrect RUN_ID mapping")
        }
        val repairedNames = localDataSource.repairMissingEmployeeNames()
        if (repairedNames > 0) {
            AppLog.debug("Cache", "Recovered $repairedNames employee names from cached form HTML")
        }
        val cachedRunIds = localDataSource.getRunIds(accountUsername)
        AppLog.debug(
            "Sync",
            "Starting $accountUsername with ${cachedRunIds.size} cached application IDs",
        )
        val metadata = buildList {
            ApplicationBucket.entries.forEachIndexed { index, bucket ->
                onProgress(
                    ApplicationSyncProgress(
                        label = "Loading ${bucket.displayName} applications",
                        completed = index,
                        total = ApplicationBucket.entries.size,
                    ),
                )
                addAll(fetchAllPages(bucket))
            }
        }
            .preferMostAdvancedBucket()
            .map { it.copy(sourceAccountUsername = accountUsername) }
        val discoveredCount = metadata.count { it.runId !in cachedRunIds }
        AppLog.debug(
            "Sync",
            "Fetched ${metadata.size} list rows; $discoveredCount are new to this device",
        )
        onProgress(ApplicationSyncProgress("Saving application list", metadata.size, metadata.size))
        localDataSource.upsertMetadata(metadata)
        val urgentRowsReset = localDataSource.resetUrgentDetailsMissingPeriods()
        if (urgentRowsReset > 0) {
            AppLog.debug(
                "Cache",
                "Queued $urgentRowsReset urgent applications with missing dates for repair",
            )
        }
        val removedCount = localDataSource.reconcileRunIds(
            accountUsername = accountUsername,
            remoteRunIds = metadata.mapTo(mutableSetOf(), OaApplication::runId),
        )
        if (removedCount > 0) {
            AppLog.debug("Sync", "Removed $removedCount applications no longer present in OA")
        }

        val incomplete = localDataSource.getIncomplete(accountUsername)
        AppLog.debug("Sync", "${incomplete.size} applications need detail parsing")
        val limiter = Semaphore(DETAIL_REQUEST_CONCURRENCY)
        val progressMutex = Mutex()
        var completedDetails = 0
        onProgress(ApplicationSyncProgress("Loading application details", 0, incomplete.size))
        val outcomes = coroutineScope {
            incomplete.map { application ->
                async {
                    limiter.withPermit {
                        runCatching {
                            val detailed = remoteDataSource.fetchDetails(application)
                            localDataSource.upsertDetails(
                                detailed.copy(detailsState = ApplicationDetailsState.COMPLETE),
                            )
                            AppLog.debug(
                                "Details",
                                "run=${application.runId}, type=${application.type}, " +
                                    "periods=${detailed.activityPeriods.size}",
                            )
                        }.fold(
                            onSuccess = {
                                true
                            },
                            onFailure = { error ->
                                if (error is CancellationException) throw error
                                localDataSource.markDetailsFailed(application.runId)
                                AppLog.error(
                                    "Details",
                                    "Failed run=${application.runId}, type=${application.type}",
                                    error,
                                )
                                false
                            },
                        ).also {
                            progressMutex.withLock {
                                completedDetails++
                                onProgress(
                                    ApplicationSyncProgress(
                                        label = "Loading application details",
                                        completed = completedDetails,
                                        total = incomplete.size,
                                    ),
                                )
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        ApplicationSyncResult(
            discoveredCount = discoveredCount,
            enrichedCount = outcomes.count { it },
            failedDetailCount = outcomes.count { !it },
            removedCount = removedCount,
        ).also { result ->
            AppLog.debug(
                "Sync",
                "Finished: new=${result.discoveredCount}, removed=${result.removedCount}, " +
                    "enriched=${result.enrichedCount}, failed=${result.failedDetailCount}",
            )
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
    }

    private suspend fun fetchAllPages(
        bucket: ApplicationBucket,
    ): List<OaApplication> {
        val first = remoteDataSource.fetchPage(bucket, page = 1, pageSize = PAGE_SIZE)
        if (first.totalPages <= 1) return first.items

        return buildList {
            addAll(first.items)
            for (page in 2..first.totalPages) {
                addAll(remoteDataSource.fetchPage(bucket, page, PAGE_SIZE).items)
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 100
        const val DETAIL_REQUEST_CONCURRENCY = 5
    }
}

internal fun List<OaApplication>.preferMostAdvancedBucket(): List<OaApplication> =
    groupBy(OaApplication::runId).values.map { matchingRows ->
        matchingRows.maxBy { it.bucket.lifecyclePriority }
    }

private val ApplicationBucket.lifecyclePriority: Int
    get() = when (this) {
        ApplicationBucket.TODO -> 0
        ApplicationBucket.TRACKING -> 1
        ApplicationBucket.HAVE_DONE -> 2
    }

private val ApplicationBucket.displayName: String
    get() = when (this) {
        ApplicationBucket.TODO -> "Todo"
        ApplicationBucket.TRACKING -> "Tracking"
        ApplicationBucket.HAVE_DONE -> "Have Done"
    }
