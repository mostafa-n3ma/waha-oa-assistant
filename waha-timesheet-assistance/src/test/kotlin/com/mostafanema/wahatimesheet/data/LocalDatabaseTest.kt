package com.mostafanema.wahatimesheet.data

import com.mostafanema.wahatimesheet.model.EmployeeContact
import com.mostafanema.wahatimesheet.model.EmployeeAttendance
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalDatabaseTest {
    @Test
    fun `stores employee WhatsApp contacts locally`() {
        val databaseFile = createTempDirectory("timesheet-db").resolve("test.sqlite").toFile()
        LocalDatabase.open(databaseFile).use { database ->
            database.upsertContact(EmployeeContact("103", "Sara Ahmed", "+964 770 123 4567", notes = "Verified"))
            val contact = database.listContacts().single()
            assertEquals("9647701234567", contact.whatsappNumber)
            assertEquals("Verified", contact.notes)
        }
    }

    @Test
    fun `validates international WhatsApp numbers`() {
        assertTrue(LocalDatabase.isValidInternationalPhone("+964 770 123 4567"))
        assertFalse(LocalDatabase.isValidInternationalPhone("07701234567"))
        assertFalse(LocalDatabase.isValidInternationalPhone("123"))
    }

    @Test
    fun `syncs every imported employee without replacing saved numbers`() {
        val databaseFile = createTempDirectory("timesheet-directory").resolve("test.sqlite").toFile()
        LocalDatabase.open(databaseFile).use { database ->
            database.upsertContact(EmployeeContact("103", "Old Name", "9647701234567"))

            database.syncEmployees(
                listOf(
                    EmployeeAttendance("103", "Sara Ahmed", "Local", emptyList()),
                    EmployeeAttendance("104", "Ali Hassan", "Local", emptyList()),
                ),
            )

            val contacts = database.listContacts().associateBy(EmployeeContact::employeeId)
            assertEquals(2, contacts.size)
            assertEquals("Sara Ahmed", contacts.getValue("103").employeeName)
            assertEquals("9647701234567", contacts.getValue("103").whatsappNumber)
            assertEquals("", contacts.getValue("104").whatsappNumber)
        }
    }
}
