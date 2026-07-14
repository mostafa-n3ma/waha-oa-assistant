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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import kotlinx.coroutines.launch
import com.mostafanema.wahaoa.presentation.components.rememberPdfDocumentInputLauncher
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun UrgentWorkRoute(
    onBack: () -> Unit,
    onDraftCreated: () -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: UrgentWorkViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var requestAnnex by remember { mutableStateOf(false) }
    var requestedInitialConfirmation by remember { mutableStateOf(false) }

    val annexInput = rememberPdfDocumentInputLauncher(
        title = "Annex / work order",
        onDocument = { viewModel.selectAnnex(it.fileName, it.bytes) },
        onError = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
    )
    val confirmationInput = rememberPdfDocumentInputLauncher(
        title = "Urgent-work confirmation",
        onDocument = {
            viewModel.selectConfirmation(it.fileName, it.bytes)
            requestAnnex = true
        },
        onError = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
    )

    LaunchedEffect(Unit) {
        viewModel.startNewDraft()
        if (!requestedInitialConfirmation) {
            requestedInitialConfirmation = true
            confirmationInput.launch()
        }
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
            onChooseConfirmation = confirmationInput::launch,
            onChooseAnnex = annexInput::launch,
            onRetry = viewModel::createDraft,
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
