package com.mostafanema.wahatimesheet.model

import java.io.File
import java.time.LocalDate

data class AttendanceRecord(
    val sourceRow: Int,
    val date: LocalDate?,
    val dateText: String,
    val punches: String,
    val firstPunch: String,
    val lastPunch: String,
    val duration: String,
    val late: String,
    val early: String,
    val noonPunch: String = "",
    val missingNoon: String = "",
)

data class EmployeeAttendance(
    val employeeId: String,
    val name: String,
    val department: String,
    val records: List<AttendanceRecord>,
) {
    val firstDate: LocalDate? = records.mapNotNull { it.date }.minOrNull()
    val lastDate: LocalDate? = records.mapNotNull { it.date }.maxOrNull()
    val key: String = employeeId.ifBlank { name.trim().lowercase() }
}

data class AttendanceImport(
    val sourceFile: File,
    val sheetName: String,
    val employees: List<EmployeeAttendance>,
    val skippedRows: Int,
) {
    val recordCount: Int = employees.sumOf { it.records.size }
    val firstDate: LocalDate? = employees.mapNotNull { it.firstDate }.minOrNull()
    val lastDate: LocalDate? = employees.mapNotNull { it.lastDate }.maxOrNull()
}

data class EmployeeContact(
    val employeeId: String,
    val employeeName: String,
    val whatsappNumber: String,
    val enabled: Boolean = true,
    val notes: String = "",
)

data class GeneratedReport(
    val employeeKey: String,
    val employeeName: String,
    val file: File,
)

enum class SendStatus { PREPARED, SUBMITTED, SENT, FAILED, SKIPPED }

data class SendResult(
    val employeeKey: String,
    val employeeName: String,
    val status: SendStatus,
    val message: String,
)
