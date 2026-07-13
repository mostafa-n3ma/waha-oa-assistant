package com.mostafanema.wahaoa.domain.repository

import com.mostafanema.wahaoa.domain.model.Employee

interface EmployeeRepository {
    suspend fun getEmployees(): List<Employee>
}
