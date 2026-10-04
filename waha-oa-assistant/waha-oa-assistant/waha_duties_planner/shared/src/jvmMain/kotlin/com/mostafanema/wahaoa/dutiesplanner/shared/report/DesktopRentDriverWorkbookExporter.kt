package com.mostafanema.wahaoa.dutiesplanner.shared.report

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FileOutputStream
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.apache.poi.ss.usermodel.BorderStyle
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.Font
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.usermodel.PrintSetup
import org.apache.poi.ss.usermodel.PageMargin
import org.apache.poi.ss.usermodel.VerticalAlignment
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.ss.util.RegionUtil
import org.apache.poi.xssf.usermodel.XSSFCellStyle
import org.apache.poi.xssf.usermodel.XSSFClientAnchor
import org.apache.poi.xssf.usermodel.XSSFColor
import org.apache.poi.xssf.usermodel.XSSFFont
import org.apache.poi.xssf.usermodel.XSSFWorkbook

class DesktopRentDriverWorkbookExporter(
    private val generator: RentDriverWorkbookGenerator = RentDriverWorkbookGenerator(),
) : RentDriverWorkbookExporter {
    override suspend fun export(data: RentDriverWorkbookData): String? {
        val selectedFile = chooseOutputFile(data) ?: return null
        val logo = javaClass.classLoader?.getResourceAsStream(LogoResource)?.use { it.readBytes() }
        withContext(Dispatchers.IO) {
            generator.generate(
                data = data,
                outputFile = selectedFile,
                generatedOn = java.time.LocalDate.now(),
                logoBytes = logo,
            )
        }
        return selectedFile.absolutePath
    }

    private fun chooseOutputFile(data: RentDriverWorkbookData): File? {
        val reportMonth = java.time.LocalDate.of(
            data.period.start.year,
            data.period.start.month.ordinal + 1,
            1,
        ).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        val suggestedName = "Rent Driver Report - $reportMonth.xlsx"
        val dialog = FileDialog(null as Frame?, "Export rent driver monthly report", FileDialog.SAVE).apply {
            file = suggestedName
            isVisible = true
        }
        val selectedName = dialog.file ?: return null
        val output = File(dialog.directory ?: ".", selectedName)
        return if (output.extension.equals("xlsx", ignoreCase = true)) output else File("${output.absolutePath}.xlsx")
    }

    private companion object {
        const val LogoResource = "waha_app_icon.png"
    }
}

class RentDriverWorkbookGenerator {
    fun generate(
        data: RentDriverWorkbookData,
        outputFile: File,
        generatedOn: java.time.LocalDate,
        logoBytes: ByteArray?,
    ) {
        require(data.drivers.isNotEmpty()) { "There are no rent drivers to include in the report." }
        outputFile.parentFile?.mkdirs()
        XSSFWorkbook().use { workbook ->
            val styles = WorkbookStyles(workbook)
            val sheetNames = createUniqueSheetNames(data.drivers)
            val orderedDrivers = data.drivers.sortedWith(compareBy<RentDriverDirectoryEntry> { it.displayOrder }.thenBy { it.englishName })
            val summarySheet = workbook.createSheet("Summary")
            orderedDrivers.forEach { driver -> workbook.createSheet(checkNotNull(sheetNames[driver.id])) }
            createSummarySheet(workbook, summarySheet, data, generatedOn, logoBytes, styles, sheetNames)
            orderedDrivers.forEach { driver ->
                    createDriverSheet(
                        workbook = workbook,
                        sheet = workbook.getSheet(checkNotNull(sheetNames[driver.id])),
                        data = data,
                        driver = driver,
                        generatedOn = generatedOn,
                        logoBytes = logoBytes,
                        styles = styles,
                    )
                }
            workbook.setActiveSheet(0)
            workbook.creationHelper.createFormulaEvaluator().evaluateAll()
            workbook.forceFormulaRecalculation = true
            FileOutputStream(outputFile).use(workbook::write)
        }
    }

    private fun createSummarySheet(
        workbook: XSSFWorkbook,
        sheet: org.apache.poi.xssf.usermodel.XSSFSheet,
        data: RentDriverWorkbookData,
        generatedOn: java.time.LocalDate,
        logoBytes: ByteArray?,
        styles: WorkbookStyles,
        sheetNames: Map<Long, String>,
    ) {
        configureSheet(sheet, landscape = true)
        addBrandHeader(
            workbook = workbook,
            sheet = sheet,
            title = "RENT DRIVER MONTHLY ATTENDANCE REPORT",
            subtitle = "SE Department  •  ${data.period.start} to ${data.period.endInclusive}",
            logoBytes = logoBytes,
            styles = styles,
            lastColumn = 8,
            accentBand = true,
        )

        val headings = listOf(
            "No.",
            "Driver name (EN)",
            "Driver name (AR)",
            "Car plate",
            "Total days",
            "Internal",
            "Baghdad",
            "Rest",
            "Absent",
        )
        val headerRow = sheet.createRow(SummaryHeaderRow)
        headerRow.heightInPoints = 28f
        headings.forEachIndexed { column, heading ->
            headerRow.createCell(column).apply {
                setCellValue(heading)
                cellStyle = styles.tableHeader
            }
        }

        val orderedDrivers = data.drivers.sortedWith(compareBy<RentDriverDirectoryEntry> { it.displayOrder }.thenBy { it.englishName })
        orderedDrivers.forEachIndexed { index, driver ->
            val row = sheet.createRow(SummaryHeaderRow + 1 + index)
            row.heightInPoints = 23f
            val driverSheet = formulaSheetName(checkNotNull(sheetNames[driver.id]))
            val values = listOf<Any>(index + 1, driver.englishName, driver.arabicName, driver.carPlateNumber)
            values.forEachIndexed { column, value ->
                row.createCell(column).apply {
                    when (value) {
                        is Int -> setCellValue(value.toDouble())
                        else -> setCellValue(value.toString())
                    }
                    cellStyle = if (index % 2 == 0) styles.body else styles.bodyAlternate
                }
            }
            listOf(
                "$driverSheet!A9",
                "$driverSheet!I9",
                "$driverSheet!E9",
                "$driverSheet!A9-$driverSheet!I9-$driverSheet!E9",
            ).forEachIndexed { formulaIndex, formula ->
                row.createCell(4 + formulaIndex).apply {
                    cellFormula = formula
                    cellStyle = if (index % 2 == 0) styles.number else styles.numberAlternate
                }
            }
            val driverRange = driverSheetRange(data.period)
            row.createCell(8).apply {
                cellFormula = "COUNTIF($driverSheet!F$driverRange,\"Absent\")"
                cellStyle = if (index % 2 == 0) styles.number else styles.numberAlternate
            }
        }

        val totalRowIndex = SummaryHeaderRow + 1 + orderedDrivers.size
        val totalRow = sheet.createRow(totalRowIndex)
        totalRow.heightInPoints = 26f
        sheet.addMergedRegion(CellRangeAddress(totalRowIndex, totalRowIndex, 0, 3))
        totalRow.createCell(0).apply {
            setCellValue("Department totals")
            cellStyle = styles.totalLabel
        }
        (4..8).forEach { column ->
            totalRow.createCell(column).apply {
                val firstDataExcelRow = SummaryHeaderRow + 2
                val lastDataExcelRow = SummaryHeaderRow + 1 + orderedDrivers.size
                cellFormula = "SUM(${columnName(column)}$firstDataExcelRow:${columnName(column)}$lastDataExcelRow)"
                cellStyle = styles.totalNumber
            }
        }

        val footerRowIndex = totalRowIndex + 3
        addVisibleFooter(sheet, footerRowIndex, 8, generatedOn, styles)
        sheet.setAutoFilter(CellRangeAddress(SummaryHeaderRow, SummaryHeaderRow + orderedDrivers.size, 0, 8))
        setColumnWidths(sheet, listOf(7, 25, 24, 14, 14, 12, 12, 12, 12))
        workbook.setPrintArea(workbook.getSheetIndex(sheet), 0, 8, 0, footerRowIndex)
        applyPageFooter(sheet, generatedOn)
    }

    private fun createDriverSheet(
        workbook: XSSFWorkbook,
        sheet: org.apache.poi.xssf.usermodel.XSSFSheet,
        data: RentDriverWorkbookData,
        driver: RentDriverDirectoryEntry,
        generatedOn: java.time.LocalDate,
        logoBytes: ByteArray?,
        styles: WorkbookStyles,
    ) {
        configureSheet(sheet, landscape = false)
        addBrandHeader(
            workbook = workbook,
            sheet = sheet,
            title = "RENT DRIVER ATTENDANCE",
            subtitle = "SE Department  •  ${data.period.start} to ${data.period.endInclusive}",
            logoBytes = logoBytes,
            styles = styles,
            lastColumn = 7,
            accentBand = false,
        )

        val recordsByDate = data.history.filter { it.driverId == driver.id }.associateBy { it.date }
        val metadata = listOf(
            "Name (EN)" to driver.englishName,
            "Name (AR)" to driver.arabicName,
            "Car plate" to driver.carPlateNumber,
            "Phone" to driver.phone.ifBlank { "—" },
        )
        metadata.forEachIndexed { index, (label, value) ->
            val labelColumn = index * 2
            sheet.getRow(MetadataRow).createCell(labelColumn).apply {
                setCellValue(label)
                cellStyle = styles.driverMetadataLabel
            }
            sheet.getRow(MetadataRow).createCell(labelColumn + 1).apply {
                setCellValue(value)
                cellStyle = styles.driverMetadataValue
            }
        }

        val firstDataExcelRow = DetailHeaderRow + 2
        val lastDataExcelRow = firstDataExcelRow + data.period.dates.size - 1
        val internalDays = recordsByDate.values.count {
            it.dutyStatus == RentDutyStatus.ON_DUTY && it.dutyType == RentDutyType.INTERNAL
        }
        val summary = listOf(
            Triple("Total days", 0..3, "COUNTIF(F$firstDataExcelRow:F$lastDataExcelRow,\"Attend\")+COUNTIF(F$firstDataExcelRow:F$lastDataExcelRow,\"Baghdad\")"),
            Triple("Baghdad days", 4..7, "COUNTIF(F$firstDataExcelRow:F$lastDataExcelRow,\"Baghdad\")"),
        )
        summary.forEach { (label, range, formula) ->
            sheet.getRow(SummaryLabelRow).createCell(range.first).apply {
                setCellValue(label)
                cellStyle = styles.driverSummaryLabel
            }
            sheet.getRow(SummaryValueRow).createCell(range.first).apply {
                cellFormula = formula
                cellStyle = styles.driverSummaryValue
            }
            addMergedRegionWithBorder(sheet, CellRangeAddress(SummaryLabelRow, SummaryLabelRow, range.first, range.last))
            addMergedRegionWithBorder(sheet, CellRangeAddress(SummaryValueRow, SummaryValueRow, range.first, range.last))
        }
        sheet.getRow(SummaryValueRow).createCell(InternalCountColumn).setCellValue(internalDays.toDouble())
        sheet.setColumnHidden(InternalCountColumn, true)

        val headings = listOf("No.", "Date", "Day", "Attendance")
        val headerRow = sheet.createRow(DetailHeaderRow)
        headerRow.heightInPoints = 28f
        headings.forEachIndexed { column, heading ->
            val range = DriverTableColumnRanges[column]
            if (range.first != range.last) {
                addMergedRegionWithBorder(sheet, CellRangeAddress(DetailHeaderRow, DetailHeaderRow, range.first, range.last))
            }
            headerRow.createCell(range.first).apply {
                setCellValue(heading)
                cellStyle = styles.driverTableHeader
            }
        }

        data.period.dates.forEachIndexed { index, date ->
            val row = sheet.createRow(DetailHeaderRow + 1 + index)
            row.heightInPoints = 23f
            val record = recordsByDate[date]
            val attendance = when {
                record?.dutyStatus == RentDutyStatus.ON_DUTY && record.dutyType == RentDutyType.BAGHDAD -> "Baghdad"
                record?.dutyStatus == RentDutyStatus.ON_DUTY || record?.dutyStatus == RentDutyStatus.ON_REST -> "Attend"
                record?.dutyStatus == RentDutyStatus.ABSENT -> "Absent"
                else -> ""
            }
            row.createCell(DriverTableColumnRanges[0].first).apply {
                setCellValue((index + 1).toDouble())
                cellStyle = styles.driverNumber
            }
            val dateRange = DriverTableColumnRanges[1]
            addMergedRegionWithBorder(sheet, CellRangeAddress(row.rowNum, row.rowNum, dateRange.first, dateRange.last))
            row.createCell(dateRange.first).apply {
                setCellValue(java.time.LocalDate.of(date.year, date.month.ordinal + 1, date.day))
                cellStyle = styles.driverDate
            }
            val dayRange = DriverTableColumnRanges[2]
            addMergedRegionWithBorder(sheet, CellRangeAddress(row.rowNum, row.rowNum, dayRange.first, dayRange.last))
            row.createCell(dayRange.first).apply {
                setCellValue(date.dayOfWeek.displayName())
                cellStyle = styles.driverBody
            }
            val attendanceRange = DriverTableColumnRanges[3]
            addMergedRegionWithBorder(sheet, CellRangeAddress(row.rowNum, row.rowNum, attendanceRange.first, attendanceRange.last))
            row.createCell(attendanceRange.first).apply {
                setCellValue(attendance)
                cellStyle = styles.driverAttendance
            }
        }

        val totalRowIndex = DetailHeaderRow + 1 + data.period.dates.size
        val totalRow = sheet.createRow(totalRowIndex)
        addMergedRegionWithBorder(sheet, CellRangeAddress(totalRowIndex, totalRowIndex, 0, 4))
        totalRow.createCell(0).apply {
            setCellValue("Total days")
            cellStyle = styles.driverTotalLabel
        }
        addMergedRegionWithBorder(sheet, CellRangeAddress(totalRowIndex, totalRowIndex, 5, 7))
        totalRow.createCell(5).apply {
            cellFormula = "COUNTIF(F$firstDataExcelRow:F$lastDataExcelRow,\"Attend\")+COUNTIF(F$firstDataExcelRow:F$lastDataExcelRow,\"Baghdad\")"
            cellStyle = styles.driverTotalNumber
        }

        addVisibleFooter(sheet, totalRowIndex + 3, 7, generatedOn, styles)
        setColumnWidths(sheet, listOf(9, 11, 9, 14, 9, 11, 9, 11))
        workbook.setPrintArea(workbook.getSheetIndex(sheet), 0, 7, 0, totalRowIndex + 3)
        applyPageFooter(sheet, generatedOn)
    }

    private fun addBrandHeader(
        workbook: XSSFWorkbook,
        sheet: org.apache.poi.xssf.usermodel.XSSFSheet,
        title: String,
        subtitle: String,
        logoBytes: ByteArray?,
        styles: WorkbookStyles,
        lastColumn: Int,
        accentBand: Boolean,
    ) {
        repeat(4) { rowIndex -> sheet.createRow(rowIndex).heightInPoints = 24f }
        (0..2).forEach { row -> sheet.addMergedRegion(CellRangeAddress(row, row, 2, lastColumn)) }
        sheet.getRow(0).createCell(2).apply {
            setCellValue("WAHA OIL COMPANY")
            cellStyle = styles.companyTitle
        }
        sheet.getRow(1).createCell(2).apply {
            setCellValue(title)
            cellStyle = styles.reportTitle
        }
        sheet.getRow(2).createCell(2).apply {
            setCellValue(subtitle)
            cellStyle = styles.reportSubtitle
        }
        (0..lastColumn).forEach { column ->
            sheet.getRow(3).createCell(column).apply {
                setCellValue("")
                cellStyle = if (accentBand) styles.accent else styles.headerSpacer
            }
        }
        logoBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
            val pictureIndex = workbook.addPicture(bytes, Workbook.PICTURE_TYPE_PNG)
            val anchor = XSSFClientAnchor(0, 0, 0, 0, 0, 0, 2, 3)
            sheet.createDrawingPatriarch().createPicture(anchor, pictureIndex)
        }
        repeat(lastColumn + 1) { column -> sheet.setColumnWidth(column, 14 * 256) }
        sheet.createRow(MetadataRow).heightInPoints = 25f
        sheet.createRow(SummaryLabelRow).heightInPoints = 22f
        sheet.createRow(SummaryValueRow).heightInPoints = 29f
    }

    private fun addVisibleFooter(
        sheet: org.apache.poi.xssf.usermodel.XSSFSheet,
        rowIndex: Int,
        lastColumn: Int,
        generatedOn: java.time.LocalDate,
        styles: WorkbookStyles,
    ) {
        sheet.addMergedRegion(CellRangeAddress(rowIndex, rowIndex, 0, lastColumn))
        sheet.createRow(rowIndex).createCell(0).apply {
            setCellValue("SE Department  •  Managed By Mostafa Nema  •  Generated ${generatedOn.format(DisplayDate)}")
            cellStyle = styles.visibleFooter
        }
    }

    private fun configureSheet(sheet: org.apache.poi.xssf.usermodel.XSSFSheet, landscape: Boolean) {
        sheet.isDisplayGridlines = false
        sheet.setFitToPage(true)
        sheet.setHorizontallyCenter(true)
        sheet.isPrintGridlines = false
        sheet.printSetup.apply {
            this.landscape = landscape
            paperSize = PrintSetup.A4_PAPERSIZE
            fitWidth = 1
            fitHeight = 1
        }
        sheet.setMargin(PageMargin.LEFT, 0.3)
        sheet.setMargin(PageMargin.RIGHT, 0.3)
        sheet.setMargin(PageMargin.TOP, 0.45)
        sheet.setMargin(PageMargin.BOTTOM, 0.55)
    }

    private fun applyPageFooter(sheet: org.apache.poi.xssf.usermodel.XSSFSheet, generatedOn: java.time.LocalDate) {
        sheet.footer.left = "SE Department"
        sheet.footer.center = "Managed By Mostafa Nema"
        sheet.footer.right = "${generatedOn.format(DisplayDate)}  •  Page &P of &N"
    }

    private fun setColumnWidths(sheet: org.apache.poi.xssf.usermodel.XSSFSheet, widths: List<Int>) {
        widths.forEachIndexed { index, width -> sheet.setColumnWidth(index, width * 256) }
    }

    private fun addMergedRegionWithBorder(
        sheet: org.apache.poi.xssf.usermodel.XSSFSheet,
        range: CellRangeAddress,
    ) {
        sheet.addMergedRegion(range)
        RegionUtil.setBorderTop(BorderStyle.THIN, range, sheet)
        RegionUtil.setBorderBottom(BorderStyle.THIN, range, sheet)
        RegionUtil.setBorderLeft(BorderStyle.THIN, range, sheet)
        RegionUtil.setBorderRight(BorderStyle.THIN, range, sheet)
    }

    private fun createUniqueSheetNames(drivers: List<RentDriverDirectoryEntry>): Map<Long, String> {
        val used = mutableSetOf("summary")
        return drivers.sortedWith(compareBy<RentDriverDirectoryEntry> { it.displayOrder }.thenBy { it.englishName })
            .associate { driver ->
                val base = driver.englishName
                    .replace(Regex("[\\\\/?*\\[\\]:]"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .ifBlank { "Driver ${driver.id}" }
                var suffix = 1
                var candidate = base.take(31)
                while (!used.add(candidate.lowercase())) {
                    suffix += 1
                    val ending = " ($suffix)"
                    candidate = base.take(31 - ending.length) + ending
                }
                driver.id to candidate
            }
    }

    private fun formulaSheetName(sheetName: String): String = "'${sheetName.replace("'", "''")}'"
    private fun driverSheetRange(period: com.mostafanema.wahaoa.dutiesplanner.shared.domain.PlannerTimesheetPeriod): String {
        val first = DetailHeaderRow + 2
        val last = first + period.dates.size - 1
        return "$first:F$last"
    }
    private fun columnName(column: Int): String = ('A'.code + column).toChar().toString()
    private fun DayOfWeek.displayName(): String = name.lowercase().replaceFirstChar(Char::uppercase)

    private companion object {
        const val MetadataRow = 5
        const val SummaryLabelRow = 7
        const val SummaryValueRow = 8
        const val DetailHeaderRow = 10
        const val SummaryHeaderRow = 6
        const val InternalCountColumn = 8
        val DriverTableColumnRanges = listOf(0..0, 1..2, 3..4, 5..7)
        val DisplayDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy")
    }
}

private class WorkbookStyles(private val workbook: XSSFWorkbook) {
    private val darkGreen = XSSFColor(byteArrayOf(0x18, 0x4F, 0x35), null)
    private val green = XSSFColor(byteArrayOf(0x2D, 0x6A, 0x4B), null)
    private val alternate = XSSFColor(byteArrayOf(0xF5.toByte(), 0xF8.toByte(), 0xF6.toByte()), null)
    private val gold = XSSFColor(byteArrayOf(0xD4.toByte(), 0xA8.toByte(), 0x43), null)

    val companyTitle = style(font(size = 18, bold = true, color = IndexedColors.WHITE.index), fill = darkGreen, alignment = HorizontalAlignment.CENTER)
    val reportTitle = style(font(size = 13, bold = true, color = IndexedColors.WHITE.index), fill = darkGreen, alignment = HorizontalAlignment.CENTER)
    val reportSubtitle = style(font(size = 11, color = IndexedColors.WHITE.index), fill = green, alignment = HorizontalAlignment.CENTER)
    val accent = style(fill = gold)
    val headerSpacer = style()
    val tableHeader = style(font(bold = true, color = IndexedColors.WHITE.index), fill = darkGreen, alignment = HorizontalAlignment.CENTER, bordered = true, wrap = true)
    val body = style(alignment = HorizontalAlignment.LEFT, bordered = true)
    val bodyAlternate = style(fill = alternate, alignment = HorizontalAlignment.LEFT, bordered = true)
    val number = style(alignment = HorizontalAlignment.CENTER, bordered = true, numberFormat = "0")
    val numberAlternate = style(fill = alternate, alignment = HorizontalAlignment.CENTER, bordered = true, numberFormat = "0")
    val totalLabel = style(font(bold = true, color = IndexedColors.WHITE.index), fill = green, alignment = HorizontalAlignment.RIGHT, bordered = true)
    val totalNumber = style(font(bold = true, color = IndexedColors.WHITE.index), fill = green, alignment = HorizontalAlignment.CENTER, bordered = true, numberFormat = "0")
    val visibleFooter = style(font(size = 9, italic = true, color = IndexedColors.GREY_50_PERCENT.index), alignment = HorizontalAlignment.CENTER)
    val driverMetadataLabel = style(font(bold = true, color = IndexedColors.DARK_GREEN.index), alignment = HorizontalAlignment.CENTER, bordered = true)
    val driverMetadataValue = style(alignment = HorizontalAlignment.LEFT, bordered = true)
    val driverSummaryLabel = style(font(bold = true, color = IndexedColors.DARK_GREEN.index), alignment = HorizontalAlignment.CENTER, bordered = true)
    val driverSummaryValue = style(font(size = 16, bold = true, color = IndexedColors.DARK_GREEN.index), alignment = HorizontalAlignment.CENTER, bordered = true, numberFormat = "0")
    val driverTableHeader = style(font(bold = true, color = IndexedColors.DARK_GREEN.index), alignment = HorizontalAlignment.CENTER, bordered = true)
    val driverNumber = style(alignment = HorizontalAlignment.CENTER, bordered = true, numberFormat = "0")
    val driverDate = style(alignment = HorizontalAlignment.CENTER, bordered = true, numberFormat = "dd-mmm-yyyy")
    val driverBody = style(alignment = HorizontalAlignment.LEFT, bordered = true)
    val driverAttendance = style(font(bold = true), alignment = HorizontalAlignment.CENTER, bordered = true)
    val driverTotalLabel = style(font(bold = true, color = IndexedColors.DARK_GREEN.index), alignment = HorizontalAlignment.RIGHT, bordered = true)
    val driverTotalNumber = style(font(bold = true, color = IndexedColors.DARK_GREEN.index), alignment = HorizontalAlignment.CENTER, bordered = true, numberFormat = "0")

    private fun font(
        size: Short = 10,
        bold: Boolean = false,
        italic: Boolean = false,
        color: Short = IndexedColors.BLACK.index,
    ): Font = workbook.createFont().apply {
        fontName = "Aptos"
        fontHeightInPoints = size
        this.bold = bold
        this.italic = italic
        this.color = color
    }

    private fun style(
        font: Font? = null,
        fill: XSSFColor? = null,
        alignment: HorizontalAlignment = HorizontalAlignment.LEFT,
        bordered: Boolean = false,
        wrap: Boolean = false,
        numberFormat: String? = null,
    ): XSSFCellStyle = workbook.createCellStyle().apply {
        font?.let(::setFont)
        fill?.let {
            setFillForegroundColor(it)
            fillPattern = FillPatternType.SOLID_FOREGROUND
        }
        this.alignment = alignment
        verticalAlignment = VerticalAlignment.CENTER
        wrapText = wrap
        if (bordered) {
            borderTop = BorderStyle.THIN
            borderBottom = BorderStyle.THIN
            borderLeft = BorderStyle.THIN
            borderRight = BorderStyle.THIN
            val borderColor = IndexedColors.GREY_25_PERCENT.index
            topBorderColor = borderColor
            bottomBorderColor = borderColor
            leftBorderColor = borderColor
            rightBorderColor = borderColor
        }
        numberFormat?.let { dataFormat = workbook.createDataFormat().getFormat(it) }
    }
}
