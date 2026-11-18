package com.mostafanema.wahaoa.dutiesplanner.shared.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HolidayVillage
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.PlannerRepository
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.CarFuelRefillEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.FuelRefillDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerHolidayEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.PlannerSavedValuesStore
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.PlannerSavedValues
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerSpacing
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.components.SearchableDropdownMenu
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

enum class SavedListKind(val title: String, val singular: String) {
    USERS("Saved users", "user"),
    DESTINATIONS("Saved destinations", "destination"),
}

@Composable
fun SettingsRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    defaultDate: LocalDate,
    onBack: () -> Unit,
    onOpenDrivers: () -> Unit,
    onOpenCars: () -> Unit,
    onOpenRefills: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenDestinations: () -> Unit,
    onOpenHolidays: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val drivers by remember(dao) { dao.observeWahaDrivers() }.collectAsState(emptyList())
    var showOvertime by remember { mutableStateOf(false) }
    var showLeaves by remember { mutableStateOf(false) }
    var savingLeave by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ManagementScaffold(title = "Settings & management", subtitle = "Planner master data", onBack = onBack, modifier = modifier) {
        item {
            Text(
                "Edit the information used by every daily plan.",
                modifier = Modifier.widthIn(max = ContentWidth).fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { ManagementLink(Icons.Default.Groups, "Drivers", "Waha and rent driver information", onOpenDrivers) }
        item { ManagementLink(Icons.Default.DirectionsCar, "Waha cars", "Plate, type, condition and latest refuel", onOpenCars) }
        item { ManagementLink(Icons.Default.MoreTime, "Register overtime", "Change an existing Waha duty to overtime", { showOvertime = true }) }
        item { ManagementLink(Icons.Default.PersonOff, "Driver leaves", "Register approved leave periods", { showLeaves = true }) }
        item { ManagementLink(Icons.Default.LocalGasStation, "Refuel history", "Add, correct or remove fuel dates", onOpenRefills) }
        item { ManagementLink(Icons.Default.People, "Saved users", "Names available in Used by menus", onOpenUsers) }
        item { ManagementLink(Icons.Default.Place, "Saved destinations", "Locations available in destination menus", onOpenDestinations) }
        item { ManagementLink(Icons.Default.HolidayVillage, "Government holidays", "Dates that accept Waha overtime only", onOpenHolidays) }
    }

    if (showOvertime) {
        OvertimeRegistrationDialog(
            drivers = drivers,
            initialDate = defaultDate,
            onDismiss = { showOvertime = false },
            onSave = { driverId, date ->
                scope.launch {
                    runCatching { repository.registerWahaOvertime(driverId, date) }
                        .onSuccess { showOvertime = false }
                        .onFailure { error = it.message ?: "Overtime could not be registered." }
                }
            },
        )
    }
    if (showLeaves) {
        DriverLeavesDialog(
            drivers = drivers,
            initialDate = defaultDate,
            saving = savingLeave,
            onDismiss = { if (!savingLeave) showLeaves = false },
            onSave = { driverId, startDate, endDate ->
                scope.launch {
                    savingLeave = true
                    runCatching { repository.saveDriverLeavePeriod(driverId, startDate, endDate) }
                        .onSuccess { showLeaves = false }
                        .onFailure { error = it.message ?: "The leave period could not be saved." }
                    savingLeave = false
                }
            },
        )
    }
    error?.let { ErrorDialog(it) { error = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OvertimeRegistrationDialog(
    drivers: List<WahaDriverEntity>,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Long, LocalDate) -> Unit,
) {
    var driverId by remember(drivers) { mutableStateOf(drivers.firstOrNull()?.id) }
    var date by remember(initialDate) { mutableStateOf(initialDate) }
    var showPicker by remember { mutableStateOf(false) }
    var driverMenuExpanded by remember { mutableStateOf(false) }
    if (showPicker) {
        PlannerDatePicker(date, { date = it; showPicker = false }, { showPicker = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.MoreTime, contentDescription = null) },
        title = { Text("Register Waha overtime") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            ) {
                Text(
                    "Select a driver and a saved duty. The history record will be changed from regular duty to overtime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp)) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Spacer(Modifier.width(PlannerSpacing.small))
                    Text(date.readableDate())
                }
                Box {
                    OutlinedButton(
                        onClick = { driverMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp),
                    ) {
                        Text(
                            drivers.firstOrNull { it.id == driverId }
                                ?.let { "${it.englishName} · ${it.wahaId}" }
                                ?: "Choose a driver",
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                    }
                    SearchableDropdownMenu(
                        expanded = driverMenuExpanded,
                        options = drivers,
                        optionText = { "${it.englishName} · ${it.wahaId}" },
                        onSelected = { driverId = it.id },
                        onDismissRequest = { driverMenuExpanded = false },
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { driverId?.let { onSave(it, date) } }, enabled = driverId != null) { Text("Register overtime") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriverLeavesDialog(
    drivers: List<WahaDriverEntity>,
    initialDate: LocalDate,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, LocalDate, LocalDate) -> Unit,
) {
    var driverId by remember(drivers) { mutableStateOf(drivers.firstOrNull()?.id) }
    var startDate by remember(initialDate) { mutableStateOf(initialDate) }
    var endDate by remember(initialDate) { mutableStateOf(initialDate) }
    var dateField by remember { mutableStateOf<LeaveDateField?>(null) }
    var driverMenuExpanded by remember { mutableStateOf(false) }
    dateField?.let { field ->
        val selectedDate = if (field == LeaveDateField.START) startDate else endDate
        PlannerDatePicker(
            selectedDate,
            onSelect = { selected ->
                when (field) {
                    LeaveDateField.START -> {
                        startDate = selected
                        if (endDate < selected) endDate = selected
                    }
                    LeaveDateField.END -> endDate = selected
                }
                dateField = null
            },
            onDismiss = { dateField = null },
        )
        return
    }
    val selectedDriver = drivers.firstOrNull { it.id == driverId }
    val dateRangeValid = startDate <= endDate
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        icon = { Icon(Icons.Default.PersonOff, contentDescription = null) },
        title = { Text("Register annual leave") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall)) {
                    Text("Driver", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box {
                        OutlinedButton(
                            onClick = { driverMenuExpanded = true },
                            enabled = !saving && drivers.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp),
                        ) {
                            Text(
                                selectedDriver?.let { "${it.englishName} · ${it.wahaId}" } ?: "Choose a driver",
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                        }
                        SearchableDropdownMenu(
                            expanded = driverMenuExpanded,
                            options = drivers,
                            optionText = { "${it.englishName} · ${it.wahaId}" },
                            onSelected = { driverId = it.id },
                            onDismissRequest = { driverMenuExpanded = false },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                    LeaveDateButton(
                        label = "Leave starts",
                        date = startDate,
                        enabled = !saving,
                        onClick = { dateField = LeaveDateField.START },
                        modifier = Modifier.weight(1f),
                    )
                    LeaveDateButton(
                        label = "Leave ends",
                        date = endDate,
                        enabled = !saving,
                        onClick = { dateField = LeaveDateField.END },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!dateRangeValid) {
                    Text(
                        "Leave end date cannot be before the start date.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    val days = endDate.toEpochDays() - startDate.toEpochDays() + 1
                    Text(
                        "$days calendar ${if (days == 1L) "day" else "days"} will be registered as leave.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { driverId?.let { onSave(it, startDate, endDate) } },
                enabled = !saving && driverId != null && dateRangeValid,
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(PlannerSpacing.small))
                    Text("Saving…")
                } else {
                    Text("Save leave")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@Composable
private fun LeaveDateButton(
    label: String,
    date: LocalDate,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.sizeIn(minHeight = 64.dp),
        contentPadding = PaddingValues(horizontal = PlannerSpacing.small, vertical = PlannerSpacing.small),
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(date.readableDate(), style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

private enum class LeaveDateField {
    START,
    END,
}

@Composable
private fun ManagementLink(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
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
                Icon(icon, contentDescription = null, modifier = Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SavedListRoute(
    store: PlannerSavedValuesStore,
    repository: PlannerRepository,
    kind: SavedListKind,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val saved by store.values.collectAsState(PlannerSavedValues(emptyList(), emptyList()))
    val values = when (kind) {
        SavedListKind.USERS -> saved.users
        SavedListKind.DESTINATIONS -> saved.destinations
    }
    var editedValue by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ManagementScaffold(
        title = kind.title,
        subtitle = "${values.size} saved",
        onBack = onBack,
        modifier = modifier,
        floatingActionButton = { FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Default.Add, "Add ${kind.singular}") } },
    ) {
        if (values.isEmpty()) item { EmptyMessage("No ${kind.title.lowercase()} yet") }
        items(values, key = { it }) { value ->
            SimpleEditableRow(
                icon = if (kind == SavedListKind.USERS) Icons.Default.People else Icons.Default.Place,
                title = value,
                subtitle = "Tap to edit",
                onClick = { editedValue = value },
            )
        }
    }

    if (adding || editedValue != null) {
        TextValueDialog(
            title = if (adding) "Add ${kind.singular}" else "Edit ${kind.singular}",
            initialValue = editedValue.orEmpty(),
            onDismiss = { adding = false; editedValue = null },
            onSave = { newValue ->
                scope.launch {
                    runCatching {
                        when (kind) {
                            SavedListKind.USERS -> if (adding) repository.addSavedUser(newValue) else repository.updateSavedUser(editedValue.orEmpty(), newValue)
                            SavedListKind.DESTINATIONS -> if (adding) repository.addSavedDestination(newValue) else repository.updateSavedDestination(editedValue.orEmpty(), newValue)
                        }
                    }.onFailure { error = it.message }
                    adding = false
                    editedValue = null
                }
            },
            onDelete = editedValue?.let { oldValue ->
                {
                    scope.launch {
                        when (kind) {
                            SavedListKind.USERS -> repository.deleteSavedUser(oldValue)
                            SavedListKind.DESTINATIONS -> repository.deleteSavedDestination(oldValue)
                        }
                        editedValue = null
                    }
                }
            },
        )
    }
    error?.let { ErrorDialog(it) { error = null } }
}

@Composable
fun RefuelHistoryRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    defaultDate: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val refills by remember(dao) { dao.observeAllFuelRefills() }.collectAsState(emptyList())
    val cars by remember(dao) { dao.observeWahaCarDirectory() }.collectAsState(emptyList())
    var edited by remember { mutableStateOf<FuelRefillDirectoryEntry?>(null) }
    var adding by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ManagementScaffold(
        title = "Refuel history",
        subtitle = "${refills.size} records",
        onBack = onBack,
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(onClick = { if (cars.isNotEmpty()) adding = true }) {
                Icon(Icons.Default.Add, "Add refuel record")
            }
        },
    ) {
        if (refills.isEmpty()) item { EmptyMessage("No refuel records yet") }
        items(refills, key = { it.id }) { refill ->
            SimpleEditableRow(
                icon = Icons.Default.LocalGasStation,
                title = refill.carPlateNumber,
                subtitle = refill.refillDate.readableDate(),
                onClick = { edited = refill },
            )
        }
    }

    if (adding || edited != null) {
        RefuelDialog(
            cars = cars,
            initialCarId = edited?.carId ?: cars.firstOrNull()?.id,
            initialDate = edited?.refillDate ?: defaultDate,
            canDelete = edited != null,
            onDismiss = { adding = false; edited = null },
            onSave = { carId, date ->
                scope.launch {
                    runCatching {
                        repository.saveFuelRefill(CarFuelRefillEntity(id = edited?.id ?: 0, carId = carId, refillDate = date))
                    }.onFailure { error = it.message ?: "The refuel record could not be saved." }
                    adding = false
                    edited = null
                }
            },
            onDelete = edited?.let { refill ->
                { scope.launch { repository.deleteFuelRefill(refill.id); edited = null } }
            },
        )
    }
    error?.let { ErrorDialog(it) { error = null } }
}

@Composable
fun HolidaysRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    defaultDate: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val holidays by remember(dao) { dao.observeAllHolidays() }.collectAsState(emptyList())
    var edited by remember { mutableStateOf<PlannerHolidayEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ManagementScaffold(
        title = "Government holidays",
        subtitle = "${holidays.size} dates",
        onBack = onBack,
        modifier = modifier,
        floatingActionButton = { FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Default.Add, "Add holiday") } },
    ) {
        if (holidays.isEmpty()) item { EmptyMessage("No government holidays recorded") }
        items(holidays, key = { it.id }) { holiday ->
            SimpleEditableRow(
                icon = Icons.Default.HolidayVillage,
                title = holiday.name,
                subtitle = holiday.date.readableDate(),
                onClick = { edited = holiday },
            )
        }
    }

    if (adding || edited != null) {
        HolidayDialog(
            initialName = edited?.name.orEmpty(),
            initialDate = edited?.date ?: defaultDate,
            canDelete = edited != null,
            onDismiss = { adding = false; edited = null },
            onSave = { name, date ->
                scope.launch {
                    runCatching { repository.saveHoliday(PlannerHolidayEntity(id = edited?.id ?: 0, name = name.trim(), date = date)) }
                        .onFailure { error = it.message ?: "The holiday could not be saved." }
                    adding = false
                    edited = null
                }
            },
            onDelete = edited?.let { holiday ->
                { scope.launch { repository.deleteHoliday(holiday.id); edited = null } }
            },
        )
    }
    error?.let { ErrorDialog(it) { error = null } }
}

@Composable
private fun ManagementScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    floatingActionButton: @Composable () -> Unit = {},
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ManagementTopBar(title, subtitle, onBack) },
        floatingActionButton = floatingActionButton,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
private fun ManagementTopBar(title: String, subtitle: String, onBack: () -> Unit) {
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
            Spacer(Modifier.size(48.dp))
        }
    }
}

@Composable
private fun SimpleEditableRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    OutlinedCard(
        modifier = Modifier.widthIn(max = ContentWidth).fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyMessage(message: String) {
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth()) {
        Text(message, modifier = Modifier.padding(PlannerSpacing.large), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TextValueDialog(
    title: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
        title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true) },
        confirmButton = { Button(onClick = { onSave(value) }, enabled = value.isNotBlank()) { Text("Save") } },
        dismissButton = {
            Row {
                onDelete?.let { delete -> TextButton(onClick = delete) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(4.dp)); Text("Delete") } }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefuelDialog(
    cars: List<WahaCarDirectoryEntry>,
    initialCarId: Long?,
    initialDate: LocalDate,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, LocalDate) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var carId by remember(initialCarId) { mutableStateOf(initialCarId) }
    var date by remember(initialDate) { mutableStateOf(initialDate) }
    var showPicker by remember { mutableStateOf(false) }
    if (showPicker) {
        PlannerDatePicker(date, { date = it; showPicker = false }, { showPicker = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.LocalGasStation, null) },
        title = { Text(if (canDelete) "Edit refuel record" else "Add refuel record") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                Text("Waha car", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                cars.forEach { car ->
                    FilterChip(
                        selected = car.id == carId,
                        onClick = { carId = car.id },
                        label = { Text("${car.plateNumber} · ${car.type.name.replace('_', ' ').lowercase()}") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp)) {
                    Icon(Icons.Default.CalendarMonth, null); Spacer(Modifier.width(PlannerSpacing.small)); Text(date.readableDate())
                }
            }
        },
        confirmButton = { Button(onClick = { carId?.let { onSave(it, date) } }, enabled = carId != null) { Text("Save") } },
        dismissButton = {
            Row {
                onDelete?.let { delete -> TextButton(onClick = delete) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(4.dp)); Text("Delete") } }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HolidayDialog(
    initialName: String,
    initialDate: LocalDate,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, LocalDate) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var date by remember(initialDate) { mutableStateOf(initialDate) }
    var showPicker by remember { mutableStateOf(false) }
    if (showPicker) {
        PlannerDatePicker(date, { date = it; showPicker = false }, { showPicker = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.HolidayVillage, null) },
        title = { Text(if (canDelete) "Edit government holiday" else "Add government holiday") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Holiday name") }, singleLine = true)
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp)) {
                    Icon(Icons.Default.CalendarMonth, null); Spacer(Modifier.width(PlannerSpacing.small)); Text(date.readableDate())
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(name, date) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = {
            Row {
                onDelete?.let { delete -> TextButton(onClick = delete) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(4.dp)); Text("Delete") } }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlannerDatePicker(initialDate: LocalDate, onSelect: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDate.toEpochDays() * MillisecondsPerDay)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onSelect(LocalDate.fromEpochDays((it / MillisecondsPerDay).toInt())) }
            }) { Text("Select") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}

@Composable
private fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Information not changed") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

private fun LocalDate.readableDate(): String = "$day ${month.shortName()} $year"
private fun Month.shortName(): String = name.take(3).lowercase().replaceFirstChar(Char::uppercase)
private const val MillisecondsPerDay = 86_400_000L
private val ContentWidth = 900.dp
