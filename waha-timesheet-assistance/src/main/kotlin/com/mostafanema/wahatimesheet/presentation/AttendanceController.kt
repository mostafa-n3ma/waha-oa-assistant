package com.mostafanema.wahatimesheet.presentation

import com.mostafanema.wahatimesheet.data.ExcelAttendanceReader
import com.mostafanema.wahatimesheet.data.LocalDatabase
import com.mostafanema.wahatimesheet.delivery.GeneratedImageDirectory
import com.mostafanema.wahatimesheet.delivery.LocalWahaRuntime
import com.mostafanema.wahatimesheet.delivery.WahaGatewayClient
import com.mostafanema.wahatimesheet.delivery.WahaGatewayStatus
import com.mostafanema.wahatimesheet.model.AttendanceImport
import com.mostafanema.wahatimesheet.model.EmployeeAttendance
import com.mostafanema.wahatimesheet.model.EmployeeContact
import com.mostafanema.wahatimesheet.model.GeneratedReport
import com.mostafanema.wahatimesheet.model.SendResult
import com.mostafanema.wahatimesheet.model.SendStatus
import com.mostafanema.wahatimesheet.report.AttendanceReportGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.Closeable
import java.io.File

data class AttendanceUiState(
    val attendanceImport: AttendanceImport? = null,
    val outputDirectory: File? = null,
    val deliveryDirectory: File? = null,
    val deliveryImages: Map<String, File> = emptyMap(),
    val contacts: Map<String, EmployeeContact> = emptyMap(),
    val generatedReports: Map<String, GeneratedReport> = emptyMap(),
    val selectedEmployeeKey: String? = null,
    val previewImage: BufferedImage? = null,
    val searchQuery: String = "",
    val isBusy: Boolean = false,
    val progressText: String = "",
    val message: String? = null,
    val error: String? = null,
    val sendResults: List<SendResult> = emptyList(),
    val gatewayStatus: String? = null,
    val gatewayAccount: String? = null,
    val gatewayError: String? = null,
    val isGatewayChecking: Boolean = false,
) {
    val employees: List<EmployeeAttendance>
        get() = attendanceImport?.employees.orEmpty()

    val selectedEmployee: EmployeeAttendance?
        get() = employees.firstOrNull { it.key == selectedEmployeeKey }

    val filteredEmployees: List<EmployeeAttendance>
        get() = if (searchQuery.isBlank()) employees else employees.filter { employee ->
            employee.name.contains(searchQuery, ignoreCase = true) ||
                employee.employeeId.contains(searchQuery, ignoreCase = true)
        }
}

class AttendanceController(
    private val database: LocalDatabase = LocalDatabase.openDefault(),
    private val reader: ExcelAttendanceReader = ExcelAttendanceReader(),
    private val reportGenerator: AttendanceReportGenerator = AttendanceReportGenerator(),
    private val imageDirectory: GeneratedImageDirectory = GeneratedImageDirectory(),
    private val wahaGateway: WahaGatewayClient = WahaGatewayClient(),
    private val wahaRuntime: LocalWahaRuntime = LocalWahaRuntime(),
) : Closeable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(
        AttendanceUiState(
            contacts = database.listContacts().associateBy(EmployeeContact::employeeId),
        ),
    )
    val state: StateFlow<AttendanceUiState> = _state.asStateFlow()

    fun importWorkbook(file: File) = runBusy("Reading ${file.name}…") {
        val result = reader.read(file)
        database.syncEmployees(result.employees)
        val contacts = database.listContacts().associateBy(EmployeeContact::employeeId)
        val deliveryImages = _state.value.deliveryDirectory?.let { imageDirectory.match(it, contacts.values) }.orEmpty()
        val selectedKey = result.employees.firstOrNull()?.key
        val preview = result.employees.firstOrNull()?.let(reportGenerator::render)
        update {
            copy(
                attendanceImport = result,
                contacts = contacts,
                deliveryImages = deliveryImages,
                selectedEmployeeKey = selectedKey,
                previewImage = preview,
                generatedReports = emptyMap(),
                sendResults = emptyList(),
                message = "Detected ${result.employees.size} employees and ${result.recordCount} attendance rows.",
            )
        }
    }

    fun setOutputDirectory(directory: File) {
        update { copy(outputDirectory = directory, message = "Reports will be saved in ${directory.absolutePath}.") }
    }

    fun setSearchQuery(query: String) {
        update { copy(searchQuery = query) }
    }

    fun selectEmployee(key: String) = runBusy("Preparing preview…") {
        val employee = _state.value.employees.firstOrNull { it.key == key } ?: return@runBusy
        val preview = reportGenerator.render(employee)
        update { copy(selectedEmployeeKey = key, previewImage = preview) }
    }

    fun saveContact(
        employeeId: String,
        employeeName: String,
        number: String,
        notes: String = "",
        enabled: Boolean = true,
    ) = runBusy("Saving contact…") {
        require(number.isBlank() || LocalDatabase.isValidInternationalPhone(number)) {
            "Enter the international number with country code, without a leading zero, or leave it blank."
        }
        database.upsertContact(
            EmployeeContact(
                employeeId = employeeId,
                employeeName = employeeName,
                whatsappNumber = LocalDatabase.normalizePhone(number),
                enabled = enabled,
                notes = notes,
            ),
        )
        val contacts = database.listContacts().associateBy(EmployeeContact::employeeId)
        val deliveryImages = _state.value.deliveryDirectory?.let { imageDirectory.match(it, contacts.values) }.orEmpty()
        update { copy(contacts = contacts, deliveryImages = deliveryImages, message = "WhatsApp number saved for $employeeName.") }
    }

    fun selectDeliveryDirectory(directory: File) = runBusy("Checking generated images…") {
        val images = imageDirectory.match(directory, _state.value.contacts.values)
        val numberedContacts = _state.value.contacts.values.count { contact ->
            contact.enabled && LocalDatabase.isValidInternationalPhone(contact.whatsappNumber)
        }
        val ready = images.keys.count { employeeId ->
            _state.value.contacts[employeeId]?.let { contact ->
                contact.enabled && LocalDatabase.isValidInternationalPhone(contact.whatsappNumber)
            } == true
        }
        update {
            copy(
                deliveryDirectory = directory,
                deliveryImages = images,
                sendResults = emptyList(),
                message = "Validated $ready of $numberedContacts employees with saved WhatsApp numbers.",
            )
        }
    }

    fun generateSelected() = runBusy("Generating report…") {
        val current = _state.value
        val employee = current.selectedEmployee ?: error("Select an employee first.")
        val directory = current.outputDirectory ?: error("Choose an output folder first.")
        val report = reportGenerator.generate(employee, directory)
        update {
            copy(
                generatedReports = generatedReports + (employee.key to report),
                message = "Saved ${report.file.name}.",
            )
        }
    }

    fun generateAll() = runBusy("Generating reports…") {
        val current = _state.value
        val directory = current.outputDirectory ?: error("Choose an output folder first.")
        require(current.employees.isNotEmpty()) { "Import a biometric workbook first." }
        val reports = current.generatedReports.toMutableMap()
        current.employees.forEachIndexed { index, employee ->
            update { copy(progressText = "Generating ${index + 1}/${current.employees.size}: ${employee.name}") }
            reports[employee.key] = reportGenerator.generate(employee, directory)
        }
        update {
            copy(
                generatedReports = reports,
                message = "Generated ${current.employees.size} employee reports.",
            )
        }
    }

    fun checkWhatsAppGateway() {
        if (_state.value.isGatewayChecking) return
        update { copy(isGatewayChecking = true, gatewayError = null) }
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { startRuntimeAndAwaitSession() } }
                .onSuccess { gateway ->
                    update {
                        copy(
                            gatewayStatus = gateway.status,
                            gatewayAccount = gateway.accountName ?: gateway.accountId,
                            gatewayError = null,
                        )
                    }
                }
                .onFailure { failure ->
                    update {
                        copy(
                            gatewayStatus = null,
                            gatewayAccount = null,
                            gatewayError = failure.message ?: "Could not reach the local WAHA gateway.",
                        )
                    }
                }
            update { copy(isGatewayChecking = false) }
        }
    }

    fun sendContact(employeeId: String, caption: String) {
        sendContacts(setOf(employeeId), caption)
    }

    fun sendContacts(
        employeeIds: Set<String>,
        caption: String,
    ) = runBusy("Preparing local WhatsApp delivery…") {
        val current = _state.value
        require(employeeIds.isNotEmpty()) { "Choose at least one employee to send." }
        val selectedContacts = employeeIds.map { employeeId ->
            current.contacts[employeeId] ?: error("Employee contact $employeeId was not found.")
        }.sortedBy { it.employeeName.lowercase() }
        val skippedResults = mutableListOf<SendResult>()
        val jobs = buildList {
            selectedContacts.forEach { contact ->
                val image = current.deliveryImages[contact.employeeId]
                when {
                    image == null -> skippedResults += SendResult(contact.employeeId, contact.employeeName, SendStatus.SKIPPED, "Matching image missing")
                    !contact.enabled -> skippedResults += SendResult(contact.employeeId, contact.employeeName, SendStatus.SKIPPED, "Contact disabled")
                    !LocalDatabase.isValidInternationalPhone(contact.whatsappNumber) ->
                        skippedResults += SendResult(contact.employeeId, contact.employeeName, SendStatus.SKIPPED, "Valid WhatsApp number missing")
                    else -> add(DeliveryJob(contact, image))
                }
            }
        }
        require(jobs.isNotEmpty()) { "None of the selected employees has both a valid number and matching image." }
        val gateway = startRuntimeAndAwaitSession()
        update {
            copy(
                gatewayStatus = gateway.status,
                gatewayAccount = gateway.accountName ?: gateway.accountId,
                gatewayError = null,
            )
        }
        require(gateway.status == "WORKING") {
            "The local WhatsApp gateway is ${gateway.status}. Reconnect it before sending."
        }

        val deliveryResults = mutableListOf<SendResult>()
        jobs.forEachIndexed { index, job ->
            update { copy(progressText = "Sending ${index + 1}/${jobs.size}: ${job.contact.employeeName}") }
            val result = runCatching {
                val receipt = wahaGateway.sendImage(
                    phoneNumber = job.contact.whatsappNumber,
                    imageFile = job.image,
                    caption = caption,
                )
                update { copy(progressText = "Confirming ${index + 1}/${jobs.size}: ${job.contact.employeeName}") }
                receipt to wahaGateway.awaitAcknowledgement(receipt.messageId)
            }.fold(
                onSuccess = { (receipt, acknowledgement) ->
                    val details = when {
                        acknowledgement != null -> "WhatsApp acknowledgement: ${acknowledgement.name}. Message ID: ${receipt.messageId}"
                        receipt.messageId != null -> "Accepted by WAHA; WhatsApp acknowledgement is still pending. Message ID: ${receipt.messageId}"
                        else -> "Accepted by WAHA; no message ID was returned."
                    }
                    database.recordSend(
                        job.contact.employeeId,
                        job.contact.employeeName,
                        LocalDatabase.normalizePhone(job.contact.whatsappNumber),
                        job.image.absolutePath,
                        SendStatus.SENT.name,
                        details,
                    )
                    SendResult(job.contact.employeeId, job.contact.employeeName, SendStatus.SENT, details)
                },
                onFailure = { failure ->
                    val details = failure.message ?: "WAHA image delivery failed."
                    database.recordSend(
                        job.contact.employeeId,
                        job.contact.employeeName,
                        LocalDatabase.normalizePhone(job.contact.whatsappNumber),
                        job.image.absolutePath,
                        SendStatus.FAILED.name,
                        details,
                    )
                    SendResult(job.contact.employeeId, job.contact.employeeName, SendStatus.FAILED, details)
                },
            )
            deliveryResults += result
            update { copy(sendResults = (deliveryResults + skippedResults).sortedBy { it.employeeName.lowercase() }) }
        }

        val results = (deliveryResults + skippedResults).sortedBy { it.employeeName.lowercase() }
        val sent = results.count { it.status == SendStatus.SENT }
        val failed = results.count { it.status == SendStatus.FAILED }
        val skippedCount = results.count { it.status == SendStatus.SKIPPED }
        update {
            copy(
                sendResults = results,
                message = if (failed == 0) {
                    "WhatsApp delivery finished: $sent sent, $skippedCount skipped."
                } else null,
                error = if (failed > 0) {
                    "WhatsApp delivery finished with $failed failed, $sent sent, and $skippedCount skipped. Check results before retrying."
                } else null,
            )
        }
    }

    fun clearMessage() {
        update { copy(message = null, error = null) }
    }

    private fun runBusy(progress: String, block: suspend () -> Unit) {
        if (_state.value.isBusy) return
        update { copy(isBusy = true, progressText = progress, error = null, message = null) }
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { block() } }
                .onFailure { failure -> update { copy(error = failure.message ?: "Unexpected error") } }
            update { copy(isBusy = false, progressText = "") }
        }
    }

    private fun update(transform: AttendanceUiState.() -> AttendanceUiState) {
        _state.value = _state.value.transform()
    }

    override fun close() {
        scope.cancel()
        runCatching { database.close() }
        runCatching { wahaRuntime.stopWhenUnused() }
    }

    private fun startRuntimeAndAwaitSession(): WahaGatewayStatus {
        wahaRuntime.ensureRunning()
        var latestFailure: Throwable? = null
        repeat(60) {
            val status = runCatching { wahaGateway.sessionStatus() }
                .onFailure { latestFailure = it }
                .getOrNull()
            if (status != null && status.status != "STARTING") return status
            Thread.sleep(1_000)
        }
        throw latestFailure ?: IllegalStateException("The local WhatsApp session did not become ready within 60 seconds.")
    }

    private data class DeliveryJob(
        val contact: EmployeeContact,
        val image: File,
    )
}
