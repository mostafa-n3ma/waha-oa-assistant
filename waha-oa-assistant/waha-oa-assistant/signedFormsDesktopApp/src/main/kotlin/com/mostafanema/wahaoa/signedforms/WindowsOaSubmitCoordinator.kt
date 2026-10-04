package com.mostafanema.wahaoa.signedforms

import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.model.OaApplication
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.usecase.RestoreSharedOaSessionUseCase
import java.io.File
import java.nio.file.Files
import javax.swing.JOptionPane
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.context.GlobalContext

class WindowsOaSubmitCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow<String?>(null)
    val status = _status.asStateFlow()
    private val submitMutex = Mutex()

    fun submit(application: OaApplication) {
        scope.launch {
            try {
                if (runSubmission(application, requireConfirmation = true)) {
                    message("OA confirmed submission of application ${application.runId}. Refresh the dashboard.")
                }
            } catch (error: Throwable) {
                message(error.message ?: "OA submission failed.", error = true)
            }
        }
    }

    suspend fun submitClaimed(application: OaApplication) {
        check(runSubmission(application, requireConfirmation = false))
    }

    private suspend fun runSubmission(application: OaApplication, requireConfirmation: Boolean) =
        submitMutex.withLock {
            _status.value = "Preparing OA application ${application.runId}…"
            try {
                require(application.bucket == ApplicationBucket.TODO) {
                    "Only applications in the OA TODO list can be submitted."
                }
                val source = application.sourceAccountUsername
                val koin = GlobalContext.get()
                val local = koin.get<CookieSessionDataSource>()
                val current = local.getSession()
                if (current == null || !koin.get<AuthRepository>().isSessionValid()) {
                    val username = source ?: current?.username
                    require(!username.isNullOrBlank() && koin.get<RestoreSharedOaSessionUseCase>()(username)) {
                        "The OA session expired. Connect session sync or sign in again."
                    }
                }
                val session = local.getSession() ?: error("Sign in before submitting an application.")
                require(!source.isNullOrBlank() && source.equals(session.username, ignoreCase = true)) {
                    "Application ${application.runId} belongs to $source. Sign in with that account first."
                }
                val confirmed = !requireConfirmation || withContext(Dispatchers.Main) {
                    JOptionPane.showConfirmDialog(
                        null,
                        "Submit ${application.workName.ifBlank { "OA application" }}\n" +
                            "ID ${application.runId} as ${session.username}?\n\n" +
                            "This applies the account's ActiveX signature and advances the OA workflow. " +
                            "It cannot be undone here.",
                        "Confirm OA submission",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE,
                    ) == JOptionPane.YES_OPTION
                }
                if (!confirmed) return@withLock false

                val cookieFile = Files.createTempFile("waha-submit-cookies-", ".json").toFile()
                try {
                    cookieFile.writeText(session.cookies.toJsonObject())
                    _status.value = "Opening Edge IE Mode for application ${application.runId}…"
                    val process = ProcessBuilder(
                        findFile("WahaOaSubmitAgent.exe").absolutePath,
                        "--driver", findFile("IEDriverServer.exe").absolutePath,
                        "--cookie-file", cookieFile.absolutePath,
                        "--run-id", application.runId,
                        "--process-key-id", application.processKeyId,
                        "--flow-id", application.flowId,
                        "--process-id", application.processId,
                        "--flow-process", application.flowProcess,
                        "--confirmed-run-id", application.runId,
                    ).redirectErrorStream(true).start()
                    val output = ArrayDeque<String>()
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            if (output.size >= 30) output.removeFirst()
                            output.addLast(line)
                            if (line.isNotBlank()) _status.value = line
                        }
                    }
                    check(process.waitFor() == 0) {
                        output.lastOrNull { it.isNotBlank() } ?: "OA submission failed."
                    }
                } finally {
                    cookieFile.delete()
                }
                true
            } finally {
                _status.value = null
            }
        }

    private fun findFile(name: String): File {
        val roots = buildList {
            System.getProperty("compose.application.resources.dir")
                ?.takeIf(String::isNotBlank)?.let { add(File(it)) }
            add(File(System.getProperty("user.dir")))
        }
        roots.forEach { root ->
            sequenceOf(File(root, "capture-engine/$name"), File(root, name))
                .firstOrNull(File::isFile)?.let { return it }
        }
        error("Windows submit component $name was not found.")
    }

    private fun Map<String, String>.toJsonObject() = entries.joinToString(prefix = "{", postfix = "}") {
        "\"${it.key.jsonEscape()}\":\"${it.value.jsonEscape()}\""
    }

    private fun String.jsonEscape() = replace("\\", "\\\\").replace("\"", "\\\"")

    private fun message(text: String, error: Boolean = false) {
        scope.launch(Dispatchers.Main) {
            JOptionPane.showMessageDialog(
                null,
                text,
                "Waha Signed Forms",
                if (error) JOptionPane.ERROR_MESSAGE else JOptionPane.INFORMATION_MESSAGE,
            )
        }
    }
}
