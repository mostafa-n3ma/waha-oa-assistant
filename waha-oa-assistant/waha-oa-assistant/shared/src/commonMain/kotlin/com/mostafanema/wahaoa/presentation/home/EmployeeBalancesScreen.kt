package com.mostafanema.wahaoa.presentation.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.domain.model.Employee

@Composable
internal fun EmployeeBalancesScreen(
    state: HomeUiState,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onUpdate: (Employee) -> Unit,
    onUpdateAll: () -> Unit,
    onRestartAll: () -> Unit,
    onPause: () -> Unit,
) {
    val enabled = !state.isUpdatingBalances && !state.isRefreshing && !state.isUploading && !state.isLoadingBalanceEmployees
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack) { Text("Back to dashboard") }
            Text("Update employee balances", style = MaterialTheme.typography.headlineSmall)
            Text("Update leave and overtime for an employee, or update everyone with a 20-second delay between requests.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onUpdateAll, enabled = enabled && state.balanceEmployees.isNotEmpty()) { Text(if (state.hasPendingBalanceUpdate) "Resume update all" else "Update all") }
                if (state.hasPendingBalanceUpdate) TextButton(onClick = onRestartAll, enabled = enabled) { Text("Update all from start") }
            }
            if (state.isLoadingBalanceEmployees) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.isUpdatingBalances) {
                val progress = state.balanceProgress
                Text("${progress?.employeeName.orEmpty()}: ${progress?.uploaded ?: 0} / ${progress?.total ?: 0} balances updated")
                if ((progress?.waitingSeconds ?: 0) > 0) Text("Next request in ${progress?.waitingSeconds}s")
                LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.updatingEmployeeId == null) TextButton(onClick = onPause) { Text("Pause update all") }
            }
            state.balanceMessage?.let { Text(it) }
            state.balanceError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onReload, enabled = enabled) { Text("Reload employees") }
            }
            if (!state.isLoadingBalanceEmployees && state.balanceEmployees.isEmpty()) Text("No employees loaded.")
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.balanceEmployees, key = { it.id }) { employee ->
                    Surface(tonalElevation = 1.dp, shape = MaterialTheme.shapes.medium) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(employee.name, style = MaterialTheme.typography.titleMedium)
                                state.employeeBalanceMessages[employee.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                            Button(onClick = { onUpdate(employee) }, enabled = enabled) { Text(if (state.updatingEmployeeId == employee.id) "Updating…" else "Update") }
                        }
                    }
                }
            }
        }
    }
}
