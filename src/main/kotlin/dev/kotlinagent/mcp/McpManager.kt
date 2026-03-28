package dev.kotlinagent.mcp

import dev.kotlinagent.config.McpServerConfig
import dev.kotlinagent.tool.ToolRegistry
import kotlinx.serialization.json.Json

/**
 * Manages the lifecycle of MCP servers: starting, tool discovery, registration, and shutdown.
 */
class McpManager(
    private val configs: List<McpServerConfig>,
    private val json: Json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        },
) {
    private val servers = mutableListOf<McpServer>()

    suspend fun startAll() {
        for (config in configs) {
            try {
                val server = McpServer(config, json)
                server.launch()
                servers.add(server)
            } catch (e: McpException) {
                System.err.println("Warning: Failed to start MCP server '${config.name}': ${e.message}")
            }
        }
    }

    suspend fun registerTools(registry: ToolRegistry) {
        for (server in servers) {
            try {
                val tools = server.discoverTools()
                for (toolInfo in tools) {
                    val mcpTool = McpTool(toolInfo, server, server.name)
                    registry.register(mcpTool)
                }
            } catch (e: McpException) {
                System.err.println("Warning: Failed to discover tools from MCP server '${server.name}': ${e.message}")
            }
        }
    }

    suspend fun shutdownAll() {
        for (server in servers) {
            try {
                server.shutdown()
            } catch (e: Exception) {
                System.err.println("Warning: Error shutting down MCP server '${server.name}': ${e.message}")
            }
        }
        servers.clear()
    }
}
