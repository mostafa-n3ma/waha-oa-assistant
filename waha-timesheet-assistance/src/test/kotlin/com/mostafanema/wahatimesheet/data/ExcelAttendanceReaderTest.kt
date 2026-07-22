package com.mostafanema.wahatimesheet.data

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.nio.file.Files
import java.time.LocalDate
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExcelAttendanceReaderTest {
    @Test
    fun `groups every matching row by employee without assuming a period length`() {
        val workbookFile = createTempDirectory("attendance-reader").resolve("sample.xlsx").toFile()
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("Attendance")
            val header = sheet.createRow(0)
            listOf("Employee ID", "Name", "Department", "Date", "Punches", "First", "Last", "Duration", "Late", "Early")
                .forEachIndexed { index, value -> header.createCell(index).setCellValue(value) }

            addRow(sheet.createRow(1), "A-17", "Zain Ali", "Local", "2026/6/26", "08:01 17:02", "08:01", "17:02", "09:01", "Late", "Early")
            addRow(sheet.createRow(2), "B-8", "Mariam Noor", "Local", "2026/6/26", "07:58 17:00", "07:58", "17:00", "09:02", "", "")
            addRow(sheet.createRow(3), "A-17", "Zain Ali", "Local", "2026/6/27", "9", "", "", "", "", "Early")
            addRow(sheet.createRow(4), "A-17", "Zain Ali", "Local", "2026/7/21", "08:00 16:55", "08:00", "16:55", "08:55", "", "")

            Files.newOutputStream(workbookFile.toPath()).use(workbook::write)
        }

        val result = ExcelAttendanceReader().read(workbookFile)

        assertEquals(2, result.employees.size)
        assertEquals(4, result.recordCount)
        val zain = result.employees.single { it.employeeId == "A-17" }
        assertEquals(3, zain.records.size)
        assertEquals(LocalDate.of(2026, 6, 26), zain.firstDate)
        assertEquals(LocalDate.of(2026, 7, 21), zain.lastDate)
        assertEquals("Late", zain.records.first().late)
        assertEquals("Early", zain.records.first().early)
        assertEquals("", zain.records[1].firstPunch)
        assertEquals("9", zain.records[1].punches)
    }

    private fun addRow(
        row: org.apache.poi.ss.usermodel.Row,
        id: String,
        name: String,
        department: String,
        date: String,
        punches: String,
        first: String,
        last: String,
        duration: String,
        late: String,
        early: String,
    ) {
        listOf(id, name, department, date, punches, first, last, duration, late, early)
            .forEachIndexed { index, value -> row.createCell(index).setCellValue(value) }
    }
}
