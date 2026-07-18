package com.mostafanema.wahaoa.presentation.eventexport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

actual fun isEventCsvExportSupported(): Boolean = true

@Composable
actual fun rememberEventCsvSaver(): EventCsvSaver = remember {
    object : EventCsvSaver {
        override fun save(suggestedFileName: String, csv: String): Result<String>? {
            val dialog = FileDialog(null as Frame?, "Export timesheet events", FileDialog.SAVE)
            dialog.file = suggestedFileName
            dialog.isVisible = true
            val selectedName = dialog.file ?: return null
            val finalName = if (selectedName.endsWith(".csv", ignoreCase = true)) {
                selectedName
            } else {
                "$selectedName.csv"
            }
            return runCatching {
                val file = File(dialog.directory.orEmpty(), finalName)
                file.writeText(csv, Charsets.UTF_8)
                file.absolutePath
            }
        }
    }
}
