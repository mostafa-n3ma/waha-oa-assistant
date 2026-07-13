package com.mostafanema.wahaoa

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.mostafanema.wahaoa.data.di.initKoinDesktop

fun main() {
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
