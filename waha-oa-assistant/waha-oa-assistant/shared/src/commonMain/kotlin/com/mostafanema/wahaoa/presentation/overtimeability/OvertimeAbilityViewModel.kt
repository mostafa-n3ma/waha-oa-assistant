package com.mostafanema.wahaoa.presentation.overtimeability

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.AnnualLeaveBalance
import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.model.OvertimeCounters
import com.mostafanema.wahaoa.domain.model.SessionExpiredException
import com.mostafanema.wahaoa.domain.usecase.GetEmployeesUseCase
import com.mostafanema.wahaoa.domain.usecase.GetAnnualLeaveBalanceUseCase
import com.mostafanema.wahaoa.domain.usecase.GetOvertimeCountersUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val NINETY_DAY_LIMIT = 40.0
private const val YEAR_LIMIT = 120.0

data class OvertimeAbilityUiState(
    val employees: List<Employee> = emptyList(),
    val selectedEmployee: Employee? = null,
    val counters: OvertimeCounters? = null,
    val annualLeaveBalance: AnnualLeaveBalance? = null,
    val isLoadingEmployees: Boolean = true,
    val isChecking: Boolean = false,
    val errorMessage: String? = null,
    val isSessionExpired: Boolean = false,
) {
    val remainingHours: OvertimeRemainingHours?
        get() = counters?.toOvertimeRemainingHours()
}

data class OvertimeRemainingHours(
    val last90Days: Double,
    val currentYear: Double,
)

internal fun OvertimeCounters.toOvertimeRemainingHours() = OvertimeRemainingHours(
    last90Days = (NINETY_DAY_LIMIT - last90DaysHours).coerceAtLeast(0.0),
    currentYear = (YEAR_LIMIT - currentYearHours).coerceAtLeast(0.0),
)

class OvertimeAbilityViewModel(
    private val getEmployees: GetEmployeesUseCase,
    private val getOvertimeCounters: GetOvertimeCountersUseCase,
    private val getAnnualLeaveBalance: GetAnnualLeaveBalanceUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OvertimeAbilityUiState())
    val uiState: StateFlow<OvertimeAbilityUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { getEmployees() }
                .onSuccess { employees ->
                    _uiState.update { it.copy(employees = employees, isLoadingEmployees = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingEmployees = false,
                            errorMessage = error.message ?: "Could not load the employee archive.",
                        )
                    }
                }
        }
    }

    fun selectEmployee(employee: Employee) {
        _uiState.update {
            it.copy(
                selectedEmployee = employee,
                counters = null,
                annualLeaveBalance = null,
                errorMessage = null,
            )
        }
    }

    fun checkBalances() {
        val employee = _uiState.value.selectedEmployee ?: return
        _uiState.update {
            it.copy(
                isChecking = true,
                counters = null,
                annualLeaveBalance = null,
                errorMessage = null,
            )
        }
        viewModelScope.launch {
            val overtimeRequest = async { getOvertimeCounters(employee.id) }
            val annualLeaveRequest = async { getAnnualLeaveBalance(employee.id) }
            val overtimeResult = overtimeRequest.await()
            val annualLeaveResult = annualLeaveRequest.await()
            val failures = listOfNotNull(
                overtimeResult.exceptionOrNull()?.let {
                    it.message ?: "The overtime balance check failed."
                },
                annualLeaveResult.exceptionOrNull()?.let {
                    it.message ?: "The annual leave balance check failed."
                },
            )
            val sessionExpired = listOfNotNull(
                overtimeResult.exceptionOrNull(),
                annualLeaveResult.exceptionOrNull(),
            ).any { it is SessionExpiredException }
            _uiState.update {
                it.copy(
                    counters = overtimeResult.getOrNull(),
                    annualLeaveBalance = annualLeaveResult.getOrNull(),
                    isChecking = false,
                    errorMessage = failures.takeIf { it.isNotEmpty() }?.joinToString("\n"),
                    isSessionExpired = sessionExpired,
                )
            }
        }
    }
}
