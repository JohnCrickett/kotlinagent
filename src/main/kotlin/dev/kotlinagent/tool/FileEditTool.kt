package dev.kotlinagent.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class FileEditTool(private val workingDirectory: File = File(".")) : Tool {
    override val name = "file_edit"
    override val description = "Apply a string replacement in a file. Replaces old_string with new_string."

    override val parameters =
        ToolParameters(
            properties =
                mapOf(
                    "file_path" to ToolProperty(type = "string", description = "Path to the file to edit"),
                    "old_string" to ToolProperty(type = "string", description = "The text to find and replace"),
                    "new_string" to ToolProperty(type = "string", description = "The replacement text"),
                    "replace_all" to ToolProperty(type = "boolean", description = "Replace all occurrences (default false)"),
                ),
            required = listOf("file_path", "old_string", "new_string"),
        )

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val filePath = arguments["file_path"]!!.jsonPrimitive.content
        val oldString = arguments["old_string"]!!.jsonPrimitive.content
        val newString = arguments["new_string"]!!.jsonPrimitive.content
        val replaceAll = arguments["replace_all"]?.jsonPrimitive?.boolean ?: false

        if (oldString.isEmpty()) {
            return ToolResult(output = "Error: old_string must not be empty", isError = true)
        }

        val file = resolveFile(filePath)

        if (!file.exists()) {
            return ToolResult(output = "Error: File '$filePath' does not exist", isError = true)
        }

        val content = file.readText()
        val occurrences = countOccurrences(content, oldString)

        if (occurrences == 0) {
            return ToolResult(output = "Error: old_string not found in file", isError = true)
        }

        if (occurrences > 1 && !replaceAll) {
            return ToolResult(
                output = "Error: old_string has multiple matches ($occurrences). Use replace_all to replace all.",
                isError = true,
            )
        }

        val newContent =
            if (replaceAll) {
                content.replace(oldString, newString)
            } else {
                content.replaceFirst(oldString, newString)
            }

        file.writeText(newContent)
        return ToolResult(output = "Successfully edited $filePath")
    }

    private fun resolveFile(path: String): File {
        val file = File(path)
        return if (file.isAbsolute) file else File(workingDirectory, path)
    }

    private fun countOccurrences(
        text: String,
        search: String,
    ): Int {
        var count = 0
        var index = 0
        while (true) {
            index = text.indexOf(search, index)
            if (index < 0) break
            count++
            index += search.length
        }
        return count
    }
}
