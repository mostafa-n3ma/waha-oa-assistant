package com.mostafanema.wahaoa.dutiesplanner.shared.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private val PlanBackground = Color(0xFF07130E)
private val PlanSurface = Color(0xFF10241A)
private val PlanAlternateSurface = Color(0xFF193124)
private val PlanGreen = Color(0xFF71D59A)
private val RentSurface = Color(0xFF332313)
private val RentAlternateSurface = Color(0xFF432F18)
private val RentOrange = Color(0xFFFFB45B)
private val PlanMuted = Color(0xFFAAC0B3)
private val PlanWhite = Color(0xFFF4FBF6)
private val PlanAmber = Color(0xFFFFC768)
@Composable
fun PlanImagePreviewRoute(
    dao: PlannerDao,
    date: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val waha by remember(dao, date) { dao.observeWahaHistory(date) }.collectAsState(emptyList())
    val rent by remember(dao, date) { dao.observeRentHistory(date) }.collectAsState(emptyList())
    val wahaDrivers by remember(dao) { dao.observeWahaDrivers() }.collectAsState(emptyList())
    val rentDrivers by remember(dao) { dao.observeRentDrivers() }.collectAsState(emptyList())
    val plan = remember(date, waha, rent, wahaDrivers, rentDrivers) {
        buildPlanImageModel(date, waha, rent, wahaDrivers, rentDrivers)
    }

    PlanImagePreviewScreen(plan = plan, onBack = onBack, modifier = modifier)
}

@Composable
private fun PlanImagePreviewScreen(
    plan: PlanImageModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val graphicsLayer = rememberGraphicsLayer()
    val shareController = rememberPlanImageShareController()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var sharing by remember { mutableStateOf(false) }
    var displayedPlan by remember(plan) { mutableStateOf(plan) }
    var showReorderDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Plan preview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(displayedPlan.date.displayDate(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.size(48.dp))
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Button(
                    enabled = !sharing,
                    onClick = {
                        scope.launch {
                            sharing = true
                            try {
                                val image = graphicsLayer.toImageBitmap()
                                shareController.share(image, "Daily_Duties_Plan_${displayedPlan.date}.png")
                            } catch (error: Throwable) {
                                snackbarHostState.showSnackbar(error.message ?: "The plan image could not be shared")
                            } finally {
                                sharing = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    if (sharing) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Share, contentDescription = null)
                    }
                    Spacer(Modifier.size(8.dp))
                    Text(if (sharing) "Preparing image…" else shareController.actionLabel)
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OutlinedButton(
                onClick = { showReorderDialog = true },
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(bottom = 10.dp),
            ) {
                Icon(Icons.Default.SwapVert, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Reorder plan")
            }
            DailyDutiesPlanDocument(
                plan = displayedPlan,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .drawWithContent {
                        graphicsLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(graphicsLayer)
                    },
            )
        }
    }

    if (showReorderDialog) {
        PlanReorderDialog(
            plan = displayedPlan,
            onMoveWaha = { key, direction ->
                displayedPlan = displayedPlan.copy(
                    waha = displayedPlan.waha.moveBy(key, direction) { it.key },
                )
            },
            onMoveRent = { key, direction ->
                displayedPlan = displayedPlan.copy(
                    rent = displayedPlan.rent.moveBy(key, direction) { it.key },
                )
            },
            onDismiss = { showReorderDialog = false },
        )
    }
}

@Composable
private fun DailyDutiesPlanDocument(
    plan: PlanImageModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(PlanBackground),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF0D2B1C)).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(PlanGreen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Color(0xFF092216), modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Daily Duties Plan", color = PlanWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("WAHA ASSISTANCE", color = PlanGreen, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Text(
                plan.date.compactDate(),
                color = PlanWhite,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
            )
        }

        PlanSectionLabel("WAHA", PlanGreen)
        PlanColumnLabels(
            accent = PlanGreen,
            background = Color(0xFF0B1B13),
        )
        if (plan.waha.isEmpty()) PlanEmptyRow("No Waha duties")
        plan.waha.forEachIndexed { index, row ->
            WahaPlanRow(row, index % 2 == 1)
        }

        PlanSectionLabel("RENT", RentOrange)
        PlanColumnLabels(
            accent = RentOrange,
            background = Color(0xFF281B0F),
        )
        if (plan.rent.isEmpty()) PlanEmptyRow("No rent duties")
        plan.rent.forEachIndexed { index, row ->
            RentPlanRow(row, index % 2 == 1)
        }

        Text(
            "Generated from the saved daily plan",
            modifier = Modifier.fillMaxWidth().background(Color(0xFF06100B)).padding(7.dp),
            color = PlanMuted,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PlanSectionLabel(label: String, accent: Color) {
    Text(
        label,
        modifier = Modifier.fillMaxWidth().background(Color(0xFF07130E)).padding(horizontal = 12.dp, vertical = 6.dp),
        color = accent,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun PlanColumnLabels(
    accent: Color,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().background(background).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PlanColumnLabel("CAR NUMBER", Modifier.weight(0.27f), accent)
        PlanColumnLabel("DRIVER / PHONE", Modifier.weight(0.38f), accent)
        PlanColumnLabel("USER / DESTINATION", Modifier.weight(0.35f), accent, TextAlign.End)
    }
}

@Composable
private fun PlanColumnLabel(
    text: String,
    modifier: Modifier,
    color: Color,
    alignment: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        textAlign = alignment,
    )
}

@Composable
private fun WahaPlanRow(
    row: WahaPlanImageRow,
    alternate: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(if (alternate) PlanAlternateSurface else PlanSurface).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(0.27f)) {
            Text(row.carPlate, color = PlanWhite, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Text(row.carType, color = PlanMuted, style = MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.weight(0.38f)) {
            Text(row.name, color = PlanWhite, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (row.phone.isNotBlank()) Text(row.phone, color = PlanGreen, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        Column(Modifier.weight(0.35f), horizontalAlignment = Alignment.End) {
            if (row.dutyType == WahaDutyType.OVERTIME) PlanBadge("OVERTIME", PlanAmber)
            Text("${row.usedBy}  →  ${row.destination}", color = PlanWhite, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, maxLines = 2)
        }
    }
}

@Composable
private fun RentPlanRow(
    row: RentPlanImageRow,
    alternate: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(if (alternate) RentAlternateSurface else RentSurface).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(0.27f)) {
            Text(row.carPlate, color = PlanWhite, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Text("Rent car", color = PlanMuted, style = MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.weight(0.38f)) {
            Text(row.name, color = PlanWhite, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (row.phone.isNotBlank()) Text(row.phone, color = RentOrange, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        Column(Modifier.weight(0.35f), horizontalAlignment = Alignment.End) {
            if (row.dutyType == RentDutyType.BAGHDAD) PlanBadge("BAGHDAD", RentOrange)
            Text("${row.usedBy}  →  ${row.destination}", color = PlanWhite, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, maxLines = 2)
        }
    }
}

@Composable
private fun PlanBadge(text: String, accent: Color) {
    Text(
        text,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFF4A3511)).padding(horizontal = 6.dp, vertical = 2.dp),
        color = accent,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun PlanEmptyRow(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth().background(PlanSurface).padding(16.dp), color = PlanMuted, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun PlanReorderDialog(
    plan: PlanImageModel,
    onMoveWaha: (Long, Int) -> Unit,
    onMoveRent: (Long, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var section by remember { mutableStateOf(PreviewOrderSection.WAHA) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
        title = { Text("Reorder daily plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = section == PreviewOrderSection.WAHA,
                        onClick = { section = PreviewOrderSection.WAHA },
                        label = { Text("Waha (${plan.waha.size})") },
                    )
                    FilterChip(
                        selected = section == PreviewOrderSection.RENT,
                        onClick = { section = PreviewOrderSection.RENT },
                        label = { Text("Rent (${plan.rent.size})") },
                    )
                }
                Text(
                    "Drag a row up or down. This list does not scroll.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                when (section) {
                    PreviewOrderSection.WAHA -> plan.waha.forEachIndexed { index, row ->
                        ReorderDialogRow(
                            key = row.key,
                            car = row.carPlate,
                            driver = row.name,
                            accent = PlanGreen,
                            alternate = index % 2 == 1,
                            onMove = { direction -> onMoveWaha(row.key, direction) },
                        )
                    }
                    PreviewOrderSection.RENT -> plan.rent.forEachIndexed { index, row ->
                        ReorderDialogRow(
                            key = row.key,
                            car = row.carPlate,
                            driver = row.name,
                            accent = RentOrange,
                            alternate = index % 2 == 1,
                            onMove = { direction -> onMoveRent(row.key, direction) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun ReorderDialogRow(
    key: Long,
    car: String,
    driver: String,
    accent: Color,
    alternate: Boolean,
    onMove: (Int) -> Unit,
) {
    val currentOnMove by rememberUpdatedState(onMove)
    val threshold = with(LocalDensity.current) { 30.dp.toPx() }
    var accumulatedDrag by remember(key) { mutableFloatStateOf(0f) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (alternate) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
            .pointerInput(key, threshold) {
                detectVerticalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onDragCancel = { accumulatedDrag = 0f },
                    onDragEnd = { accumulatedDrag = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        accumulatedDrag += amount
                        while (accumulatedDrag >= threshold) {
                            currentOnMove(1)
                            accumulatedDrag -= threshold
                        }
                        while (accumulatedDrag <= -threshold) {
                            currentOnMove(-1)
                            accumulatedDrag += threshold
                        }
                    },
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "Drag to reorder",
            tint = accent,
            modifier = Modifier.size(20.dp),
        )
        Text(car, color = accent, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Text(driver, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private enum class PreviewOrderSection { WAHA, RENT }

private data class PlanImageModel(
    val date: LocalDate,
    val waha: List<WahaPlanImageRow>,
    val rent: List<RentPlanImageRow>,
)

private data class WahaPlanImageRow(
    val key: Long,
    val name: String,
    val phone: String,
    val carPlate: String,
    val carType: String,
    val usedBy: String,
    val destination: String,
    val dutyType: WahaDutyType,
)

private data class RentPlanImageRow(
    val key: Long,
    val name: String,
    val phone: String,
    val carPlate: String,
    val usedBy: String,
    val destination: String,
    val dutyType: RentDutyType?,
)

private fun buildPlanImageModel(
    date: LocalDate,
    waha: List<WahaAssignmentHistoryEntity>,
    rent: List<RentAssignmentHistoryEntity>,
    wahaDrivers: List<WahaDriverEntity>,
    rentDrivers: List<RentDriverEntity>,
): PlanImageModel {
    val wahaDirectory = wahaDrivers.associateBy { it.id }
    val rentDirectory = rentDrivers.associateBy { it.id }
    return PlanImageModel(
        date = date,
        waha = waha.map { record ->
            WahaPlanImageRow(
                key = record.id,
                name = record.driverNameSnapshot,
                phone = wahaDirectory[record.driverId]?.phone.orEmpty(),
                carPlate = record.carPlateSnapshot,
                carType = record.carTypeSnapshot.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase),
                usedBy = record.usedBy,
                destination = record.destination,
                dutyType = record.dutyType,
            )
        },
        rent = rent.filter { it.dutyStatus == RentDutyStatus.ON_DUTY }.map { record ->
            RentPlanImageRow(
                key = record.id,
                name = record.driverNameSnapshot,
                phone = rentDirectory[record.driverId]?.phone.orEmpty(),
                carPlate = record.carPlateSnapshot,
                usedBy = record.usedBy.orEmpty(),
                destination = record.destination.orEmpty(),
                dutyType = record.dutyType,
            )
        },
    )
}

private inline fun <T> List<T>.moveBy(key: Long, direction: Int, keyOf: (T) -> Long): List<T> {
    val from = indexOfFirst { keyOf(it) == key }
    if (from == -1) return this
    val to = (from + direction).coerceIn(indices)
    if (from == to) return this
    return toMutableList().apply {
        add(to, removeAt(from))
    }
}

private fun LocalDate.displayDate(): String = "${dayOfWeek.name.lowercase().replaceFirstChar(Char::uppercase)}, $day ${month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)} $year"
private fun LocalDate.compactDate(): String = "$day ${month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)} $year"
