package com.mostafanema.wahaoa.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mostafanema.wahaoa.domain.model.Employee

@Composable
fun EmployeePicker(
    employees: List<Employee>,
    selectedEmployee: Employee?,
    isLoading: Boolean,
    onEmployeeSelected: (Employee) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val filteredEmployees = remember(employees, query) {
        employees.filter { employee -> employee.matches(query) }
    }

    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                selectedEmployee?.let { "${it.name} - ${it.idCardNumber}" }
                    ?: if (isLoading) "Loading employees..." else "Choose employee",
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                query = ""
            },
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search employees") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            )
            if (filteredEmployees.isEmpty()) {
                Text(
                    "No employees found",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                filteredEmployees.forEach { employee ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(employee.name)
                                Text(
                                    listOf(employee.employeeCode, employee.idCardNumber)
                                        .filter(String::isNotBlank)
                                        .joinToString(" - "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            query = ""
                            onEmployeeSelected(employee)
                        },
                    )
                }
            }
        }
    }
}

private fun Employee.matches(query: String): Boolean {
    val term = query.trim()
    if (term.isEmpty()) return true
    return name.contains(term, ignoreCase = true) ||
        employeeCode.contains(term, ignoreCase = true) ||
        id.contains(term, ignoreCase = true) ||
        idCardNumber.contains(term, ignoreCase = true)
}
