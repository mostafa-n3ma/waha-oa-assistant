package com.mostafanema.wahaoa.dutiesplanner.shared.ui.cars

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.PlannerRepository
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarDirectoryEntry
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarType
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerSpacing
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

@Composable
fun CarsRoute(
    dao: PlannerDao,
    repository: PlannerRepository,
    defaultRefillDate: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cars by remember(dao) { dao.observeWahaCarDirectory() }.collectAsState(emptyList())
    var selectedCar by remember { mutableStateOf<WahaCarDirectoryEntry?>(null) }
    var addingCar by remember { mutableStateOf(false) }
    var reorderingCars by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    CarsScreen(
        cars = cars,
        onBack = onBack,
        onCarSelected = { selectedCar = it },
        onAddCar = { addingCar = true },
        onReorderCars = { reorderingCars = true },
        modifier = modifier,
    )

    if (addingCar) {
        AddCarDialog(
            onDismiss = { addingCar = false },
            onSaveCar = { car ->
                scope.launch {
                    runCatching { repository.saveWahaCar(car.copy(displayOrder = cars.size)) }
                        .onSuccess { addingCar = false }
                        .onFailure { errorMessage = it.message ?: "The car could not be added." }
                }
            },
        )
    }

    if (reorderingCars) {
        CarOrderDialog(
            initialCars = cars,
            onDismiss = { reorderingCars = false },
            onSave = { orderedCars ->
                scope.launch {
                    runCatching {
                        repository.saveWahaCarOrder(orderedCars.map { it.toEntity() })
                    }.onSuccess {
                        reorderingCars = false
                    }.onFailure { errorMessage = it.message ?: "The car order could not be saved." }
                }
            },
        )
    }

    selectedCar?.let { car ->
        CarManagementDialog(
            car = car,
            defaultRefillDate = defaultRefillDate,
            onDismiss = { selectedCar = null },
            onSaveCar = { updated ->
                scope.launch {
                    runCatching { repository.saveWahaCar(updated) }
                        .onSuccess { selectedCar = null }
                        .onFailure { errorMessage = it.message ?: "The car could not be updated." }
                }
            },
            onRecordRefill = { date ->
                scope.launch {
                    runCatching { repository.recordFuelRefill(car.id, date) }
                        .onSuccess { selectedCar = null }
                        .onFailure { errorMessage = it.message ?: "The refuel record could not be saved." }
                }
            },
        )
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("Car information not changed") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorMessage = null }) { Text("OK") } },
        )
    }
}

@Composable
fun CarsScreen(
    cars: List<WahaCarDirectoryEntry>,
    onBack: () -> Unit,
    onCarSelected: (WahaCarDirectoryEntry) -> Unit,
    onAddCar: () -> Unit,
    onReorderCars: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { CarsTopBar(onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddCar) {
                Icon(Icons.Default.Add, contentDescription = "Add Waha car")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "cars-summary") {
                CarsSummary(cars = cars, modifier = Modifier.widthIn(max = 900.dp))
            }
            item(key = "cars-order") {
                OutlinedButton(
                    onClick = onReorderCars,
                    modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth(),
                ) {
                    Icon(Icons.Default.SwapVert, contentDescription = null)
                    Spacer(Modifier.width(PlannerSpacing.small))
                    Text("Rearrange cars")
                }
            }
            items(cars, key = { "car-${it.id}" }) { car ->
                CarDirectoryRow(
                    car = car,
                    onClick = { onCarSelected(car) },
                    modifier = Modifier.widthIn(max = 900.dp),
                )
            }
            item(key = "cars-footer") { Spacer(Modifier.padding(PlannerSpacing.medium)) }
        }
    }
}

@Composable
private fun CarOrderDialog(
    initialCars: List<WahaCarDirectoryEntry>,
    onDismiss: () -> Unit,
    onSave: (List<WahaCarDirectoryEntry>) -> Unit,
) {
    var cars by remember(initialCars) { mutableStateOf(initialCars) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
        title = { Text("Rearrange Waha cars") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall),
            ) {
                Text(
                    "This order is used in the planner and every plan preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                cars.forEachIndexed { index, car ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${index + 1}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(PlannerSpacing.small))
                            Column(Modifier.weight(1f)) {
                                Text(car.plateNumber, fontWeight = FontWeight.SemiBold)
                                Text(car.type.displayName(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                enabled = index > 0,
                                onClick = { cars = cars.move(index, index - 1) },
                            ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move ${car.plateNumber} up") }
                            IconButton(
                                enabled = index < cars.lastIndex,
                                onClick = { cars = cars.move(index, index + 1) },
                            ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move ${car.plateNumber} down") }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(cars) }) { Text("Save order") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun List<WahaCarDirectoryEntry>.move(from: Int, to: Int): List<WahaCarDirectoryEntry> =
    toMutableList().apply { add(to, removeAt(from)) }

private fun WahaCarDirectoryEntry.toEntity() = WahaCarEntity(
    id = id,
    type = type,
    plateNumber = plateNumber,
    status = status,
    displayOrder = displayOrder,
)

@Composable
private fun AddCarDialog(
    onDismiss: () -> Unit,
    onSaveCar: (WahaCarEntity) -> Unit,
) {
    var plateNumber by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(WahaCarType.LAND_CRUISER) }
    var status by remember { mutableStateOf(WahaCarStatus.ACTIVE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
        title = { Text("Add Waha car") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            ) {
                OutlinedTextField(
                    value = plateNumber,
                    onValueChange = { plateNumber = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Plate number") },
                    singleLine = true,
                )
                CarChoiceGroup(
                    label = "Car type",
                    options = WahaCarType.entries,
                    selected = type,
                    optionText = WahaCarType::displayName,
                    onSelected = { type = it },
                )
                CarChoiceGroup(
                    label = "Status",
                    options = WahaCarStatus.entries,
                    selected = status,
                    optionText = WahaCarStatus::displayName,
                    onSelected = { status = it },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveCar(
                        WahaCarEntity(
                            type = type,
                            plateNumber = plateNumber.trim(),
                            status = status,
                        ),
                    )
                },
                enabled = plateNumber.isNotBlank(),
            ) {
                Text("Add car")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CarsTopBar(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PlannerSpacing.small, vertical = PlannerSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Waha cars", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Status and fuel records", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.size(48.dp))
        }
    }
}

@Composable
private fun CarsSummary(cars: List<WahaCarDirectoryEntry>, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            CarSummaryValue("Active", cars.count { it.status == WahaCarStatus.ACTIVE }, MaterialTheme.colorScheme.primary)
            CarSummaryValue("Broken", cars.count { it.status == WahaCarStatus.BROKEN }, MaterialTheme.colorScheme.error)
            CarSummaryValue("In repair", cars.count { it.status == WahaCarStatus.IN_REPAIR }, MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun CarSummaryValue(label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CarDirectoryRow(car: WahaCarDirectoryEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            Surface(
                modifier = Modifier.size(50.dp),
                shape = RoundedCornerShape(14.dp),
                color = car.status.containerColor(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = car.status.contentColor())
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                    Text(car.plateNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    CarStatusPill(car.status)
                }
                Text(car.type.displayName(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.LocalGasStation, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        car.lastFuelRefillDate?.let { "Last refuel ${it.readableDate()}" } ?: "No refuel recorded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CarManagementDialog(
    car: WahaCarDirectoryEntry,
    defaultRefillDate: LocalDate,
    onDismiss: () -> Unit,
    onSaveCar: (WahaCarEntity) -> Unit,
    onRecordRefill: (LocalDate) -> Unit,
) {
    var plateNumber by remember(car) { mutableStateOf(car.plateNumber) }
    var type by remember(car) { mutableStateOf(car.type) }
    var status by remember(car) { mutableStateOf(car.status) }
    var refillDate by remember(car, defaultRefillDate) { mutableStateOf(defaultRefillDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = refillDate.toEpochDays() * MillisecondsPerDay,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { milliseconds ->
                            refillDate = LocalDate.fromEpochDays((milliseconds / MillisecondsPerDay).toInt())
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Select")
                }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = datePickerState)
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
        title = { Text("Manage car ${car.plateNumber}") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            ) {
                OutlinedTextField(
                    value = plateNumber,
                    onValueChange = { plateNumber = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Plate number") },
                    singleLine = true,
                )
                CarChoiceGroup(
                    label = "Car type",
                    options = WahaCarType.entries,
                    selected = type,
                    optionText = WahaCarType::displayName,
                    onSelected = { type = it },
                )
                CarChoiceGroup(
                    label = "Status",
                    options = WahaCarStatus.entries,
                    selected = status,
                    optionText = WahaCarStatus::displayName,
                    onSelected = { status = it },
                )
                Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                    Text("Fuel refill", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        car.lastFuelRefillDate?.let { "Latest record: ${it.readableDate()}" } ?: "No previous refill record",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp),
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(PlannerSpacing.small))
                        Text("Refill date: ${refillDate.readableDate()}")
                    }
                    OutlinedButton(
                        onClick = { onRecordRefill(refillDate) },
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Default.LocalGasStation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(PlannerSpacing.small))
                        Text("Record refuel")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveCar(
                        WahaCarEntity(
                            id = car.id,
                            type = type,
                            plateNumber = plateNumber,
                            status = status,
                            displayOrder = car.displayOrder,
                        ),
                    )
                },
                enabled = plateNumber.isNotBlank(),
            ) {
                Text("Save car")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun <T> CarChoiceGroup(
    label: String,
    options: List<T>,
    selected: T,
    optionText: (T) -> String,
    onSelected: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        options.chunked(2).forEach { rowOptions ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                rowOptions.forEach { option ->
                    FilterChip(
                        selected = option == selected,
                        onClick = { onSelected(option) },
                        label = { Text(optionText(option), maxLines = 1) },
                        modifier = Modifier.weight(1f).sizeIn(minHeight = 44.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
                if (rowOptions.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CarStatusPill(status: WahaCarStatus) {
    Surface(shape = CircleShape, color = status.containerColor()) {
        Text(
            status.displayName(),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = status.contentColor(),
            maxLines = 1,
        )
    }
}

@Composable
private fun WahaCarStatus.containerColor(): Color = when (this) {
    WahaCarStatus.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
    WahaCarStatus.BROKEN -> MaterialTheme.colorScheme.errorContainer
    WahaCarStatus.IN_REPAIR -> MaterialTheme.colorScheme.secondaryContainer
}

@Composable
private fun WahaCarStatus.contentColor(): Color = when (this) {
    WahaCarStatus.ACTIVE -> MaterialTheme.colorScheme.onPrimaryContainer
    WahaCarStatus.BROKEN -> MaterialTheme.colorScheme.onErrorContainer
    WahaCarStatus.IN_REPAIR -> MaterialTheme.colorScheme.onSecondaryContainer
}

private fun WahaCarStatus.displayName(): String = when (this) {
    WahaCarStatus.ACTIVE -> "Active"
    WahaCarStatus.BROKEN -> "Broken"
    WahaCarStatus.IN_REPAIR -> "In repair"
}

private fun WahaCarType.displayName(): String = when (this) {
    WahaCarType.LAND_CRUISER -> "Land Cruiser"
    WahaCarType.FORD -> "Ford"
    WahaCarType.PICKUP -> "Pickup"
    WahaCarType.BULLETPROOF_PICKUP -> "Bulletproof pickup"
}

private fun LocalDate.readableDate(): String = "$day ${month.shortName()} $year"

private fun Month.shortName(): String = name.take(3).lowercase().replaceFirstChar(Char::uppercase)

private const val MillisecondsPerDay = 86_400_000L
