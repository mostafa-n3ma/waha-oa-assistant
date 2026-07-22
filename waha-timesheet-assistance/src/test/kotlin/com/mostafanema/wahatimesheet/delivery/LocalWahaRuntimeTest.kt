package com.mostafanema.wahatimesheet.delivery

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalWahaRuntimeTest {
    @Test
    fun `starts stopped WAHA container when Docker is already running`() {
        val commands = mutableListOf<List<String>>()
        val runtime = runtime(commands) { command ->
            when {
                "info" in command -> success("27.5.1")
                "inspect" in command -> success("false")
                "start" in command -> success("waha-timesheet-gateway")
                else -> failure("Unexpected command")
            }
        }

        runtime.ensureRunning()

        assertTrue(commands.any { "start" in it && "waha-timesheet-gateway" in it })
        assertFalse(commands.any { it.containsAll(listOf("desktop", "start")) })
    }

    @Test
    fun `stops Docker Desktop after WAHA when no other containers are running`() {
        val commands = mutableListOf<List<String>>()
        val runtime = runtime(commands) { command ->
            when {
                "info" in command -> success("27.5.1")
                "inspect" in command -> success("true")
                command.containsAll(listOf("stop", "--time")) -> success("waha-timesheet-gateway")
                "ps" in command -> success("")
                command.containsAll(listOf("desktop", "stop")) -> success("")
                else -> failure("Unexpected command")
            }
        }

        runtime.stopWhenUnused()

        assertTrue(commands.any { it.containsAll(listOf("stop", "--time", "waha-timesheet-gateway")) })
        assertTrue(commands.any { it.containsAll(listOf("desktop", "stop")) })
    }

    @Test
    fun `leaves Docker Desktop running when another container exists`() {
        val commands = mutableListOf<List<String>>()
        val runtime = runtime(commands) { command ->
            when {
                "info" in command -> success("27.5.1")
                "inspect" in command -> success("true")
                command.containsAll(listOf("stop", "--time")) -> success("waha-timesheet-gateway")
                "ps" in command -> success("another-container")
                else -> failure("Unexpected command")
            }
        }

        runtime.stopWhenUnused()

        assertFalse(commands.any { it.containsAll(listOf("desktop", "stop")) })
    }

    private fun runtime(
        commands: MutableList<List<String>>,
        response: (List<String>) -> RuntimeCommandResult,
    ): LocalWahaRuntime {
        val docker = File(createTempDirectory("docker-runtime-test").toFile(), "docker").apply { writeText("test") }
        return LocalWahaRuntime(
            commandRunner = RuntimeCommandRunner { command, _ ->
                commands += command
                response(command)
            },
            dockerExecutable = docker,
            pause = {},
        )
    }

    private fun success(output: String) = RuntimeCommandResult(0, output)
    private fun failure(output: String) = RuntimeCommandResult(1, output)
}
