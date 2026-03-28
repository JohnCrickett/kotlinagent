package dev.kotlinagent.mcp

import dev.kotlinagent.config.McpServerConfig
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class McpServerTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `launch starts process and initializes`() =
        runTest {
            // Use a simple echo script as MCP server mock
            val config =
                McpServerConfig(
                    name = "echo-server",
                    command = "bash",
                    args = listOf("-c", createEchoMcpScript()),
                )
            val server = McpServer(config, json)
            try {
                server.launch()
                assertTrue(server.isRunning())
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `discover tools returns tool list`() =
        runTest {
            val config =
                McpServerConfig(
                    name = "tool-server",
                    command = "bash",
                    args = listOf("-c", createToolMcpScript()),
                )
            val server = McpServer(config, json)
            try {
                server.launch()
                val tools = server.discoverTools()
                assertEquals(1, tools.size)
                assertEquals("test_tool", tools[0].name)
                assertEquals("A test tool", tools[0].description)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `call tool forwards request and returns result`() =
        runTest {
            val config =
                McpServerConfig(
                    name = "tool-server",
                    command = "bash",
                    args = listOf("-c", createToolMcpScript()),
                )
            val server = McpServer(config, json)
            try {
                server.launch()
                val result =
                    server.callTool(
                        "test_tool",
                        buildJsonObject { put("input", JsonPrimitive("hello")) },
                    )
                // The mock script returns a content array
                assertTrue(result is JsonObject)
                val content = result["content"]?.jsonArray
                assertTrue(content != null && content.isNotEmpty())
                assertEquals("text", content[0].jsonObject["type"]?.jsonPrimitive?.content)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `shutdown stops the process`() =
        runTest {
            val config =
                McpServerConfig(
                    name = "echo-server",
                    command = "bash",
                    args = listOf("-c", createEchoMcpScript()),
                )
            val server = McpServer(config, json)
            server.launch()
            assertTrue(server.isRunning())
            server.shutdown()
            assertFalse(server.isRunning())
        }

    @Test
    fun `error handling for crashed server`() =
        runTest {
            val config =
                McpServerConfig(
                    name = "crash-server",
                    command = "bash",
                    args = listOf("-c", "exit 1"),
                )
            val server = McpServer(config, json)
            assertFailsWith<McpException> {
                server.launch()
            }
        }

    @Test
    fun `server name accessible from config`() {
        val config =
            McpServerConfig(
                name = "my-server",
                command = "echo",
            )
        val server = McpServer(config, json)
        assertEquals("my-server", server.name)
    }

    /**
     * Creates a bash script that acts as a minimal MCP server,
     * responding to initialize and tools/list with basic responses.
     */
    private fun createEchoMcpScript(): String =
        """
        while IFS= read -r line; do
            id=${'$'}(echo "${'$'}line" | python3 -c "import sys,json; print(json.loads(sys.stdin.read())['id'])" 2>/dev/null)
            method=${'$'}(echo "${'$'}line" | python3 -c "import sys,json; print(json.loads(sys.stdin.read())['method'])" 2>/dev/null)
            if [ "${'$'}method" = "initialize" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{"protocolVersion":"2024-11-05","capabilities":{},"serverInfo":{"name":"echo","version":"1.0"}}}'
            elif [ "${'$'}method" = "notifications/initialized" ]; then
                true
            elif [ "${'$'}method" = "shutdown" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{}}'
                exit 0
            else
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{}}'
            fi
        done
        """.trimIndent()

    private fun createToolMcpScript(): String =
        """
        while IFS= read -r line; do
            id=${'$'}(echo "${'$'}line" | python3 -c "import sys,json; print(json.loads(sys.stdin.read())['id'])" 2>/dev/null)
            method=${'$'}(echo "${'$'}line" | python3 -c "import sys,json; print(json.loads(sys.stdin.read())['method'])" 2>/dev/null)
            if [ "${'$'}method" = "initialize" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{"protocolVersion":"2024-11-05","capabilities":{"tools":{}},"serverInfo":{"name":"tool-server","version":"1.0"}}}'
            elif [ "${'$'}method" = "notifications/initialized" ]; then
                true
            elif [ "${'$'}method" = "tools/list" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{"tools":[{"name":"test_tool","description":"A test tool","inputSchema":{"type":"object","properties":{"input":{"type":"string","description":"Input value"}},"required":["input"]}}]}}'
            elif [ "${'$'}method" = "tools/call" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{"content":[{"type":"text","text":"tool result"}]}}'
            elif [ "${'$'}method" = "shutdown" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{}}'
                exit 0
            else
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{}}'
            fi
        done
        """.trimIndent()
}
