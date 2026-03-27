package dev.kotlinagent.tool

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.TimeUnit

class BashTool(initialWorkingDirectory: File = File(".")) : Tool {
    override val name = "bash"
    override val description = "Execute a bash command and return its output, stderr, and exit code."

    override val parameters =
        ToolParameters(
            properties =
                mapOf(
                    "command" to ToolProperty(type = "string", description = "The bash command to execute"),
                    "timeout" to
                        ToolProperty(
                            type = "integer",
                            description = "Timeout in seconds (default: 120)",
                        ),
                ),
            required = listOf("command"),
        )

    private var workingDirectory: File = initialWorkingDirectory.canonicalFile

    override suspend fun execute(arguments: JsonObject): ToolResult =
        withContext(Dispatchers.IO) {
            val command = arguments["command"]!!.jsonPrimitive.content
            val timeoutSeconds = arguments["timeout"]?.jsonPrimitive?.int ?: DEFAULT_TIMEOUT_SECONDS

            if (command.isBlank()) {
                return@withContext ToolResult(output = "Error: command must not be empty", isError = true)
            }

            try {
                val processBuilder =
                    ProcessBuilder("bash", "-c", buildCommandWithCdTracking(command))
                        .directory(workingDirectory)
                        .redirectErrorStream(false)

                val process = processBuilder.start()

                val finished = process.waitFor(timeoutSeconds.toLong(), TimeUnit.SECONDS)

                if (!finished) {
                    process.destroyForcibly()
                    process.waitFor(5, TimeUnit.SECONDS)
                    return@withContext ToolResult(
                        output = "Error: command timed out after $timeoutSeconds seconds",
                        isError = true,
                    )
                }

                val stdout = process.inputStream.bufferedReader().readText()
                val stderr = process.errorStream.bufferedReader().readText()
                val exitCode = process.exitValue()

                // Update working directory from the marker output
                updateWorkingDirectory(stdout)

                val cleanedStdout = removeDirectoryMarker(stdout)
                val output = formatOutput(cleanedStdout, stderr, exitCode)

                ToolResult(output = output)
            } catch (e: Exception) {
                ToolResult(output = "Error executing command: ${e.message}", isError = true)
            }
        }

    private fun buildCommandWithCdTracking(command: String): String =
        "$command; __bash_tool_rc__=\$?; echo \"$DIRECTORY_MARKER\$(pwd)\"; exit \$__bash_tool_rc__"

    private fun updateWorkingDirectory(stdout: String) {
        val markerIndex = stdout.lastIndexOf(DIRECTORY_MARKER)
        if (markerIndex >= 0) {
            val dirPath = stdout.substring(markerIndex + DIRECTORY_MARKER.length).trim()
            if (dirPath.isNotEmpty()) {
                val newDir = File(dirPath)
                if (newDir.isDirectory) {
                    workingDirectory = newDir
                }
            }
        }
    }

    private fun removeDirectoryMarker(stdout: String): String {
        val markerIndex = stdout.lastIndexOf(DIRECTORY_MARKER)
        return if (markerIndex >= 0) {
            stdout.substring(0, markerIndex).trimEnd('\n')
        } else {
            stdout
        }
    }

    private fun formatOutput(
        stdout: String,
        stderr: String,
        exitCode: Int,
    ): String {
        val parts = mutableListOf<String>()
        if (stdout.isNotEmpty()) {
            parts.add("stdout:\n$stdout")
        }
        if (stderr.isNotEmpty()) {
            parts.add("stderr:\n$stderr")
        }
        parts.add("exit_code: $exitCode")
        return parts.joinToString("\n")
    }

    companion object {
        private const val DEFAULT_TIMEOUT_SECONDS = 120
        private const val DIRECTORY_MARKER = "__BASH_TOOL_CWD__:"
    }
}
