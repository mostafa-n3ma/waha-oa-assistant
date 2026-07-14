package com.mostafanema.wahaoa.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberDocumentScannerLauncher(
    onResult: (DocumentScanResult) -> Unit,
): DocumentScannerLauncher = remember {
    object : DocumentScannerLauncher {
        override val isAvailable: Boolean = false
        override fun launch() = Unit
    }
}
