package com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerHolidayEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.DriverDeleteResult
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverLeaveEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.PlannerRepository
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.PlannerTimesheetPeriod
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.completedRegularDutyDays
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.isDefaultWeekend
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.requiredRegularDutyDays
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.toCalendarMonthPeriod
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.toPlannerTimesheetPeriod
import com.mostafanema.wahaoa.dutiesplanner.shared.report.RentDriverWorkbookData
import com.mostafanema.wahaoa.dutiesplanner.shared.report.RentDriverWorkbookExporter
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerSpacing
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.settings.PlannerDatePicker
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

@Composable
fun DriversListRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    selectedDate: LocalDate,
    rentDriverWorkbookExporter: RentDriverWorkbookExporter?,
    onBack: () -> Unit,
    onDriverSelected: (DriverSelection) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editorCategory by remember { mutableStateOf<DriverCategory?>(null) }
    var reorderingCategory by remember { mutableStateOf<DriverCategory?>(null) }
    var mutationError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val wahaPeriod = remember(selectedDate) { selectedDate.toPlannerTimesheetPeriod() }
    val rentPeriod = remember(selectedDate) { selectedDate.toCalendarMonthPeriod() }
    val wahaDrivers by remember(wahaPeriod, selectedDate) {
        dao.observeWahaDriverDirectory(wahaPeriod.start, wahaPeriod.endInclusive, selectedDate)
    }.collectAsState(emptyList())
    val rentDrivers by remember(rentPeriod) {
        dao.observeRentDriverDirectory(rentPeriod.start, rentPeriod.endInclusive)
    }.collectAsState(emptyList())
    val holidays by remember(wahaPeriod) {
        dao.observeHolidays(wahaPeriod.start, wahaPeriod.endInclusive)
    }.collectAsState(emptyList())
    val availableRentMonthKeys by remember(dao) {
        dao.observeRentHistoryMonthKeys()
    }.collectAsState(emptyList())
    val availableRentReportPeriods = remember(availableRentMonthKeys) {
        availableRentMonthKeys.mapNotNull(::calendarMonthPeriodFromKey)
    }
    var isExportingRentReport by remember { mutableStateOf(false) }
    var exportedReportPath by remember { mutableStateOf<String?>(null) }
    var showRentReportMonthPicker by remember { mutableStateOf(false) }
    var selectedRentReportPeriod by remember { mutableStateOf<PlannerTimesheetPeriod?>(null) }

    DriversListScreen(
        wahaDrivers = wahaDrivers,
        rentDrivers = rentDrivers,
        wahaPeriod = wahaPeriod,
        rentPeriod = rentPeriod,
        holidays = holidays,
        onBack = onBack,
        onDriverSelected = onDriverSelected,
        onAddDriver = { editorCategory = it },
        onReorderDrivers = { reorderingCategory = it },
        canExportRentReport = rentDriverWorkbookExporter != null && availableRentReportPeriods.isNotEmpty(),
        isExportingRentReport = isExportingRentReport,
        onExportRentReport = {
            selectedRentReportPeriod = availableRentReportPeriods.firstOrNull()
            showRentReportMonthPicker = true
        },
        modifier = modifier,
    )

    if (showRentReportMonthPicker) {
        RentReportMonthDialog(
            periods = availableRentReportPeriods,
            selectedPeriod = selectedRentReportPeriod,
            onPeriodSelected = { selectedRentReportPeriod = it },
            onDismiss = { showRentReportMonthPicker = false },
            onExport = {
                val exporter = rentDriverWorkbookExporter ?: return@RentReportMonthDialog
                val reportPeriod = selectedRentReportPeriod ?: return@RentReportMonthDialog
                showRentReportMonthPicker = false
                isExportingRentReport = true
                scope.launch {
                    runCatching {
                        val reportDrivers = dao.observeRentDriverDirectory(
                            reportPeriod.start,
                            reportPeriod.endInclusive,
                        ).first()
                        val reportHistory = dao.observeRentHistory(
                            reportPeriod.start,
                            reportPeriod.endInclusive,
                        ).first()
                        val reportHolidays = dao.observeHolidays(
                            reportPeriod.start,
                            reportPeriod.endInclusive,
                        ).first()
                        exporter.export(
                            RentDriverWorkbookData(
                                period = reportPeriod,
                                drivers = reportDrivers,
                                history = reportHistory,
                                holidays = reportHolidays,
                            ),
                        )
                    }.onSuccess { path ->
                        exportedReportPath = path
                    }.onFailure { error ->
                        mutationError = error.message ?: "The Excel report could not be created."
                    }
                    isExportingRentReport = false
                }
            },
        )
    }

    editorCategory?.let { category ->
        DriverEditorDialog(
            draft = DriverEditorDraft(category = category),
            onDismiss = { editorCategory = null },
            onSave = { draft ->
                scope.launch {
                    runCatching {
                        when (draft.category) {
                            DriverCategory.WAHA -> repository.saveWahaDriver(
                                draft.copy(
                                    displayOrder = (wahaDrivers.maxOfOrNull { it.displayOrder } ?: -1) + 1,
                                ).toWahaEntity(),
                            )
                            DriverCategory.RENT -> repository.saveRentDriver(
                                draft.copy(
                                    displayOrder = (rentDrivers.maxOfOrNull { it.displayOrder } ?: -1) + 1,
                                ).toRentEntity(),
                            )
                        }
                    }.onSuccess {
                        editorCategory = null
                    }.onFailure { error ->
                        mutationError = error.message ?: "The driver could not be saved."
                    }
                }
            },
        )
    }
    reorderingCategory?.let { category ->
        val items = when (category) {
            DriverCategory.WAHA -> wahaDrivers.map {
                DriverOrderItem(it.id, it.englishName, "Waha ID ${it.wahaId}")
            }
            DriverCategory.RENT -> rentDrivers.map {
                DriverOrderItem(it.id, it.englishName, "Car ${it.carPlateNumber}")
            }
        }
        DriverOrderDialog(
            category = category,
            initialDrivers = items,
            onDismiss = { reorderingCategory = null },
            onSave = { orderedDrivers ->
                scope.launch {
                    runCatching {
                        when (category) {
                            DriverCategory.WAHA -> {
                                val byId = wahaDrivers.associateBy { it.id }
                                repository.saveWahaDriverOrder(
                                    orderedDrivers.mapNotNull { byId[it.id]?.toEntity() },
                                )
                            }
                            DriverCategory.RENT -> {
                                val byId = rentDrivers.associateBy { it.id }
                                repository.saveRentDriverOrder(
                                    orderedDrivers.mapNotNull { byId[it.id]?.toEntity() },
                                )
                            }
                        }
                    }.onSuccess {
                        reorderingCategory = null
                    }.onFailure { error ->
                        mutationError = error.message ?: "The driver order could not be saved."
                    }
                }
            },
        )
    }
    mutationError?.let { message ->
        DriverMutationErrorDialog(message = message, onDismiss = { mutationError = null })
    }
    exportedReportPath?.let { path ->
        AlertDialog(
            onDismissRequest = { exportedReportPath = null },
            icon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
            title = { Text("Monthly report created") },
            text = { Text("The rent-driver workbook was saved to:\n$path") },
            confirmButton = {
                TextButton(onClick = { exportedReportPath = null }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun RentReportMonthDialog(
    periods: List<PlannerTimesheetPeriod>,
    selectedPeriod: PlannerTimesheetPeriod?,
    onPeriodSelected: (PlannerTimesheetPeriod) -> Unit,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
        title = { Text("Select report month") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                Text(
                    "Only months containing saved rent-driver data are available. Reports run from day 1 to the end of the selected month.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall),
                ) {
                    items(periods, key = { it.start.toString() }) { reportPeriod ->
                        FilterChip(
                            selected = reportPeriod == selectedPeriod,
                            onClick = { onPeriodSelected(reportPeriod) },
                            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
                            label = {
                                Text(
                                    "${reportPeriod.start.month.displayName()} ${reportPeriod.start.year}  •  " +
                                        "1–${reportPeriod.endInclusive.day} ${reportPeriod.start.month.shortName()}",
                                )
                            },
                            leadingIcon = if (reportPeriod == selectedPeriod) {
                                { Icon(Icons.Default.EventAvailable, contentDescription = null) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onExport, enabled = selectedPeriod != null) { Text("Export Excel") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DriversListScreen(
    wahaDrivers: List<WahaDriverDirectoryEntry>,
    rentDrivers: List<RentDriverDirectoryEntry>,
    wahaPeriod: PlannerTimesheetPeriod,
    rentPeriod: PlannerTimesheetPeriod,
    holidays: List<PlannerHolidayEntity>,
    onBack: () -> Unit,
    onDriverSelected: (DriverSelection) -> Unit,
    onAddDriver: (DriverCategory) -> Unit,
    onReorderDrivers: (DriverCategory) -> Unit,
    canExportRentReport: Boolean,
    isExportingRentReport: Boolean,
    onExportRentReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var category by remember { mutableStateOf(DriverCategory.WAHA) }
    var query by remember { mutableStateOf("") }
    val requiredDays = remember(wahaPeriod, holidays) {
        wahaPeriod.requiredRegularDutyDays(holidays.mapTo(mutableSetOf()) { it.date })
    }
    val normalizedQuery = query.trim()
    val visibleWaha = remember(wahaDrivers, normalizedQuery) {
        wahaDrivers.filter { driver ->
            normalizedQuery.isEmpty() || listOf(driver.englishName, driver.arabicName, driver.wahaId)
                .any { it.contains(normalizedQuery, ignoreCase = true) }
        }
    }
    val visibleRent = remember(rentDrivers, normalizedQuery) {
        rentDrivers.filter { driver ->
            normalizedQuery.isEmpty() || listOf(driver.englishName, driver.arabicName, driver.carPlateNumber)
                .any { it.contains(normalizedQuery, ignoreCase = true) }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DriversTopBar(
                title = "Drivers",
                subtitle = if (category == DriverCategory.WAHA) {
                    "${shortDate(wahaPeriod.start)} – ${shortDate(wahaPeriod.endInclusive)}"
                } else {
                    "${rentPeriod.start.month.displayName()} ${rentPeriod.start.year}  •  " +
                        "${shortDate(rentPeriod.start)} – ${shortDate(rentPeriod.endInclusive)}"
                },
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { onAddDriver(category) },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = if (category == DriverCategory.WAHA) "Add Waha driver" else "Add rent driver")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = PlannerSpacing.medium, vertical = PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            stickyHeader(key = "directory-controls") {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 900.dp),
                    color = MaterialTheme.colorScheme.background,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(bottom = PlannerSpacing.small),
                        verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                    ) {
                        DriverCategoryTabs(category = category, onCategorySelected = { category = it })
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Search drivers") },
                            placeholder = {
                                Text(if (category == DriverCategory.WAHA) "Name or Waha ID" else "Name or car plate")
                            },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        )
                    }
                }
            }

            item(key = "driver-order-${category.name}") {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 900.dp),
                    verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                ) {
                    if (category == DriverCategory.RENT && canExportRentReport) {
                        Button(
                            onClick = onExportRentReport,
                            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
                            enabled = !isExportingRentReport,
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null)
                            Spacer(Modifier.width(PlannerSpacing.small))
                            Text(if (isExportingRentReport) "Creating Excel report…" else "Export monthly Excel report")
                        }
                    }
                    OutlinedButton(
                        onClick = { onReorderDrivers(category) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.SwapVert, contentDescription = null)
                        Spacer(Modifier.width(PlannerSpacing.small))
                        Text(if (category == DriverCategory.WAHA) "Rearrange Waha drivers" else "Rearrange rent drivers")
                    }
                }
            }

            if (category == DriverCategory.WAHA) {
                if (visibleWaha.isEmpty()) {
                    item(key = "empty-waha") { EmptyDriversMessage("No Waha drivers match this search.") }
                }
                items(visibleWaha, key = { "waha-${it.id}" }) { driver ->
                    WahaDriverRow(
                        driver = driver,
                        requiredDays = requiredDays,
                        onClick = { onDriverSelected(DriverSelection(DriverCategory.WAHA, driver.id)) },
                        modifier = Modifier.widthIn(max = 900.dp),
                    )
                }
            } else {
                if (visibleRent.isEmpty()) {
                    item(key = "empty-rent") { EmptyDriversMessage("No rent drivers match this search.") }
                }
                items(visibleRent, key = { "rent-${it.id}" }) { driver ->
                    RentDriverRow(
                        driver = driver,
                        onClick = { onDriverSelected(DriverSelection(DriverCategory.RENT, driver.id)) },
                        modifier = Modifier.widthIn(max = 900.dp),
                    )
                }
            }
            item(key = "directory-footer") { Spacer(Modifier.height(PlannerSpacing.large)) }
        }
    }
}

@Composable
fun DriverDetailsRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    selection: DriverSelection,
    selectedDate: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editorDraft by remember { mutableStateOf<DriverEditorDraft?>(null) }
    var deleteDraft by remember { mutableStateOf<DriverEditorDraft?>(null) }
    var mutationError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val wahaPeriod = remember(selectedDate) { selectedDate.toPlannerTimesheetPeriod() }
    val wahaHolidays by remember(wahaPeriod) {
        dao.observeHolidays(wahaPeriod.start, wahaPeriod.endInclusive)
    }.collectAsState(emptyList())

    when (selection.category) {
        DriverCategory.WAHA -> {
            val drivers by remember(wahaPeriod, selectedDate) {
                dao.observeWahaDriverDirectory(wahaPeriod.start, wahaPeriod.endInclusive, selectedDate)
            }.collectAsState(emptyList())
            val driver = drivers.firstOrNull { candidate ->
                selection.wahaId?.let { candidate.wahaId == it } ?: (candidate.id == selection.id)
            }
            driver?.let {
                val history by remember(it.id, wahaPeriod) {
                    dao.observeWahaHistory(it.id, wahaPeriod.start, wahaPeriod.endInclusive)
                }.collectAsState(emptyList())
                val leaves by remember(it.id, wahaPeriod) {
                    dao.observeAllWahaDriverLeaves()
                }.collectAsState(emptyList())
                WahaDriverDetailsScreen(
                    driver = it,
                    history = history,
                    leaves = leaves.filter { leave -> leave.driverId == it.id && leave.date >= wahaPeriod.start && leave.date <= wahaPeriod.endInclusive },
                    allLeaves = leaves.filter { leave -> leave.driverId == it.id },
                    repository = repository,
                    holidays = wahaHolidays,
                    period = wahaPeriod,
                    selectedDate = selectedDate,
                    onBack = onBack,
                    onEdit = { editorDraft = it.toEditorDraft() },
                    onDelete = { deleteDraft = it.toEditorDraft() },
                    modifier = modifier,
                )
            } ?: LoadingDriverScreen(onBack = onBack, modifier = modifier)
        }

        DriverCategory.RENT -> {
            val rentPeriod = remember(selectedDate) { selectedDate.toCalendarMonthPeriod() }
            val rentHolidays by remember(rentPeriod) {
                dao.observeHolidays(rentPeriod.start, rentPeriod.endInclusive)
            }.collectAsState(emptyList())
            val drivers by remember(rentPeriod) {
                dao.observeRentDriverDirectory(rentPeriod.start, rentPeriod.endInclusive)
            }.collectAsState(emptyList())
            val history by remember(selection.id, rentPeriod) {
                dao.observeRentHistory(selection.id, rentPeriod.start, rentPeriod.endInclusive)
            }.collectAsState(emptyList())
            drivers.firstOrNull { it.id == selection.id }?.let { driver ->
                RentDriverDetailsScreen(
                    driver = driver,
                    history = history,
                    holidays = rentHolidays,
                    period = rentPeriod,
                    onBack = onBack,
                    onEdit = { editorDraft = it.toEditorDraft() },
                    onDelete = { deleteDraft = it.toEditorDraft() },
                    modifier = modifier,
                )
            } ?: LoadingDriverScreen(onBack = onBack, modifier = modifier)
        }
    }

    editorDraft?.let { draft ->
        DriverEditorDialog(
            draft = draft,
            onDismiss = { editorDraft = null },
            onSave = { updated ->
                scope.launch {
                    runCatching {
                        when (updated.category) {
                            DriverCategory.WAHA -> repository.saveWahaDriver(updated.toWahaEntity())
                            DriverCategory.RENT -> repository.saveRentDriver(updated.toRentEntity())
                        }
                    }.onSuccess {
                        editorDraft = null
                    }.onFailure { error ->
                        mutationError = error.message ?: "The driver could not be updated."
                    }
                }
            },
        )
    }
    deleteDraft?.let { draft ->
        DeleteDriverDialog(
            driverName = draft.englishName,
            onDismiss = { deleteDraft = null },
            onConfirm = {
                scope.launch {
                    val result = when (draft.category) {
                        DriverCategory.WAHA -> repository.deleteWahaDriver(draft.id)
                        DriverCategory.RENT -> repository.deleteRentDriver(draft.id)
                    }
                    deleteDraft = null
                    when (result) {
                        DriverDeleteResult.DELETED -> onBack()
                        DriverDeleteResult.HAS_HISTORY -> mutationError =
                            "This driver has attendance, duty, or leave history and cannot be deleted. Historical reports must remain intact."
                        DriverDeleteResult.NOT_FOUND -> mutationError = "This driver no longer exists."
                    }
                }
            },
        )
    }
    mutationError?.let { message ->
        DriverMutationErrorDialog(message = message, onDismiss = { mutationError = null })
    }
}

@Composable
private fun WahaDriverDetailsScreen(
    driver: WahaDriverDirectoryEntry,
    history: List<WahaAssignmentHistoryEntity>,
    leaves: List<WahaDriverLeaveEntity>,
    allLeaves: List<WahaDriverLeaveEntity>,
    repository: PlannerRepository,
    holidays: List<PlannerHolidayEntity>,
    period: PlannerTimesheetPeriod,
    selectedDate: LocalDate,
    onBack: () -> Unit,
    onEdit: (WahaDriverDirectoryEntry) -> Unit,
    onDelete: (WahaDriverDirectoryEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var section by remember { mutableStateOf(DriverDetailSection.ATTENDANCE) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }
    val holidayDates = holidays.mapTo(mutableSetOf()) { it.date }
    val requiredDays = period.requiredRegularDutyDays(holidayDates)
    val regularDates = history.filter { it.dutyType == WahaDutyType.ON_DUTY }.map { it.date }
    val completedDays = completedRegularDutyDays(regularDates, leaves.map { it.date })
    val overtimeDays = history.count { it.dutyType == WahaDutyType.OVERTIME }

    DriverDetailsLayout(
        title = "Driver details",
        englishName = driver.englishName,
        arabicName = driver.arabicName,
        identity = "Waha ID ${driver.wahaId}",
        availableText = if (driver.isOnLeave) "On approved leave" else "Available for planning",
        available = !driver.isOnLeave,
        section = section,
        onSectionSelected = { section = it },
        onBack = onBack,
        onEdit = { onEdit(driver) },
        onDelete = { onDelete(driver) },
        modifier = modifier,
    ) {
        item(key = "annual-leave-management") {
            DriverAnnualLeaves(driver.id, allLeaves, repository)
        }
        when (section) {
            DriverDetailSection.OVERVIEW -> {
                item(key = "waha-overview") {
                    DriverOverview(
                        rows = listOf(
                            OverviewRow("Waha ID", driver.wahaId, Icons.Default.Badge),
                            OverviewRow("Phone", driver.phone, Icons.Default.Phone),
                            OverviewRow("Current availability", if (driver.isOnLeave) "Approved leave on ${shortDate(selectedDate)}" else "No approved leave on ${shortDate(selectedDate)}", Icons.Default.EventAvailable),
                            OverviewRow("Timesheet period", "${shortDate(period.start)} – ${shortDate(period.endInclusive)}", Icons.Default.CalendarMonth),
                        ),
                    )
                }
            }

            DriverDetailSection.ATTENDANCE -> {
                item(key = "waha-metrics") {
                    Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                        DriverMetricGrid(
                            metrics = listOf(
                                DriverMetric("Credited", "$completedDays", "Regular + leave"),
                                DriverMetric("Overtime", "$overtimeDays", "Separate days"),
                                DriverMetric("Remaining", "${(requiredDays - completedDays).coerceAtLeast(0)}", "$requiredDays required"),
                            ),
                        )
                        DutyProgress(completed = completedDays, required = requiredDays)
                    }
                }
                item(key = "waha-calendar-title") {
                    DetailsSectionHeader("Attendance calendar", "Car plate is shown on worked days")
                }
                item(key = "waha-calendar") {
                    WahaAttendanceCalendar(
                        period = period,
                        history = history,
                        leaves = leaves,
                        holidays = holidays,
                        selectedDate = selectedDate,
                        onDaySelected = { selectedDay = it },
                    )
                }
                item(key = "overtime-note") {
                    InformationBanner("Overtime is displayed separately and never counts toward required regular-duty days.")
                }
            }

            DriverDetailSection.DUTIES -> {
                if (history.isEmpty()) {
                    item(key = "empty-waha-history") { EmptyDriversMessage("No assignments in this timesheet period.") }
                }
                items(history.sortedByDescending { it.date }, key = { "waha-duty-${it.id}" }) { duty ->
                    WahaDutyHistoryRow(duty)
                }
            }
        }
    }

    selectedDay?.let { date ->
        WahaDayDialog(
            date = date,
            assignment = history.firstOrNull { it.date == date },
            leave = leaves.any { it.date == date },
            holiday = holidays.firstOrNull { it.date == date },
            onDismiss = { selectedDay = null },
        )
    }
}

@Composable
private fun RentDriverDetailsScreen(
    driver: RentDriverDirectoryEntry,
    history: List<RentAssignmentHistoryEntity>,
    holidays: List<PlannerHolidayEntity>,
    period: PlannerTimesheetPeriod,
    onBack: () -> Unit,
    onEdit: (RentDriverDirectoryEntry) -> Unit,
    onDelete: (RentDriverDirectoryEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var section by remember { mutableStateOf(DriverDetailSection.ATTENDANCE) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }
    val onDuty = history.count { it.dutyStatus == RentDutyStatus.ON_DUTY }
    val internalDuty = history.count {
        it.dutyStatus == RentDutyStatus.ON_DUTY && it.dutyType == RentDutyType.INTERNAL
    }
    val baghdadDuty = history.count {
        it.dutyStatus == RentDutyStatus.ON_DUTY && it.dutyType == RentDutyType.BAGHDAD
    }
    val onRest = history.count { it.dutyStatus == RentDutyStatus.ON_REST }
    val absent = history.count { it.dutyStatus == RentDutyStatus.ABSENT }

    DriverDetailsLayout(
        title = "Driver details",
        englishName = driver.englishName,
        arabicName = driver.arabicName,
        identity = "Rent car ${driver.carPlateNumber}",
        availableText = "Rent driver",
        available = true,
        section = section,
        onSectionSelected = { section = it },
        onBack = onBack,
        onEdit = { onEdit(driver) },
        onDelete = { onDelete(driver) },
        modifier = modifier,
    ) {
        when (section) {
            DriverDetailSection.OVERVIEW -> {
                item(key = "rent-overview") {
                    DriverOverview(
                        rows = listOf(
                            OverviewRow("Car plate", driver.carPlateNumber, Icons.Default.LocalTaxi),
                            OverviewRow("Phone", driver.phone, Icons.Default.Phone),
                            OverviewRow("Assignment", "Car is permanently assigned to this driver", Icons.Default.DirectionsCar),
                            OverviewRow("Report period", "${shortDate(period.start)} – ${shortDate(period.endInclusive)}", Icons.Default.CalendarMonth),
                        ),
                    )
                }
            }

            DriverDetailSection.ATTENDANCE -> {
                item(key = "rent-metrics") {
                    DriverMetricGrid(
                        metrics = listOf(
                            DriverMetric("Internal", "$internalDuty", "Standard duty"),
                            DriverMetric("Baghdad", "$baghdadDuty", "Baghdad duty"),
                            DriverMetric("Attendance", "${onDuty + onRest}", "$onRest rest · $absent absent"),
                        ),
                    )
                }
                item(key = "rent-calendar-title") {
                    DetailsSectionHeader("Monthly attendance", "Car ${driver.carPlateNumber}")
                }
                item(key = "rent-calendar") {
                    RentAttendanceCalendar(
                        period = period,
                        history = history,
                        holidays = holidays,
                        onDaySelected = { selectedDay = it },
                    )
                }
                item(key = "rest-note") {
                    InformationBanner("On-rest days remain counted as attendance in the rent-driver monthly report.")
                }
            }

            DriverDetailSection.DUTIES -> {
                if (history.isEmpty()) {
                    item(key = "empty-rent-history") { EmptyDriversMessage("No attendance records in this period.") }
                }
                items(history.sortedByDescending { it.date }, key = { "rent-duty-${it.id}" }) { duty ->
                    RentDutyHistoryRow(duty)
                }
            }
        }
    }

    selectedDay?.let { date ->
        RentDayDialog(
            date = date,
            record = history.firstOrNull { it.date == date },
            carPlate = driver.carPlateNumber,
            holiday = holidays.firstOrNull { it.date == date },
            onDismiss = { selectedDay = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DriverDetailsLayout(
    title: String,
    englishName: String,
    arabicName: String,
    identity: String,
    availableText: String,
    available: Boolean,
    section: DriverDetailSection,
    onSectionSelected: (DriverDetailSection) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DriversTopBar(
                title = title,
                subtitle = identity,
                onBack = onBack,
                actions = {
                    IconButton(onClick = onEdit, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit driver")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete driver", tint = MaterialTheme.colorScheme.error)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = PlannerSpacing.medium, vertical = PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "driver-profile") {
                DriverProfileHeader(
                    englishName = englishName,
                    arabicName = arabicName,
                    identity = identity,
                    statusText = availableText,
                    available = available,
                    modifier = Modifier.widthIn(max = 900.dp),
                )
            }
            stickyHeader(key = "driver-detail-tabs") {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 900.dp),
                    color = MaterialTheme.colorScheme.background,
                    shadowElevation = 2.dp,
                ) {
                    DriverDetailTabs(
                        selected = section,
                        onSelected = onSectionSelected,
                        modifier = Modifier.padding(bottom = PlannerSpacing.small),
                    )
                }
            }
            content()
            item(key = "details-footer") { Spacer(Modifier.height(PlannerSpacing.large)) }
        }
    }
}

@Composable
private fun DriversTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = { Spacer(Modifier.size(48.dp)) },
) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PlannerSpacing.small, vertical = PlannerSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            actions()
        }
    }
}

@Composable
private fun DriverCategoryTabs(
    category: DriverCategory,
    onCategorySelected: (DriverCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DriverCategory.entries.forEach { item ->
            val selected = category == item
            Surface(
                modifier = Modifier.weight(1f).sizeIn(minHeight = 48.dp).clip(RoundedCornerShape(9.dp)).clickable { onCategorySelected(item) },
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                shape = RoundedCornerShape(9.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = PlannerSpacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        if (item == DriverCategory.WAHA) Icons.Default.Person else Icons.Default.LocalTaxi,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(PlannerSpacing.small))
                    Text(if (item == DriverCategory.WAHA) "Waha drivers" else "Rent drivers", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun WahaDriverRow(
    driver: WahaDriverDirectoryEntry,
    requiredDays: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val credited = (driver.regularDutyDays + driver.leaveDays).toInt()
    OutlinedCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            DriverAvatar(driver.englishName)
            Column(modifier = Modifier.weight(1f)) {
                Text(driver.englishName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${driver.arabicName} · ID ${driver.wahaId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill("$credited / $requiredDays regular", DriverTone.GREEN)
                        if (driver.overtimeDays > 0) StatusPill("${driver.overtimeDays} OT", DriverTone.ORANGE)
                    }
                    if (driver.isOnLeave) StatusPill("On leave", DriverTone.RED)
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RentDriverRow(
    driver: RentDriverDirectoryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            DriverAvatar(driver.englishName, rent = true)
            Column(modifier = Modifier.weight(1f)) {
                Text(driver.englishName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${driver.arabicName} · Car ${driver.carPlateNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                        StatusPill("${driver.internalDutyDays} internal", DriverTone.GREEN)
                        if (driver.baghdadDutyDays > 0) {
                            StatusPill("${driver.baghdadDutyDays} Baghdad", DriverTone.ORANGE)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                        StatusPill("${driver.onRestDays} rest", DriverTone.NEUTRAL)
                        if (driver.absentDays > 0) StatusPill("${driver.absentDays} absent", DriverTone.RED)
                    }
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DriverAvatar(name: String, rent: Boolean = false, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (rent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = name.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = if (rent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun DriverProfileHeader(
    englishName: String,
    arabicName: String,
    identity: String,
    statusText: String,
    available: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.large),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            DriverAvatar(englishName, modifier = Modifier.size(58.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(englishName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(arabicName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(identity, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(7.dp))
                StatusPill(statusText, if (available) DriverTone.GREEN else DriverTone.RED)
            }
        }
    }
}

@Composable
private fun DriverDetailTabs(
    selected: DriverDetailSection,
    onSelected: (DriverDetailSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DriverDetailSection.entries.forEach { section ->
            FilterChip(
                selected = selected == section,
                onClick = { onSelected(section) },
                label = { Text(section.displayName(), maxLines = 1) },
                modifier = Modifier.weight(1f).sizeIn(minHeight = 44.dp),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
            )
        }
    }
}

private data class DriverMetric(val label: String, val value: String, val context: String)

@Composable
private fun DriverMetricGrid(metrics: List<DriverMetric>, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().widthIn(max = 900.dp), horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
        metrics.forEach { metric ->
            OutlinedCard(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(PlannerSpacing.medium)) {
                    Text(metric.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(metric.label, style = MaterialTheme.typography.labelMedium)
                    Text(metric.context, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DutyProgress(completed: Int, required: Int, modifier: Modifier = Modifier) {
    val progress = if (required == 0) 0f else (completed.toFloat() / required).coerceIn(0f, 1f)
    OutlinedCard(modifier = modifier.fillMaxWidth().widthIn(max = 900.dp)) {
        Column(modifier = Modifier.padding(PlannerSpacing.medium), verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Required-duty progress", style = MaterialTheme.typography.labelMedium)
                Text("$completed of $required days", style = MaterialTheme.typography.labelMedium)
            }
            Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(modifier = Modifier.fillMaxWidth(progress).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
private fun WahaAttendanceCalendar(
    period: PlannerTimesheetPeriod,
    history: List<WahaAssignmentHistoryEntity>,
    leaves: List<WahaDriverLeaveEntity>,
    holidays: List<PlannerHolidayEntity>,
    selectedDate: LocalDate,
    onDaySelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val assignments = history.associateBy { it.date }
    val leaveDates = leaves.mapTo(mutableSetOf()) { it.date }
    val holidayDates = holidays.mapTo(mutableSetOf()) { it.date }
    AttendanceCalendarFrame(modifier = modifier) {
        CalendarCells(period) { date ->
            val assignment = assignments[date]
            val tone = when {
                date in leaveDates -> CalendarTone.LEAVE
                assignment?.dutyType == WahaDutyType.ON_DUTY -> CalendarTone.REGULAR
                assignment?.dutyType == WahaDutyType.OVERTIME -> CalendarTone.OVERTIME
                date in holidayDates -> CalendarTone.HOLIDAY
                date.isDefaultWeekend() -> CalendarTone.WEEKEND
                else -> CalendarTone.EMPTY
            }
            CalendarDayCell(
                date = date,
                secondaryText = assignment?.carPlateSnapshot,
                tone = tone,
                selected = date == selectedDate,
                onClick = { onDaySelected(date) },
            )
        }
        CalendarLegend(waha = true)
    }
}

@Composable
private fun RentAttendanceCalendar(
    period: PlannerTimesheetPeriod,
    history: List<RentAssignmentHistoryEntity>,
    holidays: List<PlannerHolidayEntity>,
    onDaySelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val records = history.associateBy { it.date }
    val holidayDates = holidays.mapTo(mutableSetOf()) { it.date }
    AttendanceCalendarFrame(modifier = modifier) {
        CalendarCells(period) { date ->
            val record = records[date]
            val tone = when (record?.dutyStatus) {
                RentDutyStatus.ON_DUTY -> when (record.dutyType) {
                    RentDutyType.BAGHDAD -> CalendarTone.BAGHDAD
                    RentDutyType.INTERNAL, null -> CalendarTone.INTERNAL
                }
                RentDutyStatus.ON_REST -> CalendarTone.REST
                RentDutyStatus.ABSENT -> CalendarTone.LEAVE
                null -> if (date in holidayDates) CalendarTone.HOLIDAY else CalendarTone.EMPTY
            }
            CalendarDayCell(
                date = date,
                secondaryText = when (record?.dutyType) {
                    RentDutyType.BAGHDAD -> "BGD"
                    RentDutyType.INTERNAL -> "INT"
                    null -> null
                },
                tone = tone,
                selected = false,
                onClick = { onDaySelected(date) },
            )
        }
        CalendarLegend(waha = false)
    }
}

@Composable
private fun AttendanceCalendarFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth().widthIn(max = 900.dp)) {
        Column(modifier = Modifier.padding(PlannerSpacing.medium), verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { day ->
                    Text(day, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            content()
        }
    }
}

@Composable
private fun CalendarCells(period: PlannerTimesheetPeriod, dayContent: @Composable (LocalDate) -> Unit) {
    val leadingBlanks = (period.start.dayOfWeek.ordinal + 1) % 7
    val cells: List<LocalDate?> = List(leadingBlanks) { null } + period.dates
    cells.chunked(7).forEach { week ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            week.forEach { date ->
                Box(modifier = Modifier.weight(1f)) {
                    if (date == null) Spacer(Modifier.fillMaxWidth().aspectRatio(.88f)) else dayContent(date)
                }
            }
            repeat(7 - week.size) { Spacer(Modifier.weight(1f).aspectRatio(.88f)) }
        }
    }
}

private enum class CalendarTone { EMPTY, REGULAR, INTERNAL, BAGHDAD, OVERTIME, LEAVE, REST, HOLIDAY, WEEKEND }

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    secondaryText: String?,
    tone: CalendarTone,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = when (tone) {
        CalendarTone.REGULAR -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        CalendarTone.INTERNAL -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        CalendarTone.BAGHDAD -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        CalendarTone.OVERTIME -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        CalendarTone.LEAVE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        CalendarTone.REST -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        CalendarTone.HOLIDAY -> MaterialTheme.colorScheme.errorContainer.copy(alpha = .45f) to MaterialTheme.colorScheme.onSurface
        CalendarTone.WEEKEND -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .7f) to MaterialTheme.colorScheme.onSurfaceVariant
        CalendarTone.EMPTY -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier.fillMaxWidth().aspectRatio(.88f).clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = colors.first,
        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(date.day.toString(), style = MaterialTheme.typography.labelSmall, color = colors.second)
            secondaryText?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = colors.second, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CalendarLegend(waha: Boolean, modifier: Modifier = Modifier) {
    if (waha) {
        Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
            LegendItem("Duty", MaterialTheme.colorScheme.primaryContainer)
            LegendItem("Overtime", MaterialTheme.colorScheme.secondaryContainer)
            LegendItem("Leave", MaterialTheme.colorScheme.errorContainer)
        }
    } else {
        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                LegendItem("Internal", MaterialTheme.colorScheme.primaryContainer)
                LegendItem("Baghdad", MaterialTheme.colorScheme.secondaryContainer)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                LegendItem("Rest", MaterialTheme.colorScheme.tertiaryContainer)
                LegendItem("Absent", MaterialTheme.colorScheme.errorContainer)
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class OverviewRow(
    val label: String,
    val value: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
private fun DriverOverview(rows: List<OverviewRow>, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier.fillMaxWidth().widthIn(max = 900.dp)) {
        rows.forEachIndexed { index, row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(row.icon, contentDescription = null, modifier = Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(row.value, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (index < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun DetailsSectionHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().widthIn(max = 900.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InformationBanner(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().widthIn(max = 900.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant).padding(PlannerSpacing.medium),
        horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WahaDutyHistoryRow(duty: WahaAssignmentHistoryEntity, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier.fillMaxWidth().widthIn(max = 900.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
            DateBlock(duty.date)
            Column(modifier = Modifier.weight(1f)) {
                Text("Car ${duty.carPlateSnapshot} · ${duty.usedBy}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(duty.destination, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(duty.dutyType.displayName(), if (duty.dutyType == WahaDutyType.ON_DUTY) DriverTone.GREEN else DriverTone.ORANGE)
        }
    }
}

@Composable
private fun RentDutyHistoryRow(duty: RentAssignmentHistoryEntity, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier.fillMaxWidth().widthIn(max = 900.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
            DateBlock(duty.date)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    when (duty.dutyStatus) {
                        RentDutyStatus.ON_DUTY -> duty.usedBy ?: "On duty"
                        RentDutyStatus.ON_REST -> "Rest day"
                        RentDutyStatus.ABSENT -> "Absent"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    listOfNotNull(duty.destination, duty.dutyType?.displayName()).joinToString(" · ").ifBlank { duty.carPlateSnapshot },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val pill = when (duty.dutyStatus) {
                RentDutyStatus.ON_DUTY -> when (duty.dutyType) {
                    RentDutyType.BAGHDAD -> "Baghdad" to DriverTone.ORANGE
                    RentDutyType.INTERNAL, null -> "Internal" to DriverTone.GREEN
                }
                RentDutyStatus.ON_REST -> "On rest" to DriverTone.NEUTRAL
                RentDutyStatus.ABSENT -> "Absent" to DriverTone.RED
            }
            StatusPill(pill.first, pill.second)
        }
    }
}

@Composable
private fun DateBlock(date: LocalDate, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.size(46.dp), shape = RoundedCornerShape(11.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(date.day.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(date.month.shortName(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WahaDayDialog(
    date: LocalDate,
    assignment: WahaAssignmentHistoryEntity?,
    leave: Boolean,
    holiday: PlannerHolidayEntity?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.WorkHistory, contentDescription = null) },
        title = { Text(longDate(date)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                holiday?.let { DetailLine("Government holiday", it.name) }
                if (leave) DetailLine("Status", "Approved leave · counts as a regular day")
                assignment?.let {
                    DetailLine("Duty", it.dutyType.displayName())
                    DetailLine("Car", "${it.carPlateSnapshot} · ${it.carTypeSnapshot.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)}")
                    DetailLine("Used by", it.usedBy)
                    DetailLine("Destination", it.destination)
                }
                if (!leave && assignment == null && holiday == null) DetailLine("Status", if (date.isDefaultWeekend()) "Default weekend · no assignment" else "No assignment")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun RentDayDialog(
    date: LocalDate,
    record: RentAssignmentHistoryEntity?,
    carPlate: String,
    holiday: PlannerHolidayEntity?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.LocalTaxi, contentDescription = null) },
        title = { Text(longDate(date)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                DetailLine("Car", carPlate)
                holiday?.let { DetailLine("Government holiday", it.name) }
                record?.let {
                    DetailLine("Status", it.dutyStatus.displayName())
                    it.dutyType?.let { type -> DetailLine("Duty type", type.displayName()) }
                    it.usedBy?.let { user -> DetailLine("Used by", user) }
                    it.destination?.let { destination -> DetailLine("Destination", destination) }
                } ?: DetailLine("Status", "No attendance record")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private enum class DriverTone { GREEN, ORANGE, RED, NEUTRAL }

@Composable
private fun StatusPill(text: String, tone: DriverTone, modifier: Modifier = Modifier) {
    val colors = when (tone) {
        DriverTone.GREEN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        DriverTone.ORANGE -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        DriverTone.RED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        DriverTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(modifier = modifier, shape = CircleShape, color = colors.first) {
        Text(text, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = colors.second, maxLines = 1)
    }
}

@Composable
private fun EmptyDriversMessage(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().widthIn(max = 900.dp).padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
    ) {
        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LoadingDriverScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { DriversTopBar("Driver details", "Loading", onBack) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            Text("Loading driver…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DriverEditorDialog(
    draft: DriverEditorDraft,
    onDismiss: () -> Unit,
    onSave: (DriverEditorDraft) -> Unit,
) {
    var value by remember(draft) { mutableStateOf(draft) }
    val isValid = value.englishName.isNotBlank() &&
        value.arabicName.isNotBlank() &&
        value.phone.isNotBlank() &&
        when (value.category) {
            DriverCategory.WAHA -> value.wahaId.isNotBlank()
            DriverCategory.RENT -> value.carPlateNumber.isNotBlank()
        }
    AlertDialog(
        modifier = Modifier.imePadding(),
        onDismissRequest = onDismiss,
        icon = { Icon(if (draft.id == 0L) Icons.Default.Add else Icons.Default.Edit, contentDescription = null) },
        title = {
            Text(
                when {
                    draft.id == 0L && draft.category == DriverCategory.WAHA -> "Add Waha driver"
                    draft.id == 0L -> "Add rent driver"
                    else -> "Edit driver information"
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).imePadding(),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            ) {
                if (value.category == DriverCategory.WAHA) {
                    DriverEditorField(
                        value = value.wahaId,
                        onValueChange = { value = value.copy(wahaId = it) },
                        label = "Waha ID",
                    )
                }
                DriverEditorField(
                    value = value.englishName,
                    onValueChange = { value = value.copy(englishName = it) },
                    label = "English name",
                )
                DriverEditorField(
                    value = value.arabicName,
                    onValueChange = { value = value.copy(arabicName = it) },
                    label = "Arabic name",
                )
                DriverEditorField(
                    value = value.phone,
                    onValueChange = { value = value.copy(phone = it) },
                    label = "Phone number",
                    keyboardType = KeyboardType.Phone,
                )
                if (value.category == DriverCategory.RENT) {
                    DriverEditorField(
                        value = value.carPlateNumber,
                        onValueChange = { value = value.copy(carPlateNumber = it) },
                        label = "Fixed car plate number",
                    )
                }
                Text(
                    "All fields are required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(value) }, enabled = isValid) {
                Text(if (draft.id == 0L) "Add driver" else "Save changes")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DriverEditorField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
    )
}

private data class DriverOrderItem(
    val id: Long,
    val name: String,
    val detail: String,
)

@Composable
private fun DriverOrderDialog(
    category: DriverCategory,
    initialDrivers: List<DriverOrderItem>,
    onDismiss: () -> Unit,
    onSave: (List<DriverOrderItem>) -> Unit,
) {
    var drivers by remember(initialDrivers) { mutableStateOf(initialDrivers) }
    val categoryName = if (category == DriverCategory.WAHA) "Waha" else "rent"
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
        title = { Text("Rearrange $categoryName drivers") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall),
            ) {
                Text(
                    "This order is used in the drivers screen and planner driver lists on every device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                drivers.forEachIndexed { index, driver ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${index + 1}",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(PlannerSpacing.small))
                            Column(Modifier.weight(1f)) {
                                Text(driver.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    driver.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                enabled = index > 0,
                                onClick = { drivers = drivers.move(index, index - 1) },
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move ${driver.name} up")
                            }
                            IconButton(
                                enabled = index < drivers.lastIndex,
                                onClick = { drivers = drivers.move(index, index + 1) },
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move ${driver.name} down")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(drivers) }) { Text("Save order") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun List<DriverOrderItem>.move(from: Int, to: Int): List<DriverOrderItem> =
    toMutableList().apply { add(to, removeAt(from)) }

@Composable
private fun DeleteDriverDialog(
    driverName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Delete driver?") },
        text = {
            Text(
                "$driverName will be permanently removed. Drivers with attendance, duty, or leave history cannot be deleted because their reports must remain intact.",
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DriverMutationErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Driver information not changed") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

private fun DriverEditorDraft.toWahaEntity(): WahaDriverEntity = WahaDriverEntity(
    id = id,
    wahaId = wahaId,
    englishName = englishName,
    arabicName = arabicName,
    phone = phone,
    displayOrder = displayOrder,
)

private fun DriverEditorDraft.toRentEntity(): RentDriverEntity = RentDriverEntity(
    id = id,
    englishName = englishName,
    arabicName = arabicName,
    phone = phone,
    carPlateNumber = carPlateNumber,
    displayOrder = displayOrder,
)

private fun WahaDriverDirectoryEntry.toEditorDraft(): DriverEditorDraft = DriverEditorDraft(
    category = DriverCategory.WAHA,
    id = id,
    wahaId = wahaId,
    englishName = englishName,
    arabicName = arabicName,
    phone = phone,
    displayOrder = displayOrder,
)

private fun RentDriverDirectoryEntry.toEditorDraft(): DriverEditorDraft = DriverEditorDraft(
    category = DriverCategory.RENT,
    id = id,
    englishName = englishName,
    arabicName = arabicName,
    phone = phone,
    carPlateNumber = carPlateNumber,
    displayOrder = displayOrder,
)

private fun WahaDriverDirectoryEntry.toEntity(): WahaDriverEntity = WahaDriverEntity(
    id = id,
    wahaId = wahaId,
    englishName = englishName,
    arabicName = arabicName,
    phone = phone,
    displayOrder = displayOrder,
)

private fun RentDriverDirectoryEntry.toEntity(): RentDriverEntity = RentDriverEntity(
    id = id,
    englishName = englishName,
    arabicName = arabicName,
    phone = phone,
    carPlateNumber = carPlateNumber,
    displayOrder = displayOrder,
)

private fun DriverDetailSection.displayName(): String = when (this) {
    DriverDetailSection.OVERVIEW -> "Overview"
    DriverDetailSection.ATTENDANCE -> "Attendance"
    DriverDetailSection.DUTIES -> "Duties"
}

private fun WahaDutyType.displayName(): String = if (this == WahaDutyType.ON_DUTY) "Regular" else "Overtime"

private fun RentDutyStatus.displayName(): String = when (this) {
    RentDutyStatus.ON_DUTY -> "On duty"
    RentDutyStatus.ON_REST -> "On rest"
    RentDutyStatus.ABSENT -> "Absent"
}

private fun RentDutyType.displayName(): String = if (this == RentDutyType.INTERNAL) "Internal" else "Baghdad"

private fun calendarMonthPeriodFromKey(monthKey: String): PlannerTimesheetPeriod? = runCatching {
    LocalDate.parse("$monthKey-01").toCalendarMonthPeriod()
}.getOrNull()

private fun Month.displayName(): String = name.lowercase().replaceFirstChar(Char::uppercase)

private fun Month.shortName(): String = name.take(3).lowercase().replaceFirstChar(Char::uppercase)

private fun shortDate(date: LocalDate): String = "${date.day} ${date.month.shortName()}"

private fun longDate(date: LocalDate): String = "${date.dayOfWeek.displayName()}, ${date.day} ${date.month.shortName()} ${date.year}"

private fun DayOfWeek.displayName(): String = name.lowercase().replaceFirstChar(Char::uppercase)


@Composable
private fun DriverAnnualLeaves(
    driverId: Long,
    leaves: List<WahaDriverLeaveEntity>,
    repository: PlannerRepository,
    modifier: Modifier = Modifier,
) {
    val periods = remember(leaves) { groupLeavePeriods(leaves.map { it.date }) }
    var editing by remember(driverId) { mutableStateOf<DriverLeavePeriod?>(null) }
    var removing by remember(driverId) { mutableStateOf<DriverLeavePeriod?>(null) }
    var saving by remember(driverId) { mutableStateOf(false) }
    var error by remember(driverId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun save(period: DriverLeavePeriod, start: LocalDate?, end: LocalDate?) {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            try {
                repository.replaceDriverLeavePeriod(driverId, period.start, period.end, start, end)
                editing = null
                removing = null
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                error = failure.message ?: "Annual leave could not be updated. Please try again."
            } finally {
                saving = false
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
        DetailsSectionHeader("Annual leave", "All registered periods · consecutive days are grouped")
        if (periods.isEmpty()) Text("No annual leave registered.", style = MaterialTheme.typography.bodyMedium)
        periods.asReversed().forEach { period ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(PlannerSpacing.medium)) {
                    Text("${shortDate(period.start)} – ${shortDate(period.end)}", style = MaterialTheme.typography.titleSmall)
                    Text("${period.end.toEpochDays() - period.start.toEpochDays() + 1} calendar days", style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { error = null; editing = period }, enabled = !saving) { Text("Edit dates") }
                        TextButton(onClick = { error = null; removing = period }, enabled = !saving) {
                            Text("Remove leave", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    editing?.let { period ->
        EditDriverLeaveDialog(period, saving, error, { editing = null }, { start, end -> save(period, start, end) })
    }
    removing?.let { period ->
        AlertDialog(
            onDismissRequest = { if (!saving) removing = null },
            title = { Text("Remove annual leave?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                    Text("Remove leave from ${shortDate(period.start)} to ${shortDate(period.end)}? Attendance credits and availability will be updated.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = { save(period, null, null) }, enabled = !saving) { Text(if (saving) "Removing…" else "Remove leave") } },
            dismissButton = { TextButton(onClick = { removing = null }, enabled = !saving) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EditDriverLeaveDialog(
    period: DriverLeavePeriod,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (LocalDate, LocalDate) -> Unit,
) {
    var start by remember(period) { mutableStateOf(period.start) }
    var end by remember(period) { mutableStateOf(period.end) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }
    pickingStart?.let { isStart ->
        PlannerDatePicker(if (isStart) start else end, { date ->
            if (isStart) start = date else end = date
            pickingStart = null
        }, { pickingStart = null })
        return
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Edit annual leave") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                OutlinedButton(onClick = { pickingStart = true }, enabled = !saving) { Text("Starts: ${shortDate(start)}") }
                OutlinedButton(onClick = { pickingStart = false }, enabled = !saving) { Text("Ends: ${shortDate(end)}") }
                if (start > end) Text("Leave end date cannot be before the start date.", color = MaterialTheme.colorScheme.error)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button(onClick = { onSave(start, end) }, enabled = !saving && start <= end) { Text(if (saving) "Saving…" else "Save dates") } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}
