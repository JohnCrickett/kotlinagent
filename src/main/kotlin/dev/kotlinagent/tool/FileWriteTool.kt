package dev.kotlinagent.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class FileWriteTool(private val workingDirectory: File = File(".")) : Tool {
    override val name = "file_write"
    override val description = "Write content to a file. Creates the file if it does not exist, overwrites if it does."

    override val parameters =
        ToolParameters(
            properties =
                mapOf(
                    "file_path" to ToolProperty(type = "string", description = "Path to the file to write"),
                    "content" to ToolProperty(type = "string", description = "The content to write to the file"),
                ),
            required = listOf("file_path", "content"),
        )

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val filePath = arguments["file_path"]!!.jsonPrimitive.content
        val content = arguments["content"]!!.jsonPrimitive.content

        val file = resolveFile(filePath)

        return try {
            file.parentFile?.mkdirs()
            file.writeText(content)
            ToolResult(output = "Successfully wrote to $filePath")
        } catch (e: Exception) {
            ToolResult(output = "Error writing file '$filePath': ${e.message}", isError = true)
        }
    }

    private fun resolveFile(path: String): File {
        val file = File(path)
        return if (file.isAbsolute) file else File(workingDirectory, path)
    }
}
