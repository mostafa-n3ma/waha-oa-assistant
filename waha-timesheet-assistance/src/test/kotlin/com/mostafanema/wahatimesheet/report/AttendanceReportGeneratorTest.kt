package com.mostafanema.wahatimesheet.report

import com.mostafanema.wahatimesheet.model.AttendanceRecord
import com.mostafanema.wahatimesheet.model.EmployeeAttendance
import java.time.LocalDate
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AttendanceReportGeneratorTest {
    @Test
    fun `creates a readable jpeg named with employee and detected date range`() {
        val employee = EmployeeAttendance(
            employeeId = "42",
            name = "Ahmed Hassan",
            department = "Local Employees",
            records = listOf(
                record(1, LocalDate.of(2026, 6, 26), "08:00 12:00 13:00 17:00", "Late", "Early"),
                record(2, LocalDate.of(2026, 7, 21), "08:02 17:01", "", ""),
            ),
        )
        val output = createTempDirectory("attendance-report").toFile()

        val report = AttendanceReportGenerator().generate(employee, output)
        val image = ImageIO.read(report.file)

        assertTrue(report.file.name.startsWith("Ahmed Hassan 26.6-21.7"))
        assertTrue(report.file.length() > 10_000)
        assertEquals(1600, image.width)
        assertTrue(image.height > 250)
    }

    private fun record(row: Int, date: LocalDate, punches: String, late: String, early: String) = AttendanceRecord(
        sourceRow = row,
        date = date,
        dateText = date.toString(),
        punches = punches,
        firstPunch = punches.substringBefore(' '),
        lastPunch = punches.substringAfterLast(' '),
        duration = "09:00",
        late = late,
        early = early,
    )
}
