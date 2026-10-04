package com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.PlannerRepository
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.components.SearchableDropdownMenu
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.components.SearchableMultiSelectDropdownMenu
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

private val CompactWidth = 700.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyPlannerRoute(
    plannerState: DailyPlannerState,
    repository: PlannerRepository,
    onPlanSaved: (LocalDate) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onDriverDetails: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState = plannerState.uiState
    var selectedSection by remember { mutableStateOf(PlannerSection.WAHA) }
    var repairCarId by remember { mutableStateOf<Long?>(null) }
    var selectedCarId by remember { mutableStateOf<Long?>(null) }
    var addValueTarget by remember { mutableStateOf<SavedValueTarget?>(null) }
    var validationIssues by remember { mutableStateOf(emptyList<PlannerValidationIssue>()) }
    var showRequestSheet by remember { mutableStateOf(false) }
    var showRequestImport by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DailyPlannerScreen(
        uiState = uiState,
        selectedSection = selectedSection,
        onSectionSelected = { selectedSection = it },
        onWahaDriverSelected = plannerState::assignWahaDriver,
        onWahaUserSelected = plannerState::updateWahaUser,
        onWahaDestinationSelected = plannerState::updateWahaDestination,
        onWahaDutyTypeSelected = plannerState::updateWahaDutyType,
        onRentStatusSelected = plannerState::updateRentStatus,
        onRentDutyTypeSelected = plannerState::updateRentDutyType,
        onRentUserSelected = plannerState::updateRentUser,
        onRentDestinationSelected = plannerState::updateRentDestination,
        onAddValue = { addValueTarget = it },
        onDriverDetails = onDriverDetails,
        onCarDetails = { selectedCarId = it },
        onRepairTransfer = { repairCarId = it },
        onSave = {
            val issues = plannerState.validateForSave()
            if (issues.isNotEmpty()) {
                validationIssues = issues
            } else {
                scope.launch {
                    runCatching {
                        repository.replaceDailyPlan(
                            date = uiState.planDate,
                            waha = plannerState.buildWahaHistoryRecords(),
                            rent = plannerState.buildRentHistoryRecords(),
                        )
                    }.onSuccess {
                        onPlanSaved(uiState.planDate)
                    }.onFailure { error ->
                        snackbarHostState.showSnackbar(error.message ?: "The plan could not be saved")
                    }
                }
            }
        },
        onOpenHistory = onOpenHistory,
        onOpenSettings = onOpenSettings,
        onOpenRequests = { showRequestSheet = true },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )

    if (showRequestSheet) {
        RequestInboxBottomSheet(
            requests = uiState.requests,
            onToggle = plannerState::toggleRequest,
            onDelete = plannerState::deleteRequest,
            onClearCompleted = plannerState::clearCompletedRequests,
            onClearAll = plannerState::clearAllRequests,
            onImport = {
                showRequestSheet = false
                showRequestImport = true
            },
            onDismiss = { showRequestSheet = false },
        )
    }

    if (showRequestImport) {
        WhatsAppRequestImportDialog(
            onDismiss = {
                showRequestImport = false
                showRequestSheet = true
            },
            onImport = { text ->
                val importedCount = plannerState.importWhatsAppRequests(text)
                if (importedCount > 0) {
                    showRequestImport = false
                    showRequestSheet = true
                    scope.launch {
                        snackbarHostState.showSnackbar("Imported $importedCount requests")
                    }
                }
                importedCount
            },
        )
    }

    repairCarId?.let { carId ->
        uiState.wahaCars.firstOrNull { it.carId == carId }?.let { car ->
            RepairTransferDialog(
                car = car,
                driver = uiState.drivers.firstOrNull { it.id == car.driverId },
                onDismiss = { repairCarId = null },
            )
        }
    }

    selectedCarId?.let { carId ->
        uiState.wahaCars.firstOrNull { it.carId == carId }?.let { car ->
            CarDetailsDialog(
                car = car,
                onStatusSelected = { status ->
                    scope.launch {
                        runCatching {
                            repository.saveWahaCar(
                                WahaCarEntity(
                                    id = car.carId,
                                    type = car.carType,
                                    plateNumber = car.plateNumber,
                                    status = status,
                                    displayOrder = car.displayOrder,
                                ),
                            )
                        }.onSuccess {
                            plannerState.updateWahaCarStatus(carId, status)
                        }.onFailure { error ->
                            snackbarHostState.showSnackbar(error.message ?: "Car status could not be updated")
                        }
                    }
                },
                onDismiss = { selectedCarId = null },
            )
        }
    }

    if (validationIssues.isNotEmpty()) {
        SaveValidationDialog(
            issues = validationIssues,
            onDismiss = { validationIssues = emptyList() },
        )
    }

    addValueTarget?.let { target ->
        AddSavedValueDialog(
            kind = target.kind,
            onDismiss = { addValueTarget = null },
            onConfirm = { value ->
                plannerState.saveNewValue(target, value)
                scope.launch {
                    when (target.kind) {
                        SavedValueKind.USER -> repository.addSavedUser(value)
                        SavedValueKind.DESTINATION -> repository.addSavedDestination(value)
                    }
                }
                addValueTarget = null
            },
        )
    }
}

@Composable
fun DailyPlannerScreen(
    uiState: DailyPlannerUiState,
    selectedSection: PlannerSection,
    onSectionSelected: (PlannerSection) -> Unit,
    onWahaDriverSelected: (Long, Long?) -> Unit,
    onWahaUserSelected: (Long, String?) -> Unit,
    onWahaDestinationSelected: (Long, String?) -> Unit,
    onWahaDutyTypeSelected: (Long, WahaDutyType) -> Unit,
    onRentStatusSelected: (Long, RentDutyStatus) -> Unit,
    onRentDutyTypeSelected: (Long, RentDutyType) -> Unit,
    onRentUserSelected: (Long, String?) -> Unit,
    onRentDestinationSelected: (Long, String?) -> Unit,
    onAddValue: (SavedValueTarget) -> Unit,
    onDriverDetails: (Long, String) -> Unit,
    onCarDetails: (Long) -> Unit,
    onRepairTransfer: (Long) -> Unit,
    onSave: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRequests: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PlannerTopBar(
                pendingRequestCount = uiState.requests.count { !it.isCompleted },
                onOpenRequests = onOpenRequests,
                onSave = onSave,
                onOpenHistory = onOpenHistory,
                onOpenSettings = onOpenSettings,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            if (maxWidth < CompactWidth) {
                CompactPlannerContent(
                    uiState = uiState,
                    selectedSection = selectedSection,
                    onSectionSelected = onSectionSelected,
                    onWahaDriverSelected = onWahaDriverSelected,
                    onWahaUserSelected = onWahaUserSelected,
                    onWahaDestinationSelected = onWahaDestinationSelected,
                    onWahaDutyTypeSelected = onWahaDutyTypeSelected,
                    onRentStatusSelected = onRentStatusSelected,
                    onRentDutyTypeSelected = onRentDutyTypeSelected,
                    onRentUserSelected = onRentUserSelected,
                    onRentDestinationSelected = onRentDestinationSelected,
                    onAddValue = onAddValue,
                    onDriverDetails = onDriverDetails,
                    onCarDetails = onCarDetails,
                    onRepairTransfer = onRepairTransfer,
                )
            } else {
                ExpandedPlannerContent(
                    uiState = uiState,
                    onWahaDriverSelected = onWahaDriverSelected,
                    onWahaUserSelected = onWahaUserSelected,
                    onWahaDestinationSelected = onWahaDestinationSelected,
                    onWahaDutyTypeSelected = onWahaDutyTypeSelected,
                    onRentStatusSelected = onRentStatusSelected,
                    onRentDutyTypeSelected = onRentDutyTypeSelected,
                    onRentUserSelected = onRentUserSelected,
                    onRentDestinationSelected = onRentDestinationSelected,
                    onAddValue = onAddValue,
                    onDriverDetails = onDriverDetails,
                    onCarDetails = onCarDetails,
                    onRepairTransfer = onRepairTransfer,
                )
            }
        }
    }
}

@Composable
private fun PlannerTopBar(
    pendingRequestCount: Int,
    onOpenRequests: () -> Unit,
    onSave: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        BoxWithConstraints {
            val compact = maxWidth < CompactWidth
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) PlannerSpacing.small else PlannerSpacing.large,
                        vertical = PlannerSpacing.medium,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) PlannerSpacing.small else PlannerSpacing.medium),
            ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary,
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsCar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(10.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Car Daily Planner",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Waha Assistance",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
                IconButton(
                    onClick = onOpenRequests,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Box {
                        Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = "Open temporary requests")
                        if (pendingRequestCount > 0) {
                            Surface(
                                modifier = Modifier.align(Alignment.TopEnd).sizeIn(minWidth = 18.dp, minHeight = 18.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        pendingRequestCount.coerceAtMost(99).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onError,
                                    )
                                }
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(Icons.Default.History, contentDescription = "Open plan history")
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Open settings and management")
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = if (compact) PlannerSpacing.small else PlannerSpacing.medium),
                ) {
                    Icon(Icons.Default.Save, contentDescription = if (compact) "Save" else null, modifier = Modifier.size(18.dp))
                    if (!compact) {
                        Spacer(Modifier.width(PlannerSpacing.small))
                        Text("Save")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactPlannerContent(
    uiState: DailyPlannerUiState,
    selectedSection: PlannerSection,
    onSectionSelected: (PlannerSection) -> Unit,
    onWahaDriverSelected: (Long, Long?) -> Unit,
    onWahaUserSelected: (Long, String?) -> Unit,
    onWahaDestinationSelected: (Long, String?) -> Unit,
    onWahaDutyTypeSelected: (Long, WahaDutyType) -> Unit,
    onRentStatusSelected: (Long, RentDutyStatus) -> Unit,
    onRentDutyTypeSelected: (Long, RentDutyType) -> Unit,
    onRentUserSelected: (Long, String?) -> Unit,
    onRentDestinationSelected: (Long, String?) -> Unit,
    onAddValue: (SavedValueTarget) -> Unit,
    onDriverDetails: (Long, String) -> Unit,
    onCarDetails: (Long) -> Unit,
    onRepairTransfer: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(PlannerSpacing.medium),
        verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
    ) {
        item(key = "summary") { PlannerSummary(uiState = uiState, compact = true) }
        stickyHeader(key = "tabs") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.background,
                shadowElevation = 3.dp,
            ) {
                PlannerSectionTabs(
                    selected = selectedSection,
                    onSelected = onSectionSelected,
                    modifier = Modifier.padding(vertical = PlannerSpacing.small),
                )
            }
        }
        item(key = "section-header") {
            SectionHeader(
                section = selectedSection,
                summary = if (selectedSection == PlannerSection.WAHA) {
                    wahaSummary(uiState.wahaCars)
                } else {
                    rentSummary(uiState.rentDrivers)
                },
            )
        }
        if (selectedSection == PlannerSection.WAHA) {
            items(uiState.wahaCars, key = { "waha-${it.carId}" }) { item ->
                WahaAssignmentCard(
                    item = item,
                    selectedDriver = uiState.drivers.firstOrNull { it.id == item.driverId },
                    availableDrivers = uiState.driversForSelector(item.carId),
                    savedUsers = uiState.savedUsers,
                    savedDestinations = uiState.savedDestinations,
                    allowedDutyTypes = uiState.allowedWahaDutyTypes,
                    onDriverSelected = { onWahaDriverSelected(item.carId, it) },
                    onUserSelected = { onWahaUserSelected(item.carId, it) },
                    onDestinationSelected = { onWahaDestinationSelected(item.carId, it) },
                    onDutyTypeSelected = { onWahaDutyTypeSelected(item.carId, it) },
                    onAddUser = { onAddValue(SavedValueTarget.WahaUser(item.carId)) },
                    onAddDestination = { onAddValue(SavedValueTarget.WahaDestination(item.carId)) },
                    onDriverDetails = {
                        uiState.drivers.firstOrNull { it.id == item.driverId }
                            ?.let { onDriverDetails(it.id, it.wahaId) }
                    },
                    onCarDetails = { onCarDetails(item.carId) },
                    onRepairTransfer = { onRepairTransfer(item.carId) },
                )
            }
        } else {
            items(uiState.rentDrivers, key = { "rent-${it.driverId}" }) { item ->
                RentAssignmentCard(
                    item = item,
                    savedUsers = uiState.savedUsers,
                    savedDestinations = uiState.savedDestinations,
                    onStatusSelected = { onRentStatusSelected(item.driverId, it) },
                    onDutyTypeSelected = { onRentDutyTypeSelected(item.driverId, it) },
                    onUserSelected = { onRentUserSelected(item.driverId, it) },
                    onDestinationSelected = { onRentDestinationSelected(item.driverId, it) },
                    onAddUser = { onAddValue(SavedValueTarget.RentUser(item.driverId)) },
                    onAddDestination = { onAddValue(SavedValueTarget.RentDestination(item.driverId)) },
                )
            }
        }
        item(key = "footer") { PlannerFooter() }
    }
}

@Composable
private fun ExpandedPlannerContent(
    uiState: DailyPlannerUiState,
    onWahaDriverSelected: (Long, Long?) -> Unit,
    onWahaUserSelected: (Long, String?) -> Unit,
    onWahaDestinationSelected: (Long, String?) -> Unit,
    onWahaDutyTypeSelected: (Long, WahaDutyType) -> Unit,
    onRentStatusSelected: (Long, RentDutyStatus) -> Unit,
    onRentDutyTypeSelected: (Long, RentDutyType) -> Unit,
    onRentUserSelected: (Long, String?) -> Unit,
    onRentDestinationSelected: (Long, String?) -> Unit,
    onAddValue: (SavedValueTarget) -> Unit,
    onDriverDetails: (Long, String) -> Unit,
    onCarDetails: (Long) -> Unit,
    onRepairTransfer: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(PlannerSpacing.large),
        verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
    ) {
        PlannerSummary(uiState = uiState, compact = false)
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            PlannerPanel(
                section = PlannerSection.WAHA,
                summary = wahaSummary(uiState.wahaCars),
                modifier = Modifier.weight(1.35f).fillMaxHeight(),
            ) {
                items(uiState.wahaCars, key = { "waha-${it.carId}" }) { item ->
                    WahaAssignmentCard(
                        item = item,
                        selectedDriver = uiState.drivers.firstOrNull { it.id == item.driverId },
                        availableDrivers = uiState.driversForSelector(item.carId),
                        savedUsers = uiState.savedUsers,
                        savedDestinations = uiState.savedDestinations,
                        allowedDutyTypes = uiState.allowedWahaDutyTypes,
                        onDriverSelected = { onWahaDriverSelected(item.carId, it) },
                        onUserSelected = { onWahaUserSelected(item.carId, it) },
                        onDestinationSelected = { onWahaDestinationSelected(item.carId, it) },
                        onDutyTypeSelected = { onWahaDutyTypeSelected(item.carId, it) },
                        onAddUser = { onAddValue(SavedValueTarget.WahaUser(item.carId)) },
                        onAddDestination = { onAddValue(SavedValueTarget.WahaDestination(item.carId)) },
                        onDriverDetails = {
                            uiState.drivers.firstOrNull { it.id == item.driverId }
                                ?.let { onDriverDetails(it.id, it.wahaId) }
                        },
                        onCarDetails = { onCarDetails(item.carId) },
                        onRepairTransfer = { onRepairTransfer(item.carId) },
                    )
                }
            }
            PlannerPanel(
                section = PlannerSection.RENT,
                summary = rentSummary(uiState.rentDrivers),
                modifier = Modifier.weight(.8f).fillMaxHeight(),
            ) {
                items(uiState.rentDrivers, key = { "rent-${it.driverId}" }) { item ->
                    RentAssignmentCard(
                        item = item,
                        savedUsers = uiState.savedUsers,
                        savedDestinations = uiState.savedDestinations,
                        onStatusSelected = { onRentStatusSelected(item.driverId, it) },
                        onDutyTypeSelected = { onRentDutyTypeSelected(item.driverId, it) },
                        onUserSelected = { onRentUserSelected(item.driverId, it) },
                        onDestinationSelected = { onRentDestinationSelected(item.driverId, it) },
                        onAddUser = { onAddValue(SavedValueTarget.RentUser(item.driverId)) },
                        onAddDestination = { onAddValue(SavedValueTarget.RentDestination(item.driverId)) },
                    )
                }
            }
        }
        PlannerFooter()
    }
}

@Composable
private fun PlannerPanel(
    section: PlannerSection,
    summary: String,
    modifier: Modifier = Modifier,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    OutlinedCard(modifier = modifier) {
        SectionHeader(section = section, summary = summary, modifier = Modifier.padding(PlannerSpacing.medium))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
            content = content,
        )
    }
}

@Composable
private fun PlannerSummary(
    uiState: DailyPlannerUiState,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    if (compact) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
            DateSummaryCard(uiState)
            Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                MetricCard("Period", "${uiState.periodDay} of 31", Modifier.weight(1f))
                MetricCard("Waha", "${uiState.wahaCars.count { it.driverId != null }} of ${uiState.wahaCars.size}", Modifier.weight(1f))
                MetricCard("Rental", "${uiState.rentDrivers.count { it.dutyStatus == RentDutyStatus.ON_DUTY }} duty", Modifier.weight(1f))
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
        ) {
            DateSummaryCard(uiState, Modifier.weight(1.8f))
            MetricCard("Timesheet period", "${shortDate(uiState.periodStart)} – ${shortDate(uiState.periodEnd)}", Modifier.weight(1f))
            MetricCard("Period day", "${uiState.periodDay} of 31", Modifier.weight(.8f))
            MetricCard("Waha assigned", "${uiState.wahaCars.count { it.driverId != null }} of ${uiState.wahaCars.size}", Modifier.weight(.8f))
        }
    }
}

@Composable
private fun DateSummaryCard(
    uiState: DailyPlannerUiState,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(PlannerSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                PlannerLabel("Planning for")
                Text(
                    text = longDate(uiState.planDate),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
            }
            StatusBadge(text = "Plan date", tone = BadgeTone.GREEN)
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(PlannerSpacing.medium)) {
            PlannerLabel(label)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlannerSectionTabs(
    selected: PlannerSection,
    onSelected: (PlannerSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(PlannerSpacing.xSmall),
        horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall),
    ) {
        PlannerSection.entries.forEach { section ->
            val isSelected = section == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onSelected(section) },
                shape = RoundedCornerShape(9.dp),
                color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                tonalElevation = if (isSelected) 2.dp else 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (section == PlannerSection.WAHA) "Waha drivers" else "Rental drivers",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    section: PlannerSection,
    summary: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
    ) {
        Icon(
            imageVector = if (section == PlannerSection.WAHA) Icons.Default.Business else Icons.Default.LocalTaxi,
            contentDescription = null,
            tint = if (section == PlannerSection.WAHA) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = if (section == PlannerSection.WAHA) "Waha fleet" else "Rental drivers",
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WahaAssignmentCard(
    item: WahaPlanItem,
    selectedDriver: PlannerDriver?,
    availableDrivers: List<PlannerDriver>,
    savedUsers: List<String>,
    savedDestinations: List<String>,
    allowedDutyTypes: Set<WahaDutyType>,
    onDriverSelected: (Long?) -> Unit,
    onUserSelected: (String?) -> Unit,
    onDestinationSelected: (String?) -> Unit,
    onDutyTypeSelected: (WahaDutyType) -> Unit,
    onAddUser: () -> Unit,
    onAddDestination: () -> Unit,
    onDriverDetails: () -> Unit,
    onCarDetails: () -> Unit,
    onRepairTransfer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (item.carStatus) {
        WahaCarStatus.ACTIVE -> MaterialTheme.colorScheme.surface
        WahaCarStatus.BROKEN -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .32f)
        WahaCarStatus.IN_REPAIR -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)
    }

    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
    ) {
        Column(
            modifier = Modifier.padding(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                IconButton(
                    onClick = onCarDetails,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        Icons.Default.DirectionsCar,
                        contentDescription = "View and edit car ${item.plateNumber}",
                        tint = when (item.carStatus) {
                            WahaCarStatus.ACTIVE -> MaterialTheme.colorScheme.primary
                            WahaCarStatus.BROKEN -> MaterialTheme.colorScheme.error
                            WahaCarStatus.IN_REPAIR -> MaterialTheme.colorScheme.secondary
                        },
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.plateNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        item.carType.displayName(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when (item.carStatus) {
                    WahaCarStatus.BROKEN -> StatusBadge("Broken · repair transfer", BadgeTone.ORANGE)
                    WahaCarStatus.IN_REPAIR -> StatusBadge("In repair", BadgeTone.ORANGE)
                    WahaCarStatus.ACTIVE -> Unit
                }
                if (item.carStatus == WahaCarStatus.BROKEN) {
                    IconButton(
                        onClick = onRepairTransfer,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Default.Build, contentDescription = "Configure repair transfer")
                    }
                }
            }

            if (!item.canBePlanned) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(PlannerSpacing.medium),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text("Car unavailable while it is in the repair shop", style = MaterialTheme.typography.bodyMedium)
                }
                return@Column
            }

            PlannerDropdown(
                label = if (item.carStatus == WahaCarStatus.BROKEN) "Driver taking car to repair" else "Driver",
                selectedText = selectedDriver?.let { "${it.englishName} · ${it.regularDutyDays} regular" },
                placeholder = "Select available driver",
                options = availableDrivers,
                optionText = { "${it.englishName} · ${it.regularDutyDays} regular" },
                optionEnabled = { !it.isOnLeave },
                onSelected = { onDriverSelected(it.id) },
                onClear = if (selectedDriver != null) ({ onDriverSelected(null) }) else null,
            )

            selectedDriver?.let { driver ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                ) {
                    Text(
                        text = "${driver.regularDutyDays} regular · ${driver.overtimeDays} overtime · ${driver.currentStreakDays}-day streak",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(
                        onClick = onDriverDetails,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Default.PersonSearch, contentDescription = "View ${driver.englishName} attendance")
                    }
                }
            }

            if (item.carStatus == WahaCarStatus.BROKEN) {
                ReadOnlyPlannerField(label = "Used by", value = "No user — repair transfer")
            } else {
                SavedValueDropdown(
                    label = "Used by",
                    selectedText = item.usedBy,
                    placeholder = "Select user",
                    options = savedUsers,
                    enabled = selectedDriver != null,
                    onSelected = onUserSelected,
                    onAddNew = onAddUser,
                )
            }

            SavedValueDropdown(
                label = "Destination",
                selectedText = item.destination,
                placeholder = "Select destination",
                options = savedDestinations,
                enabled = selectedDriver != null,
                onSelected = onDestinationSelected,
                onAddNew = onAddDestination,
            )

            WahaDutySelector(
                selected = item.dutyType,
                enabled = selectedDriver != null,
                allowedDutyTypes = allowedDutyTypes,
                onSelected = onDutyTypeSelected,
            )
        }
    }
}

@Composable
private fun RentAssignmentCard(
    item: RentPlanItem,
    savedUsers: List<String>,
    savedDestinations: List<String>,
    onStatusSelected: (RentDutyStatus) -> Unit,
    onDutyTypeSelected: (RentDutyType) -> Unit,
    onUserSelected: (String?) -> Unit,
    onDestinationSelected: (String?) -> Unit,
    onAddUser: () -> Unit,
    onAddDestination: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium),
        ) {
            Column {
                Text(
                    text = "${item.englishName} · ${item.arabicName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Car ${item.carPlateNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            ) {
                RentDutyStatus.entries.forEach { status ->
                    val selectedContainerColor = when (status) {
                        RentDutyStatus.ON_DUTY -> MaterialTheme.colorScheme.primaryContainer
                        RentDutyStatus.ON_REST -> MaterialTheme.colorScheme.secondaryContainer
                        RentDutyStatus.ABSENT -> MaterialTheme.colorScheme.errorContainer
                    }
                    val selectedLabelColor = when (status) {
                        RentDutyStatus.ON_DUTY -> MaterialTheme.colorScheme.onPrimaryContainer
                        RentDutyStatus.ON_REST -> MaterialTheme.colorScheme.onSecondaryContainer
                        RentDutyStatus.ABSENT -> MaterialTheme.colorScheme.onErrorContainer
                    }
                    FilterChip(
                        selected = status == item.dutyStatus,
                        onClick = { onStatusSelected(status) },
                        label = { Text(status.displayName()) },
                        modifier = Modifier.weight(1f).sizeIn(minHeight = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = selectedContainerColor,
                            selectedLabelColor = selectedLabelColor,
                        ),
                    )
                }
            }

            if (item.dutyStatus == RentDutyStatus.ON_DUTY) {
                PlannerDropdown(
                    label = "Duty type",
                    selectedText = item.dutyType?.displayName(),
                    placeholder = "Select duty type",
                    options = RentDutyType.entries,
                    optionText = RentDutyType::displayName,
                    onSelected = onDutyTypeSelected,
                )
                SavedValueDropdown(
                    label = "Used by",
                    selectedText = item.usedBy,
                    placeholder = "Select user",
                    options = savedUsers,
                    onSelected = onUserSelected,
                    onAddNew = onAddUser,
                )
                SavedValueDropdown(
                    label = "Destination",
                    selectedText = item.destination,
                    placeholder = "Select destination",
                    options = savedDestinations,
                    onSelected = onDestinationSelected,
                    onAddNew = onAddDestination,
                )
            } else {
                Text(
                    text = if (item.dutyStatus == RentDutyStatus.ON_REST) {
                        "Rest is still counted as an attendance day in the monthly report."
                    } else {
                        "Absence is recorded but is not counted as an attendance day."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WahaDutySelector(
    selected: WahaDutyType,
    onSelected: (WahaDutyType) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    allowedDutyTypes: Set<WahaDutyType> = WahaDutyType.entries.toSet(),
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall),
    ) {
        PlannerLabel("Duty")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
        ) {
            WahaDutyType.entries.forEach { dutyType ->
                val isOnDuty = dutyType == WahaDutyType.ON_DUTY
                FilterChip(
                    selected = selected == dutyType,
                    onClick = { onSelected(dutyType) },
                    enabled = enabled && dutyType in allowedDutyTypes,
                    label = { Text(dutyType.displayName()) },
                    modifier = Modifier.weight(1f).sizeIn(minHeight = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isOnDuty) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        selectedLabelColor = if (isOnDuty) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    ),
                )
            }
        }
        if (allowedDutyTypes.size == 1) {
            Text(
                text = if (WahaDutyType.OVERTIME in allowedDutyTypes) {
                    "Government holiday · overtime assignments only"
                } else {
                    "Normal working date · regular duty only"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun <T> PlannerDropdown(
    label: String,
    selectedText: String?,
    placeholder: String,
    options: List<T>,
    optionText: (T) -> String,
    optionEnabled: (T) -> Boolean = { true },
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall)) {
        PlannerLabel(label)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
            ) {
                Text(
                    text = selectedText ?: placeholder,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selectedText == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
            }
            SearchableDropdownMenu(
                expanded = expanded,
                options = options,
                optionText = optionText,
                optionEnabled = optionEnabled,
                disabledSuffix = "On leave",
                onSelected = onSelected,
                onDismissRequest = { expanded = false },
                modifier = Modifier.widthIn(min = 240.dp, max = 420.dp),
                onClear = onClear,
            )
        }
    }
}

@Composable
private fun SavedValueDropdown(
    label: String,
    selectedText: String?,
    placeholder: String,
    options: List<String>,
    onSelected: (String?) -> Unit,
    onAddNew: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedValues = remember(selectedText) { selectedText.toSavedValueSelections() }
    val allOptions = remember(options, selectedValues) { (options + selectedValues).distinct() }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall)) {
        PlannerLabel(label)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
            ) {
                Text(
                    text = selectedText ?: placeholder,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selectedText == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
            }
            SearchableMultiSelectDropdownMenu(
                expanded = expanded,
                options = allOptions,
                optionText = { it },
                selectedOptions = selectedValues,
                onSelectionChanged = { onSelected(it.toSavedValueSnapshot()) },
                onDismissRequest = { expanded = false },
                modifier = Modifier.widthIn(min = 240.dp, max = 420.dp),
                onAddNew = onAddNew,
                addNewLabel = "Add new ${label.lowercase()}",
            )
        }
    }
}

private fun String?.toSavedValueSelections(): List<String> = this
    ?.split(',')
    ?.map(String::trim)
    ?.filter(String::isNotEmpty)
    ?.distinct()
    .orEmpty()

private fun List<String>.toSavedValueSnapshot(): String? =
    map(String::trim).filter(String::isNotEmpty).distinct().joinToString(", ").ifEmpty { null }

@Composable
private fun ReadOnlyPlannerField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall)) {
        PlannerLabel(label)
        Surface(
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(modifier = Modifier.padding(horizontal = PlannerSpacing.medium), contentAlignment = Alignment.CenterStart) {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PlannerLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private enum class BadgeTone { GREEN, ORANGE }

@Composable
private fun StatusBadge(text: String, tone: BadgeTone, modifier: Modifier = Modifier) {
    val background = when (tone) {
        BadgeTone.GREEN -> MaterialTheme.colorScheme.primaryContainer
        BadgeTone.ORANGE -> MaterialTheme.colorScheme.secondaryContainer
    }
    val content = when (tone) {
        BadgeTone.GREEN -> MaterialTheme.colorScheme.onPrimaryContainer
        BadgeTone.ORANGE -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(modifier = modifier, shape = CircleShape, color = background) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = PlannerSpacing.small, vertical = PlannerSpacing.xSmall),
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlannerFooter(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = PlannerSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
    ) {
        Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Text(
            "Plan can be saved now and edited later from History.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriverDetailsSheet(
    driver: PlannerDriver,
    planDate: LocalDate,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PlannerSpacing.large, vertical = PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.large),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(driver.englishName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${driver.arabicName} · Waha ID ${driver.wahaId}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close driver details")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                MetricCard("Regular", driver.regularDutyDays.toString(), Modifier.weight(1f))
                MetricCard("Overtime", driver.overtimeDays.toString(), Modifier.weight(1f))
                MetricCard("Streak", "${driver.currentStreakDays} days", Modifier.weight(1f))
            }
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                Text("Current timesheet period", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                DriverCalendar()
            }
            Text(
                text = if (driver.isOnLeave) {
                    "This driver has an approved leave on ${shortDate(planDate)} and cannot be assigned."
                } else {
                    "Available for this plan. Today’s selection would make ${driver.regularDutyDays + 1} regular duties in the current period."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(PlannerSpacing.small))
        }
    }
}

@Composable
private fun DriverCalendar(modifier: Modifier = Modifier) {
    val days = (26..31).toList() + (1..15).toList()
    val dutyDays = setOf(26, 28, 31, 2, 7, 9, 12, 14, 15)
    val overtimeDays = setOf(29)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall)) {
        days.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall)) {
                week.forEach { day ->
                    val background = when (day) {
                        in overtimeDays -> MaterialTheme.colorScheme.secondaryContainer
                        in dutyDays -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = background,
                    ) {
                        Box(modifier = Modifier.height(38.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = when (day) {
                                    in overtimeDays -> "$day O"
                                    in dutyDays -> "$day D"
                                    else -> day.toString()
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CarDetailsDialog(
    car: WahaPlanItem,
    onStatusSelected: (WahaCarStatus) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
        title = { Text("Car ${car.plateNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                RepairDetailRow("Type", car.carType.displayName())
                RepairDetailRow("Current status", car.carStatus.displayName())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                ) {
                    Icon(
                        Icons.Default.LocalGasStation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        PlannerLabel("Last fuel refill")
                        Text(
                            text = car.lastFuelRefillDate?.let(::longDate) ?: "Not recorded",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                HorizontalDivider()
                PlannerLabel("Change car status")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall),
                ) {
                    WahaCarStatus.entries.forEach { status ->
                        FilterChip(
                            selected = car.carStatus == status,
                            onClick = { onStatusSelected(status) },
                            label = {
                                Text(
                                    status.displayName(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = if (car.carStatus == status) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when (status) {
                                    WahaCarStatus.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
                                    WahaCarStatus.BROKEN -> MaterialTheme.colorScheme.errorContainer
                                    WahaCarStatus.IN_REPAIR -> MaterialTheme.colorScheme.secondaryContainer
                                },
                            ),
                        )
                    }
                }
                Text(
                    text = when (car.carStatus) {
                        WahaCarStatus.ACTIVE -> "This car is available for normal daily assignments."
                        WahaCarStatus.BROKEN -> "Assign only a driver and repair destination; no company user is allowed."
                        WahaCarStatus.IN_REPAIR -> "This car is unavailable and cannot be added to the daily plan."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun SaveValidationDialog(
    issues: List<PlannerValidationIssue>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text("Plan cannot be saved") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                Text(
                    text = "Fix the following ${issues.size} ${if (issues.size == 1) "assignment" else "assignments"}, then tap Save again.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                ) {
                    itemsIndexed(
                        items = issues,
                        key = { index, issue -> "$index-${issue.title}" },
                    ) { index, issue ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = .35f))
                                .padding(PlannerSpacing.medium),
                            horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.xSmall),
                            ) {
                                Text(
                                    text = issue.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = issue.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Review plan")
            }
        },
    )
}

@Composable
private fun RepairTransferDialog(
    car: WahaPlanItem,
    driver: PlannerDriver?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Build, contentDescription = null) },
        title = { Text("Repair transfer · Car ${car.plateNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                Text(
                    "This is a driver duty for taking a broken Waha car to repair. No company user is assigned to the car.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                RepairDetailRow("Car condition", "Broken")
                RepairDetailRow("Assigned driver", driver?.englishName ?: "Not selected")
                RepairDetailRow("Used by", "No user — repair transfer")
                RepairDetailRow("Destination", car.destination ?: "Not selected")
                RepairDetailRow("Duty", car.dutyType.displayName())
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } },
    )
}

private fun WahaCarStatus.displayName(): String = when (this) {
    WahaCarStatus.ACTIVE -> "Active"
    WahaCarStatus.BROKEN -> "Broken"
    WahaCarStatus.IN_REPAIR -> "In repair"
}

@Composable
private fun RepairDetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, modifier = Modifier.weight(1.4f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequestInboxBottomSheet(
    requests: List<PlannerRequestItem>,
    onToggle: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onClearCompleted: () -> Unit,
    onClearAll: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val pending = requests.filterNot(PlannerRequestItem::isCompleted)
    val completed = requests.filter(PlannerRequestItem::isCompleted)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
                .widthIn(max = 900.dp),
        ) {
            val sheetContentHeight = (maxHeight * .82f).coerceAtMost(680.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sheetContentHeight)
                    .navigationBarsPadding()
                    .padding(horizontal = PlannerSpacing.medium),
                verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Requests", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${pending.size} pending · ${completed.size} completed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = onImport) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(PlannerSpacing.xSmall))
                    Text("Paste requests")
                }
            }

            if (requests.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.AutoMirrored.Filled.NoteAdd,
                            contentDescription = null,
                            modifier = Modifier.size(42.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(PlannerSpacing.small))
                        Text("No temporary requests", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Paste copied WhatsApp messages to build the checklist.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = PlannerSpacing.small),
                    verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
                ) {
                    if (pending.isNotEmpty()) {
                        item(key = "pending-header") {
                            Text("Pending", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        items(pending, key = { "request-${it.id}" }) { request ->
                            RequestChecklistRow(request, onToggle, onDelete)
                        }
                    }
                    if (completed.isNotEmpty()) {
                        item(key = "completed-header") {
                            Text(
                                "Completed",
                                modifier = Modifier.padding(top = PlannerSpacing.small),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(completed, key = { "request-${it.id}" }) { request ->
                            RequestChecklistRow(request, onToggle, onDelete)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (completed.isNotEmpty()) {
                        TextButton(onClick = onClearCompleted) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null)
                            Spacer(Modifier.width(PlannerSpacing.xSmall))
                            Text("Clear completed")
                        }
                    }
                    TextButton(onClick = onClearAll) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(PlannerSpacing.xSmall))
                        Text("Clear all")
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun RequestChecklistRow(
    request: PlannerRequestItem,
    onToggle: (Int) -> Unit,
    onDelete: (Int) -> Unit,
) {
    val contentColor = if (request.isCompleted) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().clickable { onToggle(request.id) },
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (request.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PlannerSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = request.isCompleted,
                onCheckedChange = { onToggle(request.id) },
            )
            Column(Modifier.weight(1f)) {
                Text(
                    request.requesterName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    textDecoration = if (request.isCompleted) TextDecoration.LineThrough else null,
                )
                Text(
                    request.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                )
            }
            IconButton(onClick = { onDelete(request.id) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete request from ${request.requesterName}")
            }
        }
    }
}

@Composable
private fun WhatsAppRequestImportDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Int,
) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        withFrameNanos { }
        focusRequester.requestFocus()
        withFrameNanos { }
        keyboardController?.show()
    }

    AlertDialog(
        modifier = Modifier.imePadding(),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null) },
        title = { Text("Paste WhatsApp requests") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small)) {
                OutlinedButton(
                    onClick = {
                        @Suppress("DEPRECATION")
                        val clipboardText = clipboardManager.getText()?.text.orEmpty()
                        if (clipboardText.isNotEmpty()) {
                            text = clipboardText
                            error = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Paste everything from clipboard")
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    placeholder = { Text("Paste the copied WhatsApp messages here") },
                    minLines = 8,
                    maxLines = 14,
                    isError = error != null,
                    supportingText = error?.let { message -> ({ Text(message) }) },
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = {
                    if (onImport(text) == 0) {
                        error = "No new WhatsApp requests were found. Check the copied text or remove duplicates."
                    }
                },
            ) {
                Text("Import")
            }
        },
    )
}

@Composable
private fun AddSavedValueDialog(
    kind: SavedValueKind,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(kind) { mutableStateOf("") }
    val noun = if (kind == SavedValueKind.USER) "user" else "destination"
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Add, contentDescription = null) },
        title = { Text("Add new $noun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlannerSpacing.medium)) {
                Text(
                    "This value will be saved and offered in future daily plans.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (kind == SavedValueKind.USER) "User or team name" else "Destination") },
                    singleLine = true,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(PlannerSpacing.small))
                Text("Save & select")
            }
        },
    )
}

private fun wahaSummary(items: List<WahaPlanItem>): String {
    val regularJobs = items.count { it.carStatus == WahaCarStatus.ACTIVE && it.driverId != null }
    val repairTransfers = items.count { it.isRepairTransfer }
    val open = items.count { it.canBePlanned && it.driverId == null }
    val unavailable = items.count { !it.canBePlanned }
    return "$regularJobs jobs · $repairTransfers repair · $open open · $unavailable unavailable"
}

private fun rentSummary(items: List<RentPlanItem>): String {
    val duty = items.count { it.dutyStatus == RentDutyStatus.ON_DUTY }
    val rest = items.count { it.dutyStatus == RentDutyStatus.ON_REST }
    val absent = items.count { it.dutyStatus == RentDutyStatus.ABSENT }
    return "$duty duty · $rest rest · $absent absent"
}

private fun longDate(date: LocalDate): String =
    "${date.dayOfWeek.displayName()}, ${date.day} ${date.month.displayName()} ${date.year}"

private fun shortDate(date: LocalDate): String = "${date.day} ${date.month.displayName()}"

private fun DayOfWeek.displayName(): String = when (this) {
    DayOfWeek.MONDAY -> "Monday"
    DayOfWeek.TUESDAY -> "Tuesday"
    DayOfWeek.WEDNESDAY -> "Wednesday"
    DayOfWeek.THURSDAY -> "Thursday"
    DayOfWeek.FRIDAY -> "Friday"
    DayOfWeek.SATURDAY -> "Saturday"
    DayOfWeek.SUNDAY -> "Sunday"
}

private fun Month.displayName(): String = when (this) {
    Month.JANUARY -> "January"
    Month.FEBRUARY -> "February"
    Month.MARCH -> "March"
    Month.APRIL -> "April"
    Month.MAY -> "May"
    Month.JUNE -> "June"
    Month.JULY -> "July"
    Month.AUGUST -> "August"
    Month.SEPTEMBER -> "September"
    Month.OCTOBER -> "October"
    Month.NOVEMBER -> "November"
    Month.DECEMBER -> "December"
}
