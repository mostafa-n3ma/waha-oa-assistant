package com.mostafanema.wahaoa.data.network

import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class DeleteDraftParametersTest {
    @Test
    fun extractsAllIdentifiersFromOaDeleteControl() {
        val cells = MutableList(16) { "" }
        cells[14] = "<a href=\"javascript:delete_run('206068','114','18','1','1');\">Delete</a>"
        val rawMetadata = JsonObject(
            mapOf(
                "RUN_ID" to JsonPrimitive("206068"),
                "cell" to JsonArray(cells.map(::JsonPrimitive)),
            ),
        ).toString()
        val application = OaApplication(
            runId = "206068",
            processKeyId = "27294069",
            flowId = "114",
            processId = "1",
            flowProcess = "1",
            bucket = ApplicationBucket.TODO,
            workName = "Leave Application(Local)",
            rawMetadata = rawMetadata,
        )

        assertEquals(
            DeleteDraftParameters("206068", "114", "18", "1", "1"),
            application.deleteDraftParameters(Json { ignoreUnknownKeys = true }),
        )
    }
}
