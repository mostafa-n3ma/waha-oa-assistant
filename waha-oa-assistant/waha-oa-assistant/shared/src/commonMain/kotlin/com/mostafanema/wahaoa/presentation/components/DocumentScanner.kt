package com.mostafanema.wahaoa.presentation.components

import androidx.compose.runtime.Composable

data class SelectedPdfDocument(
    val fileName: String,
    val bytes: ByteArray,
    val source: PdfDocumentSource = PdfDocumentSource.FILE,
)

enum class PdfDocumentSource {
    FILE,
    SCANNER,
}

sealed interface DocumentScanResult {
    data class Success(val document: SelectedPdfDocument) : DocumentScanResult
    data class Failure(val message: String) : DocumentScanResult
    data object Cancelled : DocumentScanResult
}

interface DocumentScannerLauncher {
    val isAvailable: Boolean
    fun launch()
}

@Composable
expect fun rememberDocumentScannerLauncher(
    onResult: (DocumentScanResult) -> Unit,
): DocumentScannerLauncher
