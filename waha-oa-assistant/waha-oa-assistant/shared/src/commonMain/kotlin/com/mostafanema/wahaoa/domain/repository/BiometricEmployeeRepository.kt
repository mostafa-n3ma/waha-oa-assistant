package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.BiometricEmployee

interface BiometricEmployeeRepository {
    suspend fun getEmployees(): List<BiometricEmployee>
}
