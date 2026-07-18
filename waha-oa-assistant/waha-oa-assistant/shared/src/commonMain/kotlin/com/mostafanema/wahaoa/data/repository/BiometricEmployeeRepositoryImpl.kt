package com.mostafanema.wahaoa.data.repository

import com.mostafanema.wahaoa.domain.model.BiometricEmployee
import com.mostafanema.wahaoa.domain.repository.BiometricEmployeeRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import waha_oa_assistant.shared.generated.resources.Res

internal class BiometricEmployeeRepositoryImpl(
    private val json: Json,
) : BiometricEmployeeRepository {
    private var cache: List<BiometricEmployee>? = null

    @OptIn(ExperimentalResourceApi::class)
    override suspend fun getEmployees(): List<BiometricEmployee> {
        cache?.let { return it }
        return json.decodeFromString<BiometricEmployeeArchive>(
            Res.readBytes("files/biometric_employees_cache.json").decodeToString(),
        ).employees.map { BiometricEmployee(it.id, it.name) }
            .sortedBy(BiometricEmployee::name)
            .also { cache = it }
    }
}

@Serializable
private data class BiometricEmployeeArchive(
    val employees: List<BiometricEmployeeRecord>,
)

@Serializable
private data class BiometricEmployeeRecord(
    val id: String,
    val name: String,
)
