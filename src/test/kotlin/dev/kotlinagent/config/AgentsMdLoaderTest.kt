package dev.kotlinagent.config

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createFile
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AgentsMdLoaderTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `loads AGENTS md from working directory`() {
        val agentsMd = tempDir.resolve("AGENTS.md")
        agentsMd.createFile()
        agentsMd.writeText("## Commands\n- Build: ./gradlew build")

        val result = AgentsMdLoader.load(workingDirectory = tempDir)

        assertEquals("## Commands\n- Build: ./gradlew build", result)
    }

    @Test
    fun `returns null when AGENTS md not found`() {
        val result = AgentsMdLoader.load(workingDirectory = tempDir)

        assertNull(result)
    }

    @Test
    fun `uses config override path when provided`() {
        val customPath = tempDir.resolve("custom/AGENTS.md")
        customPath.parent.toFile().mkdirs()
        customPath.createFile()
        customPath.writeText("Custom agents content")

        val result =
            AgentsMdLoader.load(
                workingDirectory = tempDir,
                configOverridePath = customPath.toString(),
            )

        assertEquals("Custom agents content", result)
    }

    @Test
    fun `config override path takes precedence over default`() {
        // Create both default and override files
        val defaultFile = tempDir.resolve("AGENTS.md")
        defaultFile.createFile()
        defaultFile.writeText("Default content")

        val overrideFile = tempDir.resolve("custom/AGENTS.md")
        overrideFile.parent.toFile().mkdirs()
        overrideFile.createFile()
        overrideFile.writeText("Override content")

        val result =
            AgentsMdLoader.load(
                workingDirectory = tempDir,
                configOverridePath = overrideFile.toString(),
            )

        assertEquals("Override content", result)
    }

    @Test
    fun `returns null when config override path points to nonexistent file`() {
        val result =
            AgentsMdLoader.load(
                workingDirectory = tempDir,
                configOverridePath = "/nonexistent/AGENTS.md",
            )

        assertNull(result)
    }

    @Test
    fun `returns null for empty file`() {
        val agentsMd = tempDir.resolve("AGENTS.md")
        agentsMd.createFile()
        agentsMd.writeText("")

        val result = AgentsMdLoader.load(workingDirectory = tempDir)

        assertNull(result)
    }
}
