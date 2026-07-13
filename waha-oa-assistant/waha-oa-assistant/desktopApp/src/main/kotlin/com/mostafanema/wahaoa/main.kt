package com.mostafanema.wahaoa

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.mostafanema.wahaoa.data.di.initKoinDesktop
import io.github.vinceglb.filekit.FileKit

fun main() {
    FileKit.init(appId = "com.mostafanema.wahaoa")
    initKoinDesktop()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "waha-oa-assistant",
        ) {
            App()
        }
    }
}
