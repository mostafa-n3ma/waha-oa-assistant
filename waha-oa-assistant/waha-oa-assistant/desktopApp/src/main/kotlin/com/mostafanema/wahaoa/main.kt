package com.mostafanema.wahaoa

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.mostafanema.wahaoa.data.di.initKoinDesktop
import io.github.vinceglb.filekit.FileKit
import org.jetbrains.compose.resources.painterResource
import waha_oa_assistant.shared.generated.resources.Res
import waha_oa_assistant.shared.generated.resources.waha_app_icon

fun main() {
    FileKit.init(appId = "com.mostafanema.wahaoa")
    initKoinDesktop()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "waha-oa-assistant",
            icon = painterResource(Res.drawable.waha_app_icon),
        ) {
            App()
        }
    }
}
