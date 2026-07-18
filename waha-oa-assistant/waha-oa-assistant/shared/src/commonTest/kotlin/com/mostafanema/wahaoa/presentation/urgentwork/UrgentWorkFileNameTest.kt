package com.mostafanema.wahaoa.presentation.urgentwork

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UrgentWorkFileNameTest {
    @Test
    fun scannedDocumentsUseEmployeeTypeAndDisplayDate() {
        assertEquals(
            "Mostafa Nema confirmation 14.7.2026.pdf",
            urgentScanFileName(
                employeeName = "Mostafa Nema",
                oaDate = "2026/07/14",
                documentType = UrgentDocumentType.CONFIRMATION,
            ),
        )
        assertEquals(
            "Mostafa Nema workorder 14.7.2026.pdf",
            urgentScanFileName(
                employeeName = "Mostafa Nema",
                oaDate = "2026/07/14",
                documentType = UrgentDocumentType.WORK_ORDER,
            ),
        )
    }

    @Test
    fun unsafeFileNameCharactersAreRemoved() {
        assertEquals(
            "Mostafa Nema confirmation 14.7.2026.pdf",
            urgentScanFileName(
                employeeName = " Mostafa / Nema ",
                oaDate = "2026/07/14",
                documentType = UrgentDocumentType.CONFIRMATION,
            ),
        )
    }

    @Test
    fun invalidDateDoesNotGenerateAFileName() {
        assertNull(
            urgentScanFileName(
                employeeName = "Mostafa Nema",
                oaDate = "not-a-date",
                documentType = UrgentDocumentType.CONFIRMATION,
            ),
        )
    }
}
