package com.mostafanema.wahatimesheet.data

import com.mostafanema.wahatimesheet.model.AttendanceImport
import com.mostafanema.wahatimesheet.model.AttendanceRecord
import com.mostafanema.wahatimesheet.model.EmployeeAttendance
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.ss.usermodel.FormulaEvaluator
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

class ExcelAttendanceReader {
    fun read(file: File): AttendanceImport {
        require(file.isFile) { "Excel file does not exist: ${file.absolutePath}" }
        require(file.extension.lowercase() in supportedExtensions) {
            "Unsupported file type. Choose an .xlsx or .xls workbook."
        }

        WorkbookFactory.create(file, null, true).use { workbook ->
            val sheet = (0 until workbook.numberOfSheets)
                .asSequence()
                .map(workbook::getSheetAt)
                .firstOrNull { it.physicalNumberOfRows > 1 }
                ?: error("The workbook does not contain a populated worksheet.")
            val formatter = DataFormatter().apply {
                setUseCachedValuesForFormulaCells(true)
            }
            val evaluator = workbook.creationHelper.createFormulaEvaluator()
            val grouped = linkedMapOf<String, MutableEmployee>()
            var skippedRows = 0

            for (rowIndex in sheet.firstRowNum..sheet.lastRowNum) {
                val row = sheet.getRow(rowIndex) ?: continue
                val id = text(row, 0, formatter, evaluator)
                val name = text(row, 1, formatter, evaluator).trim()
                val dateCell = row.getCell(3)
                val parsedDate = parseDate(dateCell, text(row, 3, formatter, evaluator))

                if (name.isBlank() || parsedDate == null) {
                    if (rowIndex != sheet.firstRowNum && rowHasContent(row, formatter, evaluator)) skippedRows++
                    continue
                }

                val normalizedId = id.trim()
                val key = normalizedId.ifBlank { normalizeName(name) }
                val employee = grouped.getOrPut(key) {
                    MutableEmployee(
                        id = normalizedId,
                        name = name,
                        department = text(row, 2, formatter, evaluator).trim(),
                    )
                }
                employee.records += AttendanceRecord(
                    sourceRow = rowIndex + 1,
                    date = parsedDate,
                    dateText = parsedDate.format(outputDateFormatter),
                    punches = clean(text(row, 4, formatter, evaluator)),
                    firstPunch = clean(text(row, 5, formatter, evaluator)),
                    lastPunch = clean(text(row, 6, formatter, evaluator)),
                    duration = clean(text(row, 7, formatter, evaluator)),
                    late = clean(text(row, 8, formatter, evaluator)),
                    early = clean(text(row, 9, formatter, evaluator)),
                )
            }

            val employees = grouped.values.map { mutable ->
                EmployeeAttendance(
                    employeeId = mutable.id,
                    name = mutable.name,
                    department = mutable.department,
                    records = mutable.records.sortedWith(
                        compareBy<AttendanceRecord> { it.date ?: LocalDate.MAX }
                            .thenBy { it.sourceRow },
                    ),
                )
            }.sortedBy { it.name.lowercase() }

            require(employees.isNotEmpty()) {
                "No employee attendance rows were found. Expected employee names in column B and dates in column D."
            }
            return AttendanceImport(
                sourceFile = file,
                sheetName = sheet.sheetName,
                employees = employees,
                skippedRows = skippedRows,
            )
        }
    }

    private fun text(
        row: Row,
        column: Int,
        formatter: DataFormatter,
        evaluator: FormulaEvaluator,
    ): String {
        val cell = row.getCell(column) ?: return ""
        if (cell.cellType == CellType.FORMULA) {
            return formatter.formatCellValue(cell).trim()
        }
        return runCatching { formatter.formatCellValue(cell, evaluator) }
            .getOrElse { formatter.formatCellValue(cell) }
            .trim()
    }

    private fun parseDate(cell: Cell?, value: String): LocalDate? {
        if (cell != null && cell.cellType == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.localDateTimeCellValue.toLocalDate()
        }
        val normalized = value.trim()
        if (normalized.isBlank()) return null
        for (formatter in inputDateFormatters) {
            try {
                return LocalDate.parse(normalized, formatter)
            } catch (_: DateTimeParseException) {
                // Try the next supported format.
            }
        }
        return null
    }

    private fun rowHasContent(row: Row, formatter: DataFormatter, evaluator: FormulaEvaluator): Boolean =
        (0..9).any { text(row, it, formatter, evaluator).isNotBlank() }

    private fun normalizeName(value: String): String =
        value.trim().replace(whitespace, " ").lowercase()

    private fun clean(value: String): String =
        if (value.uppercase() in formulaErrors) "" else value.trim()

    private data class MutableEmployee(
        val id: String,
        val name: String,
        val department: String,
        val records: MutableList<AttendanceRecord> = mutableListOf(),
    )

    companion object {
        private val supportedExtensions = setOf("xlsx", "xls")
        private val whitespace = Regex("\\s+")
        private val formulaErrors = setOf("#VALUE!", "#REF!", "#DIV/0!", "#N/A", "#NAME?")
        private val outputDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        private val inputDateFormatters = listOf(
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("M/d/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"),
        )
    }
}
