package com.mostafanema.wahaoa.dutiesplanner.shared.report

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerHolidayEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.PlannerTimesheetPeriod
import java.io.File
import kotlinx.datetime.LocalDate
import org.apache.poi.ss.usermodel.BorderStyle
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RentDriverWorkbookGeneratorTest {
    @Test
    fun createsOfficialMultiSheetWorkbookWithAttendanceFormulas() {
        val output = File("build/reports/rent-driver-workbook-sample.xlsx")
        val period = PlannerTimesheetPeriod(LocalDate(2026, 9, 1), LocalDate(2026, 9, 30))
        val drivers = listOf(
            rentDriver(id = 1, name = "Hadi Saleh", arabicName = "هادي صالح", plate = "34181", order = 0),
            rentDriver(id = 2, name = "Ali Hassan", arabicName = "علي حسن", plate = "12892", order = 1),
        )
        val data = RentDriverWorkbookData(
            period = period,
            drivers = drivers,
            history = listOf(
                record(1, "Hadi Saleh", "34181", LocalDate(2026, 9, 2), RentDutyStatus.ON_DUTY, RentDutyType.INTERNAL),
                record(1, "Hadi Saleh", "34181", LocalDate(2026, 9, 3), RentDutyStatus.ON_REST),
                record(1, "Hadi Saleh", "34181", LocalDate(2026, 9, 4), RentDutyStatus.ABSENT),
                record(2, "Ali Hassan", "12892", LocalDate(2026, 9, 2), RentDutyStatus.ON_DUTY, RentDutyType.BAGHDAD),
            ),
            holidays = listOf(PlannerHolidayEntity(date = LocalDate(2026, 9, 6), name = "Official holiday")),
        )

        RentDriverWorkbookGenerator().generate(
            data = data,
            outputFile = output,
            generatedOn = java.time.LocalDate.of(2026, 9, 3),
            logoBytes = listOf(
                File("../../shared/src/commonMain/composeResources/drawable/waha_app_icon.png"),
                File("shared/src/commonMain/composeResources/drawable/waha_app_icon.png"),
            ).first(File::isFile).readBytes(),
        )

        XSSFWorkbook(output).use { workbook ->
            assertEquals(
                listOf("Summary", "Hadi Saleh", "Ali Hassan"),
                (0 until workbook.numberOfSheets).map { workbook.getSheetName(it) },
            )
            val summary = workbook.getSheet("Summary")
            assertEquals("WAHA OIL COMPANY", summary.getRow(0).getCell(2).stringCellValue)
            assertEquals("Driver name (EN)", summary.getRow(6).getCell(1).stringCellValue)
            assertEquals("Driver name (AR)", summary.getRow(6).getCell(2).stringCellValue)
            assertEquals("Total days", summary.getRow(6).getCell(4).stringCellValue)
            assertEquals("Hadi Saleh", summary.getRow(7).getCell(1).stringCellValue)
            assertEquals("هادي صالح", summary.getRow(7).getCell(2).stringCellValue)
            assertEquals(2.0, summary.getRow(7).getCell(4).numericCellValue)
            assertEquals(1.0, summary.getRow(7).getCell(7).numericCellValue)
            assertEquals(1.0, summary.getRow(7).getCell(8).numericCellValue)
            assertEquals(1.0, summary.getRow(8).getCell(6).numericCellValue)
            assertEquals(0.0, summary.getRow(8).getCell(7).numericCellValue)
            assertEquals(0.0, summary.getRow(8).getCell(8).numericCellValue)
            assertEquals(null, summary.paneInformation)
            assertEquals(1, summary.printSetup.fitWidth.toInt())
            assertEquals(1, summary.printSetup.fitHeight.toInt())
            assertEquals("Summary!\$A\$1:\$I\$13", workbook.getPrintArea(workbook.getSheetIndex(summary)))

            val hadi = workbook.getSheet("Hadi Saleh")
            assertEquals("Name (EN)", hadi.getRow(5).getCell(0).stringCellValue)
            assertEquals("Hadi Saleh", hadi.getRow(5).getCell(1).stringCellValue)
            assertEquals("Name (AR)", hadi.getRow(5).getCell(2).stringCellValue)
            assertEquals("هادي صالح", hadi.getRow(5).getCell(3).stringCellValue)
            assertEquals("Total days", hadi.getRow(7).getCell(0).stringCellValue)
            assertEquals(2.0, hadi.getRow(8).getCell(0).numericCellValue)
            assertEquals("Baghdad days", hadi.getRow(7).getCell(4).stringCellValue)
            assertEquals(0.0, hadi.getRow(8).getCell(4).numericCellValue)
            assertTrue(hadi.isColumnHidden(8))
            assertEquals(1.0, hadi.getRow(8).getCell(8).numericCellValue)
            assertEquals("Attendance", hadi.getRow(10).getCell(5).stringCellValue)
            assertEquals(FillPatternType.NO_FILL, hadi.getRow(10).getCell(0).cellStyle.fillPattern)
            assertEquals(BorderStyle.THIN, hadi.getRow(10).getCell(5).cellStyle.borderLeft)
            assertEquals(BorderStyle.THIN, hadi.getRow(10).getCell(7).cellStyle.borderRight)
            assertEquals(BorderStyle.THIN, hadi.getRow(11).getCell(5).cellStyle.borderLeft)
            assertEquals(BorderStyle.THIN, hadi.getRow(11).getCell(7).cellStyle.borderRight)
            assertEquals("", hadi.getRow(11).getCell(5).stringCellValue)
            assertEquals("Attend", hadi.getRow(12).getCell(5).stringCellValue)
            assertEquals("Attend", hadi.getRow(13).getCell(5).stringCellValue)
            assertEquals("Absent", hadi.getRow(14).getCell(5).stringCellValue)
            assertEquals(2.0, hadi.getRow(41).getCell(5).numericCellValue)
            assertEquals(null, hadi.paneInformation)
            assertEquals(1, hadi.printSetup.fitWidth.toInt())
            assertEquals(1, hadi.printSetup.fitHeight.toInt())
            assertEquals("'Hadi Saleh'!\$A\$1:\$H\$45", workbook.getPrintArea(workbook.getSheetIndex(hadi)))

            val ali = workbook.getSheet("Ali Hassan")
            assertEquals("Baghdad", ali.getRow(12).getCell(5).stringCellValue)
            assertEquals("Managed By Mostafa Nema", hadi.footer.center)
            assertTrue(hadi.drawingPatriarch.shapes.isNotEmpty())
            assertTrue(summary.ctWorksheet.isSetAutoFilter)
        }
    }

    private fun rentDriver(
        id: Long,
        name: String,
        arabicName: String,
        plate: String,
        order: Int,
    ) = RentDriverDirectoryEntry(
        id = id,
        englishName = name,
        arabicName = arabicName,
        phone = "0000000000",
        carPlateNumber = plate,
        displayOrder = order,
        onDutyDays = 0,
        internalDutyDays = 0,
        baghdadDutyDays = 0,
        onRestDays = 0,
        absentDays = 0,
    )

    private fun record(
        driverId: Long,
        name: String,
        plate: String,
        date: LocalDate,
        status: RentDutyStatus,
        type: RentDutyType? = null,
    ) = RentAssignmentHistoryEntity(
        driverId = driverId,
        driverNameSnapshot = name,
        carPlateSnapshot = plate,
        date = date,
        usedBy = "SE Department".takeIf { status == RentDutyStatus.ON_DUTY },
        destination = "Field location".takeIf { status == RentDutyStatus.ON_DUTY },
        dutyStatus = status,
        dutyType = type,
    )
}
