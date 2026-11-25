package com.mostafanema.wahaoa.signedforms

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.model.CookieSession
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.usecase.RestoreSharedOaSessionUseCase
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.context.GlobalContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.swing.JFileChooser
import javax.swing.JOptionPane

data class CaptureProgress(val message: String, val fraction: Float? = null)

class WindowsSignedCaptureCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<CaptureProgress?>(null)
    val state = _state.asStateFlow()
    private var pendingCaptureFolder: File? = null

    fun capture(application: OaApplication) {
        if (application.flowId == "165") {
            message("Urgent-work confirmation and annex export will be added later.")
            return
        }
        scope.launch {
            _state.value = CaptureProgress("Opening Edge for ${application.employeeName ?: application.runId}…")
            try {
                val session = requireSession(application)
                val temporaryPdf = Files.createTempFile("waha-${application.runId}-", ".pdf").toFile()
                runEngine(application, session.cookies, temporaryPdf) { stage, fraction ->
                    _state.value = CaptureProgress(stage, fraction)
                }
                val destination = withContext(Dispatchers.Main) {
                    JFileChooser().apply {
                        dialogTitle = "Save signed OA form"
                        selectedFile = File(safeName(application) + ".pdf")
                    }.let { chooser ->
                        if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                            chooser.selectedFile.ensurePdfExtension()
                        } else null
                    }
                }
                if (destination != null) {
                    Files.move(temporaryPdf.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    message("Signed PDF saved:\n${destination.absolutePath}")
                } else temporaryPdf.delete()
            } catch (error: Throwable) {
                message(error.message ?: "Capture failed.", error = true)
            } finally {
                _state.value = null
            }
        }
    }

    fun captureAll(applications: List<OaApplication>) {
        val capturable = applications.filter { it.flowId != "165" }
        if (capturable.isEmpty()) {
            message("There are no leave, overtime, or swap forms to capture.")
            return
        }
        val folder = pendingCaptureFolder ?: JFileChooser().apply {
            dialogTitle = "Choose signed PDF export folder"
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        }.let { if (it.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) it.selectedFile else null } ?: return
        pendingCaptureFolder = folder

        scope.launch {
            try {
                val session = requireActiveSession(null)
                val activeUsername = session.username?.takeIf(String::isNotBlank)
                    ?: error("The signed-in account could not be identified. Sign in again.")
                val currentAccountForms = capturable.filter { application ->
                    application.sourceAccountUsername.isNullOrBlank() ||
                        application.sourceAccountUsername.equals(activeUsername, ignoreCase = true)
                }
                val remainingAccounts = capturable
                    .mapNotNull { it.sourceAccountUsername?.takeIf(String::isNotBlank) }
                    .filterNot { it.equals(activeUsername, ignoreCase = true) }
                    .distinctBy { it.lowercase() }
                if (currentAccountForms.isEmpty()) {
                    error(
                        "No forms belong to $activeUsername. Sign out and log in as " +
                            "${remainingAccounts.firstOrNull() ?: "the form creator"}.",
                    )
                }
                folder.mkdirs()
                currentAccountForms.forEachIndexed { index, application ->
                    val itemNumber = index + 1
                    val output = File(folder, safeName(application) + ".pdf")
                    if (!output.exists()) {
                        val activeSession = requireActiveSession(activeUsername)
                        runEngine(application, activeSession.cookies, output) { stage, itemFraction ->
                            val overall = (index + (itemFraction ?: 0f)) / currentAccountForms.size.toFloat()
                            _state.value = CaptureProgress(
                                "$activeUsername: $itemNumber/${currentAccountForms.size} • $stage",
                                overall,
                            )
                        }
                    } else {
                        _state.value = CaptureProgress(
                            "$activeUsername: $itemNumber/${currentAccountForms.size} • Existing PDF skipped",
                            itemNumber / currentAccountForms.size.toFloat(),
                        )
                    }
                    if (index % 5 == 4) Thread.sleep(1_000)
                }
                val nextAccount = remainingAccounts.firstOrNull()
                if (nextAccount == null) {
                    pendingCaptureFolder = null
                    message("Capture all completed. Existing PDFs were skipped.\n${folder.absolutePath}")
                } else {
                    message(
                        "Capture for $activeUsername is complete.\n\n" +
                            "Sign out, log in as $nextAccount, then click Capture All again. " +
                            "The same folder will be reused and existing PDFs will be skipped.\n\n" +
                            folder.absolutePath,
                    )
                }
            } catch (error: Throwable) {
                message(error.message ?: "Capture all stopped.", error = true)
            } finally {
                _state.value = null
            }
        }
    }

    private suspend fun requireSession(application: OaApplication) =
        requireActiveSession(application.sourceAccountUsername).also { session ->
            val source = application.sourceAccountUsername
            require(source.isNullOrBlank() || source.equals(session.username, ignoreCase = true)) {
                "This form belongs to $source. Sign in with that account before capturing it."
            }
        }

    private suspend fun requireActiveSession(source: String?): CookieSession {
        val koin = GlobalContext.get()
        val local = koin.get<CookieSessionDataSource>()
        val current = local.getSession()
        if (current == null || !koin.get<AuthRepository>().isSessionValid()) {
            val username = source ?: current?.username
            require(!username.isNullOrBlank() && koin.get<RestoreSharedOaSessionUseCase>()(username)) {
                "The OA session expired. Connect session sync or sign in again."
            }
        }
        val session = local.getSession() ?: error("Sign in before capturing a form.")
        // Validation can rotate cookies. Export the live jar, not the login-time snapshot.
        val cookies = koin.get<CookiesStorage>().get(Url("https://oa.petroalwaha.com/general/approve_center/list/print.php"))
            .associate { it.name to it.value }
        require(cookies.isNotEmpty()) { "The OA session has no cookies. Sign in again." }
        return CookieSession(cookies = cookies, username = session.username)
    }

    private fun runEngine(
        application: OaApplication,
        cookies: Map<String, String>,
        output: File,
        onProgress: (String, Float?) -> Unit,
    ) {
        val engine = findEngine()
        val driver = findDriver()
        val cookieFile = Files.createTempFile("waha-cookies-", ".json").toFile()
        try {
            cookieFile.writeText(cookies.toJsonObject())
            onProgress("Starting Edge IE Mode…", 0.1f)
            val process = ProcessBuilder(
                engine.absolutePath,
                "--driver", driver.absolutePath,
                "--cookie-file", cookieFile.absolutePath,
                "--url", application.readOnlyUrl(),
                "--output-file", output.absolutePath,
                "--auto",
            ).redirectErrorStream(true).start()
            val log = ArrayDeque<String>()
            process.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (log.size >= 30) log.removeFirst()
                    log.addLast(line)
                    when {
                        line.startsWith("Complete OA login", ignoreCase = true) ->
                            onProgress("Session rejected by Edge. Complete OA login and CAPTCHA in the Edge window; capture will resume automatically.", 0.2f)
                        line.startsWith("Swap form settled", ignoreCase = true) ->
                            onProgress("Swap form loaded; preparing capture…", 0.68f)
                        line.contains("Waiting for DWebSignSeal", ignoreCase = true) ->
                            onProgress("Waiting for ActiveX signatures…", 0.45f)
                        line.contains("ActiveX object", ignoreCase = true) ->
                            onProgress("Signatures rendered; preparing capture…", 0.68f)
                        line.contains("Bring the OA Edge", ignoreCase = true) ->
                            onProgress("Capturing and stitching the complete form…", 0.78f)
                        line.startsWith("Saved:", ignoreCase = true) ->
                            onProgress("Creating signed PDF…", 0.95f)
                    }
                }
            }
            check(process.waitFor() == 0 && output.isFile) {
                log.lastOrNull { it.isNotBlank() } ?: "The Windows capture engine failed."
            }
            onProgress("Capture complete", 1f)
        } finally {
            cookieFile.delete()
        }
    }

    private fun findEngine(): File = findFile(
        "WAHA_CAPTURE_AGENT",
        "tools/windows-signed-capture-agent/publish/win-x86/WindowsSignedCaptureAgent.exe",
        "capture-engine/WindowsSignedCaptureAgent.exe",
    )

    private fun findDriver(): File = findFile(
        "WAHA_IE_DRIVER",
        "tools/windows-signed-capture-agent/bin/Release/net8.0-windows/win-x86/IEDriverServer.exe",
        "capture-engine/IEDriverServer.exe",
    )

    private fun findFile(environmentName: String, vararg relativePaths: String): File {
        System.getenv(environmentName)?.let(::File)?.takeIf(File::isFile)?.let { return it }
        val searchRoots = buildList {
            System.getProperty("compose.application.resources.dir")
                ?.takeIf(String::isNotBlank)
                ?.let { add(File(it).absoluteFile) }
            add(File(System.getProperty("user.dir")).absoluteFile)
        }
        for (root in searchRoots) {
            var directory: File? = root
            while (directory != null) {
                relativePaths.map { File(directory, it) }.firstOrNull(File::isFile)?.let { return it }
                directory = directory.parentFile
            }
        }
        error("Windows capture component not found. Build WindowsSignedCaptureAgent first.")
    }

    private fun OaApplication.readOnlyUrl() =
        "https://oa.petroalwaha.com/general/approve_center/list/print.php" +
            "?RUN_ID=$runId&FLOW_ID=$flowId&FLOW_VIEW=1,2,4,3,9,10&READ_CONTENT=" +
            "&PRCS_ID=$processId&FLOW_PRCS=$flowProcess&PRCS_KEY_ID=$processKeyId" +
            "&archive_time=&CHILD_RUN=0&is_doc_attachment=0"

    private fun safeName(application: OaApplication): String {
        val employee = application.employeeName?.takeIf(String::isNotBlank) ?: "employee"
        val type = when (application.flowId) {
            "114" -> "Annual_Leave"
            "127" -> "Overtime"
            "178" -> "Work_Rest_Swap"
            else -> "OA_Form"
        }
        val start = application.activityPeriods.minOfOrNull { it.start }
        val end = application.activityPeriods.maxOfOrNull { it.endInclusive }
        val dates = when {
            application.flowId == "178" && application.swapDetails != null -> {
                val details = requireNotNull(application.swapDetails)
                "Work_${details.workStart?.fileLabel() ?: "Unknown"}-${details.workEnd?.fileLabel() ?: "Unknown"}" +
                    "_Rest_${details.restStart?.fileLabel() ?: "Unknown"}-${details.restEnd?.fileLabel() ?: "Unknown"}"
            }
            start == null -> "Unknown_Date"
            end == null || end == start -> start.fileLabel()
            else -> "${start.fileLabel()}-${end.fileLabel()}"
        }
        return "$employee $dates $type ${application.runId}"
            .map { if (it in "\\/:*?\"<>|") '_' else it }
            .joinToString("")
    }

    private fun kotlinx.datetime.LocalDate.fileLabel(): String = "$day.${month.ordinal + 1}.$year"

    private fun Map<String, String>.toJsonObject() = entries.joinToString(prefix = "{", postfix = "}") {
        "\"${it.key.jsonEscape()}\":\"${it.value.jsonEscape()}\""
    }
    private fun String.jsonEscape() = replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n")
    private fun File.ensurePdfExtension() = if (name.endsWith(".pdf", true)) this else File(parentFile, "$name.pdf")
    private fun message(text: String, error: Boolean = false) {
        scope.launch(Dispatchers.Main) { JOptionPane.showMessageDialog(null, text, "Waha Signed Forms", if (error) JOptionPane.ERROR_MESSAGE else JOptionPane.INFORMATION_MESSAGE) }
    }
}
