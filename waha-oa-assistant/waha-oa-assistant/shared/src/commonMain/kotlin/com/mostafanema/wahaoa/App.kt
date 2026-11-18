package com.mostafanema.wahaoa

import com.mostafanema.wahaoa.presentation.swap.SwapRoute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.mostafanema.wahaoa.presentation.eventexport.EventExportRoute
import com.mostafanema.wahaoa.presentation.overtime.OvertimeRoute
import com.mostafanema.wahaoa.presentation.overtimeability.OvertimeAbilityRoute
import com.mostafanema.wahaoa.presentation.urgentwork.UrgentWorkRoute
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfChooser
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfErrorDialog
import com.mostafanema.wahaoa.presentation.submissionrequests.SubmissionRequestsRoute
import org.koin.compose.viewmodel.koinViewModel

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3F9B68),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF245C3D),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFA5CDDC),
    onSecondary = Color.White,
    tertiary = Color(0xFFF1BC7B),
    onTertiary = Color.White,
    background = Color(0xFF111512),
    onBackground = Color.White,
    surface = Color(0xFF171C18),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF303630),
    onSurfaceVariant = Color.White,
    inverseSurface = Color(0xFF303630),
    inverseOnSurface = Color.White,
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color.White,
)

@Composable
private fun WahaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors) {
        // Bare Text and Icon outside Surface must inherit the dark theme foreground.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

enum class AppMode { FULL, SIGNED_FORMS }

@Composable
fun App(
    mode: AppMode = AppMode.FULL,
    onCaptureApplication: (OaApplication) -> Unit = {},
    onCaptureAll: (List<OaApplication>) -> Unit = {},
    captureStatus: String? = null,
    captureProgress: Float? = null,
    signedFormsTodoContent: @Composable (
        activeUsername: String?,
        onBack: () -> Unit,
    ) -> Unit = { _, _ -> },
) {
    val viewModel: AppViewModel = koinViewModel()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val selectedApplicationType by viewModel.selectedApplicationType.collectAsStateWithLifecycle()
    val dashboardRefreshVersion by viewModel.dashboardRefreshVersion.collectAsStateWithLifecycle()
    val activeUsername by viewModel.activeUsername.collectAsStateWithLifecycle()
    val prefillSavedAccount by viewModel.prefillSavedAccount.collectAsStateWithLifecycle()
    val incomingPdf by viewModel.incomingPdf.collectAsStateWithLifecycle()
    val incomingPdfError by viewModel.incomingPdfError.collectAsStateWithLifecycle()
    val draftDocument by viewModel.draftDocument.collectAsStateWithLifecycle()
    WahaTheme {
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
                onSignOut = viewModel::signOut,
                onApplicationTypeSelected = viewModel::openApplications,
                onNewAnnualLeave = viewModel::openAnnualLeave,
                onNewOvertime = viewModel::openOvertime,
                onNewUrgentWork = viewModel::openUrgentWork,
                onNewSwap = viewModel::openSwap,
                onCheckOvertimeAbility = viewModel::openOvertimeAbility,
                onExportTimesheetEvents = viewModel::openEventExport,
                readOnlySignedForms = mode == AppMode.SIGNED_FORMS,
                onOpenSignedFormsTodo = viewModel::openSignedFormsTodo,
                onOpenSubmissionRequests = viewModel::openSubmissionRequests,
            )
            AppDestination.APPLICATIONS -> ApplicationsRoute(
                type = selectedApplicationType,
                activeUsername = activeUsername,
                onBack = viewModel::returnHome,
                onSessionExpired = viewModel::onSessionExpired,
                readOnlySignedForms = mode == AppMode.SIGNED_FORMS,
                onCaptureApplication = onCaptureApplication,
                onCaptureAll = onCaptureAll,
                captureStatus = captureStatus,
                captureProgress = captureProgress,
            )
            AppDestination.ANNUAL_LEAVE -> AnnualLeaveRoute(
                initialDocument = draftDocument,
                onBack = viewModel::returnHome,
                onDraftCreated = viewModel::onDraftCreated,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.OVERTIME -> OvertimeRoute(
                initialDocument = draftDocument,
                onBack = viewModel::returnHome,
                onDraftCreated = viewModel::onDraftCreated,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.SWAP -> SwapRoute(
                onBack = viewModel::returnHome,
                onDraftCreated = viewModel::onDraftCreated,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.OVERTIME_ABILITY -> OvertimeAbilityRoute(
                onBack = viewModel::returnHome,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.EVENT_EXPORT -> EventExportRoute(
                onBack = viewModel::returnHome,
            )
            AppDestination.URGENT_WORK -> UrgentWorkRoute(
                initialConfirmation = draftDocument,
                onBack = viewModel::returnHome,
                onDraftCreated = viewModel::onDraftCreated,
                onSessionExpired = viewModel::onSessionExpired,
            )
            AppDestination.SIGNED_FORMS_TODO -> signedFormsTodoContent(
                activeUsername,
                viewModel::returnHome,
            )
            AppDestination.SUBMISSION_REQUESTS -> SubmissionRequestsRoute(
                onBack = viewModel::returnHome,
            )
        }
        if (destination != AppDestination.LOADING && destination != AppDestination.LOGIN) {
            incomingPdf?.let { document ->
                IncomingPdfChooser(
                    document = document,
                    onDraftTypeSelected = viewModel::useIncomingPdf,
                    onDismiss = viewModel::dismissIncomingPdf,
                )
            }
        }
        incomingPdfError?.let { message ->
            IncomingPdfErrorDialog(
                message = message,
                onDismiss = viewModel::dismissIncomingPdfError,
            )
        }
    }
}

@Preview
@Composable
private fun LoginPreview() {
    WahaTheme {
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
