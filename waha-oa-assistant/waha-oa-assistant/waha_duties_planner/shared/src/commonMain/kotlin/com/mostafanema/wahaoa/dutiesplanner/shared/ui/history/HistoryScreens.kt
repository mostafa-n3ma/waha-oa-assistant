package com.mostafanema.wahaoa.dutiesplanner.shared.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.DailyHistorySummary
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.PlannerRepository
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerSpacing
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.components.SearchableDropdownMenu
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.displayName
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

@Composable
fun HistoryRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    onBack: () -> Unit,
    onOpenDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summaries by remember(dao) { dao.observeDailyHistorySummaries() }.collectAsState(emptyList())
    val periods = remember(summaries) { groupHistoryByMonth(summaries) }
    var pendingDelete by remember { mutableStateOf<HistoryMonthPeriod?>(null) }
    var deletingPeriodKey by remember { mutableStateOf<String?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    HistoryScreen(
        periods = periods,
        savedDayCount = summaries.size,
        onBack = onBack,
        onOpenDate = onOpenDate,
        onDeletePeriod = { pendingDelete = it },
        modifier = modifier,
    )

    pendingDelete?.let { period ->
        val isDeleting = deletingPeriodKey == period.key
        AlertDialog(
            onDismissRequest = { if (!isDeleting) pendingDelete = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Delete ${period.title} history?") },
            text = {
                Text(
                    "This will permanently delete all ${period.plans.size} saved daily plans from " +
                        "${period.startDate.readableDate()} through ${period.endDate.readableDate()}, including every " +
                        "Waha assignment and rent attendance record. This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        deletingPeriodKey = period.key
                        scope.launch {
                            runCatching { repository.deleteHistoryPeriod(period.startDate, period.endDate) }
                                .onSuccess {
                                    deletingPeriodKey = null
                                    pendingDelete = null
                                }
                                .onFailure {
                                    deletingPeriodKey = null
                                    pendingDelete = null
                                    deleteError = it.message ?: "The monthly history could not be deleted."
                                }
                        }
                    },
                ) { Text(if (isDeleting) "Deleting…" else "Delete month", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }, enabled = !isDeleting) { Text("Cancel") }
            },
        )
    }

    deleteError?.let { message ->
        AlertDialog(
            onDismissRequest = { deleteError = null },
            title = { Text("History not deleted") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { deleteError = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun HistoryScreen(
    periods: List<HistoryMonthPeriod>,
    savedDayCount: Int,
    onBack: () -> Unit,
    onOpenDate: (LocalDate) -> Unit,
    onDeletePeriod: (HistoryMonthPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expandedPeriods by remember(periods.firstOrNull()?.key) {
        mutableStateOf(periods.firstOrNull()?.let { setOf(it.key) }.orEmpty())
    }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { HistoryTopBar("Plan history", "${periods.size} monthly periods · $savedDayCount saved days", onBack) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item("history-intro") {
                Text(
                    "Expand a month to review its saved daily plans. You can remove a complete month from its delete button.",
                    modifier = Modifier.widthIn(max = ContentWidth).fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (periods.isEmpty()) {
                item("history-empty") { EmptyHistory() }
            } else {
                items(periods, key = { "history-period-${it.key}" }) { period ->
                    val expanded = period.key in expandedPeriods
                    HistoryPeriodCard(
                        period = period,
                        expanded = expanded,
                        onToggle = {
                            expandedPeriods = if (expanded) expandedPeriods - period.key else expandedPeriods + period.key
                        },
                        onDelete = { onDeletePeriod(period) },
                        onOpenDate = onOpenDate,
                    )
                }
            }
            item("history-footer") { Spacer(Modifier.padding(PlannerSpacing.medium)) }
        }
    }
}

@Composable
private fun HistoryPeriodCard(
    period: HistoryMonthPeriod,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onOpenDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        modifier = modifier.widthIn(max = ContentWidth).fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(PlannerSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
        ) {
            Icon(
                if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.ChevronRight,
                contentDescription = if (expanded) "Collapse ${period.title}" else "Expand ${period.title}",
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(period.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "${period.plans.size} saved days · ${period.startDate.readableDate()} – ${period.endDate.readableDate()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete ${period.title} history",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(
                    start = PlannerSpacing.medium,
                    end = PlannerSpacing.medium,
                    bottom = PlannerSpacing.medium,
                ),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            ) {
                period.plans.forEach { summary ->
                    DailyHistoryCard(summary, onClick = { onOpenDate(summary.date) })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyHistoryCard(summary: DailyHistorySummary, onClick: () -> Unit) {
    OutlinedCard(
        modifier = Modifier.widthIn(max = ContentWidth).fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                Text(summary.date.readableDate(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HistoryPill("Waha ${summary.wahaAssignments}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    if (summary.wahaOvertime > 0) {
                        HistoryPill("OT ${summary.wahaOvertime}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    HistoryPill("Rent duty ${summary.rentOnDuty}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    if (summary.rentOnRest > 0) HistoryPill("Rest ${summary.rentOnRest}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    if (summary.rentAbsent > 0) HistoryPill("Absent ${summary.rentAbsent}", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                    if (summary.rentBaghdad > 0) HistoryPill("Baghdad ${summary.rentBaghdad}", BaghdadContainer, BaghdadContent)
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DailyHistoryDetailsRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    date: LocalDate,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onDateChanged: (LocalDate) -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val waha by remember(dao, date) { dao.observeWahaHistory(date) }.collectAsState(emptyList())
    val rent by remember(dao, date) { dao.observeRentHistory(date) }.collectAsState(emptyList())
    val drivers by remember(dao) { dao.observeWahaDrivers() }.collectAsState(emptyList())
    val cars by remember(dao) { dao.observeWahaCars() }.collectAsState(emptyList())
    val rentDrivers by remember(dao) { dao.observeRentDrivers() }.collectAsState(emptyList())
    val driverLeaves by remember(dao, date) { dao.observeWahaDriverLeaves(date) }.collectAsState(emptyList())
    val holidays by remember(dao, date) { dao.observeHolidays(date, date) }.collectAsState(emptyList())
    var confirmDelete by remember { mutableStateOf(false) }
    var selectedWaha by remember { mutableStateOf<WahaAssignmentHistoryEntity?>(null) }
    var selectedRent by remember { mutableStateOf<RentAssignmentHistoryEntity?>(null) }
    var deleteWaha by remember { mutableStateOf<WahaAssignmentHistoryEntity?>(null) }
    var deleteRent by remember { mutableStateOf<RentAssignmentHistoryEntity?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isChangingDate by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    DailyHistoryDetailsScreen(
        date = date,
        waha = waha,
        rent = rent,
        onBack = onBack,
        onEditWaha = { selectedWaha = it },
        onEditRent = { selectedRent = it },
        onAddWaha = {
            val driver = drivers.firstOrNull { candidate ->
                driverLeaves.none { it.driverId == candidate.id } && waha.none { it.driverId == candidate.id }
            }
            val car = cars.firstOrNull { candidate -> waha.none { it.carId == candidate.id } }
            if (driver == null || car == null) {
                errorMessage = "No unused Waha driver and car combination is available for this date."
            } else {
                selectedWaha = WahaAssignmentHistoryEntity(
                    driverId = driver.id,
                    driverWahaIdSnapshot = driver.wahaId,
                    driverNameSnapshot = driver.englishName,
                    date = date,
                    carId = car.id,
                    carPlateSnapshot = car.plateNumber,
                    carTypeSnapshot = car.type,
                    usedBy = "",
                    destination = "",
                    dutyType = when {
                        holidays.isNotEmpty() -> WahaDutyType.OVERTIME
                        else -> WahaDutyType.ON_DUTY
                    },
                )
            }
        },
        onAddRent = {
            val driver = rentDrivers.firstOrNull { candidate -> rent.none { it.driverId == candidate.id } }
            if (driver == null) {
                errorMessage = "Every rent driver already has a record for this date."
            } else {
                selectedRent = RentAssignmentHistoryEntity(
                    driverId = driver.id,
                    driverNameSnapshot = driver.englishName,
                    carPlateSnapshot = driver.carPlateNumber,
                    date = date,
                    usedBy = null,
                    destination = null,
                    dutyStatus = RentDutyStatus.ON_REST,
                    dutyType = null,
                )
            }
        },
        onEditDate = { showDatePicker = true },
        onDelete = { confirmDelete = true },
        onPreview = onPreview,
        modifier = modifier,
    )

    if (showDatePicker) {
        PlanDatePickerDialog(
            initialDate = date,
            enabled = !isChangingDate,
            onDismiss = { showDatePicker = false },
            onSave = { newDate ->
                if (newDate == date) {
                    showDatePicker = false
                } else {
                    isChangingDate = true
                    scope.launch {
                        runCatching { repository.moveDailyPlanDate(date, newDate) }
                            .onSuccess {
                                showDatePicker = false
                                onDateChanged(newDate)
                            }
                            .onFailure {
                                isChangingDate = false
                                showDatePicker = false
                                errorMessage = it.message ?: "The plan date could not be changed."
                            }
                    }
                }
            },
        )
    }

    selectedWaha?.let { record ->
        WahaRecordEditor(
            record = record,
            drivers = drivers.filter { driver ->
                driver.id == record.driverId || (
                    driverLeaves.none { it.driverId == driver.id } &&
                        waha.none { it.id != record.id && it.driverId == driver.id }
                    )
            },
            cars = cars.filter { car -> car.id == record.carId || waha.none { it.id != record.id && it.carId == car.id } },
            allowedDutyTypes = when {
                holidays.isNotEmpty() -> listOf(WahaDutyType.OVERTIME)
                date.dayOfWeek == DayOfWeek.FRIDAY || date.dayOfWeek == DayOfWeek.SATURDAY -> WahaDutyType.entries
                else -> listOf(WahaDutyType.ON_DUTY)
            },
            onDismiss = { selectedWaha = null },
            onSave = { updated ->
                scope.launch {
                    runCatching { repository.saveWahaHistory(updated) }
                        .onSuccess { selectedWaha = null }
                        .onFailure { errorMessage = it.message ?: "The Waha record could not be changed." }
                }
            },
            onDelete = if (record.id == 0L) null else ({ selectedWaha = null; deleteWaha = record }),
        )
    }

    selectedRent?.let { record ->
        RentRecordEditor(
            record = record,
            drivers = rentDrivers.filter { driver ->
                driver.id == record.driverId || rent.none { it.id != record.id && it.driverId == driver.id }
            },
            onDismiss = { selectedRent = null },
            onSave = { updated ->
                scope.launch {
                    runCatching { repository.saveRentHistory(updated) }
                        .onSuccess { selectedRent = null }
                        .onFailure { errorMessage = it.message ?: "The rent record could not be changed." }
                }
            },
            onDelete = if (record.id == 0L) null else ({ selectedRent = null; deleteRent = record }),
        )
    }

    deleteWaha?.let { record ->
        DeleteRecordDialog(
            message = "Remove ${record.driverNameSnapshot} from this Waha plan?",
            onDismiss = { deleteWaha = null },
            onConfirm = { scope.launch { repository.deleteWahaHistory(record.id); deleteWaha = null } },
        )
    }

    deleteRent?.let { record ->
        DeleteRecordDialog(
            message = "Remove ${record.driverNameSnapshot} from this rent attendance day?",
            onDismiss = { deleteRent = null },
            onConfirm = { scope.launch { repository.deleteRentHistory(record.id); deleteRent = null } },
        )
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("History not changed") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorMessage = null }) { Text("OK") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Delete this daily history?") },
            text = { Text("Every Waha assignment and rent attendance record for ${date.readableDate()} will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.deleteDailyPlan(date)
                            confirmDelete = false
                            onDeleted()
                        }
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DailyHistoryDetailsScreen(
    date: LocalDate,
    waha: List<WahaAssignmentHistoryEntity>,
    rent: List<RentAssignmentHistoryEntity>,
    onBack: () -> Unit,
    onEditWaha: (WahaAssignmentHistoryEntity) -> Unit,
    onEditRent: (RentAssignmentHistoryEntity) -> Unit,
    onAddWaha: () -> Unit,
    onAddRent: () -> Unit,
    onEditDate: () -> Unit,
    onDelete: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HistoryTopBar(
                title = date.readableDate(),
                subtitle = "Tap a record to edit",
                onBack = onBack,
                onEditDate = onEditDate,
                onDelete = onDelete,
                onPreview = onPreview,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item("daily-summary") { DailySnapshotSummary(waha, rent) }
            item("waha-heading") { SectionHeading("Waha assignments", "${waha.size} records", Icons.Default.DirectionsCar, onAddWaha) }
            if (waha.isEmpty()) item("waha-empty") { SectionEmpty("No Waha assignments saved for this date.") }
            items(waha, key = { "waha-${it.id}" }) { WahaHistoryRow(it, onClick = { onEditWaha(it) }) }
            item("rent-heading") { SectionHeading("Rent attendance", "${rent.size} records", Icons.Default.Person, onAddRent) }
            if (rent.isEmpty()) item("rent-empty") { SectionEmpty("No rent attendance saved for this date.") }
            items(rent, key = { "rent-${it.id}" }) { RentHistoryRow(it, onClick = { onEditRent(it) }) }
            item("daily-footer") { Spacer(Modifier.padding(PlannerSpacing.medium)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailySnapshotSummary(waha: List<WahaAssignmentHistoryEntity>, rent: List<RentAssignmentHistoryEntity>) {
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
        ) {
            HistoryPill("Waha ${waha.size}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            HistoryPill("Overtime ${waha.count { it.dutyType == WahaDutyType.OVERTIME }}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            HistoryPill("Rent duty ${rent.count { it.dutyStatus == RentDutyStatus.ON_DUTY }}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            HistoryPill("Rest ${rent.count { it.dutyStatus == RentDutyStatus.ON_REST }}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            HistoryPill("Absent ${rent.count { it.dutyStatus == RentDutyStatus.ABSENT }}", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    count: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier.widthIn(max = ContentWidth).fillMaxWidth().padding(top = PlannerSpacing.medium, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(count, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        IconButton(onClick = onAdd, modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)) {
            Icon(Icons.Default.Add, contentDescription = "Add $title")
        }
    }
}

@Composable
private fun WahaHistoryRow(record: WahaAssignmentHistoryEntity, onClick: () -> Unit) {
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(PlannerSpacing.medium), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                Text(record.driverNameSnapshot, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HistoryPill(
                    record.dutyType.displayName(),
                    if (record.dutyType == WahaDutyType.OVERTIME) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    if (record.dutyType == WahaDutyType.OVERTIME) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text("Car ${record.carPlateSnapshot} · ${record.driverWahaIdSnapshot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${record.usedBy}  →  ${record.destination}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun RentHistoryRow(record: RentAssignmentHistoryEntity, onClick: () -> Unit) {
    val isBaghdad = record.dutyStatus == RentDutyStatus.ON_DUTY && record.dutyType == RentDutyType.BAGHDAD
    val container = when {
        record.dutyStatus == RentDutyStatus.ABSENT -> MaterialTheme.colorScheme.errorContainer
        isBaghdad -> BaghdadContainer
        record.dutyStatus == RentDutyStatus.ON_DUTY -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when {
        record.dutyStatus == RentDutyStatus.ABSENT -> MaterialTheme.colorScheme.onErrorContainer
        isBaghdad -> BaghdadContent
        record.dutyStatus == RentDutyStatus.ON_DUTY -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(PlannerSpacing.medium), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                Text(record.driverNameSnapshot, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HistoryPill(
                    if (record.dutyStatus == RentDutyStatus.ON_DUTY) record.dutyType?.displayName() ?: "Duty" else record.dutyStatus.displayName(),
                    container,
                    content,
                )
            }
            Text("Car ${record.carPlateSnapshot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (record.dutyStatus == RentDutyStatus.ON_DUTY) {
                Text("${record.usedBy.orEmpty()}  →  ${record.destination.orEmpty()}", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    if (record.dutyStatus == RentDutyStatus.ON_REST) "Counted as attendance in the monthly report" else "Not counted as attendance",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WahaRecordEditor(
    record: WahaAssignmentHistoryEntity,
    drivers: List<WahaDriverEntity>,
    cars: List<WahaCarEntity>,
    allowedDutyTypes: List<WahaDutyType>,
    onDismiss: () -> Unit,
    onSave: (WahaAssignmentHistoryEntity) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var driverId by remember(record) { mutableStateOf(record.driverId) }
    var carId by remember(record) { mutableStateOf(record.carId) }
    var dutyType by remember(record) { mutableStateOf(record.dutyType) }
    var usedBy by remember(record) { mutableStateOf(record.usedBy) }
    var destination by remember(record) { mutableStateOf(record.destination) }
    val selectedDriver = drivers.firstOrNull { it.id == driverId }
    val selectedCar = cars.firstOrNull { it.id == carId }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
        title = { Text(if (record.id == 0L) "Add Waha assignment" else "Edit Waha assignment") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            ) {
                HistoryDropdownField(
                    label = "Driver",
                    selectedText = selectedDriver?.let { "${it.englishName} · ${it.wahaId}" } ?: record.driverNameSnapshot,
                    options = drivers,
                    optionText = { "${it.englishName} · ${it.wahaId}" },
                    onSelected = { driverId = it.id },
                )
                HistoryDropdownField(
                    label = "Waha car",
                    selectedText = selectedCar?.let { "${it.plateNumber} · ${it.type.displayName()}" } ?: record.carPlateSnapshot,
                    options = cars,
                    optionText = { "${it.plateNumber} · ${it.type.displayName()}" },
                    onSelected = { carId = it.id },
                )
                Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                    Text("Duty", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                        allowedDutyTypes.forEach { option ->
                            FilterChip(
                                selected = option == dutyType,
                                onClick = { dutyType = option },
                                label = { Text(option.displayName()) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = usedBy,
                    onValueChange = { usedBy = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Used by") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Destination") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val driver = selectedDriver ?: return@Button
                    val car = selectedCar ?: return@Button
                    onSave(
                        record.copy(
                            driverId = driver.id,
                            driverWahaIdSnapshot = driver.wahaId,
                            driverNameSnapshot = driver.englishName,
                            carId = car.id,
                            carPlateSnapshot = car.plateNumber,
                            carTypeSnapshot = car.type,
                            usedBy = usedBy,
                            destination = destination,
                            dutyType = dutyType,
                        ),
                    )
                },
                enabled = selectedDriver != null && selectedCar != null && usedBy.isNotBlank() && destination.isNotBlank(),
            ) { Text("Save record") }
        },
        dismissButton = {
            Row {
                onDelete?.let { delete ->
                    TextButton(onClick = delete) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Remove")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun RentRecordEditor(
    record: RentAssignmentHistoryEntity,
    drivers: List<RentDriverEntity>,
    onDismiss: () -> Unit,
    onSave: (RentAssignmentHistoryEntity) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var driverId by remember(record) { mutableStateOf(record.driverId) }
    var status by remember(record) { mutableStateOf(record.dutyStatus) }
    var dutyType by remember(record) { mutableStateOf(record.dutyType ?: RentDutyType.INTERNAL) }
    var usedBy by remember(record) { mutableStateOf(record.usedBy.orEmpty()) }
    var destination by remember(record) { mutableStateOf(record.destination.orEmpty()) }
    val selectedDriver = drivers.firstOrNull { it.id == driverId }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Person, contentDescription = null) },
        title = { Text(if (record.id == 0L) "Add rent record" else "Edit ${record.driverNameSnapshot}") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            ) {
                if (record.id == 0L) {
                    HistoryDropdownField(
                        label = "Rent driver",
                        selectedText = selectedDriver?.let { "${it.englishName} · Car ${it.carPlateNumber}" } ?: record.driverNameSnapshot,
                        options = drivers,
                        optionText = { "${it.englishName} · Car ${it.carPlateNumber}" },
                        onSelected = { driverId = it.id },
                    )
                } else {
                    Text("Car ${record.carPlateSnapshot}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                    Text("Attendance status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                        RentDutyStatus.entries.forEach { option ->
                            FilterChip(
                                selected = option == status,
                                onClick = { status = option },
                                label = { Text(option.displayName()) },
                            )
                        }
                    }
                }
                if (status == RentDutyStatus.ON_DUTY) {
                    Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                        Text("Duty type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                            RentDutyType.entries.forEach { option ->
                                FilterChip(
                                    selected = option == dutyType,
                                    onClick = { dutyType = option },
                                    label = { Text(option.displayName()) },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = usedBy,
                        onValueChange = { usedBy = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Used by") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Destination") },
                        singleLine = true,
                    )
                } else {
                    Text(
                        if (status == RentDutyStatus.ON_REST) "Rest remains counted as attendance." else "Absence is not counted as attendance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val driver = selectedDriver ?: return@Button
                    onSave(
                        record.copy(
                            driverId = driver.id,
                            driverNameSnapshot = driver.englishName,
                            carPlateSnapshot = driver.carPlateNumber,
                            dutyStatus = status,
                            dutyType = if (status == RentDutyStatus.ON_DUTY) dutyType else null,
                            usedBy = if (status == RentDutyStatus.ON_DUTY) usedBy else null,
                            destination = if (status == RentDutyStatus.ON_DUTY) destination else null,
                        ),
                    )
                },
                enabled = selectedDriver != null && (status != RentDutyStatus.ON_DUTY || (usedBy.isNotBlank() && destination.isNotBlank())),
            ) { Text("Save record") }
        },
        dismissButton = {
            Row {
                onDelete?.let { delete ->
                    TextButton(onClick = delete) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Remove")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun <T> HistoryDropdownField(
    label: String,
    selectedText: String,
    options: List<T>,
    optionText: (T) -> String,
    onSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp)) {
                Text(selectedText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
            }
            SearchableDropdownMenu(
                expanded = expanded,
                options = options,
                optionText = optionText,
                onSelected = onSelected,
                onDismissRequest = { expanded = false },
            )
        }
    }
}

@Composable
private fun DeleteRecordDialog(message: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null) },
        title = { Text("Remove this record?") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun HistoryPill(text: String, containerColor: Color, contentColor: Color) {
    Surface(shape = CircleShape, color = containerColor) {
        Text(text, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = contentColor)
    }
}

@Composable
private fun SectionEmpty(message: String) {
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth()) {
        Text(message, modifier = Modifier.padding(PlannerSpacing.medium), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyHistory() {
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.large),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
        ) {
            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(38.dp), tint = MaterialTheme.colorScheme.primary)
            Text("No saved daily plans", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Validated plans will appear here after they are saved.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onEditDate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onPreview: (() -> Unit)? = null,
) {
    Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PlannerSpacing.small, vertical = PlannerSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onEditDate == null && onDelete == null && onPreview == null) {
                Spacer(Modifier.size(48.dp))
            } else {
                Row {
                    onEditDate?.let {
                        IconButton(onClick = it, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = "Change plan date", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    onPreview?.let {
                        IconButton(onClick = it, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                            Icon(Icons.Default.Image, contentDescription = "Preview plan image", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    onDelete?.let {
                        IconButton(onClick = it, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete daily history", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDatePickerDialog(
    initialDate: LocalDate,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDate.toEpochDays() * MillisecondsPerDay)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onSave(LocalDate.fromEpochDays((millis / MillisecondsPerDay).toInt()))
                    }
                },
                enabled = enabled && state.selectedDateMillis != null,
            ) { Text(if (enabled) "Save date" else "Saving…") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = enabled) { Text("Cancel") } },
    ) {
        DatePicker(state = state)
    }
}

private fun LocalDate.readableDate(): String = "$day ${month.shortName()} $year"
private fun Month.shortName(): String = name.take(3).lowercase().replaceFirstChar(Char::uppercase)
private const val MillisecondsPerDay = 86_400_000L
private val ContentWidth = 900.dp
private val BaghdadContainer = Color(0xFF4B3A1B)
private val BaghdadContent = Color(0xFFFFDFA3)
