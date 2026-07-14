package com.mostafanema.wahaoa.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.mostafanema.wahaoa.iosRootViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.PDFKit.PDFDocument
import platform.PDFKit.PDFPage
import platform.UIKit.UIViewController
import platform.VisionKit.VNDocumentCameraScan
import platform.VisionKit.VNDocumentCameraViewController
import platform.VisionKit.VNDocumentCameraViewControllerDelegateProtocol
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.time.Clock

@Composable
actual fun rememberDocumentScannerLauncher(
    onResult: (DocumentScanResult) -> Unit,
): DocumentScannerLauncher {
    val currentOnResult = rememberUpdatedState(onResult)
    return remember {
        IosDocumentScannerLauncher { currentOnResult.value(it) }
    }
}

private class IosDocumentScannerLauncher(
    private val onResult: (DocumentScanResult) -> Unit,
) : DocumentScannerLauncher {
    private var retainedDelegate: DocumentCameraDelegate? = null

    override val isAvailable: Boolean
        get() = VNDocumentCameraViewController.isSupported()

    override fun launch() {
        val presenter = iosRootViewController?.topPresentedViewController()
        if (!isAvailable || presenter == null) {
            onResult(DocumentScanResult.Failure("The document scanner is unavailable on this device."))
            return
        }
        val camera = VNDocumentCameraViewController()
        retainedDelegate = DocumentCameraDelegate(
            onResult = onResult,
            onFinished = { retainedDelegate = null },
        ).also { camera.delegate = it }
        presenter.presentViewController(camera, animated = true, completion = null)
    }
}

private class DocumentCameraDelegate(
    private val onResult: (DocumentScanResult) -> Unit,
    private val onFinished: () -> Unit,
) : NSObject(), VNDocumentCameraViewControllerDelegateProtocol {
    override fun documentCameraViewController(
        controller: VNDocumentCameraViewController,
        didFinishWithScan: VNDocumentCameraScan,
    ) {
        val result = runCatching { didFinishWithScan.toPdfDocument() }
            .fold(
                onSuccess = { DocumentScanResult.Success(it) },
                onFailure = {
                    DocumentScanResult.Failure(it.message ?: "Creating the scanned PDF failed.")
                },
            )
        controller.dismissViewControllerAnimated(true) {
            onResult(result)
            onFinished()
        }
    }

    override fun documentCameraViewControllerDidCancel(controller: VNDocumentCameraViewController) {
        controller.dismissViewControllerAnimated(true) {
            onResult(DocumentScanResult.Cancelled)
            onFinished()
        }
    }

    override fun documentCameraViewController(
        controller: VNDocumentCameraViewController,
        didFailWithError: NSError,
    ) {
        controller.dismissViewControllerAnimated(true) {
            onResult(
                DocumentScanResult.Failure(
                    didFailWithError.localizedDescription.ifBlank { "Document scanning failed." },
                ),
            )
            onFinished()
        }
    }
}

private fun VNDocumentCameraScan.toPdfDocument(): SelectedPdfDocument {
    check(pageCount > 0u) { "No pages were scanned." }
    val document = PDFDocument()
    repeat(pageCount.toInt()) { index ->
        val image = imageOfPageAtIndex(index.toULong())
        val page = PDFPage(image = image)
        document.insertPage(page, atIndex = index.toULong())
    }
    val data = document.dataRepresentation() ?: error("The scanned PDF could not be created.")
    return SelectedPdfDocument(
        fileName = "Waha Scan ${Clock.System.now().toEpochMilliseconds()}.pdf",
        bytes = data.toByteArray(),
    )
}

private tailrec fun UIViewController.topPresentedViewController(): UIViewController =
    presentedViewController?.topPresentedViewController() ?: this

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val source = bytes ?: return ByteArray(0)
    return ByteArray(size).also { destination ->
        destination.usePinned { pinned ->
            memcpy(pinned.addressOf(0), source, length)
        }
    }
}
