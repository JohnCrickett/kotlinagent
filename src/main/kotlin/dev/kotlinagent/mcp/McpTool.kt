package dev.kotlinagent.mcp

import dev.kotlinagent.tool.Tool
import dev.kotlinagent.tool.ToolParameters
import dev.kotlinagent.tool.ToolProperty
import dev.kotlinagent.tool.ToolResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Wraps an MCP tool as a Tool implementation for the ToolRegistry.
 * Tool name is namespaced as mcp__{serverName}__{toolName}.
 */
class McpTool(
    private val toolInfo: McpToolInfo,
    private val server: McpServerInterface,
    private val serverName: String,
) : Tool {
    override val name: String = "mcp__${serverName}__${toolInfo.name}"
    override val description: String = toolInfo.description
    override val parameters: ToolParameters = parseInputSchema(toolInfo.inputSchema)

    override suspend fun execute(arguments: JsonObject): ToolResult {
        return try {
            val result = server.callTool(toolInfo.name, arguments)
            val isError = result["isError"]?.jsonPrimitive?.boolean == true
            val content = result["content"]?.jsonArray
            val text =
                content?.joinToString("\n") { element ->
                    element.jsonObject["text"]?.jsonPrimitive?.content ?: ""
                } ?: result.toString()

            ToolResult(output = text, isError = isError)
        } catch (e: McpException) {
            ToolResult(output = "MCP error: ${e.message}", isError = true)
        }
    }

    private fun parseInputSchema(schema: JsonObject): ToolParameters {
        val properties = mutableMapOf<String, ToolProperty>()
        val required = mutableListOf<String>()

        schema["properties"]?.jsonObject?.forEach { (propName, propValue) ->
            val propObj = propValue.jsonObject
            properties[propName] =
                ToolProperty(
                    type = propObj["type"]?.jsonPrimitive?.content ?: "string",
                    description = propObj["description"]?.jsonPrimitive?.content ?: "",
                )
        }

        schema["required"]?.jsonArray?.forEach { element ->
            required.add(element.jsonPrimitive.content)
        }

        return ToolParameters(properties = properties, required = required)
    }
}
