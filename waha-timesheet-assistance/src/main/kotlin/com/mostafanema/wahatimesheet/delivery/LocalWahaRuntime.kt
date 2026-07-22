package com.mostafanema.wahatimesheet.delivery

import java.io.File
import java.util.concurrent.TimeUnit

data class RuntimeCommandResult(
    val exitCode: Int,
    val output: String,
)

fun interface RuntimeCommandRunner {
    fun run(command: List<String>, timeoutSeconds: Long): RuntimeCommandResult
}

class ProcessRuntimeCommandRunner : RuntimeCommandRunner {
    override fun run(command: List<String>, timeoutSeconds: Long): RuntimeCommandResult {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            error("Timed out while managing the local WAHA runtime.")
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        return RuntimeCommandResult(process.exitValue(), output)
    }
}

class LocalWahaRuntime(
    private val commandRunner: RuntimeCommandRunner = ProcessRuntimeCommandRunner(),
    private val dockerExecutable: File = File("/Applications/Docker.app/Contents/Resources/bin/docker"),
    private val containerName: String = "waha-timesheet-gateway",
    private val pause: (Long) -> Unit = Thread::sleep,
) {
    fun ensureRunning() {
        require(dockerExecutable.isFile) { "Docker Desktop is not installed in /Applications." }
        if (!isDockerEngineRunning()) {
            val start = docker("desktop", "start", timeoutSeconds = 120)
            require(start.exitCode == 0) {
                "Docker Desktop could not start${start.output.asDetails()}."
            }
            waitForDockerEngine()
        }

        val inspection = docker("container", "inspect", "--format", "{{.State.Running}}", containerName)
        require(inspection.exitCode == 0) {
            "The local WAHA container is not installed. Run the WAHA setup before sending."
        }
        if (inspection.output.trim() != "true") {
            val start = docker("start", containerName, timeoutSeconds = 60)
            require(start.exitCode == 0) {
                "The local WAHA container could not start${start.output.asDetails()}."
            }
        }
    }

    fun stopWhenUnused() {
        if (!dockerExecutable.isFile || !isDockerEngineRunning()) return

        val inspection = docker("container", "inspect", "--format", "{{.State.Running}}", containerName)
        if (inspection.exitCode == 0 && inspection.output.trim() == "true") {
            docker("stop", "--time", "10", containerName, timeoutSeconds = 30)
        }

        val otherContainers = docker("ps", "--format", "{{.Names}}")
        if (otherContainers.exitCode == 0 && otherContainers.output.lineSequence().none { it.isNotBlank() }) {
            docker("desktop", "stop", timeoutSeconds = 120)
        }
    }

    private fun waitForDockerEngine() {
        repeat(90) {
            if (isDockerEngineRunning()) return
            pause(1_000)
        }
        error("Docker Desktop did not become ready within 90 seconds.")
    }

    private fun isDockerEngineRunning(): Boolean =
        docker("info", "--format", "{{.ServerVersion}}", timeoutSeconds = 10).exitCode == 0

    private fun docker(vararg arguments: String, timeoutSeconds: Long = 20): RuntimeCommandResult =
        commandRunner.run(listOf(dockerExecutable.absolutePath) + arguments, timeoutSeconds)

    private fun String.asDetails(): String = if (isBlank()) "" else ": ${replace(Regex("\\s+"), " ").take(500)}"
}
