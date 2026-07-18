package com.mostafanema.wahaoa.presentation.eventexport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mostafanema.wahaoa.domain.model.TimesheetEventExport
import com.mostafanema.wahaoa.domain.usecase.GenerateTimesheetEventsCsvUseCase
import com.mostafanema.wahaoa.domain.usecase.ObserveApplicationsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EventExportUiState(
    val export: TimesheetEventExport? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

class EventExportViewModel(
    observeApplications: ObserveApplicationsUseCase,
    private val generateExport: GenerateTimesheetEventsCsvUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(EventExportUiState())
    val uiState: StateFlow<EventExportUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeApplications().collectLatest { applications ->
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                runCatching { generateExport(applications) }
                    .onSuccess { export ->
                        _uiState.update { it.copy(export = export, isLoading = false) }
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Generating events failed.",
                            )
                        }
                    }
            }
        }
    }
}
