package com.mostafanema.wahatimesheet.integration

import com.mostafanema.wahatimesheet.data.ExcelAttendanceReader
import com.mostafanema.wahatimesheet.report.AttendanceReportGenerator
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConfiguredWorkbookSmokeTest {
    @Test
    fun `reads the configured real workbook and creates one preview`() {
        val samplePath = System.getProperty("attendance.sample")
            ?: System.getenv("ATTENDANCE_SAMPLE")
            ?: return
        val outputPath = System.getProperty("attendance.preview.output")
            ?: System.getenv("ATTENDANCE_PREVIEW_OUTPUT")
            ?: return
        val imported = ExcelAttendanceReader().read(File(samplePath))

        assertTrue(imported.employees.isNotEmpty())
        assertTrue(imported.recordCount > 0)
        if (File(samplePath).name == "SE-1026-1110.xlsx") {
            val first = imported.employees.single { it.employeeId == "1008" }.records.first()
            assertEquals("11:44", first.noonPunch)
            assertEquals("16:30", first.lastPunch)
            assertEquals("", first.late)
        }
        assertTrue(
            imported.employees.flatMap { it.records }.none { record ->
                listOf(record.firstPunch, record.lastPunch, record.duration, record.late, record.early, record.noonPunch, record.missingNoon)
                    .any { value -> value.contains("INDEX(", ignoreCase = true) || value.startsWith('=') }
            },
        )
        val report = AttendanceReportGenerator().generate(imported.employees.first(), File(outputPath))
        assertTrue(report.file.isFile)
        println("Generated smoke preview: ${report.file.absolutePath}")
    }
}
