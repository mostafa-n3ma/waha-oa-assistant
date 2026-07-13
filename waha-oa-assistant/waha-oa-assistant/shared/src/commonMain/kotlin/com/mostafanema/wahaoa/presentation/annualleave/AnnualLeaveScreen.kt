package com.mostafanema.wahaoa.presentation.annualleave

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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch
import com.mostafanema.wahaoa.presentation.components.EmployeePicker
import com.mostafanema.wahaoa.presentation.components.OaDatePickerField
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AnnualLeaveRoute(
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: AnnualLeaveViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val picker = rememberFilePickerLauncher(
        type = FileKitType.File(extensions = listOf("pdf")),
    ) { file ->
        if (file != null) {
            scope.launch { viewModel.selectDocument(file.name, file.readBytes()) }
        }
    }
    var requestedInitialFile by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.startNewDraft()
        if (!requestedInitialFile) {
            requestedInitialFile = true
            picker.launch()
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
            onBack()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnnualLeaveScreen(
            state = state,
            onBack = onBack,
            onChooseFile = picker::launch,
            onEmployeeSelected = viewModel::selectEmployee,
            onStartDateChanged = viewModel::setStartDate,
            onEndDateChanged = viewModel::setEndDate,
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
private fun AnnualLeaveScreen(
    state: AnnualLeaveUiState,
    onBack: () -> Unit,
    onChooseFile: () -> Unit,
    onEmployeeSelected: (com.mostafanema.wahaoa.domain.model.Employee) -> Unit,
    onStartDateChanged: (String) -> Unit,
    onEndDateChanged: (String) -> Unit,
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
                    "New annual leave",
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
                    state.document?.fileName ?: "Choose annual leave PDF",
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OaDatePickerField(
                        label = "Start date",
                        value = state.startDateText,
                        onDateSelected = onStartDateChanged,
                        modifier = Modifier.weight(1f),
                    )
                    OaDatePickerField(
                        label = "End date",
                        value = state.endDateText,
                        onDateSelected = onEndDateChanged,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (state.isCheckingBalance) ProgressLine("Checking annual leave balance...")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryValue("Duration", state.durationDays?.let { "$it days" } ?: "--", Modifier.weight(1f))
                    SummaryValue(
                        "Remaining after leave",
                        state.remainingAfterRequest?.let { "$it days" } ?: "--",
                        Modifier.weight(1f),
                    )
                }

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
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}
