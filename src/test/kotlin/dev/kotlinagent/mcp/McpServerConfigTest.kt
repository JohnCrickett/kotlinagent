package dev.kotlinagent.mcp

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.config.McpServerConfig
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class McpServerConfigTest {
    @Test
    fun `config has command and args`() {
        val config =
            McpServerConfig(
                name = "test-server",
                command = "node",
                args = listOf("server.js", "--port", "3000"),
            )
        assertEquals("test-server", config.name)
        assertEquals("node", config.command)
        assertEquals(listOf("server.js", "--port", "3000"), config.args)
    }

    @Test
    fun `config args default to empty list`() {
        val config = McpServerConfig(name = "simple", command = "mcp-server")
        assertEquals(emptyList(), config.args)
    }

    @Test
    fun `config env defaults to empty map`() {
        val config = McpServerConfig(name = "simple", command = "mcp-server")
        assertEquals(emptyMap(), config.env)
    }

    @Test
    fun `config supports environment variables`() {
        val config =
            McpServerConfig(
                name = "test-server",
                command = "mcp-server",
                env = mapOf("API_KEY" to "secret", "DEBUG" to "true"),
            )
        assertEquals("secret", config.env["API_KEY"])
        assertEquals("true", config.env["DEBUG"])
    }

    @Test
    fun `config serializes and deserializes`() {
        val json = Json { ignoreUnknownKeys = true }
        val config =
            McpServerConfig(
                name = "test",
                command = "node",
                args = listOf("server.js"),
                env = mapOf("KEY" to "value"),
            )
        val serialized = json.encodeToString(McpServerConfig.serializer(), config)
        val deserialized = json.decodeFromString(McpServerConfig.serializer(), serialized)
        assertEquals(config, deserialized)
    }

    @Test
    fun `agent config parses mcp servers from json`() {
        val json = Json { ignoreUnknownKeys = true }
        val configJson =
            """
            {
                "mcpServers": [
                    {
                        "name": "filesystem",
                        "command": "npx",
                        "args": ["-y", "@modelcontextprotocol/server-filesystem"],
                        "env": {"HOME": "/tmp"}
                    },
                    {
                        "name": "git",
                        "command": "mcp-git"
                    }
                ]
            }
            """.trimIndent()
        val config = json.decodeFromString(AgentConfig.serializer(), configJson)
        assertEquals(2, config.mcpServers.size)
        assertEquals("filesystem", config.mcpServers[0].name)
        assertEquals("npx", config.mcpServers[0].command)
        assertEquals(listOf("-y", "@modelcontextprotocol/server-filesystem"), config.mcpServers[0].args)
        assertEquals("/tmp", config.mcpServers[0].env["HOME"])
        assertEquals("git", config.mcpServers[1].name)
        assertEquals("mcp-git", config.mcpServers[1].command)
        assertTrue(config.mcpServers[1].args.isEmpty())
    }
}
