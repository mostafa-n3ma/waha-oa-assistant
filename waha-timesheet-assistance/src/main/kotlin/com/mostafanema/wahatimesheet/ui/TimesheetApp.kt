package com.mostafanema.wahatimesheet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mostafanema.wahatimesheet.data.LocalDatabase
import com.mostafanema.wahatimesheet.model.EmployeeAttendance
import com.mostafanema.wahatimesheet.model.EmployeeContact
import com.mostafanema.wahatimesheet.model.SendStatus
import com.mostafanema.wahatimesheet.presentation.AttendanceController
import com.mostafanema.wahatimesheet.presentation.AttendanceUiState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JFileChooser
import org.jetbrains.skia.Image as SkiaImage

private val AppColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF72D39A),
    onPrimary = Color(0xFF062113),
    primaryContainer = Color(0xFF1D5C3A),
    onPrimaryContainer = Color(0xFFD8FFE5),
    background = Color(0xFF101512),
    onBackground = Color(0xFFE1E9E3),
    surface = Color(0xFF171D19),
    onSurface = Color(0xFFE1E9E3),
    surfaceVariant = Color(0xFF273029),
    onSurfaceVariant = Color(0xFFBEC9C0),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF7C211D),
    onErrorContainer = Color.White,
)

private enum class AppSection { REPORTS, CONTACTS, WHATSAPP }

@Composable
fun TimesheetApp(
    controller: AttendanceController,
    isClosing: Boolean = false,
) {
    val state by controller.state.collectAsState()
    var section by remember { mutableStateOf(AppSection.REPORTS) }
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(state.message, state.error) {
        val message = state.error ?: state.message ?: return@LaunchedEffect
        snackbarHost.showSnackbar(message)
        controller.clearMessage()
    }

    MaterialTheme(colorScheme = AppColors) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHost) }) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    AppNavigationMenu(
                        section = section,
                        employeeCount = state.contacts.size,
                        numberCount = state.contacts.values.count { it.whatsappNumber.isNotBlank() },
                        onSectionSelected = { section = it },
                    )
                    when (section) {
                        AppSection.REPORTS -> ReportsScreen(state, controller, Modifier.weight(1f))
                        AppSection.CONTACTS -> ContactsScreen(state, controller, Modifier.weight(1f))
                        AppSection.WHATSAPP -> WhatsAppScreen(state, controller, Modifier.weight(1f))
                    }
                }
            }
            if (isClosing) ShutdownOverlay()
        }
    }
}

@Composable
private fun ShutdownOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Card(Modifier.widthIn(min = 420.dp, max = 520.dp)) {
            Row(
                Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                CircularProgressIndicator(Modifier.size(34.dp), strokeWidth = 3.dp)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Closing safely…", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Stopping local WAHA and releasing Docker resources. This can take a few seconds.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppNavigationMenu(
    section: AppSection,
    employeeCount: Int,
    numberCount: Int,
    onSectionSelected: (AppSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.width(230.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Timesheet Assistance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("Monthly workflow", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        WorkflowNavigationItem(
            title = "1. Reports",
            subtitle = "Import and create images",
            selected = section == AppSection.REPORTS,
            icon = { Icon(Icons.Default.Folder, contentDescription = null) },
            onClick = { onSectionSelected(AppSection.REPORTS) },
        )
        WorkflowNavigationItem(
            title = "2. Employee Numbers",
            subtitle = "Add WhatsApp numbers",
            selected = section == AppSection.CONTACTS,
            icon = { Icon(Icons.Default.People, contentDescription = null) },
            onClick = { onSectionSelected(AppSection.CONTACTS) },
        )
        WorkflowNavigationItem(
            title = "3. WhatsApp Sending",
            subtitle = "Prepare or send images",
            selected = section == AppSection.WHATSAPP,
            icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
            onClick = { onSectionSelected(AppSection.WHATSAPP) },
        )
        Spacer(Modifier.weight(1f))
        HorizontalDivider()
        Text("$employeeCount employees stored", style = MaterialTheme.typography.bodySmall)
        Text("$numberCount WhatsApp numbers saved", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WorkflowNavigationItem(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            icon()
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ReportsScreen(
    state: AttendanceUiState,
    controller: AttendanceController,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader(
            title = "Attendance reports",
            subtitle = "Import a biometric workbook, review every employee, then generate private images.",
        )
        ImportActions(state, controller)
        if (state.isBusy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                Text(state.progressText, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            EmployeeList(state, controller, Modifier.width(330.dp).fillMaxHeight())
            ReportPreview(state, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun ImportActions(state: AttendanceUiState, controller: AttendanceController) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { chooseWorkbook()?.let(controller::importWorkbook) }, enabled = !state.isBusy) {
                    Text("Choose Excel file")
                }
                OutlinedButton(onClick = { chooseDirectory()?.let(controller::setOutputDirectory) }, enabled = !state.isBusy) {
                    Text("Choose output folder")
                }
                Button(
                    onClick = controller::generateAll,
                    enabled = !state.isBusy && state.attendanceImport != null && state.outputDirectory != null,
                ) {
                    Text("Generate all")
                }
                OutlinedButton(
                    onClick = controller::generateSelected,
                    enabled = !state.isBusy && state.selectedEmployee != null && state.outputDirectory != null,
                ) {
                    Text("Generate selected")
                }
            }
            Text(
                state.attendanceImport?.let { imported ->
                    "${imported.sourceFile.name} • ${imported.employees.size} employees • ${imported.recordCount} rows • sheet ${imported.sheetName}"
                } ?: "No workbook imported",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                state.outputDirectory?.absolutePath ?: "No output folder selected",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmployeeList(
    state: AttendanceUiState,
    controller: AttendanceController,
    modifier: Modifier = Modifier,
) {
    Card(modifier) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = controller::setSearchQuery,
                label = { Text("Search employees") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.filteredEmployees, key = EmployeeAttendance::key) { employee ->
                    val contact = state.contacts[employee.employeeId.ifBlank { employee.key }]
                    val generated = employee.key in state.generatedReports
                    EmployeeListItem(
                        employee = employee,
                        selected = state.selectedEmployeeKey == employee.key,
                        hasContact = contact?.whatsappNumber?.isNotBlank() == true,
                        generated = generated,
                        onClick = { controller.selectEmployee(employee.key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmployeeListItem(
    employee: EmployeeAttendance,
    selected: Boolean,
    hasContact: Boolean,
    generated: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        color = color,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(employee.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "ID ${employee.employeeId.ifBlank { "—" }} • ${employee.records.size} rows",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hasContact) Icon(Icons.Default.People, "WhatsApp number saved", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(5.dp))
            if (generated) Icon(Icons.Default.CheckCircle, "Report generated", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ReportPreview(state: AttendanceUiState, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val employee = state.selectedEmployee
            Text(employee?.name ?: "Report preview", style = MaterialTheme.typography.titleLarge)
            if (employee == null || state.previewImage == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Import a workbook and select an employee.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val bitmap = remember(state.previewImage) { state.previewImage.asComposeImageBitmap() }
                Box(Modifier.fillMaxSize().background(Color(0xFF0B0E0C), RoundedCornerShape(8.dp))) {
                    Image(
                        painter = BitmapPainter(bitmap),
                        contentDescription = "Attendance report preview for ${employee.name}",
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactsScreen(
    state: AttendanceUiState,
    controller: AttendanceController,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    val contacts = state.contacts.values
        .filter { contact ->
            query.isBlank() || contact.employeeName.contains(query, ignoreCase = true) ||
                contact.employeeId.contains(query, ignoreCase = true)
        }
        .sortedBy { it.employeeName.lowercase() }

    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenHeader(
            "Employee WhatsApp directory",
            "Every employee detected in an imported workbook is saved here. Numbers stay available for future months.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search name or biometric ID") },
                singleLine = true,
                modifier = Modifier.width(380.dp),
            )
            Text(
                "${state.contacts.size} employees • ${state.contacts.values.count { it.whatsappNumber.isNotBlank() }} numbers saved",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (contacts.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Text(
                    "No employees are stored yet. Import a biometric workbook from the Reports screen first.",
                    modifier = Modifier.padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Employee", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("WhatsApp number", Modifier.width(300.dp), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(180.dp))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(contacts, key = EmployeeContact::employeeId) { contact ->
                    EmployeeContactRow(
                        contact = contact,
                        isBusy = state.isBusy,
                        onSave = { phone, enabled ->
                            controller.saveContact(
                                employeeId = contact.employeeId,
                                employeeName = contact.employeeName,
                                number = phone,
                                notes = contact.notes,
                                enabled = enabled,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmployeeContactRow(
    contact: EmployeeContact,
    isBusy: Boolean,
    onSave: (phone: String, enabled: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var phone by remember(contact.employeeId, contact.whatsappNumber) { mutableStateOf(contact.whatsappNumber) }
    var enabled by remember(contact.employeeId, contact.enabled) { mutableStateOf(contact.enabled) }
    val valid = phone.isBlank() || LocalDatabase.isValidInternationalPhone(phone)
    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(contact.employeeName, fontWeight = FontWeight.SemiBold)
                Text("Biometric ID: ${contact.employeeId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Country code + number") },
                placeholder = { Text("9647…") },
                singleLine = true,
                isError = !valid,
                modifier = Modifier.width(300.dp),
            )
            Row(Modifier.width(92.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = enabled, onCheckedChange = { enabled = it })
                Text("Send")
            }
            Button(onClick = { onSave(phone, enabled) }, enabled = valid && !isBusy, modifier = Modifier.width(76.dp)) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun WhatsAppScreen(
    state: AttendanceUiState,
    controller: AttendanceController,
    modifier: Modifier = Modifier,
) {
    var caption by remember { mutableStateOf("Your attendance record for the current period. Please review it and report any correction needed.") }
    var showMultiSelect by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var pendingSingle by remember { mutableStateOf<EmployeeContact?>(null) }
    val numberedContacts = state.contacts.values
        .filter { it.enabled && LocalDatabase.isValidInternationalPhone(it.whatsappNumber) }
        .sortedBy { it.employeeName.lowercase() }
    val readyContacts = numberedContacts.filter { it.employeeId in state.deliveryImages }
    val missingCount = numberedContacts.size - readyContacts.size
    val gatewayConnected = state.gatewayStatus == "WORKING"

    LaunchedEffect(Unit) {
        if (state.gatewayStatus == null) controller.checkWhatsAppGateway()
    }

    pendingSingle?.let { contact ->
        AlertDialog(
            onDismissRequest = { pendingSingle = null },
            title = { Text("Send to ${contact.employeeName}?") },
            text = { Text("The matched image and message will be sent directly through your local WAHA connection to ${contact.whatsappNumber}.") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSingle = null
                        controller.sendContact(contact.employeeId, caption)
                    },
                    enabled = !state.isBusy,
                ) { Text("Send now") }
            },
            dismissButton = { TextButton(onClick = { pendingSingle = null }) { Text("Cancel") } },
        )
    }

    if (showMultiSelect) {
        AlertDialog(
            onDismissRequest = { showMultiSelect = false },
            title = { Text("Choose employees to send") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Only employees with a saved number and a matching image can be selected.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (numberedContacts.isEmpty()) {
                        Text("No valid WhatsApp numbers are saved yet.")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(numberedContacts, key = EmployeeContact::employeeId) { contact ->
                                val hasImage = contact.employeeId in state.deliveryImages
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Checkbox(
                                        checked = contact.employeeId in selectedIds,
                                        onCheckedChange = { checked ->
                                            if (hasImage) {
                                                selectedIds = if (checked) selectedIds + contact.employeeId else selectedIds - contact.employeeId
                                            }
                                        },
                                        enabled = hasImage,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(contact.employeeName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (hasImage) state.deliveryImages.getValue(contact.employeeId).name else "Matching image missing",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (hasImage) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showMultiSelect = false
                    controller.sendContacts(selectedIds, caption)
                }, enabled = selectedIds.isNotEmpty() && !state.isBusy) { Text("Send selected (${selectedIds.size})") }
            },
            dismissButton = { TextButton(onClick = { showMultiSelect = false }) { Text("Cancel") } },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                "Local WhatsApp delivery",
                "Choose a previous report-image folder, then send selected employee reports through the local WAHA gateway.",
            )
        }
        item {
            Card(Modifier.fillMaxWidth().widthIn(max = 1_050.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("1. Choose generated images", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { chooseImageDirectory()?.let(controller::selectDeliveryDirectory) },
                            enabled = !state.isBusy,
                        ) { Text("Choose images folder") }
                    }
                    Text(
                        state.deliveryDirectory?.absolutePath ?: "No image folder selected",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${readyContacts.size} ready • $missingCount missing images • ${numberedContacts.size} valid saved numbers",
                        color = if (readyContacts.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    Text("2. Local WAHA connection", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                gatewayConnected -> "Connected${state.gatewayAccount?.let { " as $it" }.orEmpty()}"
                                state.gatewayStatus != null -> "Session: ${state.gatewayStatus}"
                                state.isGatewayChecking -> "Checking…"
                                else -> "Not checked"
                            },
                            color = if (gatewayConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedButton(onClick = controller::checkWhatsAppGateway, enabled = !state.isGatewayChecking) {
                            Text("Check connection")
                        }
                        if (state.isGatewayChecking) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }
                    state.gatewayError?.let { error ->
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("3. Message draft", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        caption,
                        { caption = it },
                        label = { Text("Text sent with each image") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                selectedIds = emptySet()
                                showMultiSelect = true
                            },
                            enabled = numberedContacts.isNotEmpty() && state.deliveryDirectory != null && !state.isBusy,
                        ) { Text("Choose multiple employees") }
                        Text("Or use Send beside one employee below.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "Images are encoded only for a localhost API request; no file paths or employee JSON manifest are shared. Multiple recipients are sent sequentially: the app checks each message acknowledgement for up to 10 seconds, then continues immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Docker is managed automatically: opening this tab starts Docker Desktop and WAHA when needed. Closing the app stops WAHA and stops Docker Desktop only when no other containers are running.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.isBusy) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text(state.progressText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Text("Employees with saved WhatsApp numbers", style = MaterialTheme.typography.titleMedium)
        }
        if (numberedContacts.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Text("No valid enabled numbers are saved. Add them from Employee Numbers.", Modifier.padding(20.dp))
                }
            }
        } else {
            items(numberedContacts, key = EmployeeContact::employeeId) { contact ->
                DeliveryContactRow(
                    contact = contact,
                    image = state.deliveryImages[contact.employeeId],
                    isBusy = state.isBusy,
                    onSend = { pendingSingle = contact },
                )
            }
        }
        if (state.sendResults.isNotEmpty()) {
            item { Text("Latest send results", style = MaterialTheme.typography.titleMedium) }
            items(state.sendResults, key = { "result_${it.employeeKey}" }) { result ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (result.status == SendStatus.SENT || result.status == SendStatus.SUBMITTED || result.status == SendStatus.PREPARED) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (result.status == SendStatus.SENT || result.status == SendStatus.SUBMITTED || result.status == SendStatus.PREPARED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("${result.employeeName}: ${result.status}", Modifier.weight(1f))
                        Text(result.message.take(100), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryContactRow(
    contact: EmployeeContact,
    image: File?,
    isBusy: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(contact.employeeName, fontWeight = FontWeight.SemiBold)
                Text("${contact.whatsappNumber} • ID ${contact.employeeId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.width(360.dp)) {
                Text(if (image != null) "Image matched" else "Image missing", color = if (image != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Text(
                    image?.name ?: "No matching JPG/JPEG in the chosen folder",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(onClick = onSend, enabled = image != null && !isBusy, modifier = Modifier.width(90.dp)) { Text("Send") }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun chooseWorkbook(): File? {
    val dialog = FileDialog(null as Frame?, "Choose biometric Excel file", FileDialog.LOAD)
    dialog.filenameFilter = java.io.FilenameFilter { _, name ->
        name.endsWith(".xlsx", ignoreCase = true) || name.endsWith(".xls", ignoreCase = true)
    }
    dialog.isVisible = true
    val fileName = dialog.file ?: return null
    return File(dialog.directory, fileName)
}

private fun chooseDirectory(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = "Choose report output folder"
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        isAcceptAllFileFilterUsed = false
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

private fun chooseImageDirectory(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = "Choose folder containing generated employee images"
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        isAcceptAllFileFilterUsed = false
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

private fun java.awt.image.BufferedImage.asComposeImageBitmap() =
    java.io.ByteArrayOutputStream().use { output ->
        javax.imageio.ImageIO.write(this, "png", output)
        SkiaImage.makeFromEncoded(output.toByteArray()).toComposeImageBitmap()
    }
