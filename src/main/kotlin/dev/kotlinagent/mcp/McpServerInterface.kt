package dev.kotlinagent.mcp

import kotlinx.serialization.json.JsonObject

/**
 * Interface for calling MCP tools on a server.
 * Allows McpTool to be tested without real process management.
 */
interface McpServerInterface {
    suspend fun callTool(
        name: String,
        arguments: JsonObject,
    ): JsonObject
}
