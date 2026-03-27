package dev.kotlinagent.tool

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BashToolTest {
    private lateinit var tool: BashTool
    private lateinit var tempDir: File

    @BeforeTest
    fun setUp() {
        tempDir = createTempDirectory("bash-tool-test").toFile()
        tool = BashTool(initialWorkingDirectory = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `tool has correct name and parameters`() {
        assertEquals("bash", tool.name)
        assertTrue(tool.parameters.required.contains("command"))
        assertTrue(tool.parameters.properties.containsKey("command"))
        assertTrue(tool.parameters.properties.containsKey("timeout"))
    }

    @Test
    fun `simple command execution returns stdout`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive("echo hello"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("hello"))
        }

    @Test
    fun `captures stdout correctly`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive("echo 'line1' && echo 'line2'"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("line1"))
            assertTrue(result.output.contains("line2"))
        }

    @Test
    fun `captures stderr correctly`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive("echo 'error output' >&2"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("error output"))
        }

    @Test
    fun `returns exit code for successful command`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive("true"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("exit_code: 0"))
        }

    @Test
    fun `returns non-zero exit code for failed command`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive("false"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("exit_code: 1"))
        }

    @Test
    fun `timeout kills process and returns error`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "command" to JsonPrimitive("sleep 30"),
                            "timeout" to JsonPrimitive(1),
                        ),
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.output.contains("timed out"))
        }

    @Test
    fun `working directory persists between calls`() =
        runTest {
            val subDir = File(tempDir, "subdir")
            subDir.mkdir()

            tool.execute(
                JsonObject(mapOf("command" to JsonPrimitive("cd subdir"))),
            )

            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive("pwd"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("subdir"))
        }

    @Test
    fun `executes command in initial working directory`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive("pwd"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains(tempDir.canonicalPath))
        }

    @Test
    fun `empty command returns error`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("command" to JsonPrimitive(""))),
                )

            assertTrue(result.isError)
        }

    @Test
    fun `registered in tool registry`() {
        val registry = ToolRegistry()
        val bashTool = BashTool()
        registry.register(bashTool)

        assertTrue(registry.has("bash"))
        assertEquals(bashTool, registry.get("bash"))
    }
}
