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
import androidx.compose.material3.Button
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Refresh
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
import kotlinx.datetime.LocalDate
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
        onSignOut = onSignOut,
        onApplicationTypeSelected = onApplicationTypeSelected,
        onNewAnnualLeave = onNewAnnualLeave,
        onNewOvertime = onNewOvertime,
        onNewUrgentWork = onNewUrgentWork,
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
) {
    var accountMenuExpanded by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 920.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Dashboard",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.summary.period.displayLabel(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        activeUsername?.let { username ->
                            Text(
                                text = username,
                                modifier = Modifier.widthIn(max = 190.dp),
                                color = MaterialTheme.colorScheme.onBackground,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box {
                            IconButton(onClick = { accountMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = "Account options",
                                    tint = MaterialTheme.colorScheme.primary,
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
                    }
                }
            }

            BoxWithConstraints(Modifier.fillMaxWidth()) {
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

            Text(
                text = "This timesheet period",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )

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
    count: Int,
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
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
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
