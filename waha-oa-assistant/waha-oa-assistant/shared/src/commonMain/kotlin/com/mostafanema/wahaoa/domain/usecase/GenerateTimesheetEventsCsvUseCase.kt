package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.data.parser.formValueByName
import com.mostafanema.wahaoa.data.parser.parseSwapDetails
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.BiometricEmployee
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.TimesheetEvent
import com.mostafanema.wahaoa.domain.model.TimesheetEventExport
import com.mostafanema.wahaoa.domain.model.TimesheetEventExportIssue
import com.mostafanema.wahaoa.domain.model.TimesheetEventType
import com.mostafanema.wahaoa.domain.repository.BiometricEmployeeRepository
import com.mostafanema.wahaoa.util.toTwoTimesheetPeriodsWindow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class GenerateTimesheetEventsCsvUseCase(
    private val biometricEmployees: BiometricEmployeeRepository,
) {
    suspend operator fun invoke(
        applications: List<OaApplication>,
        referenceDate: LocalDate = Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault()).date,
    ): TimesheetEventExport {
        val employees = biometricEmployees.getEmployees()
        val exportWindow = referenceDate.toTwoTimesheetPeriodsWindow()
        val events = mutableListOf<TimesheetEvent>()
        val issues = mutableListOf<TimesheetEventExportIssue>()

        applications
            .filter { it.bucket != ApplicationBucket.TODO }
            .sortedBy { it.runId.toLongOrNull() ?: Long.MAX_VALUE }
            .forEach { application ->
                if (application.type == ApplicationType.SWAP) {
                    // Activity periods alone lose which dates are work versus rest.
                    val swap = application.swapDetails
                        ?: parseSwapDetails(application.rawDetails.orEmpty())
                    val workStart = swap.workStart
                    val workEnd = swap.workEnd
                    val restStart = swap.restStart
                    val restEnd = swap.restEnd
                    if (workStart == null || workEnd == null || restStart == null || restEnd == null) {
                        issues += application.issue("Swap work/rest dates are missing or invalid")
                        return@forEach
                    }
                    if (workEnd < workStart || restEnd < restStart ||
                        workEnd.toEpochDays() - workStart.toEpochDays() !=
                        restEnd.toEpochDays() - restStart.toEpochDays() ||
                        (workStart <= restEnd && restStart <= workEnd)
                    ) {
                        issues += application.issue("Swap work/rest ranges are reversed, unequal, or overlapping")
                        return@forEach
                    }
                    if (!exportWindow.overlaps(workStart, workEnd) &&
                        !exportWindow.overlaps(restStart, restEnd)
                    ) return@forEach
                    val employee = employees.match(application)
                    if (employee == null) {
                        issues += application.issue("Employee could not be matched to biometric data")
                        return@forEach
                    }
                    val swappedDays = (workEnd.toEpochDays() - workStart.toEpochDays() + 1).toInt()
                    events += TimesheetEvent(
                        employeeId = employee.id,
                        employeeName = employee.name,
                        type = TimesheetEventType.SWAP,
                        startDate = workStart,
                        endDate = restStart,
                        sourceApplicationId = application.runId,
                        swappedDays = swappedDays,
                        note = if (swappedDays > 1) {
                            "${application.runId}; work dates: $workStart to $workEnd; " +
                                "rest dates: $restStart to $restEnd"
                        } else null,
                    )
                    return@forEach
                }
                if (application.activityPeriods.isEmpty()) {
                    issues += application.issue("No activity date was found")
                    return@forEach
                }
                val relevantPeriods = application.activityPeriods.filter { period ->
                    exportWindow.overlaps(period.start, period.endInclusive)
                }
                if (relevantPeriods.isEmpty()) return@forEach
                val type = application.toTimesheetEventType()
                if (type == null) {
                    issues += application.issue("Unsupported or unknown event type")
                    return@forEach
                }
                val employee = employees.match(application)
                if (employee == null) {
                    issues += application.issue("Employee could not be matched to biometric data")
                    return@forEach
                }
                relevantPeriods.forEach { period ->
                    events += TimesheetEvent(
                        employeeId = employee.id,
                        employeeName = employee.name,
                        type = type,
                        startDate = period.start,
                        endDate = period.endInclusive,
                        sourceApplicationId = application.runId,
                    )
                }
            }

        val sortedEvents = events.sortedWith(
            compareBy<TimesheetEvent> { it.startDate }
                .thenBy { it.employeeId.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy(TimesheetEvent::sourceApplicationId),
        )

        return TimesheetEventExport(
            events = sortedEvents,
            skippedApplications = issues,
            periodStart = exportWindow.start,
            periodEnd = exportWindow.endInclusive,
            csv = sortedEvents.toCsv(),
        )
    }
}

private fun OaApplication.toTimesheetEventType(): TimesheetEventType? = when (type) {
    ApplicationType.OVERTIME -> TimesheetEventType.OVERTIME
    ApplicationType.URGENT_WORK -> TimesheetEventType.URGENT_PLAN
    ApplicationType.LEAVE -> when (
        rawDetails.orEmpty().formValueByName("DATA_7").trim().lowercase()
    ) {
        "annual leave" -> TimesheetEventType.ANNUAL_LEAVE
        "sickness leave", "sick leave" -> TimesheetEventType.SICK_LEAVE
        else -> null
    }
    ApplicationType.SWAP, ApplicationType.OTHER -> null
}

private fun List<BiometricEmployee>.match(application: OaApplication): BiometricEmployee? {
    application.employeeName?.let { name ->
        matchName(name)?.let { return it }
    }
    val attachmentText = application.attachmentFileNames.joinToString(" ")
    return matchName(attachmentText)
}

internal fun List<BiometricEmployee>.matchName(candidate: String): BiometricEmployee? {
    val normalizedCandidate = candidate.normalizedName()
    if (normalizedCandidate.isBlank()) return null
    val scored = map { employee ->
        employee to employee.name.normalizedName().nameMatchScore(normalizedCandidate)
    }
    val bestScore = scored.maxOfOrNull { it.second } ?: return null
    if (bestScore < 2) return null
    val matches = scored.filter { it.second == bestScore }
    return matches.singleOrNull()?.first
}

private fun String.nameMatchScore(candidate: String): Int {
    if (candidate == this) return 100
    if (candidate.startsWith(this) || startsWith(candidate)) return 90
    val expectedTokens = split(' ').filter(String::isNotBlank)
    val candidateTokens = candidate.split(' ').filter(String::isNotBlank)
    var matchingPrefix = 0
    while (
        matchingPrefix < expectedTokens.size &&
        matchingPrefix < candidateTokens.size &&
        expectedTokens[matchingPrefix] == candidateTokens[matchingPrefix]
    ) {
        matchingPrefix++
    }
    if (matchingPrefix >= 2) return matchingPrefix * 10
    val phrase = expectedTokens.take(2).joinToString(" ")
    return if (phrase.isNotBlank() && candidate.contains(phrase)) 2 else 0
}

private fun String.normalizedName(): String = lowercase()
    .replace(Regex("[^a-z0-9]+"), " ")
    .trim()
    .replace(Regex("\\s+"), " ")

private fun OaApplication.issue(reason: String) = TimesheetEventExportIssue(runId, reason)

internal fun List<TimesheetEvent>.toCsv(): String = buildString {
    appendLine(
        "LOGID,EMPLOYE_ID,EMPLOYE_NAME,EVENT_TYPE,START_DATE,END_DATE," +
            "DURATION,SENT,APPROVED,DOWNLOADED,NOTE",
    )
    this@toCsv.forEach { event ->
        append(',')
        append(event.employeeId.csvCell())
        append(',')
        append(event.employeeName.csvCell())
        append(',')
        append(event.type.name)
        append(',')
        append(event.startDate.sheetDate())
        append(',')
        append(event.endDate.sheetDate())
        append(',')
        append(event.durationDays)
        append(",FALSE,FALSE,FALSE,")
        appendLine((event.note ?: event.sourceApplicationId).csvCell())
    }
}

private fun String.csvCell(): String {
    if (none { it == ',' || it == '"' || it == '\n' || it == '\r' }) return this
    return "\"${replace("\"", "\"\"")}\""
}

private fun LocalDate.sheetDate(): String = "${month.ordinal + 1}/$day/$year"
