package com.mostafanema.wahaoa.presentation.incomingpdf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IncomingPdf(
    val fileName: String,
    val bytes: ByteArray,
)

sealed interface IncomingPdfEvent {
    data class Received(val document: IncomingPdf) : IncomingPdfEvent
    data class Rejected(val message: String) : IncomingPdfEvent
}

object IncomingPdfInbox {
    private val _event = MutableStateFlow<IncomingPdfEvent?>(null)
    val event: StateFlow<IncomingPdfEvent?> = _event.asStateFlow()

    fun receive(fileName: String, bytes: ByteArray) {
        val normalizedName = fileName.trim().ifBlank { "Shared document.pdf" }
        val rejection = when {
            !normalizedName.endsWith(".pdf", ignoreCase = true) ->
                "Waha OA can only import PDF files."
            !bytes.hasPdfHeader() ->
                "The shared file is not a valid PDF document."
            else -> null
        }
        _event.value = rejection?.let(IncomingPdfEvent::Rejected)
            ?: IncomingPdfEvent.Received(IncomingPdf(normalizedName, bytes.copyOf()))
    }

    fun reject(message: String) {
        _event.value = IncomingPdfEvent.Rejected(message)
    }

    fun consume(event: IncomingPdfEvent) {
        if (_event.value === event) _event.value = null
    }

    internal fun reset() {
        _event.value = null
    }
}

private fun ByteArray.hasPdfHeader(): Boolean {
    if (size < PDF_HEADER.size) return false
    return PDF_HEADER.indices.all { index -> this[index] == PDF_HEADER[index] }
}

private val PDF_HEADER = "%PDF-".encodeToByteArray()
