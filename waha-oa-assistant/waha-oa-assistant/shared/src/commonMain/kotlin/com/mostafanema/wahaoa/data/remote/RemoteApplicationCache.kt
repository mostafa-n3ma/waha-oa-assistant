package com.mostafanema.wahaoa.data.remote

import com.mostafanema.wahaoa.domain.model.OaApplication
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
internal data class RemoteApplicationCache(
    @SerialName("owner_id") val ownerId: String,
    @SerialName("oa_username") val oaUsername: String,
    @SerialName("run_id") val runId: String,
    @SerialName("flow_id") val flowId: String,
    @SerialName("employee_id") val employeeId: String?,
    @SerialName("employee_name") val employeeName: String?,
    @SerialName("application_type") val applicationType: String,
    val bucket: String,
    val payload: JsonObject,
)

internal fun OaApplication.toRemoteCache(ownerId: String): RemoteApplicationCache = RemoteApplicationCache(
    ownerId = ownerId, oaUsername = requireNotNull(sourceAccountUsername?.takeIf(String::isNotBlank)),
    runId = runId, flowId = flowId, employeeId = employeeId, employeeName = employeeName,
    applicationType = type.name, bucket = bucket.name,
    payload = buildJsonObject {
        put("schema_version", 1)
        put("process_key_id", processKeyId); put("process_id", processId); put("flow_process", flowProcess)
        put("work_name", workName); put("flow_status", flowStatus); put("sponsor", sponsor)
        put("sponsor_department", sponsorDepartment); put("work_step", workStep)
        put("current_step", currentStep); put("current_user", currentUser)
        put("completed_time", completedTime); put("operation", operation)
        put("application_date", applicationDate?.toString()); put("details_state", detailsState.name)
        putJsonArray("activity_periods") {
            activityPeriods.forEach { period -> addJsonObject { put("start", period.start.toString()); put("end", period.endInclusive.toString()) } }
        }
        putJsonArray("attachment_file_names") { attachmentFileNames.forEach { add(JsonPrimitive(it)) } }
        swapDetails?.let { swap -> putJsonObject("swap") {
            put("work_start", swap.workStart?.toString()); put("work_end", swap.workEnd?.toString())
            put("rest_start", swap.restStart?.toString()); put("rest_end", swap.restEnd?.toString())
            put("swapped_days", swap.swappedDays); put("location", swap.location)
            put("reason", swap.reason); put("assignment", swap.assignment)
        } }
        // OA HTML includes scripts and signature data; upload normalized application data only.
    },
)
