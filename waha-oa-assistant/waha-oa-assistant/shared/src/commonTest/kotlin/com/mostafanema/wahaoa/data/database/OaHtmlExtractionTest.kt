package com.mostafanema.wahaoa.data.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class OaHtmlExtractionTest {
    @Test
    fun employeeNameIsExtractedFromDataSelectorSpan() {
        val html = """
            <span class="data_name" id="DATA_37_name">
                <a href="javascript:;">Hussein Faris Abdullateef</a>
            </span>
            <input type="hidden" name="DATA_37" value="595"/>
        """.trimIndent()

        assertEquals(
            "Hussein Faris Abdullateef",
            html.elementTextById("DATA_37_name"),
        )
    }

    @Test
    fun attachmentNamesAreExtractedWithoutDuplicates() {
        val html = """
            <a class="attach_name" href="/inc/attach.php">Confirmation 21.6.pdf</a>
            <a class="attach_name" href="/inc/attach.php">WorkOrder 21.6.pdf</a>
            <a class="attach_name" href="/inc/attach.php">Confirmation 21.6.pdf</a>
        """.trimIndent()

        assertEquals(
            listOf("Confirmation 21.6.pdf", "WorkOrder 21.6.pdf"),
            html.attachmentFileNames(),
        )
    }
}
