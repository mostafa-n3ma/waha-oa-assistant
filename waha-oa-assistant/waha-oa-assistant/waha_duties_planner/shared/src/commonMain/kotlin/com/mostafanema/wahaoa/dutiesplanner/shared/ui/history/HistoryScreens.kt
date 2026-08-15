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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.DailyHistorySummary
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDutyType
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.PlannerSpacing
import com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner.displayName
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

@Composable
fun HistoryRoute(
    dao: PlannerDao,
    onBack: () -> Unit,
    onOpenDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summaries by remember(dao) { dao.observeDailyHistorySummaries() }.collectAsState(emptyList())
    HistoryScreen(summaries, onBack, onOpenDate, modifier)
}

@Composable
private fun HistoryScreen(
    summaries: List<DailyHistorySummary>,
    onBack: () -> Unit,
    onOpenDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { HistoryTopBar("Plan history", "${summaries.size} saved days", onBack) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item("history-intro") {
                Text(
                    "Open a date to review the exact daily plan saved in history.",
                    modifier = Modifier.widthIn(max = ContentWidth).fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (summaries.isEmpty()) {
                item("history-empty") { EmptyHistory() }
            } else {
                items(summaries, key = { "history-${it.date}" }) { summary ->
                    DailyHistoryCard(summary, onClick = { onOpenDate(summary.date) })
                }
            }
            item("history-footer") { Spacer(Modifier.padding(PlannerSpacing.medium)) }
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
    date: LocalDate,
    onBack: () -> Unit,
    onEdit: (List<WahaAssignmentHistoryEntity>, List<RentAssignmentHistoryEntity>) -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val waha by remember(dao, date) { dao.observeWahaHistory(date) }.collectAsState(emptyList())
    val rent by remember(dao, date) { dao.observeRentHistory(date) }.collectAsState(emptyList())
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    DailyHistoryDetailsScreen(
        date = date,
        waha = waha,
        rent = rent,
        onBack = onBack,
        onEdit = { onEdit(waha, rent) },
        onDelete = { confirmDelete = true },
        modifier = modifier,
    )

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
                            dao.deleteDailyHistory(date)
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
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { HistoryTopBar(date.readableDate(), "Daily plan snapshot", onBack, onEdit, onDelete) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(PlannerSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item("daily-summary") { DailySnapshotSummary(waha, rent) }
            item("waha-heading") { SectionHeading("Waha assignments", "${waha.size} records", Icons.Default.DirectionsCar) }
            if (waha.isEmpty()) item("waha-empty") { SectionEmpty("No Waha assignments saved for this date.") }
            items(waha, key = { "waha-${it.id}" }) { WahaHistoryRow(it) }
            item("rent-heading") { SectionHeading("Rent attendance", "${rent.size} records", Icons.Default.Person) }
            if (rent.isEmpty()) item("rent-empty") { SectionEmpty("No rent attendance saved for this date.") }
            items(rent, key = { "rent-${it.id}" }) { RentHistoryRow(it) }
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
private fun SectionHeading(title: String, count: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        modifier = Modifier.widthIn(max = ContentWidth).fillMaxWidth().padding(top = PlannerSpacing.medium, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlannerSpacing.small),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(count, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WahaHistoryRow(record: WahaAssignmentHistoryEntity) {
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth()) {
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
private fun RentHistoryRow(record: RentAssignmentHistoryEntity) {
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
    OutlinedCard(Modifier.widthIn(max = ContentWidth).fillMaxWidth()) {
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
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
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
            if (onEdit == null && onDelete == null) {
                Spacer(Modifier.size(48.dp))
            } else {
                Row {
                    onEdit?.let { edit ->
                        IconButton(onClick = edit, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit daily plan")
                        }
                    }
                    onDelete?.let { delete ->
                        IconButton(onClick = delete, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete daily history", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

private fun LocalDate.readableDate(): String = "$day ${month.shortName()} $year"
private fun Month.shortName(): String = name.take(3).lowercase().replaceFirstChar(Char::uppercase)
private val ContentWidth = 900.dp
private val BaghdadContainer = Color(0xFF4B3A1B)
private val BaghdadContent = Color(0xFFFFDFA3)
