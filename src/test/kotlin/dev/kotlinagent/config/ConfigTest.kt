package dev.kotlinagent.config

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ConfigTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            prettyPrint = true
        }

    @Test
    fun `default config has sensible defaults`() {
        val config = AgentConfig()
        assertEquals("", config.apiKey)
        assertEquals("gemini-2.5-flash", config.model)
        assertTrue(config.permissionModes.isEmpty())
        assertTrue(config.mcpServers.isEmpty())
        assertTrue(config.skillDirectories.isEmpty())
        assertEquals(128_000, config.contextWindowMax)
        assertEquals(0.8, config.contextWindowWarningThreshold)
    }

    @Test
    fun `config serializes and deserializes correctly`() {
        val config =
            AgentConfig(
                apiKey = "test-key",
                model = "gemini-pro",
                permissionModes = mapOf("bash" to "ask"),
                mcpServers = listOf(McpServerConfig("server1", "http://localhost:8080")),
                skillDirectories = listOf("/home/user/.agent/skills"),
                contextWindowMax = 200_000,
                contextWindowWarningThreshold = 0.9,
            )
        val serialized = json.encodeToString(config)
        val deserialized = json.decodeFromString<AgentConfig>(serialized)
        assertEquals(config, deserialized)
    }

    @Test
    fun `load config from single file`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val configFile = tempDir.resolve("config")
            val config = AgentConfig(apiKey = "my-api-key", model = "gemini-pro")
            configFile.writeText(json.encodeToString(config))

            val loaded = ConfigLoader.loadFromFile(configFile)
            assertNotNull(loaded)
            assertEquals("my-api-key", loaded.apiKey)
            assertEquals("gemini-pro", loaded.model)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `missing config file returns null`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val missingFile = tempDir.resolve("nonexistent")
            val loaded = ConfigLoader.loadFromFile(missingFile)
            assertEquals(null, loaded)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `merge precedence - local overrides project overrides global`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val globalDir = tempDir.resolve("global/.agent").createDirectories()
            val projectDir = tempDir.resolve("project/.agent").createDirectories()
            val localDir = tempDir.resolve("project/.agent").createDirectories()

            val globalConfig =
                AgentConfig(
                    apiKey = "global-key",
                    model = "global-model",
                    contextWindowMax = 100_000,
                )
            globalDir.resolve("config").writeText(json.encodeToString(globalConfig))

            val projectConfig =
                AgentConfig(
                    apiKey = "project-key",
                    model = "",
                    contextWindowMax = 0,
                )
            projectDir.resolve("config").writeText(json.encodeToString(projectConfig))

            val localConfig =
                AgentConfig(
                    apiKey = "",
                    model = "local-model",
                    contextWindowMax = 0,
                )
            localDir.resolve("config.local").writeText(json.encodeToString(localConfig))

            val merged =
                ConfigLoader.loadAndMerge(
                    globalConfigPath = globalDir.resolve("config"),
                    projectConfigPath = projectDir.resolve("config"),
                    localConfigPath = localDir.resolve("config.local"),
                    envProvider = { null },
                )

            // local model overrides (non-empty)
            assertEquals("local-model", merged.model)
            // project apiKey overrides global (non-empty)
            assertEquals("project-key", merged.apiKey)
            // global contextWindowMax used when others are 0/default
            assertEquals(100_000, merged.contextWindowMax)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `merge with all files missing returns default config`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val merged =
                ConfigLoader.loadAndMerge(
                    globalConfigPath = tempDir.resolve("a"),
                    projectConfigPath = tempDir.resolve("b"),
                    localConfigPath = tempDir.resolve("c"),
                    envProvider = { null },
                )
            assertEquals(AgentConfig(), merged)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `merge combines lists from all levels`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val dir = tempDir.resolve(".agent").createDirectories()

            val globalConfig =
                AgentConfig(
                    mcpServers = listOf(McpServerConfig("global-server", "http://global:8080")),
                    skillDirectories = listOf("/global/skills"),
                )
            dir.resolve("global").writeText(json.encodeToString(globalConfig))

            val projectConfig =
                AgentConfig(
                    mcpServers = listOf(McpServerConfig("project-server", "http://project:8080")),
                    skillDirectories = listOf("/project/skills"),
                )
            dir.resolve("project").writeText(json.encodeToString(projectConfig))

            val merged =
                ConfigLoader.loadAndMerge(
                    globalConfigPath = dir.resolve("global"),
                    projectConfigPath = dir.resolve("project"),
                    localConfigPath = dir.resolve("missing"),
                )

            assertEquals(2, merged.mcpServers.size)
            assertEquals(2, merged.skillDirectories.size)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `merge combines maps from all levels with later taking precedence`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val dir = tempDir.resolve(".agent").createDirectories()

            val globalConfig =
                AgentConfig(
                    permissionModes = mapOf("bash" to "ask", "file_read" to "allow"),
                )
            dir.resolve("global").writeText(json.encodeToString(globalConfig))

            val projectConfig =
                AgentConfig(
                    permissionModes = mapOf("bash" to "deny"),
                )
            dir.resolve("project").writeText(json.encodeToString(projectConfig))

            val merged =
                ConfigLoader.loadAndMerge(
                    globalConfigPath = dir.resolve("global"),
                    projectConfigPath = dir.resolve("project"),
                    localConfigPath = dir.resolve("missing"),
                )

            assertEquals("deny", merged.permissionModes["bash"])
            assertEquals("allow", merged.permissionModes["file_read"])
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `GEMINI_API_KEY env var overrides config file apiKey`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val dir = tempDir.resolve(".agent").createDirectories()
            val globalConfig = AgentConfig(apiKey = "file-key")
            dir.resolve("config").writeText(json.encodeToString(globalConfig))

            val merged =
                ConfigLoader.loadAndMerge(
                    globalConfigPath = dir.resolve("config"),
                    projectConfigPath = dir.resolve("missing"),
                    localConfigPath = dir.resolve("missing"),
                    envProvider = { if (it == "GEMINI_API_KEY") "env-key" else null },
                )

            assertEquals("env-key", merged.apiKey)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `empty GEMINI_API_KEY env var does not override config`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val dir = tempDir.resolve(".agent").createDirectories()
            val globalConfig = AgentConfig(apiKey = "file-key")
            dir.resolve("config").writeText(json.encodeToString(globalConfig))

            val merged =
                ConfigLoader.loadAndMerge(
                    globalConfigPath = dir.resolve("config"),
                    projectConfigPath = dir.resolve("missing"),
                    localConfigPath = dir.resolve("missing"),
                    envProvider = { if (it == "GEMINI_API_KEY") "" else null },
                )

            assertEquals("file-key", merged.apiKey)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `all config fields are parsed correctly`() {
        val tempDir = Files.createTempDirectory("agent-config-test")
        try {
            val configFile = tempDir.resolve("config")
            val config =
                AgentConfig(
                    apiKey = "key-123",
                    model = "gemini-2.0-flash",
                    permissionModes = mapOf("bash" to "ask", "file_write" to "deny"),
                    mcpServers =
                        listOf(
                            McpServerConfig("server1", "http://localhost:8080"),
                            McpServerConfig("server2", "http://localhost:9090"),
                        ),
                    skillDirectories = listOf("/skills/a", "/skills/b"),
                    contextWindowMax = 256_000,
                    contextWindowWarningThreshold = 0.75,
                )
            configFile.writeText(json.encodeToString(config))

            val loaded = ConfigLoader.loadFromFile(configFile)
            assertNotNull(loaded)
            assertEquals("key-123", loaded.apiKey)
            assertEquals("gemini-2.0-flash", loaded.model)
            assertEquals(2, loaded.permissionModes.size)
            assertEquals("ask", loaded.permissionModes["bash"])
            assertEquals("deny", loaded.permissionModes["file_write"])
            assertEquals(2, loaded.mcpServers.size)
            assertEquals("server1", loaded.mcpServers[0].name)
            assertEquals("http://localhost:9090", loaded.mcpServers[1].url)
            assertEquals(2, loaded.skillDirectories.size)
            assertEquals(256_000, loaded.contextWindowMax)
            assertEquals(0.75, loaded.contextWindowWarningThreshold)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
}
