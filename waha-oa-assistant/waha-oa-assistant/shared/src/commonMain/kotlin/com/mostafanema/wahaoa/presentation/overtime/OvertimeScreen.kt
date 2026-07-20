package com.mostafanema.wahaoa.presentation.overtime

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.model.DraftDocument
import com.mostafanema.wahaoa.presentation.components.EmployeePicker
import com.mostafanema.wahaoa.presentation.components.OaDatePickerField
import com.mostafanema.wahaoa.presentation.components.OaTimePickerField
import kotlinx.coroutines.launch
import com.mostafanema.wahaoa.presentation.components.rememberPdfDocumentInputLauncher
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun OvertimeRoute(
    initialDocument: DraftDocument? = null,
    onBack: () -> Unit,
    onDraftCreated: () -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: OvertimeViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val documentInput = rememberPdfDocumentInputLauncher(
        title = "Overtime attachment",
        onDocument = { viewModel.selectDocument(it.fileName, it.bytes) },
        onError = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
    )
    LaunchedEffect(initialDocument) {
        viewModel.startNewDraft()
        if (initialDocument == null) {
            documentInput.launch()
        } else {
            viewModel.selectDocument(initialDocument.fileName, initialDocument.bytes)
        }
    }
    LaunchedEffect(state.isSessionExpired) {
        if (state.isSessionExpired) onSessionExpired()
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { message ->
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(state.successMessage) {
        state.successMessage?.let { message ->
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
            viewModel.clearMessages()
            onDraftCreated()
        }
    }

    Box(Modifier.fillMaxSize()) {
        OvertimeScreen(
            state = state,
            onBack = onBack,
            onChooseFile = documentInput::launch,
            onEmployeeSelected = viewModel::selectEmployee,
            onPositionChanged = viewModel::setPosition,
            onDateChanged = viewModel::setOvertimeDate,
            onFromTimeChanged = viewModel::setFromTime,
            onToTimeChanged = viewModel::setToTime,
            onDescriptionChanged = viewModel::setDescription,
            onSave = viewModel::save,
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
        )
    }
}

@Composable
private fun OvertimeScreen(
    state: OvertimeUiState,
    onBack: () -> Unit,
    onChooseFile: () -> Unit,
    onEmployeeSelected: (Employee) -> Unit,
    onPositionChanged: (String) -> Unit,
    onDateChanged: (String) -> Unit,
    onFromTimeChanged: (String) -> Unit,
    onToTimeChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onSave: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Text(
                    "New overtime",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            OutlinedButton(
                onClick = onChooseFile,
                enabled = !state.isCreatingDraft && !state.isSaving,
            ) {
                Icon(Icons.Default.AttachFile, contentDescription = null)
                Text(
                    state.document?.fileName ?: "Choose overtime PDF",
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            if (state.isCreatingDraft) ProgressLine("Creating OA draft and uploading PDF...")

            state.draft?.let { draft ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        "OA draft ${draft.runId} created",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                EmployeePicker(
                    employees = state.employees,
                    selectedEmployee = state.selectedEmployee,
                    isLoading = state.isLoadingEmployees,
                    onEmployeeSelected = onEmployeeSelected,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.position,
                    onValueChange = onPositionChanged,
                    label = { Text("Position") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.isCheckingCounters) ProgressLine("Checking overtime history...")
                state.counters?.let { counters ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SummaryValue("This month", counters.currentMonthHours.hoursLabel(), Modifier.weight(1f))
                        SummaryValue("90 days", counters.last90DaysHours.hoursLabel(), Modifier.weight(1f))
                        SummaryValue("This year", counters.currentYearHours.hoursLabel(), Modifier.weight(1f))
                    }
                }
                state.limitMessage?.let { message ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            message,
                            Modifier.fillMaxWidth().padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                OaDatePickerField(
                    label = "Overtime date",
                    value = state.overtimeDateText,
                    onDateSelected = onDateChanged,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OaTimePickerField(
                        label = "From",
                        value = state.fromTime,
                        onTimeSelected = onFromTimeChanged,
                        modifier = Modifier.weight(1f),
                    )
                    OaTimePickerField(
                        label = "To",
                        value = state.toTime,
                        onTimeSelected = onToTimeChanged,
                        modifier = Modifier.weight(1f),
                    )
                }

                SummaryValue(
                    "Number of hours",
                    state.durationHours?.hoursLabel() ?: "--",
                    Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.description,
                    onValueChange = onDescriptionChanged,
                    label = { Text("Description and justification") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = onSave,
                    enabled = state.canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Default.Check, contentDescription = null)
                    }
                    Text("Save draft", modifier = Modifier.padding(start = 8.dp))
                }
            }

            Spacer(Modifier.heightIn(min = 8.dp))
        }
    }
}

@Composable
private fun ProgressLine(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(label, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun SummaryValue(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(6.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun Double.hoursLabel(): String {
    val amount = if (this % 1.0 == 0.0) toInt().toString() else toString()
    return "$amount h"
}
