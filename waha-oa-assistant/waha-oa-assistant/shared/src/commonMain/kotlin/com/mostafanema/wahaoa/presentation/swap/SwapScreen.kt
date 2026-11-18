package com.mostafanema.wahaoa.presentation.swap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.presentation.components.EmployeePicker
import com.mostafanema.wahaoa.presentation.components.OaDatePickerField
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SwapRoute(
    onBack: () -> Unit, onDraftCreated: () -> Unit, onSessionExpired: () -> Unit,
    viewModel: SwapViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { viewModel.startNewDraft() }
    LaunchedEffect(state.isSessionExpired) { if (state.isSessionExpired) onSessionExpired() }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { snackbar.showSnackbar(it); viewModel.clearMessages() }
    }
    LaunchedEffect(state.successMessage) {
        state.successMessage?.let { snackbar.showSnackbar(it); viewModel.clearMessages(); onDraftCreated() }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 720.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, enabled = !state.isSaving) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("New workday / rest day swap", style = MaterialTheme.typography.headlineSmall)
            }
            EmployeePicker(state.employees, state.selectedEmployee, state.isLoadingEmployees || state.isSaving, viewModel::selectEmployee, Modifier.fillMaxWidth())
            state.selectedEmployee?.let { Text("Employee ID: ${it.employeeCode}", style = MaterialTheme.typography.bodyMedium) }
            OutlinedTextField(state.position, viewModel::setPosition, label = { Text("Position") }, singleLine = true, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth())
            Text("Work dates", style = MaterialTheme.typography.titleMedium)
            OaDatePickerField("Work start date", state.workStart, viewModel::setWorkStart, Modifier.fillMaxWidth(), enabled = !state.isSaving)
            OaDatePickerField("Work end date", state.workEnd, viewModel::setWorkEnd, Modifier.fillMaxWidth(), enabled = !state.isSaving)
            Text("Rest dates", style = MaterialTheme.typography.titleMedium)
            OaDatePickerField("Rest start date", state.restStart, viewModel::setRestStart, Modifier.fillMaxWidth(), enabled = !state.isSaving)
            OaDatePickerField("Rest end date", state.restEnd, viewModel::setRestEnd, Modifier.fillMaxWidth(), enabled = !state.isSaving)
            Text("Swapped days: ${state.swappedDays ?: "—"}")
            Text("Work dates: Friday or Saturday. Rest dates: Sunday–Thursday. Apply before the earliest date.", style = MaterialTheme.typography.bodySmall)
            state.dateError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            OutlinedTextField(state.location, viewModel::setLocation, label = { Text("Work location") }, singleLine = true, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.reason, viewModel::setReason, label = { Text("Reason for swap") }, minLines = 3, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.assignment, viewModel::setAssignment, label = { Text("Work assignment") }, minLines = 3, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(state.employeeConfirmed, viewModel::setConfirmed, enabled = !state.isSaving)
                Text("I confirm the swap information is accurate and I will comply with the approved arrangement.", Modifier.weight(1f))
            }
            state.draft?.let { Text("OA draft ${it.runId}", style = MaterialTheme.typography.bodySmall) }
            Button(viewModel::save, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
                if (state.isSaving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(if (state.isSaving) "Saving draft…" else "Save swap draft", Modifier.padding(start = 8.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}
