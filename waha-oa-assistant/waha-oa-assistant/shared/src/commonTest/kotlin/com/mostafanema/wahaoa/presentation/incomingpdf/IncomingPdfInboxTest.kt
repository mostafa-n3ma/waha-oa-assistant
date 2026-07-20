package com.mostafanema.wahaoa.presentation.incomingpdf

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class IncomingPdfInboxTest {
    @AfterTest
    fun tearDown() {
        IncomingPdfInbox.reset()
    }

    @Test
    fun acceptsPdfAndCopiesItsBytes() {
        val source = "%PDF-1.7\nbody".encodeToByteArray()

        IncomingPdfInbox.receive("  Leave Form.PDF  ", source)
        source[0] = 0

        val event = assertIs<IncomingPdfEvent.Received>(IncomingPdfInbox.event.value)
        assertEquals("Leave Form.PDF", event.document.fileName)
        assertContentEquals("%PDF-1.7\nbody".encodeToByteArray(), event.document.bytes)

        IncomingPdfInbox.consume(event)
        assertNull(IncomingPdfInbox.event.value)
    }

    @Test
    fun rejectsNonPdfExtension() {
        IncomingPdfInbox.receive("leave.jpg", "%PDF-1.7".encodeToByteArray())

        val event = assertIs<IncomingPdfEvent.Rejected>(IncomingPdfInbox.event.value)
        assertEquals("Waha OA can only import PDF files.", event.message)
    }

    @Test
    fun rejectsContentWithoutPdfHeader() {
        IncomingPdfInbox.receive("leave.pdf", "not a pdf".encodeToByteArray())

        val event = assertIs<IncomingPdfEvent.Rejected>(IncomingPdfInbox.event.value)
        assertEquals("The shared file is not a valid PDF document.", event.message)
    }
}
