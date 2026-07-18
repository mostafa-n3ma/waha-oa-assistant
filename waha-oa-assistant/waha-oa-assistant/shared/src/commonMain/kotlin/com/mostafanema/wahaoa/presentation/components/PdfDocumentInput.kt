package com.mostafanema.wahaoa.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch

class PdfDocumentInputLauncher internal constructor(
    private val launchAction: () -> Unit,
) {
    fun launch() = launchAction()
}

@Composable
fun rememberPdfDocumentInputLauncher(
    title: String = "Add PDF",
    onDocument: (SelectedPdfDocument) -> Unit,
    onError: (String) -> Unit,
): PdfDocumentInputLauncher {
    val scope = rememberCoroutineScope()
    var showSourceChooser by remember { mutableStateOf(false) }
    val filePicker = rememberFilePickerLauncher(
        type = FileKitType.File(extensions = listOf("pdf")),
    ) { file ->
        if (file != null) {
            scope.launch {
                runCatching { SelectedPdfDocument(file.name, file.readBytes()) }
                    .onSuccess(onDocument)
                    .onFailure { onError(it.message ?: "Reading the selected PDF failed.") }
            }
        }
    }
    val scanner = rememberDocumentScannerLauncher { result ->
        when (result) {
            is DocumentScanResult.Success -> onDocument(
                result.document.copy(source = PdfDocumentSource.SCANNER),
            )
            is DocumentScanResult.Failure -> onError(result.message)
            DocumentScanResult.Cancelled -> Unit
        }
    }

    if (showSourceChooser) {
        AlertDialog(
            onDismissRequest = { showSourceChooser = false },
            title = { Text(title) },
            text = { Text("Scan a paper document or choose an existing PDF.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSourceChooser = false
                        scanner.launch()
                    },
                ) {
                    Icon(Icons.Default.DocumentScanner, contentDescription = null)
                    Text("Scan document")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSourceChooser = false
                        filePicker.launch()
                    },
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null)
                    Text("Choose PDF")
                }
            },
        )
    }

    return PdfDocumentInputLauncher {
        if (scanner.isAvailable) showSourceChooser = true else filePicker.launch()
    }
}
