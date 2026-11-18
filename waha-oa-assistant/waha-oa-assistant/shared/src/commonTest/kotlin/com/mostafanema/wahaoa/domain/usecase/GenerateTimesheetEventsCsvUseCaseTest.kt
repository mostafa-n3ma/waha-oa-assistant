package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.ApplicationActivityPeriod
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.BiometricEmployee
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.SwapApplicationDetails
import com.mostafanema.wahaoa.domain.model.TimesheetEventType
import com.mostafanema.wahaoa.domain.repository.BiometricEmployeeRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GenerateTimesheetEventsCsvUseCaseTest {
    private val employees = listOf(
        BiometricEmployee("1081", "Takeed Khier Allah O"),
        BiometricEmployee("1488", "Hassan Hasson Hasan"),
    )
    private val useCase = GenerateTimesheetEventsCsvUseCase(
        object : BiometricEmployeeRepository {
            override suspend fun getEmployees(): List<BiometricEmployee> = employees
        },
    )

    @Test
    fun exportsAnnualLeaveUsingTruncatedBiometricName() = runTest {
        val export = useCase(
            listOf(
                application(
                    runId = "205001",
                    type = ApplicationType.LEAVE,
                    employeeName = "Takeed Khier Allah Obaid",
                    rawDetails = "<input name=\"DATA_7\" value=\"Annual Leave\">",
                    date = LocalDate(2026, 6, 8),
                    endDate = LocalDate(2026, 6, 11),
                ),
            ),
            referenceDate = LocalDate(2026, 7, 18),
        )

        assertEquals(1, export.events.size)
        assertEquals("1081", export.events.single().employeeId)
        assertEquals(TimesheetEventType.ANNUAL_LEAVE, export.events.single().type)
        assertEquals(4, export.events.single().durationDays)
        assertTrue(
            export.csv.contains(
                ",1081,Takeed Khier Allah O,ANNUAL_LEAVE,6/8/2026,6/11/2026," +
                    "4,FALSE,FALSE,FALSE,205001",
            ),
        )
        assertTrue(
            export.csv.startsWith(
                "LOGID,EMPLOYE_ID,EMPLOYE_NAME,EVENT_TYPE,START_DATE,END_DATE," +
                    "DURATION,SENT,APPROVED,DOWNLOADED,NOTE",
            ),
        )
    }

    @Test
    fun urgentEmployeeCanBeRecoveredFromAttachmentFileName() = runTest {
        val export = useCase(
            listOf(
                application(
                    runId = "205002",
                    type = ApplicationType.URGENT_WORK,
                    employeeName = null,
                    rawDetails = "",
                    date = LocalDate(2026, 6, 21),
                    attachmentFileNames = listOf("Hassan Hasson Urgent Confirmation 21.6.pdf"),
                ),
            ),
            referenceDate = LocalDate(2026, 7, 18),
        )

        assertEquals("1488", export.events.single().employeeId)
        assertEquals(TimesheetEventType.URGENT_PLAN, export.events.single().type)
    }

    @Test
    fun todoDraftsAreNotExported() = runTest {
        val draft = application(
            runId = "205003",
            type = ApplicationType.OVERTIME,
            employeeName = "Takeed Khier Allah Obaid",
            rawDetails = "",
            date = LocalDate(2026, 6, 20),
        ).copy(bucket = ApplicationBucket.TODO)

        assertTrue(
            useCase(listOf(draft), referenceDate = LocalDate(2026, 7, 18)).events.isEmpty(),
        )
    }

    @Test
    fun exportsOnlyEventsOverlappingCurrentAndPreviousPeriods() = runTest {
        val oldEvent = application(
            runId = "204000",
            type = ApplicationType.OVERTIME,
            employeeName = "Takeed Khier Allah Obaid",
            rawDetails = "",
            date = LocalDate(2026, 5, 25),
        )
        val previousPeriodEvent = application(
            runId = "205000",
            type = ApplicationType.OVERTIME,
            employeeName = "Takeed Khier Allah Obaid",
            rawDetails = "",
            date = LocalDate(2026, 5, 26),
        )
        val crossingLeave = application(
            runId = "205100",
            type = ApplicationType.LEAVE,
            employeeName = "Takeed Khier Allah Obaid",
            rawDetails = "<input name=\"DATA_7\" value=\"Annual Leave\">",
            date = LocalDate(2026, 6, 24),
            endDate = LocalDate(2026, 6, 28),
        )
        val nextPeriodEvent = application(
            runId = "206000",
            type = ApplicationType.OVERTIME,
            employeeName = "Takeed Khier Allah Obaid",
            rawDetails = "",
            date = LocalDate(2026, 7, 26),
        )

        val export = useCase(
            listOf(oldEvent, previousPeriodEvent, crossingLeave, nextPeriodEvent),
            referenceDate = LocalDate(2026, 7, 18),
        )

        assertEquals(listOf("205000", "205100"), export.events.map { it.sourceApplicationId })
        assertEquals(LocalDate(2026, 5, 26), export.periodStart)
        assertEquals(LocalDate(2026, 7, 25), export.periodEnd)
    }

    @Test
    fun exportsSingleSwapWithWorkAsStartAndRestAsEnd() = runTest {
        val export = useCase(listOf(swap()), referenceDate = LocalDate(2026, 10, 24))

        assertTrue(export.skippedApplications.isEmpty())
        val event = export.events.single()
        assertEquals(TimesheetEventType.SWAP, event.type)
        assertEquals(LocalDate(2026, 10, 16), event.startDate)
        assertEquals(LocalDate(2026, 10, 19), event.endDate)
        assertEquals(1, event.durationDays)
        assertEquals(2, export.csv.trim().lines().size)
        assertTrue(export.csv.contains(",1081,Takeed Khier Allah O,SWAP,10/16/2026,10/19/2026,1,FALSE,FALSE,FALSE,300001"))
    }

    @Test
    fun exportsMultiDaySwapWithRestBeforeWork() = runTest {
        val app = swap().copy(swapDetails = swap().swapDetails!!.copy(
            workEnd = LocalDate(2026, 10, 17),
            restStart = LocalDate(2026, 10, 12), restEnd = LocalDate(2026, 10, 13),
            swappedDays = 2,
        ))
        val export = useCase(listOf(app), referenceDate = LocalDate(2026, 10, 24))
        assertTrue(export.skippedApplications.isEmpty())
        val event = export.events.single()
        assertEquals(TimesheetEventType.SWAP, event.type)
        assertEquals(LocalDate(2026, 10, 16), event.startDate)
        assertEquals(LocalDate(2026, 10, 12), event.endDate)
        assertEquals(2, event.durationDays)
        assertTrue(export.csv.contains("SWAP,10/16/2026,10/12/2026,2,"))
        assertTrue(export.csv.contains("work dates: 2026-10-16 to 2026-10-17; rest dates: 2026-10-12 to 2026-10-13"))
    }

    @Test
    fun exportsInWindowSideAndRetainsOutOfWindowCounterpart() = runTest {
        val app = swap().copy(swapDetails = swap().swapDetails!!.copy(
            restStart = LocalDate(2026, 10, 26), restEnd = LocalDate(2026, 10, 26),
        ))
        val export = useCase(listOf(app), referenceDate = LocalDate(2026, 10, 24))
        assertEquals(TimesheetEventType.SWAP, export.events.single().type)
        assertEquals(LocalDate(2026, 10, 26), export.events.single().endDate)

        val nextExport = useCase(listOf(app.copy(swapDetails = app.swapDetails!!.copy(
            workStart = LocalDate(2026, 8, 25), workEnd = LocalDate(2026, 8, 25),
            restStart = LocalDate(2026, 8, 26), restEnd = LocalDate(2026, 8, 26),
        ))), referenceDate = LocalDate(2026, 10, 24))
        assertEquals(TimesheetEventType.SWAP, nextExport.events.single().type)
        assertEquals(LocalDate(2026, 8, 25), nextExport.events.single().startDate)
        assertEquals(LocalDate(2026, 8, 26), nextExport.events.single().endDate)
    }

    @Test
    fun parsesSwapDatesFromCachedHtmlWhenStructuredDetailsAreAbsent() = runTest {
        val app = swap().copy(swapDetails = null, rawDetails = """
            <input name="DATA_6" value="2026-10-16">
            <input name="DATA_7" value="2026-10-16">
            <input name="DATA_8" value="2026-10-19">
            <input name="DATA_9" value="2026-10-19">
        """.trimIndent())
        val export = useCase(listOf(app), referenceDate = LocalDate(2026, 10, 24))
        assertEquals(1, export.events.size)
        assertTrue(export.skippedApplications.isEmpty())
    }

    @Test
    fun skipsInvalidSwapDatesInsteadOfGuessingFromGenericPeriods() = runTest {
        val details = swap().swapDetails!!
        val invalidDetails = listOf(
            details.copy(workStart = null),
            details.copy(workEnd = LocalDate(2026, 10, 15)),
            details.copy(restEnd = LocalDate(2026, 10, 20)),
            details.copy(restStart = details.workStart, restEnd = details.workEnd),
        )
        for (invalid in invalidDetails) {
            val export = useCase(listOf(swap().copy(swapDetails = invalid)), referenceDate = LocalDate(2026, 10, 24))
            assertTrue(export.events.isEmpty())
            assertEquals("300001", export.skippedApplications.single().applicationId)
        }
    }

    @Test
    fun swapRespectsDraftEmployeeAndDateFilters() = runTest {
        val draft = swap().copy(bucket = ApplicationBucket.TODO)
        val unknown = swap().copy(runId = "300002", employeeName = "Unknown Employee")
        val old = swap().copy(swapDetails = swap().swapDetails!!.copy(
            workStart = LocalDate(2026, 8, 21), workEnd = LocalDate(2026, 8, 21),
            restStart = LocalDate(2026, 8, 24), restEnd = LocalDate(2026, 8, 24),
        ))
        val export = useCase(listOf(draft, unknown, old), referenceDate = LocalDate(2026, 10, 24))
        assertTrue(export.events.isEmpty())
        assertEquals("300002", export.skippedApplications.single().applicationId)
    }

    private fun swap() = application(
        runId = "300001", type = ApplicationType.SWAP,
        employeeName = "Takeed Khier Allah Obaid", rawDetails = "",
        date = LocalDate(2026, 10, 16),
    ).copy(
        activityPeriods = emptyList(),
        swapDetails = SwapApplicationDetails(
            workStart = LocalDate(2026, 10, 16), workEnd = LocalDate(2026, 10, 16),
            restStart = LocalDate(2026, 10, 19), restEnd = LocalDate(2026, 10, 19),
            swappedDays = 1, location = "", reason = "", assignment = "",
        ),
    )

    private fun application(
        runId: String,
        type: ApplicationType,
        employeeName: String?,
        rawDetails: String,
        date: LocalDate,
        endDate: LocalDate = date,
        attachmentFileNames: List<String> = emptyList(),
    ) = OaApplication(
        runId = runId,
        processKeyId = "1",
        flowId = type.flowId,
        processId = "1",
        flowProcess = "1",
        type = type,
        bucket = ApplicationBucket.HAVE_DONE,
        workName = type.name,
        employeeName = employeeName,
        activityPeriods = listOf(ApplicationActivityPeriod(date, endDate)),
        attachmentFileNames = attachmentFileNames,
        rawDetails = rawDetails,
    )
}
