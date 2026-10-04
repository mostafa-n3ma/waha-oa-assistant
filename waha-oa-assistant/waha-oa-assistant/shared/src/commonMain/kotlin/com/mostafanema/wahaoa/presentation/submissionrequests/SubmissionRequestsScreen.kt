package com.mostafanema.wahaoa.presentation.submissionrequests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import com.mostafanema.wahaoa.data.remote.OaSubmissionRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.compose.viewmodel.koinViewModel

data class SubmissionRequestsUiState(
    val requests: List<OaSubmissionRequest> = emptyList(),
    val isLoading: Boolean = false,
    val needsSupabaseSignIn: Boolean = false,
    val error: String? = null,
)

class SubmissionRequestsViewModel(private val sync: OaSessionSyncService) : ViewModel() {
    private val _state = MutableStateFlow(SubmissionRequestsUiState())
    val state: StateFlow<SubmissionRequestsUiState> = _state.asStateFlow()

    suspend fun refresh() {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, error = null) }
        runCatching {
            if (!sync.isSignedIn()) {
                _state.update { it.copy(isLoading = false, needsSupabaseSignIn = true) }
                return
            }
            sync.listSubmissionRequests()
        }.onSuccess { requests ->
            _state.update {
                it.copy(requests = requests, isLoading = false, needsSupabaseSignIn = false)
            }
        }.onFailure { error ->
            _state.update {
                it.copy(isLoading = false, error = error.message ?: "Could not load submission requests.")
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (_state.value.isLoading) return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching { sync.signIn(email, password) }
                .onSuccess {
                    _state.update { it.copy(isLoading = false, needsSupabaseSignIn = false) }
                    refresh()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(isLoading = false, error = error.message ?: "Supabase sign-in failed.")
                    }
                }
        }
    }
}

@Composable
fun SubmissionRequestsRoute(
    onBack: () -> Unit,
    viewModel: SubmissionRequestsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        while (isActive) {
            viewModel.refresh()
            delay(5_000)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Submission requests", style = MaterialTheme.typography.headlineSmall)
        }
        if (state.needsSupabaseSignIn) {
            Text("Connect the same Supabase account used on your other devices.")
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Supabase email") },
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                singleLine = true,
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Supabase password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                singleLine = true,
            )
            Button(
                onClick = { viewModel.signIn(email, password); password = "" },
                enabled = email.isNotBlank() && password.isNotBlank() && !state.isLoading,
            ) { Text("Connect") }
        } else {
            Button(onClick = { scope.launch { viewModel.refresh() } }, enabled = !state.isLoading) {
                Text("Refresh")
            }
            if (state.isLoading && state.requests.isEmpty()) CircularProgressIndicator()
            if (!state.isLoading && state.requests.isEmpty() && state.error == null) {
                Text("No submission requests yet.")
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.requests, key = OaSubmissionRequest::id) { request ->
                    SubmissionRequestItem(request)
                }
            }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun SubmissionRequestItem(request: OaSubmissionRequest) {
    val type = when (request.flowId) {
        "114" -> "Annual leave"
        "127" -> "Overtime"
        "165" -> "Urgent work"
        else -> "OA application"
    }
    val status = when (request.status) {
        "queued" -> "Requested"
        "running" -> "In progress"
        "succeeded" -> "Submitted"
        "needs_review" -> "Needs review"
        "failed" -> "Needs review"
        else -> request.status
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("$type • ID ${request.runId}", fontWeight = FontWeight.SemiBold)
            Text(status, color = MaterialTheme.colorScheme.primary)
            Text("Requested by ${request.oaUsername} on ${request.requestedBy}")
            Text("Requested: ${request.requestedAt}", style = MaterialTheme.typography.bodySmall)
            Text(request.claimedBy?.let { "Handled by $it" } ?: "Awaiting Windows Signed Forms")
            request.claimedAt?.let { Text("Started: $it", style = MaterialTheme.typography.bodySmall) }
            request.finishedAt?.let { Text("Finished: $it", style = MaterialTheme.typography.bodySmall) }
            request.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
