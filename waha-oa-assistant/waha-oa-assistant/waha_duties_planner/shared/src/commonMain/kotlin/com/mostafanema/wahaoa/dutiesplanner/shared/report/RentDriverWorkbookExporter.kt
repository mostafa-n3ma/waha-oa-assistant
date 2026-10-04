package com.mostafanema.wahaoa.dutiesplanner.shared.report

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerHolidayEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.PlannerTimesheetPeriod

data class RentDriverWorkbookData(
    val period: PlannerTimesheetPeriod,
    val drivers: List<RentDriverDirectoryEntry>,
    val history: List<RentAssignmentHistoryEntity>,
    val holidays: List<PlannerHolidayEntity>,
)

fun interface RentDriverWorkbookExporter {
    /** Returns the saved file path, or null when the user cancels the save dialog. */
    suspend fun export(data: RentDriverWorkbookData): String?
}
