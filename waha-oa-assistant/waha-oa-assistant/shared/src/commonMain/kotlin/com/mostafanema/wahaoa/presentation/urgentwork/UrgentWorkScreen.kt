package com.mostafanema.wahaoa.presentation.urgentwork

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.launch
import com.mostafanema.wahaoa.presentation.components.rememberPdfDocumentInputLauncher
import com.mostafanema.wahaoa.presentation.components.EmployeePicker
import com.mostafanema.wahaoa.presentation.components.OaDatePickerField
import com.mostafanema.wahaoa.presentation.components.PdfDocumentSource
import com.mostafanema.wahaoa.domain.model.DraftDocument
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun UrgentWorkRoute(
    initialConfirmation: DraftDocument? = null,
    onBack: () -> Unit,
    onDraftCreated: () -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: UrgentWorkViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var requestAnnex by remember { mutableStateOf(false) }
    var showDocumentDetails by remember { mutableStateOf(false) }
    var pendingDocument by remember {
        mutableStateOf(RequestedUrgentDocument.CONFIRMATION)
    }
    var pendingInitialConfirmation by remember(initialConfirmation) {
        mutableStateOf(initialConfirmation)
    }

    val annexInput = rememberPdfDocumentInputLauncher(
        title = "Annex / work order",
        onDocument = {
            viewModel.selectAnnex(
                fileName = it.fileName,
                bytes = it.bytes,
                isScanned = it.source == PdfDocumentSource.SCANNER,
            )
        },
        onError = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
    )
    val confirmationInput = rememberPdfDocumentInputLauncher(
        title = "Urgent-work confirmation",
        onDocument = {
            viewModel.selectConfirmation(
                fileName = it.fileName,
                bytes = it.bytes,
                isScanned = it.source == PdfDocumentSource.SCANNER,
            )
            requestAnnex = true
        },
        onError = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
    )

    LaunchedEffect(initialConfirmation) {
        viewModel.startNewDraft()
        pendingDocument = RequestedUrgentDocument.CONFIRMATION
        pendingInitialConfirmation = initialConfirmation
        showDocumentDetails = true
    }
    LaunchedEffect(requestAnnex) {
        if (requestAnnex) {
            requestAnnex = false
            annexInput.launch()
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
        UrgentWorkScreen(
            state = state,
            onBack = onBack,
            onChooseConfirmation = {
                pendingDocument = RequestedUrgentDocument.CONFIRMATION
                if (state.hasDocumentDetails) confirmationInput.launch() else showDocumentDetails = true
            },
            onChooseAnnex = {
                pendingDocument = RequestedUrgentDocument.WORK_ORDER
                if (state.hasDocumentDetails) annexInput.launch() else showDocumentDetails = true
            },
            onRetry = viewModel::createDraft,
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
        )
    }

    if (showDocumentDetails) {
        AlertDialog(
            onDismissRequest = { showDocumentDetails = false },
            title = { Text("Urgent-work document details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Choose the employee and urgent-work date used in both scanned filenames.")
                    EmployeePicker(
                        employees = state.employees,
                        selectedEmployee = state.selectedEmployee,
                        isLoading = state.isLoadingEmployees,
                        onEmployeeSelected = viewModel::selectEmployee,
                    )
                    OaDatePickerField(
                        label = "Urgent-work date",
                        value = state.urgentDateText,
                        onDateSelected = viewModel::setUrgentDate,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDocumentDetails = false
                        when (pendingDocument) {
                            RequestedUrgentDocument.CONFIRMATION -> {
                                val suppliedDocument = pendingInitialConfirmation
                                if (suppliedDocument == null) {
                                    confirmationInput.launch()
                                } else {
                                    pendingInitialConfirmation = null
                                    viewModel.selectConfirmation(
                                        fileName = suppliedDocument.fileName,
                                        bytes = suppliedDocument.bytes,
                                        isScanned = false,
                                    )
                                    requestAnnex = true
                                }
                            }
                            RequestedUrgentDocument.WORK_ORDER -> annexInput.launch()
                        }
                    },
                    enabled = state.hasDocumentDetails,
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDocumentDetails = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun UrgentWorkScreen(
    state: UrgentWorkUiState,
    onBack: () -> Unit,
    onChooseConfirmation: () -> Unit,
    onChooseAnnex: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize()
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
                    "New urgent work",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            state.selectedEmployee?.let { employee ->
                Text(
                    text = "${employee.name}  |  ${state.urgentDateText}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            DocumentStep(
                step = "1",
                label = "Confirmation PDF",
                fileName = state.confirmation?.fileName,
                enabled = !state.isCreating,
                onChoose = onChooseConfirmation,
            )
            DocumentStep(
                step = "2",
                label = "Annex / work order PDF",
                fileName = state.annex?.fileName,
                enabled = state.confirmation != null && !state.isCreating,
                onChoose = onChooseAnnex,
            )

            if (state.isCreating) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Creating OA draft...", modifier = Modifier.padding(start = 10.dp))
                }
            } else if (state.canCreate) {
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Create urgent-work draft", modifier = Modifier.padding(start = 8.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private enum class RequestedUrgentDocument {
    CONFIRMATION,
    WORK_ORDER,
}

@Composable
private fun DocumentStep(
    step: String,
    label: String,
    fileName: String?,
    enabled: Boolean,
    onChoose: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$step. $label",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        OutlinedButton(
            onClick = onChoose,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = if (fileName == null) Icons.Default.AttachFile else Icons.Default.CheckCircle,
                contentDescription = null,
            )
            Text(
                text = fileName ?: "Choose PDF",
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }
    }
}
