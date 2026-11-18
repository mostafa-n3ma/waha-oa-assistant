package com.mostafanema.wahaoa

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.mostafanema.wahaoa.data.di.initKoinDesktop
import io.github.vinceglb.filekit.FileKit
import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfInbox
import java.io.File
import org.jetbrains.compose.resources.painterResource
import waha_oa_assistant.shared.generated.resources.Res
import waha_oa_assistant.shared.generated.resources.waha_app_icon

fun main(args: Array<String>) {
    val swapLogFile = File(System.getProperty("user.home"), "Library/Logs/WahaOAAssistance/swap.log")
    val swapLogLock = Any()
    com.mostafanema.wahaoa.util.AppLog.swapLogSink = { line ->
        synchronized(swapLogLock) {
            swapLogFile.parentFile.mkdirs()
            if (swapLogFile.length() > 2_000_000) {
                val previous = File(swapLogFile.parentFile, "swap.previous.log")
                previous.delete()
                swapLogFile.renameTo(previous)
            }
            swapLogFile.appendText("${java.time.Instant.now()} $line\n")
        }
    }

    com.mostafanema.wahaoa.util.AppLog.debug("Swap", "Diagnostics started; draft redirect normalization enabled")
    FileKit.init(appId = "com.mostafanema.wahaoa")
    initKoinDesktop()
    args.firstOrNull { it.endsWith(".pdf", ignoreCase = true) }?.let { path ->
        runCatching {
            val file = File(path)
            IncomingPdfInbox.receive(file.name, file.readBytes())
        }.onFailure { error ->
            IncomingPdfInbox.reject(error.message ?: "The selected PDF could not be opened.")
        }
    }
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
