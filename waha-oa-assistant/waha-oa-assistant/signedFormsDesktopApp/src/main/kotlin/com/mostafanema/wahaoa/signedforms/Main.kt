package com.mostafanema.wahaoa.signedforms

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.mostafanema.wahaoa.App
import com.mostafanema.wahaoa.AppMode
import com.mostafanema.wahaoa.data.di.initKoinDesktop
import io.github.vinceglb.filekit.FileKit
import org.jetbrains.compose.resources.painterResource
import waha_oa_assistant.shared.generated.resources.Res
import waha_oa_assistant.shared.generated.resources.waha_signed_forms_icon

fun main() {
    FileKit.init(appId = "com.mostafanema.wahaoa.signedforms")
    initKoinDesktop()
    val capture = WindowsSignedCaptureCoordinator()
    val submit = WindowsOaSubmitCoordinator()
    WindowsSubmissionQueueWorker(submit).start()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Waha Signed Forms",
            icon = painterResource(Res.drawable.waha_signed_forms_icon),
        ) {
            val captureState by capture.state.collectAsState()
            val submitStatus by submit.status.collectAsState()
            App(
                mode = AppMode.SIGNED_FORMS,
                onCaptureApplication = capture::capture,
                onCaptureAll = capture::captureAll,
                captureStatus = captureState?.message,
                captureProgress = captureState?.fraction,
                signedFormsTodoContent = { activeUsername, onBack ->
                    TodoSubmitRoute(
                        activeUsername = activeUsername,
                        onBack = onBack,
                        onSubmit = submit::submit,
                        submitStatus = submitStatus,
                    )
                },
            )
        }
    }
}
