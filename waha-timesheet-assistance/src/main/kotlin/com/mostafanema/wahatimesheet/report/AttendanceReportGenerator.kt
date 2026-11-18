package com.mostafanema.wahatimesheet.report

import com.mostafanema.wahatimesheet.model.EmployeeAttendance
import com.mostafanema.wahatimesheet.model.GeneratedReport
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.FontMetrics
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

class AttendanceReportGenerator {
    fun render(employee: EmployeeAttendance): BufferedImage {
        val scratch = BufferedImage(width, 200, BufferedImage.TYPE_INT_RGB)
        val scratchGraphics = scratch.createGraphics()
        scratchGraphics.font = bodyFont
        val metrics = scratchGraphics.fontMetrics
        val rows = employee.records.map { record ->
            RenderRow(
                date = record.date?.format(displayDateFormatter) ?: record.dateText,
                punches = wrap(record.punches.ifBlank { "—" }, metrics, columnWidths[1] - cellPadding * 2),
                firstPunch = record.firstPunch.ifBlank { "—" },
                noonPunch = record.noonPunch.ifBlank { "—" },
                missingNoon = record.missingNoon.ifBlank { "—" },
                lastPunch = record.lastPunch.ifBlank { "—" },
                duration = record.duration.ifBlank { "—" },
                late = record.late.ifBlank { "—" },
                early = record.early.ifBlank { "—" },
            )
        }
        scratchGraphics.dispose()

        val tableHeight = headerRowHeight + rows.sumOf { row ->
            maxOf(minimumRowHeight, row.punches.size * lineHeight + cellPadding * 2)
        }
        val height = topMargin + titleHeight + subtitleHeight + tableGap + tableHeight + bottomMargin
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        graphics.color = background
        graphics.fillRect(0, 0, width, height)

        graphics.color = titleBackground
        graphics.fillRoundRect(sideMargin, topMargin, width - sideMargin * 2, titleHeight + subtitleHeight, 20, 20)
        graphics.color = Color.WHITE
        graphics.font = titleFont
        graphics.drawString(employee.name, sideMargin + 28, topMargin + 43)
        graphics.font = subtitleFont
        val subtitle = buildString {
            append("Employee ID: ${employee.employeeId.ifBlank { "Not available" }}")
            if (employee.department.isNotBlank()) append("   •   Department: ${employee.department}")
            append("   •   Period: ${periodLabel(employee.firstDate, employee.lastDate)}")
            append("   •   ${employee.records.size} records")
        }
        graphics.drawString(subtitle, sideMargin + 28, topMargin + titleHeight + 28)

        var y = topMargin + titleHeight + subtitleHeight + tableGap
        val tableX = sideMargin
        graphics.color = headerBackground
        graphics.fillRect(tableX, y, columnWidths.sum(), headerRowHeight)
        graphics.font = headerFont
        graphics.color = Color.WHITE
        var x = tableX
        headers.forEachIndexed { index, header ->
            drawCellText(graphics, header, x, y, columnWidths[index], headerRowHeight, header = true)
            x += columnWidths[index]
        }
        y += headerRowHeight

        graphics.font = bodyFont
        rows.forEachIndexed { index, row ->
            val rowHeight = maxOf(minimumRowHeight, row.punches.size * lineHeight + cellPadding * 2)
            graphics.color = if (index % 2 == 0) rowLight else rowDark
            graphics.fillRect(tableX, y, columnWidths.sum(), rowHeight)
            x = tableX
            val values = listOf(row.date, row.punches.joinToString("\n"), row.firstPunch, row.noonPunch, row.lastPunch, row.duration, row.late, row.missingNoon, row.early)
            values.forEachIndexed { column, value ->
                graphics.color = if (column >= 6 && value != "—") statusColor(value) else textColor
                drawCellText(graphics, value, x, y, columnWidths[column], rowHeight, header = false)
                x += columnWidths[column]
            }
            y += rowHeight
        }

        graphics.color = borderColor
        graphics.stroke = BasicStroke(1f)
        x = tableX
        graphics.drawRect(tableX, topMargin + titleHeight + subtitleHeight + tableGap, columnWidths.sum(), tableHeight)
        columnWidths.dropLast(1).forEach { columnWidth ->
            x += columnWidth
            graphics.drawLine(x, topMargin + titleHeight + subtitleHeight + tableGap, x, y)
        }
        graphics.dispose()
        return image
    }

    fun generate(employee: EmployeeAttendance, outputDirectory: File): GeneratedReport {
        outputDirectory.mkdirs()
        val output = uniqueOutputFile(employee, outputDirectory)
        writeJpeg(render(employee), output)
        return GeneratedReport(
            employeeKey = employee.key,
            employeeName = employee.name,
            file = output,
        )
    }

    fun encodeJpeg(image: BufferedImage): ByteArray {
        val output = ByteArrayOutputStream()
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        ImageIO.createImageOutputStream(output).use { imageOutput ->
            writer.output = imageOutput
            val parameters = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = 0.94f
            }
            writer.write(null, IIOImage(image, null, null), parameters)
        }
        writer.dispose()
        return output.toByteArray()
    }

    private fun writeJpeg(image: BufferedImage, file: File) {
        file.writeBytes(encodeJpeg(image))
    }

    private fun uniqueOutputFile(employee: EmployeeAttendance, directory: File): File {
        val range = filePeriod(employee.firstDate, employee.lastDate)
        val baseName = "${sanitize(employee.name)} $range".trim()
        val preferred = File(directory, "$baseName.jpg")
        if (!preferred.exists()) return preferred
        val idSuffix = employee.employeeId.ifBlank { "duplicate" }
        return File(directory, "$baseName ($idSuffix).jpg")
    }

    private fun drawCellText(
        graphics: java.awt.Graphics2D,
        value: String,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        header: Boolean,
    ) {
        val lines = value.split('\n')
        val metrics = graphics.fontMetrics
        val totalHeight = lines.size * lineHeight
        var baseline = y + (height - totalHeight) / 2 + metrics.ascent
        for (line in lines) {
            val textX = if (header || width <= 160) {
                x + (width - metrics.stringWidth(line)) / 2
            } else {
                x + cellPadding
            }
            graphics.drawString(line, textX.coerceAtLeast(x + cellPadding), baseline)
            baseline += lineHeight
        }
    }

    private fun wrap(value: String, metrics: FontMetrics, maxWidth: Int): List<String> {
        if (value == "—") return listOf(value)
        val result = mutableListOf<String>()
        var current = StringBuilder()
        for (word in value.split(Regex("\\s+"))) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (metrics.stringWidth(candidate) <= maxWidth || current.isEmpty()) {
                current = StringBuilder(candidate)
            } else {
                result += current.toString()
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) result += current.toString()
        return result.ifEmpty { listOf("—") }
    }

    private fun periodLabel(start: LocalDate?, end: LocalDate?): String = when {
        start == null && end == null -> "Dates unavailable"
        start == end -> start!!.format(displayDateFormatter)
        else -> "${start?.format(displayDateFormatter) ?: "?"} – ${end?.format(displayDateFormatter) ?: "?"}"
    }

    private fun filePeriod(start: LocalDate?, end: LocalDate?): String = when {
        start == null && end == null -> "period-unknown"
        start == end -> start!!.format(fileDateFormatter)
        else -> "${start?.format(fileDateFormatter) ?: "unknown"}-${end?.format(fileDateFormatter) ?: "unknown"}"
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("[\\\\/:*?\"<>|]"), "-").replace(Regex("\\s+"), " ").trim()

    private fun statusColor(status: String): Color = when {
        status.equals("No", ignoreCase = true) -> Color(0xB4, 0x23, 0x18)
        status.contains("Late", ignoreCase = true) -> Color(0xB4, 0x23, 0x18)
        status.contains("Early", ignoreCase = true) -> Color(0x9A, 0x67, 0x00)
        else -> textColor
    }

    private data class RenderRow(
        val date: String,
        val punches: List<String>,
        val firstPunch: String,
        val noonPunch: String,
        val missingNoon: String,
        val lastPunch: String,
        val duration: String,
        val late: String,
        val early: String,
    )

    companion object {
        private const val width = 1600
        private const val sideMargin = 44
        private const val topMargin = 38
        private const val bottomMargin = 44
        private const val titleHeight = 62
        private const val subtitleHeight = 50
        private const val tableGap = 18
        private const val headerRowHeight = 50
        private const val minimumRowHeight = 46
        private const val cellPadding = 12
        private const val lineHeight = 22
        private val columnWidths = listOf(140, 540, 110, 110, 110, 130, 110, 152, 110)
        private val headers = listOf("Date", "Biometric punch records", "Check-in", "Noon", "Check-out", "Duration", "Late", "Missing noon", "Early")
        private val background = Color(0xF1, 0xF5, 0xF2)
        private val titleBackground = Color(0x18, 0x4F, 0x35)
        private val headerBackground = Color(0x2D, 0x6A, 0x4B)
        private val rowLight = Color.WHITE
        private val rowDark = Color(0xF7, 0xFA, 0xF8)
        private val textColor = Color(0x1B, 0x24, 0x1D)
        private val borderColor = Color(0xC8, 0xD4, 0xCC)
        private val titleFont = Font("SansSerif", Font.BOLD, 28)
        private val subtitleFont = Font("SansSerif", Font.PLAIN, 17)
        private val headerFont = Font("SansSerif", Font.BOLD, 17)
        private val bodyFont = Font("SansSerif", Font.PLAIN, 16)
        private val displayDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
        private val fileDateFormatter = DateTimeFormatter.ofPattern("d.M")
    }
}
