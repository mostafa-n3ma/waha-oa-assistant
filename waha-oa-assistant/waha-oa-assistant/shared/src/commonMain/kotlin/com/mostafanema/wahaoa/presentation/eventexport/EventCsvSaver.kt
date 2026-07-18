package com.mostafanema.wahaoa.presentation.eventexport

import androidx.compose.runtime.Composable

interface EventCsvSaver {
    fun save(suggestedFileName: String, csv: String): Result<String>?
}

expect fun isEventCsvExportSupported(): Boolean

@Composable
expect fun rememberEventCsvSaver(): EventCsvSaver
