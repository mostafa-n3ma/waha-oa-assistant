package com.mostafanema.wahaoa

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "waha-oa-assistant",
    ) {
        App()
    }
}