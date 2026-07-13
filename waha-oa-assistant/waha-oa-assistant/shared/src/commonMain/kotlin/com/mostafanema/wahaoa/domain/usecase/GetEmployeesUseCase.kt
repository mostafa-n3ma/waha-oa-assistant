package com.mostafanema.wahaoa.domain.usecase

import com.mostafanema.wahaoa.domain.model.Employee
import com.mostafanema.wahaoa.domain.repository.EmployeeRepository

class GetEmployeesUseCase(
    private val repository: EmployeeRepository,
) {
    suspend operator fun invoke(): List<Employee> = repository.getEmployees()
}
