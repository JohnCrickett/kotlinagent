package dev.kotlinagent.mcp

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class McpToolTest {
    @Test
    fun `mcp tool has correct name and description`() {
        val mcpToolInfo =
            McpToolInfo(
                name = "read_file",
                description = "Read a file from disk",
                inputSchema =
                    buildJsonObject {
                        put("type", "object")
                        put(
                            "properties",
                            buildJsonObject {
                                put(
                                    "path",
                                    buildJsonObject {
                                        put("type", "string")
                                        put("description", "File path")
                                    },
                                )
                            },
                        )
                    },
            )
        val server = FakeMcpServer()
        val tool = McpTool(mcpToolInfo, server, "test-server")

        assertEquals("mcp__test-server__read_file", tool.name)
        assertEquals("Read a file from disk", tool.description)
    }

    @Test
    fun `mcp tool converts input schema to parameters`() {
        val mcpToolInfo =
            McpToolInfo(
                name = "search",
                description = "Search for text",
                inputSchema =
                    buildJsonObject {
                        put("type", "object")
                        put(
                            "properties",
                            buildJsonObject {
                                put(
                                    "query",
                                    buildJsonObject {
                                        put("type", "string")
                                        put("description", "Search query")
                                    },
                                )
                                put(
                                    "limit",
                                    buildJsonObject {
                                        put("type", "integer")
                                        put("description", "Max results")
                                    },
                                )
                            },
                        )
                        put(
                            "required",
                            kotlinx.serialization.json.JsonArray(
                                listOf(JsonPrimitive("query")),
                            ),
                        )
                    },
            )
        val tool = McpTool(mcpToolInfo, FakeMcpServer(), "srv")

        assertEquals(2, tool.parameters.properties.size)
        assertEquals("string", tool.parameters.properties["query"]?.type)
        assertEquals("Search query", tool.parameters.properties["query"]?.description)
        assertEquals("integer", tool.parameters.properties["limit"]?.type)
        assertEquals(listOf("query"), tool.parameters.required)
    }

    @Test
    fun `mcp tool execute calls server and returns result`() =
        runTest {
            val server = FakeMcpServer()
            server.callToolResult =
                buildJsonObject {
                    put(
                        "content",
                        kotlinx.serialization.json.JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("type", "text")
                                    put("text", "file contents here")
                                },
                            ),
                        ),
                    )
                }
            val mcpToolInfo =
                McpToolInfo(
                    name = "read",
                    description = "Read",
                    inputSchema = buildJsonObject { put("type", "object") },
                )
            val tool = McpTool(mcpToolInfo, server, "srv")
            val result = tool.execute(buildJsonObject { put("path", "test.txt") })

            assertEquals("file contents here", result.output)
            assertFalse(result.isError)
            assertEquals("read", server.lastCalledTool)
        }

    @Test
    fun `mcp tool returns error when server call fails`() =
        runTest {
            val server = FakeMcpServer()
            server.shouldThrow = true
            val mcpToolInfo =
                McpToolInfo(
                    name = "broken",
                    description = "Broken tool",
                    inputSchema = buildJsonObject { put("type", "object") },
                )
            val tool = McpTool(mcpToolInfo, server, "srv")
            val result = tool.execute(JsonObject(emptyMap()))

            assertTrue(result.isError)
            assertTrue(result.output.contains("MCP"))
        }

    @Test
    fun `mcp tool handles isError in response content`() =
        runTest {
            val server = FakeMcpServer()
            server.callToolResult =
                buildJsonObject {
                    put("isError", JsonPrimitive(true))
                    put(
                        "content",
                        kotlinx.serialization.json.JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("type", "text")
                                    put("text", "something went wrong")
                                },
                            ),
                        ),
                    )
                }
            val mcpToolInfo =
                McpToolInfo(
                    name = "failing",
                    description = "Fails",
                    inputSchema = buildJsonObject { put("type", "object") },
                )
            val tool = McpTool(mcpToolInfo, server, "srv")
            val result = tool.execute(JsonObject(emptyMap()))

            assertTrue(result.isError)
            assertEquals("something went wrong", result.output)
        }
}

/**
 * Fake MCP server for unit testing McpTool without process management.
 */
class FakeMcpServer : McpServerInterface {
    var callToolResult: JsonObject =
        buildJsonObject {
            put(
                "content",
                kotlinx.serialization.json.JsonArray(
                    listOf(
                        buildJsonObject {
                            put("type", "text")
                            put("text", "default result")
                        },
                    ),
                ),
            )
        }
    var shouldThrow = false
    var lastCalledTool: String? = null

    override suspend fun callTool(
        name: String,
        arguments: JsonObject,
    ): JsonObject {
        if (shouldThrow) throw McpException("Server crashed")
        lastCalledTool = name
        return callToolResult
    }
}
