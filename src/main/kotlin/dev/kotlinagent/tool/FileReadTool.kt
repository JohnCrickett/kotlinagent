package dev.kotlinagent.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class FileReadTool(private val workingDirectory: File = File(".")) : Tool {
    override val name = "file_read"
    override val description = "Read the contents of a file. Returns contents with line numbers."

    override val parameters =
        ToolParameters(
            properties =
                mapOf(
                    "file_path" to ToolProperty(type = "string", description = "Path to the file to read"),
                    "start_line" to ToolProperty(type = "integer", description = "Starting line number (1-based, inclusive)"),
                    "end_line" to ToolProperty(type = "integer", description = "Ending line number (1-based, inclusive)"),
                ),
            required = listOf("file_path"),
        )

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val filePath = arguments["file_path"]!!.jsonPrimitive.content
        val file = resolveFile(filePath)

        if (!file.exists()) {
            return ToolResult(output = "Error: File '$filePath' does not exist", isError = true)
        }

        val lines = file.readLines()
        val startLine = arguments["start_line"]?.jsonPrimitive?.int ?: 1
        val endLine = arguments["end_line"]?.jsonPrimitive?.int ?: lines.size

        val numberedLines =
            lines
                .mapIndexed { index, line -> "${index + 1}\t$line" }
                .slice((startLine - 1).coerceAtLeast(0) until endLine.coerceAtMost(lines.size))

        return ToolResult(output = numberedLines.joinToString("\n"))
    }

    private fun resolveFile(path: String): File {
        val file = File(path)
        return if (file.isAbsolute) file else File(workingDirectory, path)
    }
}
