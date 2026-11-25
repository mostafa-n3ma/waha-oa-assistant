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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.ApplicationType
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.SavedAccount
import com.mostafanema.wahaoa.util.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import com.mostafanema.wahaoa.util.toTimesheetPeriod
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ApplicationsRoute(
    type: ApplicationType,
    activeUsername: String?,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
    readOnlySignedForms: Boolean = false,
    onCaptureApplication: (OaApplication) -> Unit = {},
    onCaptureAll: (List<OaApplication>) -> Unit = {},
    captureStatus: String? = null,
    captureProgress: Float? = null,
    viewModel: ApplicationsViewModel = koinViewModel(),
) {
    val cachedApplications by viewModel.applications.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val deletingRunId by viewModel.deletingRunId.collectAsStateWithLifecycle()
    val requestingRunId by viewModel.requestingRunId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<OaApplication?>(null) }
    var pendingSubmit by remember { mutableStateOf<OaApplication?>(null) }
    val period = remember {
        Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
            .toTimesheetPeriod()
    }
    val applications = remember(cachedApplications, type, period, readOnlySignedForms) {
        cachedApplications
            .filter { application -> application.isVisibleFor(type, period) }
            .filter { application -> !readOnlySignedForms || application.bucket == ApplicationBucket.HAVE_DONE }
            .newestFirst()
    }

    LaunchedEffect(viewModel) {
        viewModel.deleteEvents.collect { event ->
            when (event) {
                is ApplicationDeleteEvent.Success ->
                    snackbarHostState.showSnackbar("Draft ${event.runId} deleted.")
                is ApplicationDeleteEvent.Failure ->
                    snackbarHostState.showSnackbar(event.message)
                ApplicationDeleteEvent.SessionExpired -> onSessionExpired()
            }
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.submissionEvents.collect { event ->
            snackbarHostState.showSnackbar(
                when (event) {
                    is SubmissionRequestEvent.Queued -> "Submission requested for ${event.runId}. Windows will pick it up."
                    is SubmissionRequestEvent.Failed -> event.message
                },
            )
        }
    }
    ApplicationsScreen(
        type = type,
        applications = applications,
        savedAccounts = savedAccounts,
        activeUsername = activeUsername,
        periodLabel = "${period.start} - ${period.endInclusive}",
        onBack = onBack,
        deletingRunId = deletingRunId,
        onDelete = { pendingDelete = it },
        onSubmit = { pendingSubmit = it },
        requestingRunId = requestingRunId,
        snackbarHostState = snackbarHostState,
        readOnlySignedForms = readOnlySignedForms,
        onCaptureApplication = onCaptureApplication,
        onCaptureAll = { onCaptureAll(applications) },
        captureStatus = captureStatus,
        captureProgress = captureProgress,
    )

    pendingDelete?.let { application ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
            title = { Text("Delete draft ${application.runId}?") },
            text = {
                Text("This removes the draft and its attachments from OA. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        viewModel.deleteDraft(application)
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
    pendingSubmit?.let { application ->
        AlertDialog(
            onDismissRequest = { pendingSubmit = null },
            title = { Text("Submit OA draft ${application.runId}?") },
            text = { Text("The running Windows app will apply your OA signature and submit this draft.") },
            confirmButton = {
                Button(onClick = {
                    pendingSubmit = null
                    viewModel.requestSubmission(application)
                }) { Text("Request submit") }
            },
            dismissButton = { TextButton(onClick = { pendingSubmit = null }) { Text("Cancel") } },
        )
    }
}

@Composable
fun ApplicationsScreen(
    type: ApplicationType,
    applications: List<OaApplication>,
    savedAccounts: List<SavedAccount>,
    activeUsername: String?,
    periodLabel: String,
    onBack: () -> Unit,
    deletingRunId: String? = null,
    onDelete: (OaApplication) -> Unit = {},
    onSubmit: (OaApplication) -> Unit = {},
    requestingRunId: String? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    readOnlySignedForms: Boolean = false,
    onCaptureApplication: (OaApplication) -> Unit = {},
    onCaptureAll: () -> Unit = {},
    captureStatus: String? = null,
    captureProgress: Float? = null,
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
                        text = "${if (type == ApplicationType.SWAP) "All dates" else periodLabel}  |  ${applications.size} applications",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (readOnlySignedForms && type != ApplicationType.URGENT_WORK) {
                    Button(onClick = onCaptureAll, enabled = applications.isNotEmpty() && captureStatus == null) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Text("Capture all", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            captureStatus?.let { status ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (captureProgress == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(
                                progress = { captureProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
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
                val groupedApplications = remember(applications) {
                    APPLICATION_GROUPS.associateWith { bucket ->
                        applications.filter { it.bucket == bucket }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    APPLICATION_GROUPS.filter { !readOnlySignedForms || it == ApplicationBucket.HAVE_DONE }.forEach { bucket ->
                        val bucketApplications = groupedApplications[bucket].orEmpty()
                        item(key = "header-${bucket.name}") {
                            StatusGroupHeader(bucket, bucketApplications.size)
                        }
                        if (bucketApplications.isEmpty()) {
                            item(key = "empty-${bucket.name}") {
                                Text(
                                    text = "No ${bucket.groupLabel().lowercase()} applications",
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        } else {
                            items(
                                items = bucketApplications,
                                key = { application -> "${bucket.name}-${application.runId}" },
                            ) { application ->
                                ApplicationItem(
                                    application = application,
                                    account = savedAccounts.firstOrNull {
                                        it.username.equals(
                                            application.sourceAccountUsername,
                                            ignoreCase = true,
                                        )
                                    },
                                    canDelete = application.sourceAccountUsername == null ||
                                        application.sourceAccountUsername.equals(
                                            activeUsername,
                                            ignoreCase = true,
                                        ),
                                    isDeleting = deletingRunId == application.runId,
                                    onDelete = { onDelete(application) },
                                    canSubmit = !readOnlySignedForms &&
                                        !application.sourceAccountUsername.isNullOrBlank() &&
                                        application.sourceAccountUsername.equals(activeUsername, ignoreCase = true) &&
                                        application.type in setOf(ApplicationType.LEAVE, ApplicationType.OVERTIME, ApplicationType.URGENT_WORK),
                                    isRequesting = requestingRunId == application.runId,
                                    onSubmit = { onSubmit(application) },
                                    showCapture = readOnlySignedForms && type != ApplicationType.URGENT_WORK,
                                    captureEnabled = captureStatus == null,
                                    onCapture = { onCaptureApplication(application) },
                                )
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun StatusGroupHeader(bucket: ApplicationBucket, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = bucket.groupLabel(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = bucket.groupColor(),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ApplicationItem(
    application: OaApplication,
    account: SavedAccount?,
    canDelete: Boolean,
    isDeleting: Boolean,
    onDelete: () -> Unit,
    canSubmit: Boolean = false,
    isRequesting: Boolean = false,
    onSubmit: () -> Unit = {},
    showCapture: Boolean = false,
    captureEnabled: Boolean = true,
    onCapture: () -> Unit = {},
) {
    if (application.type == ApplicationType.SWAP) {
        SwapApplicationItem(application, account, canDelete, isDeleting, onDelete, showCapture, captureEnabled, onCapture)
        return
    }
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
                    AccountBadge(application, account)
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
                    Column(Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ApplicationField("Status", application.displayStatus())
                        if (application.bucket == ApplicationBucket.TRACKING) {
                            ApplicationField("Currently handling", application.currentUser ?: "Not reported by OA")
                        }
                    }
                    if (application.bucket == ApplicationBucket.TODO && canDelete) {
                        DeleteDraftButton(isDeleting = isDeleting, onDelete = onDelete)
                    }
                    if (application.bucket == ApplicationBucket.TODO && canSubmit) {
                        Button(onClick = onSubmit, enabled = !isRequesting) {
                            Text(if (isRequesting) "Queuing…" else "Submit via Windows")
                        }
                    }
                    if (showCapture) CaptureButton(onCapture, captureEnabled)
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
                    AccountBadge(application, account)
                    if (application.bucket == ApplicationBucket.TRACKING) {
                        ApplicationField("Currently handling", application.currentUser ?: "Not reported by OA")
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
                    if (application.bucket == ApplicationBucket.TODO && canDelete) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            DeleteDraftButton(isDeleting = isDeleting, onDelete = onDelete)
                            if (canSubmit) Button(onClick = onSubmit, enabled = !isRequesting) {
                                Text(if (isRequesting) "Queuing…" else "Submit via Windows")
                            }
                        }
                    }
                    if (showCapture) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        CaptureButton(onCapture, captureEnabled)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwapApplicationItem(
    application: OaApplication, account: SavedAccount?, canDelete: Boolean,
    isDeleting: Boolean, onDelete: () -> Unit,
    showCapture: Boolean, captureEnabled: Boolean, onCapture: () -> Unit,
) {
    val details = application.swapDetails
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ApplicationField("ID", application.runId, Modifier.weight(1f))
                ApplicationField("Status", application.displayStatus(), Modifier.weight(2f))
            }
            AccountBadge(application, account)
            ApplicationField("Employee", application.employeeName ?: "Not loaded")
            if (application.bucket == ApplicationBucket.TRACKING) {
                ApplicationField("Currently handling", application.currentUser ?: "Not reported by OA")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ApplicationField("Work dates", "${details?.workStart.displayValue()} – ${details?.workEnd.displayValue()}", Modifier.weight(1f))
                ApplicationField("Rest dates", "${details?.restStart.displayValue()} – ${details?.restEnd.displayValue()}", Modifier.weight(1f))
            }
            ApplicationField("Swapped days", details?.swappedDays?.toString() ?: "Not loaded")
            ApplicationField("Work location", details?.location?.takeIf(String::isNotBlank) ?: "Not loaded")
            ApplicationField("Reason", details?.reason?.takeIf(String::isNotBlank) ?: "Not loaded")
            ApplicationField("Assignment", details?.assignment?.takeIf(String::isNotBlank) ?: "Not loaded")
            if (showCapture) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    CaptureButton(onCapture, captureEnabled)
                }
            }
            if (application.bucket == ApplicationBucket.TODO && canDelete) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    DeleteDraftButton(isDeleting, onDelete)
                }
            }
        }
    }
}

@Composable
private fun CaptureButton(onCapture: () -> Unit, enabled: Boolean) {
    Button(onClick = onCapture, enabled = enabled) {
        Icon(Icons.Default.Download, contentDescription = null)
        Text("Capture PDF", modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun AccountBadge(
    application: OaApplication,
    account: SavedAccount?,
) {
    val accountName = application.sourceAccountUsername
    val label = application.sponsor
        ?.trim()
        ?.substringBefore(' ')
        ?.substringBefore('.')
        ?.takeIf(String::isNotBlank)
        ?: accountName?.substringBefore('.')?.replaceFirstChar { it.uppercase() }
        ?: "Unknown"
    val background = account?.badgeColor
        ?.takeIf { it != 0 }
        ?.let(::Color)
        ?: MaterialTheme.colorScheme.surfaceVariant
    val foreground = if (account?.badgeColor != null && account.badgeColor != 0) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = background,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = foreground,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DeleteDraftButton(
    isDeleting: Boolean,
    onDelete: () -> Unit,
) {
    IconButton(onClick = onDelete, enabled = !isDeleting) {
        if (isDeleting) {
            CircularProgressIndicator(
                modifier = Modifier.padding(6.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete draft",
                tint = MaterialTheme.colorScheme.error,
            )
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

internal fun OaApplication.displayStatus(): String = when (bucket) {
    ApplicationBucket.TODO -> "To do"
    ApplicationBucket.TRACKING -> buildString {
        append("In progress")
        currentStep?.takeIf(String::isNotBlank)?.let { append(" - $it") }
    }
    ApplicationBucket.HAVE_DONE -> "Completed"
}

private fun ApplicationBucket.groupLabel(): String = when (this) {
    ApplicationBucket.TODO -> "To do"
    ApplicationBucket.TRACKING -> "In progress"
    ApplicationBucket.HAVE_DONE -> "Completed"
}

internal fun OaApplication.isVisibleFor(
    selectedType: ApplicationType,
    period: DatePeriod,
): Boolean = type == selectedType && (
    type == ApplicationType.SWAP || bucket == ApplicationBucket.TODO || activityPeriods.any { activity ->
        period.overlaps(activity.start, activity.endInclusive)
    }
)

private fun ApplicationBucket.groupColor(): Color = when (this) {
    ApplicationBucket.TODO -> Color(0xFFB36B00)
    ApplicationBucket.TRACKING -> Color(0xFF287395)
    ApplicationBucket.HAVE_DONE -> Color(0xFF2D7C50)
}

private val APPLICATION_GROUPS = listOf(
    ApplicationBucket.TODO,
    ApplicationBucket.TRACKING,
    ApplicationBucket.HAVE_DONE,
)

internal fun List<OaApplication>.newestFirst(): List<OaApplication> =
    sortedByDescending { it.runId.toLongOrNull() ?: Long.MIN_VALUE }

private fun ApplicationType.displayName(): String = when (this) {
    ApplicationType.LEAVE -> "Annual leave"
    ApplicationType.OVERTIME -> "Overtime"
    ApplicationType.URGENT_WORK -> "Urgent work"
    ApplicationType.SWAP -> "Workday / rest day swap"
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
