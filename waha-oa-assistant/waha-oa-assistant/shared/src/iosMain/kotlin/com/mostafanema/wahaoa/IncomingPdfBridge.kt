package com.mostafanema.wahaoa

import com.mostafanema.wahaoa.presentation.incomingpdf.IncomingPdfInbox
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.posix.memcpy

object IncomingPdfBridge {
    fun receive(fileName: String, data: NSData) {
        IncomingPdfInbox.receive(fileName, data.toByteArray())
    }

    fun reject(message: String) {
        IncomingPdfInbox.reject(message)
    }
}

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
