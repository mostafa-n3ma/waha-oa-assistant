package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.repository.EmployeeRepository
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import waha_oa_assistant.shared.generated.resources.Res

internal class EmployeeRepositoryImpl(
    private val json: Json,
) : EmployeeRepository {
    private var cache: List<Employee>? = null

    @OptIn(ExperimentalResourceApi::class)
    override suspend fun getEmployees(): List<Employee> {
        cache?.let { return it }
        return json.decodeFromString<EmployeeArchive>(
            Res.readBytes("files/employees_cache.json").decodeToString(),
        ).employees.map { record ->
            Employee(
                id = record.id,
                name = record.name,
                employeeCode = record.employeeCode.orEmpty(),
                idCardNumber = record.idCardNumber.orEmpty(),
                departmentId = record.departmentId.orEmpty().ifBlank { "18" },
                position = record.position.orEmpty(),
            )
        }.sortedBy(Employee::name).also { cache = it }
    }
}

@Serializable
private data class EmployeeArchive(
    val employees: List<EmployeeRecord>,
)

@Serializable
private data class EmployeeRecord(
    val id: String,
    @SerialName("user_name") val name: String,
    @SerialName("employee_code") val employeeCode: String? = null,
    @SerialName("id_number") val idCardNumber: String? = null,
    @SerialName("dept_id") val departmentId: String? = null,
    val position: String? = null,
)
