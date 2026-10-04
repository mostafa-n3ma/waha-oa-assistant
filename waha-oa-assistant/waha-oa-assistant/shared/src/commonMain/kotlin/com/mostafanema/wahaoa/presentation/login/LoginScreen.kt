package com.mostafanema.wahaoa.presentation.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.domain.model.SavedAccount
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LoginRoute(
    prefillSavedAccount: Boolean,
    onLoginSuccess: (String) -> Unit,
    viewModel: LoginViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(prefillSavedAccount) {
        viewModel.prepareForLogin(prefillSavedAccount)
    }
    LaunchedEffect(viewModel) {
        viewModel.loginSuccessEvents.collect(onLoginSuccess)
    }
    LoginScreen(
        state = state,
        onUsernameChanged = viewModel::onUsernameChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onVerificationCodeChanged = viewModel::onVerificationCodeChanged,
        onSavedAccountSelected = viewModel::onSavedAccountSelected,
        onFillSavedPasswordChanged = viewModel::onFillSavedPasswordChanged,
        onRefreshCaptcha = viewModel::refreshCaptcha,
        onLogin = viewModel::login,
        onSupabaseEmailChanged = viewModel::onSupabaseEmailChanged,
        onSupabasePasswordChanged = viewModel::onSupabasePasswordChanged,
        onSupabaseSignIn = viewModel::signInToSync,
        onUseSharedSession = viewModel::useSharedSession,
    )
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    onUsernameChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onVerificationCodeChanged: (String) -> Unit,
    onSavedAccountSelected: (SavedAccount) -> Unit,
    onFillSavedPasswordChanged: (Boolean) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onLogin: () -> Unit,
    onSupabaseEmailChanged: (String) -> Unit = {},
    onSupabasePasswordChanged: (String) -> Unit = {},
    onSupabaseSignIn: () -> Unit = {},
    onUseSharedSession: () -> Unit = {},
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var accountsExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Al-Waha OA",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Employee self-service",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(4.dp))

            if (state.savedAccounts.isNotEmpty()) {
                Box(Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { accountsExpanded = true },
                        enabled = !state.isLoggingIn,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = state.username.takeIf(String::isNotBlank)
                                ?: "Choose a recent account",
                            modifier = Modifier.weight(1f),
                        )
                        Text("\u25BE")
                    }
                    DropdownMenu(
                        expanded = accountsExpanded,
                        onDismissRequest = { accountsExpanded = false },
                    ) {
                        state.savedAccounts.forEach { account ->
                            DropdownMenuItem(
                                text = { Text(account.username) },
                                onClick = {
                                    accountsExpanded = false
                                    onSavedAccountSelected(account)
                                },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Fill saved password",
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = state.fillSavedPassword,
                        onCheckedChange = onFillSavedPasswordChanged,
                        enabled = !state.isLoggingIn,
                    )
                }
            }

            OutlinedTextField(
                value = state.username,
                onValueChange = onUsernameChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Username") },
                singleLine = true,
                enabled = !state.isLoggingIn,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(6.dp),
            )

            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Password") },
                singleLine = true,
                enabled = !state.isLoggingIn,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                ),
                trailingIcon = {
                    TextButton(onClick = { passwordVisible = !passwordVisible }) {
                        Text(if (passwordVisible) "Hide" else "Show")
                    }
                },
                shape = RoundedCornerShape(6.dp),
            )

            Text("Shared OA session", style = MaterialTheme.typography.titleMedium)
            if (!state.isSyncConfigured) {
                Text("Session sync is unavailable in this build.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (state.isSupabaseSignedIn) {
                Text("Sync connected. A CAPTCHA login here will share this OA session with your other devices.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(
                    onClick = onUseSharedSession,
                    enabled = state.username.isNotBlank() && !state.isSyncingSession,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.isSyncingSession) "Checking session…" else "Use session from another device") }
            } else {
                OutlinedTextField(
                    value = state.supabaseEmail,
                    onValueChange = onSupabaseEmailChanged,
                    label = { Text("Supabase email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                OutlinedTextField(
                    value = state.supabasePassword,
                    onValueChange = onSupabasePasswordChanged,
                    label = { Text("Supabase password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                FilledTonalButton(
                    onClick = onSupabaseSignIn,
                    enabled = state.supabaseEmail.isNotBlank() && state.supabasePassword.isNotBlank() && !state.isSyncingSession,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.isSyncingSession) "Connecting…" else "Connect session sync") }
            }
            state.syncMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }

            Text(
                text = "Verification image",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .requiredHeight(72.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        state.isCaptchaLoading -> CircularProgressIndicator(Modifier.size(28.dp))
                        state.captchaImage != null -> {
                            val bitmap = remember(state.captchaImage) {
                                runCatching {
                                    state.captchaImage.bytes.decodeToImageBitmap()
                                }.getOrNull()
                            }
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = "CAPTCHA verification image",
                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                    contentScale = ContentScale.Fit,
                                )
                            } else {
                                Text(
                                    text = "Unavailable",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        else -> Text(
                            text = "Unavailable",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onRefreshCaptcha,
                    enabled = !state.isCaptchaLoading && !state.isLoggingIn,
                ) {
                    Text("Refresh")
                }
            }

            OutlinedTextField(
                value = state.verificationCode,
                onValueChange = onVerificationCodeChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Confirmation code") },
                singleLine = true,
                enabled = !state.isLoggingIn,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onLogin() }),
                shape = RoundedCornerShape(6.dp),
            )

            state.errorMessage?.let { message ->
                StatusMessage(
                    message = message,
                    background = MaterialTheme.colorScheme.errorContainer,
                    foreground = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (state.isLoggedIn) {
                StatusMessage(
                    message = "Signed in successfully.",
                    background = Color(0xFFDCEFE2),
                    foreground = Color(0xFF174D2C),
                )
            }

            Button(
                onClick = onLogin,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(6.dp),
            ) {
                if (state.isLoggingIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Sign in")
                }
            }
        }
    }
}

@Composable
private fun StatusMessage(
    message: String,
    background: Color,
    foreground: Color,
) {
    Text(
        text = message,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = foreground,
    )
}
