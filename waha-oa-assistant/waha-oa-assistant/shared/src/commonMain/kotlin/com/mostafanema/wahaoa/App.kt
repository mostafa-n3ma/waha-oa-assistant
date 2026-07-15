package com.mostafanema.wahaoa

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mostafanema.wahaoa.presentation.AppDestination
import com.mostafanema.wahaoa.presentation.AppViewModel
import com.mostafanema.wahaoa.presentation.home.HomeRoute
import com.mostafanema.wahaoa.presentation.applications.ApplicationsRoute
import com.mostafanema.wahaoa.presentation.login.LoginRoute
import com.mostafanema.wahaoa.presentation.login.LoginScreen
import com.mostafanema.wahaoa.presentation.login.LoginUiState
import com.mostafanema.wahaoa.presentation.annualleave.AnnualLeaveRoute
import com.mostafanema.wahaoa.presentation.overtime.OvertimeRoute
import com.mostafanema.wahaoa.presentation.urgentwork.UrgentWorkRoute
import org.koin.compose.viewmodel.koinViewModel

private val LightColors = lightColorScheme(
    primary = Color(0xFF246B45),
    onPrimary = Color.White,
    secondary = Color(0xFF3E6472),
    tertiary = Color(0xFF8A5A23),
    background = Color(0xFFF7F8F5),
    onBackground = Color(0xFF171A18),
    surface = Color.White,
    onSurface = Color(0xFF171A18),
    surfaceVariant = Color(0xFFE7EBE6),
    onSurfaceVariant = Color(0xFF454A46),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF83D3A4),
    onPrimary = Color(0xFF082A18),
    secondary = Color(0xFFA5CDDC),
    tertiary = Color(0xFFF1BC7B),
    background = Color(0xFF111512),
    onBackground = Color(0xFFF1F4F1),
    surface = Color(0xFF171C18),
    onSurface = Color(0xFFF1F4F1),
    surfaceVariant = Color(0xFF303630),
    onSurfaceVariant = Color(0xFFC5CBC6),
)

@Composable
fun App() {
    val viewModel: AppViewModel = koinViewModel()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val selectedApplicationType by viewModel.selectedApplicationType.collectAsStateWithLifecycle()
    val dashboardRefreshVersion by viewModel.dashboardRefreshVersion.collectAsStateWithLifecycle()
    val activeUsername by viewModel.activeUsername.collectAsStateWithLifecycle()
    val prefillSavedAccount by viewModel.prefillSavedAccount.collectAsStateWithLifecycle()
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
    ) {
        when (destination) {
            AppDestination.LOADING -> Box(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            AppDestination.LOGIN -> LoginRoute(
                prefillSavedAccount = prefillSavedAccount,
                onLoginSuccess = viewModel::onLoggedIn,
            )
            AppDestination.HOME -> HomeRoute(
                refreshVersion = dashboardRefreshVersion,
                activeUsername = activeUsername,
                onSessionExpired = viewModel::onSessionExpired,
                onSwitchAccount = viewModel::switchAccount,
                onSignOut = viewModel::signOut,
                onApplicationTypeSelected = viewModel::openApplications,
                onNewAnnualLeave = viewModel::openAnnualLeave,
                onNewOvertime = viewModel::openOvertime,
                onNewUrgentWork = viewModel::openUrgentWork,
            )
            AppDestination.APPLICATIONS -> ApplicationsRoute(
                type = selectedApplicationType,
                activeUsername = activeUsername,
                onBack = viewModel::returnHome,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.ANNUAL_LEAVE -> AnnualLeaveRoute(
                onBack = viewModel::returnHome,
                onDraftCreated = viewModel::onDraftCreated,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.OVERTIME -> OvertimeRoute(
                onBack = viewModel::returnHome,
                onDraftCreated = viewModel::onDraftCreated,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.URGENT_WORK -> UrgentWorkRoute(
                onBack = viewModel::returnHome,
                onDraftCreated = viewModel::onDraftCreated,
                onSessionExpired = viewModel::onSessionExpired,
            )
        }
    }
}

@Preview
@Composable
private fun LoginPreview() {
    MaterialTheme(colorScheme = LightColors) {
        LoginScreen(
            state = LoginUiState(),
            onUsernameChanged = {},
            onPasswordChanged = {},
            onVerificationCodeChanged = {},
            onSavedAccountSelected = {},
            onFillSavedPasswordChanged = {},
            onRefreshCaptcha = {},
            onLogin = {},
        )
    }
}
