package com.mostafanema.wahatimesheet.delivery

import com.mostafanema.wahatimesheet.model.EmployeeContact
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class GeneratedImageDirectoryTest {
    private val matcher = GeneratedImageDirectory()

    @Test
    fun `matches generated report by employee name`() {
        val directory = createTempDirectory("report-matcher").toFile()
        val report = directory.resolve("Example Employee 26.6-21.7.jpg").apply { writeBytes(byteArrayOf(1)) }
        val contact = EmployeeContact("1001", "Example Employee", "9647700000000")

        assertEquals(report, matcher.match(directory, listOf(contact))["1001"])
    }

    @Test
    fun `employee id collision suffix has priority and newest duplicate wins`() {
        val directory = createTempDirectory("report-id-matcher").toFile()
        directory.resolve("Example Employee 26.6-21.7.jpg").apply {
            writeBytes(byteArrayOf(1))
            setLastModified(3_000)
        }
        val olderIdReport = directory.resolve("Example Employee 26.6-21.7 (1001).jpg").apply {
            writeBytes(byteArrayOf(2))
            setLastModified(1_000)
        }
        val newestIdReport = directory.resolve("Example Employee full period (1001).jpeg").apply {
            writeBytes(byteArrayOf(3))
            setLastModified(2_000)
        }
        val contact = EmployeeContact("1001", "Example Employee", "9647700000000")

        assertEquals(newestIdReport, matcher.match(directory, listOf(contact))["1001"])
        assertFalse(olderIdReport == newestIdReport)
    }

    @Test
    fun `ignores unrelated and unsupported files`() {
        val directory = createTempDirectory("report-ignore-matcher").toFile()
        directory.resolve("Different Employee 26.6-21.7.jpg").writeBytes(byteArrayOf(1))
        directory.resolve("Example Employee.pdf").writeBytes(byteArrayOf(2))
        val contact = EmployeeContact("1001", "Example Employee", "9647700000000")

        assertFalse("1001" in matcher.match(directory, listOf(contact)))
    }
}
