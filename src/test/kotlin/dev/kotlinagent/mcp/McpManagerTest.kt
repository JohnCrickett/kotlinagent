package dev.kotlinagent.mcp

import dev.kotlinagent.config.McpServerConfig
import dev.kotlinagent.tool.ToolRegistry
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class McpManagerTest {
    @Test
    fun `manager starts servers and registers tools`() =
        runTest {
            val configs =
                listOf(
                    McpServerConfig(
                        name = "tool-server",
                        command = "bash",
                        args = listOf("-c", createToolMcpScript()),
                    ),
                )
            val registry = ToolRegistry()
            val manager = McpManager(configs)
            try {
                manager.startAll()
                manager.registerTools(registry)

                // Should have discovered and registered the test_tool
                assertTrue(registry.has("mcp__tool-server__test_tool"))
                val tool = registry.get("mcp__tool-server__test_tool")!!
                assertEquals("A test tool", tool.description)
            } finally {
                manager.shutdownAll()
            }
        }

    @Test
    fun `manager handles empty config`() =
        runTest {
            val registry = ToolRegistry()
            val manager = McpManager(emptyList())
            manager.startAll()
            manager.registerTools(registry)
            manager.shutdownAll()

            assertEquals(0, registry.all().size)
        }

    @Test
    fun `manager gracefully handles server that fails to start`() =
        runTest {
            val configs =
                listOf(
                    McpServerConfig(
                        name = "bad-server",
                        command = "nonexistent-command-that-does-not-exist",
                    ),
                )
            val registry = ToolRegistry()
            val manager = McpManager(configs)
            // Should not throw - should log error and continue
            manager.startAll()
            manager.registerTools(registry)
            manager.shutdownAll()

            assertEquals(0, registry.all().size)
        }

    @Test
    fun `manager registers tools from multiple servers`() =
        runTest {
            val configs =
                listOf(
                    McpServerConfig(
                        name = "server-a",
                        command = "bash",
                        args = listOf("-c", createToolMcpScript("tool_a", "Tool A")),
                    ),
                    McpServerConfig(
                        name = "server-b",
                        command = "bash",
                        args = listOf("-c", createToolMcpScript("tool_b", "Tool B")),
                    ),
                )
            val registry = ToolRegistry()
            val manager = McpManager(configs)
            try {
                manager.startAll()
                manager.registerTools(registry)

                assertTrue(registry.has("mcp__server-a__tool_a"))
                assertTrue(registry.has("mcp__server-b__tool_b"))
                assertEquals(2, registry.all().size)
            } finally {
                manager.shutdownAll()
            }
        }

    private fun createToolMcpScript(
        toolName: String = "test_tool",
        toolDescription: String = "A test tool",
    ): String =
        """
        while IFS= read -r line; do
            id=${'$'}(echo "${'$'}line" | python3 -c "import sys,json; print(json.loads(sys.stdin.read())['id'])" 2>/dev/null)
            method=${'$'}(echo "${'$'}line" | python3 -c "import sys,json; print(json.loads(sys.stdin.read())['method'])" 2>/dev/null)
            if [ "${'$'}method" = "initialize" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{"protocolVersion":"2024-11-05","capabilities":{"tools":{}},"serverInfo":{"name":"test","version":"1.0"}}}'
            elif [ "${'$'}method" = "notifications/initialized" ]; then
                true
            elif [ "${'$'}method" = "tools/list" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{"tools":[{"name":"$toolName","description":"$toolDescription","inputSchema":{"type":"object","properties":{"input":{"type":"string","description":"Input"}},"required":["input"]}}]}}'
            elif [ "${'$'}method" = "tools/call" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{"content":[{"type":"text","text":"result from $toolName"}]}}'
            elif [ "${'$'}method" = "shutdown" ]; then
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{}}'
                exit 0
            else
                echo '{"jsonrpc":"2.0","id":'${'$'}id',"result":{}}'
            fi
        done
        """.trimIndent()
}
