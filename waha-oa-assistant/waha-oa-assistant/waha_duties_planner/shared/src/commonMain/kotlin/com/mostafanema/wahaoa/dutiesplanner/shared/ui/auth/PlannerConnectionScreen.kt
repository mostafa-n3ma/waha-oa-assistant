package com.mostafanema.wahaoa.dutiesplanner.shared.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

sealed interface PlannerConnectionState {
    data object Initializing : PlannerConnectionState
    data object Synchronizing : PlannerConnectionState
    data object Ready : PlannerConnectionState
    data class SignedOut(val errorMessage: String? = null) : PlannerConnectionState
    data class Error(val message: String) : PlannerConnectionState
    data class MissingConfiguration(val message: String) : PlannerConnectionState
}
@Composable
fun PlannerConnectionScreen(
    state: PlannerConnectionState,
    onSignIn: (email: String, password: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsCar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Car Daily Planner",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )

                when (state) {
                    PlannerConnectionState.Initializing -> LoadingMessage("Checking saved session…")
                    PlannerConnectionState.Synchronizing -> LoadingMessage("Downloading the latest planner data…")
                    PlannerConnectionState.Ready -> Unit
                    is PlannerConnectionState.SignedOut -> SignInForm(
                        errorMessage = state.errorMessage,
                        onSignIn = onSignIn,
                    )
                    is PlannerConnectionState.Error -> {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        Button(onClick = onRetry) { Text("Retry") }
                    }
                    is PlannerConnectionState.MissingConfiguration -> {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingMessage(message: String) {
    Spacer(Modifier.height(4.dp))
    CircularProgressIndicator()
    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SignInForm(
    errorMessage: String?,
    onSignIn: (email: String, password: String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Text(
        text = "Sign in with the planner account created in Supabase Authentication.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text("Email") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Password") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(
        onClick = { onSignIn(email, password) },
        enabled = email.isNotBlank() && password.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Sign in")
    }
}
