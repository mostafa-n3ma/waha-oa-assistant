package com.mostafanema.wahaoa.data.repository

import kotlin.test.Test
import kotlin.test.assertEquals

class AnnualLeaveWorkFormUrlTest {
    @Test
    fun resolvesFormRelativeToInputFormDirectory() {
        assertEquals(
            "https://oa.petroalwaha.com/general/approve_center/list/input_form/work_handle.php?run_id=1&flow_id=114",
            resolveAnnualLeaveWorkFormUrl("work_handle.php?run_id=1&amp;flow_id=114"),
        )
    }

    @Test
    fun resolvesRootRelativeForm() {
        assertEquals(
            "https://oa.petroalwaha.com/general/approve_center/list/input_form/work_handle.php?run_id=1",
            resolveAnnualLeaveWorkFormUrl(
                "/general/approve_center/list/input_form/work_handle.php?run_id=1",
            ),
        )
    }

    @Test
    fun keepsAbsoluteFormUrl() {
        val url = "https://oa.petroalwaha.com/general/approve_center/list/input_form/work_handle.php?run_id=1"
        assertEquals(url, resolveAnnualLeaveWorkFormUrl(url))
    }
}
