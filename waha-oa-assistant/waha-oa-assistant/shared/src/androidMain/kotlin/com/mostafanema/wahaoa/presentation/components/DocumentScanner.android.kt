package com.mostafanema.wahaoa.presentation.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

@Composable
actual fun rememberDocumentScannerLauncher(
    onResult: (DocumentScanResult) -> Unit,
): DocumentScannerLauncher {
    val context = LocalContext.current
    val activity = context.findActivity()
    val currentOnResult = rememberUpdatedState(onResult)
    val options = remember {
        GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(false)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
    }
    val scanner = remember(options) { GmsDocumentScanning.getClient(options) }
    val resultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        if (activityResult.resultCode != Activity.RESULT_OK) {
            currentOnResult.value(DocumentScanResult.Cancelled)
            return@rememberLauncherForActivityResult
        }
        runCatching {
            val scan = GmsDocumentScanningResult.fromActivityResultIntent(activityResult.data)
                ?: error("The scanner returned no document.")
            val pdf = scan.pdf ?: error("The scanner did not create a PDF.")
            val bytes = context.contentResolver.openInputStream(pdf.uri)?.use { it.readBytes() }
                ?: error("The scanned PDF could not be opened.")
            SelectedPdfDocument(
                fileName = "Waha Scan ${System.currentTimeMillis()}.pdf",
                bytes = bytes,
            )
        }.fold(
            onSuccess = { currentOnResult.value(DocumentScanResult.Success(it)) },
            onFailure = {
                currentOnResult.value(
                    DocumentScanResult.Failure(it.message ?: "Document scanning failed."),
                )
            },
        )
    }

    return remember(activity, scanner, resultLauncher) {
        object : DocumentScannerLauncher {
            override val isAvailable: Boolean = activity != null

            override fun launch() {
                val host = activity
                if (host == null) {
                    currentOnResult.value(
                        DocumentScanResult.Failure("The document scanner is unavailable."),
                    )
                    return
                }
                scanner.getStartScanIntent(host)
                    .addOnSuccessListener { intentSender ->
                        resultLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                    }
                    .addOnFailureListener { error ->
                        currentOnResult.value(
                            DocumentScanResult.Failure(
                                error.message ?: "The document scanner could not start.",
                            ),
                        )
                    }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
