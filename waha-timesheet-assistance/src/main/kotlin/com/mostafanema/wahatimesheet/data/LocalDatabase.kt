package com.mostafanema.wahatimesheet.data

import com.mostafanema.wahatimesheet.model.EmployeeContact
import com.mostafanema.wahatimesheet.model.EmployeeAttendance
import java.io.Closeable
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

class LocalDatabase private constructor(
    private val connection: Connection,
) : Closeable {
    init {
        connection.createStatement().use { statement ->
            statement.execute("PRAGMA foreign_keys = ON")
            statement.execute("PRAGMA journal_mode = WAL")
            statement.execute(
                """
                CREATE TABLE IF NOT EXISTS employee_contact (
                    employee_id TEXT PRIMARY KEY NOT NULL,
                    employee_name TEXT NOT NULL,
                    whatsapp_number TEXT NOT NULL DEFAULT '',
                    enabled INTEGER NOT NULL DEFAULT 1,
                    notes TEXT NOT NULL DEFAULT '',
                    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """.trimIndent(),
            )
            statement.execute(
                """
                CREATE TABLE IF NOT EXISTS send_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    employee_id TEXT NOT NULL,
                    employee_name TEXT NOT NULL,
                    whatsapp_number TEXT NOT NULL,
                    report_path TEXT NOT NULL,
                    status TEXT NOT NULL,
                    details TEXT NOT NULL DEFAULT '',
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """.trimIndent(),
            )
        }
    }

    fun listContacts(): List<EmployeeContact> =
        connection.prepareStatement(
            """
            SELECT employee_id, employee_name, whatsapp_number, enabled, notes
            FROM employee_contact
            ORDER BY employee_name COLLATE NOCASE
            """.trimIndent(),
        ).use { statement ->
            statement.executeQuery().use { result ->
                buildList {
                    while (result.next()) {
                        add(
                            EmployeeContact(
                                employeeId = result.getString("employee_id"),
                                employeeName = result.getString("employee_name"),
                                whatsappNumber = result.getString("whatsapp_number"),
                                enabled = result.getInt("enabled") != 0,
                                notes = result.getString("notes"),
                            ),
                        )
                    }
                }
            }
        }

    fun upsertContact(contact: EmployeeContact) {
        connection.prepareStatement(
            """
            INSERT INTO employee_contact (
                employee_id, employee_name, whatsapp_number, enabled, notes, updated_at
            ) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
            ON CONFLICT(employee_id) DO UPDATE SET
                employee_name = excluded.employee_name,
                whatsapp_number = excluded.whatsapp_number,
                enabled = excluded.enabled,
                notes = excluded.notes,
                updated_at = CURRENT_TIMESTAMP
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, contact.employeeId)
            statement.setString(2, contact.employeeName)
            statement.setString(3, normalizePhone(contact.whatsappNumber))
            statement.setInt(4, if (contact.enabled) 1 else 0)
            statement.setString(5, contact.notes)
            statement.executeUpdate()
        }
    }

    fun syncEmployees(employees: List<EmployeeAttendance>) {
        connection.prepareStatement(
            """
            INSERT INTO employee_contact (
                employee_id, employee_name, whatsapp_number, enabled, notes, updated_at
            ) VALUES (?, ?, '', 1, '', CURRENT_TIMESTAMP)
            ON CONFLICT(employee_id) DO UPDATE SET
                employee_name = excluded.employee_name,
                updated_at = CURRENT_TIMESTAMP
            """.trimIndent(),
        ).use { statement ->
            employees.forEach { employee ->
                statement.setString(1, employee.employeeId.ifBlank { employee.key })
                statement.setString(2, employee.name)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    fun recordSend(
        employeeId: String,
        employeeName: String,
        whatsappNumber: String,
        reportPath: String,
        status: String,
        details: String,
    ) {
        connection.prepareStatement(
            """
            INSERT INTO send_history (
                employee_id, employee_name, whatsapp_number, report_path, status, details
            ) VALUES (?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, employeeId)
            statement.setString(2, employeeName)
            statement.setString(3, whatsappNumber)
            statement.setString(4, reportPath)
            statement.setString(5, status)
            statement.setString(6, details.take(2_000))
            statement.executeUpdate()
        }
    }

    override fun close() {
        connection.close()
    }

    companion object {
        fun openDefault(): LocalDatabase {
            Class.forName("org.sqlite.JDBC")
            val directory = applicationDataDirectory().apply { mkdirs() }
            val databaseFile = File(directory, "timesheet-assistance.sqlite")
            return LocalDatabase(DriverManager.getConnection("jdbc:sqlite:${databaseFile.absolutePath}"))
        }

        fun open(file: File): LocalDatabase {
            Class.forName("org.sqlite.JDBC")
            file.parentFile?.mkdirs()
            return LocalDatabase(DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}"))
        }

        fun normalizePhone(value: String): String =
            value.trim().removePrefix("+").filter(Char::isDigit)

        fun isValidInternationalPhone(value: String): Boolean {
            val normalized = normalizePhone(value)
            return normalized.length in 7..15 && !normalized.startsWith('0')
        }

        private fun applicationDataDirectory(): File {
            val os = System.getProperty("os.name").lowercase()
            val home = File(System.getProperty("user.home"))
            return when {
                os.contains("mac") -> File(home, "Library/Application Support/WahaTimesheetAssistance")
                os.contains("win") -> File(System.getenv("APPDATA") ?: home.absolutePath, "WahaTimesheetAssistance")
                else -> File(System.getenv("XDG_DATA_HOME") ?: File(home, ".local/share").absolutePath, "waha-timesheet-assistance")
            }
        }
    }
}
