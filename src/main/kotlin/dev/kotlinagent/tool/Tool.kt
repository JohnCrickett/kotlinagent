package dev.kotlinagent.tool

import kotlinx.serialization.json.JsonObject

interface Tool {
    val name: String
    val description: String
    val parameters: ToolParameters

    suspend fun execute(arguments: JsonObject): ToolResult
}

data class ToolParameters(
    val properties: Map<String, ToolProperty>,
    val required: List<String> = emptyList(),
)

data class ToolProperty(
    val type: String,
    val description: String,
    val enum: List<String>? = null,
)

data class ToolResult(
    val output: String,
    val isError: Boolean = false,
)
