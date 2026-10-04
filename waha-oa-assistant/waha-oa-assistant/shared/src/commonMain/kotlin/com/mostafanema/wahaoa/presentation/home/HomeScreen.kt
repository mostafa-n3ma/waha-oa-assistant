package com.mostafanema.wahaoa.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.util.DatePeriod
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.presentation.eventexport.isEventCsvExportSupported
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeRoute(
    refreshVersion: Long,
    activeUsername: String?,
    onSessionExpired: () -> Unit,
    onSignOut: () -> Unit,
    onApplicationTypeSelected: (ApplicationType) -> Unit,
    onNewAnnualLeave: () -> Unit,
    onNewOvertime: () -> Unit,
    onNewUrgentWork: () -> Unit,
    onCheckOvertimeAbility: () -> Unit,
    onExportTimesheetEvents: () -> Unit,
    readOnlySignedForms: Boolean = false,
    onOpenSignedFormsTodo: () -> Unit = {},
    onOpenSubmissionRequests: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSessionExpired) {
        if (state.isSessionExpired) onSessionExpired()
    }
    LaunchedEffect(refreshVersion) {
        if (refreshVersion > 0L) viewModel.refresh()
    }
    HomeScreen(
        state = state,
        activeUsername = activeUsername,
        onRefresh = viewModel::refresh,
        onSignOut = { viewModel.cancelRefreshAndSignOut(onSignOut) },
        onApplicationTypeSelected = onApplicationTypeSelected,
        onNewAnnualLeave = onNewAnnualLeave,
        onNewOvertime = onNewOvertime,
        onNewUrgentWork = onNewUrgentWork,
        onCheckOvertimeAbility = onCheckOvertimeAbility,
        onExportTimesheetEvents = onExportTimesheetEvents,
        readOnlySignedForms = readOnlySignedForms,
        onOpenSignedFormsTodo = onOpenSignedFormsTodo,
        onOpenSubmissionRequests = onOpenSubmissionRequests,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    activeUsername: String?,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    onApplicationTypeSelected: (ApplicationType) -> Unit,
    onNewAnnualLeave: () -> Unit,
    onNewOvertime: () -> Unit,
    onNewUrgentWork: () -> Unit,
    onCheckOvertimeAbility: () -> Unit,
    onExportTimesheetEvents: () -> Unit,
    readOnlySignedForms: Boolean = false,
    onOpenSignedFormsTodo: () -> Unit = {},
    onOpenSubmissionRequests: () -> Unit = {},
) {
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var quickActionsExpanded by remember { mutableStateOf(false) }
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    TextButton(
                        onClick = { accountMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = activeUsername ?: "Account",
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    DropdownMenu(
                        expanded = accountMenuExpanded,
                        onDismissRequest = { accountMenuExpanded = false },
                    ) {
                        activeUsername?.let { username ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Signed in as", style = MaterialTheme.typography.labelSmall)
                                        Text(username, fontWeight = FontWeight.SemiBold)
                                    }
                                },
                                onClick = {},
                                enabled = false,
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Sign out") },
                            onClick = {
                                accountMenuExpanded = false
                                onSignOut()
                            },
                        )
                    }
                }
                IconButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh applications",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "Dashboard",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Today: ${today.longLabel()}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Current timesheet period",
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = state.summary.period.displayLabel(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Box {
                    TextButton(onClick = { quickActionsExpanded = true }) {
                        Text("Actions")
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                        )
                    }
                    DropdownMenu(
                        expanded = quickActionsExpanded,
                        onDismissRequest = { quickActionsExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Submission requests") },
                            onClick = {
                                quickActionsExpanded = false
                                onOpenSubmissionRequests()
                            },
                        )
                        if (!readOnlySignedForms) {
                            DropdownMenuItem(
                                text = { Text("Check employee balances") },
                                onClick = {
                                    quickActionsExpanded = false
                                    onCheckOvertimeAbility()
                                },
                            )
                            if (isEventCsvExportSupported()) {
                                DropdownMenuItem(
                                    text = { Text("Export timesheet events") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Download, contentDescription = null)
                                    },
                                    onClick = {
                                        quickActionsExpanded = false
                                        onExportTimesheetEvents()
                                    },
                                )
                            }
                        }
                    }
                }

            if (!readOnlySignedForms) BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 720.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NewApplicationButton("New annual leave", onNewAnnualLeave)
                        NewApplicationButton("New overtime", onNewOvertime)
                        NewApplicationButton("New urgent work", onNewUrgentWork)
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NewApplicationButton("New annual leave", onNewAnnualLeave, Modifier.fillMaxWidth())
                        NewApplicationButton("New overtime", onNewOvertime, Modifier.fillMaxWidth())
                        NewApplicationButton("New urgent work", onNewUrgentWork, Modifier.fillMaxWidth())
                    }
                }
            }

            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 640.dp
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SummaryMetric(
                            "Annual leave",
                            state.summary.leaveCount,
                            MetricGreen,
                            { onApplicationTypeSelected(ApplicationType.LEAVE) },
                            Modifier.weight(1f),
                        )
                        SummaryMetric(
                            "Overtime",
                            state.summary.overtimeCount,
                            MetricBlue,
                            { onApplicationTypeSelected(ApplicationType.OVERTIME) },
                            Modifier.weight(1f),
                        )
                        SummaryMetric(
                            "Urgent work",
                            state.summary.urgentWorkCount,
                            MetricAmber,
                            { onApplicationTypeSelected(ApplicationType.URGENT_WORK) },
                            Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SummaryMetric(
                            "Annual leave",
                            state.summary.leaveCount,
                            MetricGreen,
                            { onApplicationTypeSelected(ApplicationType.LEAVE) },
                        )
                        SummaryMetric(
                            "Overtime",
                            state.summary.overtimeCount,
                            MetricBlue,
                            { onApplicationTypeSelected(ApplicationType.OVERTIME) },
                        )
                        SummaryMetric(
                            "Urgent work",
                            state.summary.urgentWorkCount,
                            MetricAmber,
                            { onApplicationTypeSelected(ApplicationType.URGENT_WORK) },
                        )
                    }
                }
            }

            if (readOnlySignedForms) {
                SummaryMetric(
                    label = "HR applications to submit",
                    count = null,
                    accent = MetricAmber,
                    onClick = onOpenSignedFormsTodo,
                )
            }

            state.syncProgress?.let { progress ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = progress.label,
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = progress.displayAmount(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    val fraction = progress.fraction
                    if (fraction == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            state.errorMessage?.let { message ->
                StatusBar(
                    message = message,
                    background = MaterialTheme.colorScheme.errorContainer,
                    foreground = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            state.refreshMessage?.let { message ->
                StatusBar(
                    message = message,
                    background = MaterialTheme.colorScheme.surfaceVariant,
                    foreground = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
}

@Composable
private fun NewApplicationButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(onClick = onClick, modifier = modifier) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    count: Int?,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            count?.let {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun StatusBar(message: String, background: Color, foreground: Color) {
    Surface(color = background, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = message,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            color = foreground,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun DatePeriod.displayLabel(): String =
    "${start.shortLabel()} - ${endInclusive.shortLabel()}"

private fun LocalDate.shortLabel(): String = "${MONTHS[month.ordinal]} $day, $year"

private fun LocalDate.longLabel(): String = "${MONTHS[month.ordinal]} $day, $year"

private val MONTHS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

private val MetricGreen = Color(0xFF287A4D)
private val MetricBlue = Color(0xFF276781)
private val MetricAmber = Color(0xFF9A651F)

private fun com.mostafanema.wahaoa.domain.model.ApplicationSyncProgress.displayAmount(): String {
    val total = total ?: return completed.toString()
    val percentage = if (total == 0) 100 else (completed * 100 / total)
    return "$completed / $total ($percentage%)"
}
