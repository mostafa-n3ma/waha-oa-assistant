package com.mostafanema.wahaoa.presentation.overtimeability

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.presentation.components.EmployeePicker
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun OvertimeAbilityRoute(
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: OvertimeAbilityViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSessionExpired) {
        if (state.isSessionExpired) onSessionExpired()
    }
    OvertimeAbilityScreen(
        state = state,
        onBack = onBack,
        onEmployeeSelected = viewModel::selectEmployee,
        onCheck = viewModel::checkBalances,
    )
}

@Composable
private fun OvertimeAbilityScreen(
    state: OvertimeAbilityUiState,
    onBack: () -> Unit,
    onEmployeeSelected: (Employee) -> Unit,
    onCheck: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Employee balance check",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Text(
                text = "Select an employee to check overtime hours and annual leave balance.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            EmployeePicker(
                employees = state.employees,
                selectedEmployee = state.selectedEmployee,
                isLoading = state.isLoadingEmployees,
                onEmployeeSelected = onEmployeeSelected,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = onCheck,
                enabled = state.selectedEmployee != null && !state.isChecking,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Default.Check, contentDescription = null)
                }
                Text(
                    text = if (state.isChecking) "Checking..." else "Check",
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            state.errorMessage?.let { message ->
                ResultMessage(
                    message = message,
                    background = MaterialTheme.colorScheme.errorContainer,
                    foreground = MaterialTheme.colorScheme.onErrorContainer,
                )
            }

            state.counters?.let { counters ->
                val remaining = state.remainingHours ?: return@let
                Text(
                    text = "Overtime",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 460.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CounterResult(
                                label = "Last 90 days",
                                value = counters.last90DaysHours.hoursLabel(),
                                remaining = "${remaining.last90Days.hoursLabel()} left in current 90 days",
                                modifier = Modifier.weight(1f),
                            )
                            CounterResult(
                                label = "This year",
                                value = counters.currentYearHours.hoursLabel(),
                                remaining = "${remaining.currentYear.hoursLabel()} left this year",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CounterResult(
                                label = "Last 90 days",
                                value = counters.last90DaysHours.hoursLabel(),
                                remaining = "${remaining.last90Days.hoursLabel()} left in current 90 days",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            CounterResult(
                                label = "This year",
                                value = counters.currentYearHours.hoursLabel(),
                                remaining = "${remaining.currentYear.hoursLabel()} left this year",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

            }

            state.annualLeaveBalance?.let { balance ->
                Text(
                    text = "Annual leave",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                CounterResult(
                    label = "Remaining balance",
                    value = balance.availableBeforeRequest.daysLabel(),
                    remaining = "${balance.usedThisYear.daysLabel()} used this year",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CounterResult(
    label: String,
    value: String,
    remaining: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(6.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                remaining,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ResultMessage(message: String, background: Color, foreground: Color) {
    Surface(color = background, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = message,
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            color = foreground,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun Double.hoursLabel(): String =
    if (this % 1.0 == 0.0) "${toInt()} hours" else "$this hours"

private fun Int.daysLabel(): String = if (this == 1) "1 day" else "$this days"
