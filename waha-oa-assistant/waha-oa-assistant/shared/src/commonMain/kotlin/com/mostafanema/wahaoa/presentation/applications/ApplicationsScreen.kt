package com.mostafanema.wahaoa.presentation.applications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import com.mostafanema.wahaoa.util.toTimesheetPeriod
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ApplicationsRoute(
    type: ApplicationType,
    onBack: () -> Unit,
    viewModel: ApplicationsViewModel = koinViewModel(),
) {
    val cachedApplications by viewModel.applications.collectAsStateWithLifecycle()
    val period = remember {
        Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
            .toTimesheetPeriod()
    }
    val applications = remember(cachedApplications, type, period) {
        cachedApplications
            .filter { application ->
                application.type == type && application.activityPeriods.any { activity ->
                    period.overlaps(activity.start, activity.endInclusive)
                }
            }
            .sortedByDescending { it.activityPeriods.maxOfOrNull { period -> period.endInclusive } }
    }
    ApplicationsScreen(
        type = type,
        applications = applications,
        periodLabel = "${period.start} - ${period.endInclusive}",
        onBack = onBack,
    )
}

@Composable
fun ApplicationsScreen(
    type: ApplicationType,
    applications: List<OaApplication>,
    periodLabel: String,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 1100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to dashboard",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Column {
                    Text(
                        text = "${type.displayName()} applications",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "$periodLabel  |  ${applications.size} applications",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (applications.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No cached ${type.displayName().lowercase()} applications.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(applications, key = OaApplication::runId) { application ->
                        ApplicationItem(application)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplicationItem(application: OaApplication) {
    val startDate = application.activityPeriods.minOfOrNull { it.start }
    val endDate = application.activityPeriods.maxOfOrNull { it.endInclusive }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
            if (maxWidth >= 760.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    ApplicationField("ID", application.runId, Modifier.weight(0.7f))
                    if (application.type == ApplicationType.URGENT_WORK) {
                        ApplicationField(
                            "Confirmation file",
                            application.confirmationFileName(),
                            Modifier.weight(1.8f),
                        )
                        ApplicationField(
                            "Annex file",
                            application.annexFileName(),
                            Modifier.weight(1.8f),
                        )
                    } else {
                        ApplicationField(
                            "Employee",
                            application.employeeName ?: "Not loaded",
                            Modifier.weight(1.5f),
                        )
                        ApplicationField(
                            "Attachment",
                            application.attachmentFileNames.displayFileNames(),
                            Modifier.weight(1.8f),
                        )
                    }
                    ApplicationField("Start date", startDate.displayValue(), Modifier.weight(1f))
                    ApplicationField("End date", endDate.displayEndValue(startDate), Modifier.weight(1f))
                    ApplicationField("Status", application.displayStatus(), Modifier.weight(1.5f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ApplicationField("ID", application.runId, Modifier.weight(1f))
                        ApplicationField("Status", application.displayStatus(), Modifier.weight(1.4f))
                    }
                    if (application.type == ApplicationType.URGENT_WORK) {
                        ApplicationField("Confirmation file", application.confirmationFileName())
                        ApplicationField("Annex file", application.annexFileName())
                    } else {
                        ApplicationField("Employee", application.employeeName ?: "Not loaded")
                        ApplicationField(
                            "Attachment",
                            application.attachmentFileNames.displayFileNames(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ApplicationField("Start date", startDate.displayValue(), Modifier.weight(1f))
                        ApplicationField("End date", endDate.displayEndValue(startDate), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplicationField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun OaApplication.displayStatus(): String = when (bucket) {
    ApplicationBucket.TODO -> "To do"
    ApplicationBucket.TRACKING -> buildString {
        append("In progress")
        workStep?.takeIf(String::isNotBlank)?.let { append(" - $it") }
    }
    ApplicationBucket.HAVE_DONE -> "Completed"
}

private fun ApplicationType.displayName(): String = when (this) {
    ApplicationType.LEAVE -> "Annual leave"
    ApplicationType.OVERTIME -> "Overtime"
    ApplicationType.URGENT_WORK -> "Urgent work"
    ApplicationType.OTHER -> "Other"
}

private fun LocalDate?.displayValue(): String = this?.toString() ?: "Not loaded"

private fun LocalDate?.displayEndValue(startDate: LocalDate?): String = when {
    this == null -> "Not loaded"
    this == startDate -> "-"
    else -> toString()
}

private fun OaApplication.confirmationFileName(): String =
    attachmentFileNames.firstOrNull { !it.isAnnexFileName() }
        ?: attachmentFileNames.firstOrNull()
        ?: "Not loaded"

private fun OaApplication.annexFileName(): String =
    attachmentFileNames.firstOrNull { it.isAnnexFileName() }
        ?: attachmentFileNames.drop(1).firstOrNull()
        ?: "Not attached"

private fun String.isAnnexFileName(): Boolean =
    contains("annex", ignoreCase = true) ||
        contains("workorder", ignoreCase = true) ||
        contains("work order", ignoreCase = true)

private fun List<String>.displayFileNames(): String =
    if (isEmpty()) "Not attached" else joinToString(separator = "\n")
