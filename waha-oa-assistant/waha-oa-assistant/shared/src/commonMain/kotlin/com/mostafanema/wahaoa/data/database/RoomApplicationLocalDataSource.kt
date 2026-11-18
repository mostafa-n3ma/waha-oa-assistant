package com.mostafanema.wahaoa.data.database

import com.mostafanema.wahaoa.domain.datasource.ApplicationLocalDataSource
import com.mostafanema.wahaoa.data.parser.parseSwapDetails
import com.mostafanema.wahaoa.data.parser.attachmentFileNames
import com.mostafanema.wahaoa.data.parser.elementTextById
import com.mostafanema.wahaoa.domain.model.ApplicationActivityPeriod
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationDetailsState
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

internal class RoomApplicationLocalDataSource(
    private val dao: ApplicationDao,
) : ApplicationLocalDataSource {
    override fun observeAll(): Flow<List<OaApplication>> =
        dao.observeAll().map { rows -> rows.map(ApplicationWithPeriods::toDomain) }

    override suspend fun removeMalformedLegacyRows(): Int = dao.removeMalformedLegacyRows()

    override suspend fun repairMissingEmployeeNames(): Int {
        var repaired = 0
        dao.getApplicationsMissingEmployeeNames().forEach { application ->
            val employeeName = application.rawDetails
                ?.elementTextById("DATA_37_name")
                ?.takeIf(String::isNotBlank)
                ?: return@forEach
            dao.updateEmployeeName(application.runId, employeeName)
            repaired++
        }
        return repaired
    }

    override suspend fun resetUrgentDetailsMissingPeriods(): Int =
        dao.resetUrgentDetailsMissingPeriods()

    override suspend fun assignUnownedApplications(accountUsername: String): Int =
        dao.assignUnownedApplications(accountUsername)

    override suspend fun getRunIds(accountUsername: String): Set<String> =
        dao.getRunIds(accountUsername).toSet()

    override suspend fun getIncomplete(accountUsername: String): List<OaApplication> =
        dao.getIncomplete(accountUsername).map(ApplicationWithPeriods::toDomain)

    override suspend fun upsertMetadata(applications: List<OaApplication>) {
        if (applications.isEmpty()) return
        val existing = dao.getApplications(applications.map(OaApplication::runId))
            .associateBy(ApplicationEntity::runId)
        val merged = applications.map { incoming ->
            val cached = existing[incoming.runId]
            incoming.toEntity().let { metadata ->
                if (cached?.detailsState == ApplicationDetailsState.COMPLETE.name) {
                    metadata.copy(
                        employeeId = cached.employeeId,
                        employeeName = cached.employeeName,
                        applicationDate = cached.applicationDate,
                        detailsState = cached.detailsState,
                        rawDetails = cached.rawDetails,
                    )
                } else {
                    metadata.copy(detailsState = cached?.detailsState ?: metadata.detailsState)
                }
            }
        }
        dao.upsertApplications(merged)
    }

    override suspend fun upsertDetails(application: OaApplication) {
        dao.replaceDetails(
            application = application.toEntity(),
            periods = application.activityPeriods.mapIndexed { index, period ->
                ApplicationActivityPeriodEntity(
                    runId = application.runId,
                    position = index,
                    startDate = period.start.toString(),
                    endDateInclusive = period.endInclusive.toString(),
                )
            },
        )
    }

    override suspend fun markDetailsFailed(runId: String) = dao.markDetailsFailed(runId)

    override suspend fun delete(runId: String) = dao.delete(runId)

    override suspend fun reconcileRunIds(
        accountUsername: String,
        remoteRunIds: Set<String>,
    ): Int = if (remoteRunIds.isEmpty()) {
        dao.deleteForAccount(accountUsername)
    } else {
        dao.deleteMissing(accountUsername, remoteRunIds)
    }

    override suspend fun clear() {
        dao.deleteAll()
    }
}

private fun ApplicationWithPeriods.toDomain(): OaApplication = OaApplication(
    runId = application.runId,
    processKeyId = application.processKeyId,
    flowId = application.flowId,
    processId = application.processId,
    flowProcess = application.flowProcess,
    type = enumValueOrDefault(application.type, ApplicationType.OTHER),
    bucket = enumValueOrDefault(application.bucket, ApplicationBucket.HAVE_DONE),
    workName = application.workName,
    flowStatus = application.flowStatus,
    sponsor = application.sponsor,
    sourceAccountUsername = application.sourceAccountUsername,
    sponsorDepartment = application.sponsorDepartment,
    workStep = application.workStep,
    currentStep = application.currentStep,
    currentUser = application.currentUser,
    completedTime = application.completedTime,
    operation = application.operation,
    employeeId = application.employeeId,
    employeeName = application.employeeName,
    applicationDate = application.applicationDate?.toLocalDateOrNull(),
    activityPeriods = periods.sortedBy(ApplicationActivityPeriodEntity::position).map { period ->
        ApplicationActivityPeriod(
            start = LocalDate.parse(period.startDate),
            endInclusive = LocalDate.parse(period.endDateInclusive),
        )
    },
    attachmentFileNames = application.rawDetails?.attachmentFileNames().orEmpty(),
    detailsState = enumValueOrDefault(
        application.detailsState,
        ApplicationDetailsState.METADATA_ONLY,
    ),
    rawMetadata = application.rawMetadata,
    rawDetails = application.rawDetails,
    swapDetails = application.rawDetails?.takeIf { application.type == ApplicationType.SWAP.name }?.let(::parseSwapDetails),
)

private fun OaApplication.toEntity() = ApplicationEntity(
    runId = runId,
    processKeyId = processKeyId,
    flowId = flowId,
    processId = processId,
    flowProcess = flowProcess,
    type = type.name,
    bucket = bucket.name,
    workName = workName,
    flowStatus = flowStatus,
    sponsor = sponsor,
    sourceAccountUsername = sourceAccountUsername,
    sponsorDepartment = sponsorDepartment,
    workStep = workStep,
    currentStep = currentStep,
    currentUser = currentUser,
    completedTime = completedTime,
    operation = operation,
    employeeId = employeeId,
    employeeName = employeeName,
    applicationDate = applicationDate?.toString(),
    detailsState = detailsState.name,
    rawMetadata = rawMetadata,
    rawDetails = rawDetails,
)

private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: default

private fun String.toLocalDateOrNull(): LocalDate? = runCatching(LocalDate::parse).getOrNull()
