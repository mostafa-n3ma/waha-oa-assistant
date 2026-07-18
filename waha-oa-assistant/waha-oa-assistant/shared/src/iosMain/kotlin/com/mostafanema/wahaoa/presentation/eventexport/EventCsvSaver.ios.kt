package com.mostafanema.wahaoa.presentation.eventexport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

actual fun isEventCsvExportSupported(): Boolean = false

@Composable
actual fun rememberEventCsvSaver(): EventCsvSaver = remember {
    object : EventCsvSaver {
        override fun save(suggestedFileName: String, csv: String): Result<String>? = null
    }
}
