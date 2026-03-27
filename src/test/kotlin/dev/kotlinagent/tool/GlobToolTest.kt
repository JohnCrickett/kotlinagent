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

class GlobToolTest {
    private lateinit var tool: GlobTool
    private lateinit var tempDir: File

    @BeforeTest
    fun setUp() {
        tempDir = createTempDirectory("glob-tool-test").toFile()

        // Create directory structure
        File(tempDir, "src/main/kotlin").mkdirs()
        File(tempDir, "src/test/kotlin").mkdirs()
        File(tempDir, "docs").mkdirs()

        // Create files with staggered modification times
        File(tempDir, "src/main/kotlin/App.kt").writeText("fun main() {}")
        Thread.sleep(50)
        File(tempDir, "src/main/kotlin/Utils.kt").writeText("object Utils {}")
        Thread.sleep(50)
        File(tempDir, "src/test/kotlin/AppTest.kt").writeText("class AppTest {}")
        Thread.sleep(50)
        File(tempDir, "docs/README.md").writeText("# Readme")
        Thread.sleep(50)
        File(tempDir, "build.gradle.kts").writeText("plugins {}")

        tool = GlobTool(workingDirectory = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `glob matches kotlin files with double star pattern`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("pattern" to JsonPrimitive("**/*.kt"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("App.kt"))
            assertTrue(result.output.contains("Utils.kt"))
            assertTrue(result.output.contains("AppTest.kt"))
            assertFalse(result.output.contains("README.md"))
            assertFalse(result.output.contains("build.gradle.kts"))
        }

    @Test
    fun `glob matches files in specific directory`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("pattern" to JsonPrimitive("src/main/**/*.kt"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("App.kt"))
            assertTrue(result.output.contains("Utils.kt"))
            assertFalse(result.output.contains("AppTest.kt"))
        }

    @Test
    fun `glob matches files directly in directory with star pattern`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("pattern" to JsonPrimitive("docs/*.md"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("README.md"))
            assertFalse(result.output.contains(".kt"))
        }

    @Test
    fun `glob results sorted by modification time descending`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("pattern" to JsonPrimitive("**/*.kt"))),
                )

            assertFalse(result.isError)
            val lines = result.output.lines().filter { it.isNotBlank() }
            // Most recently modified should be first
            assertTrue(lines[0].contains("AppTest.kt"))
            assertTrue(lines[1].contains("Utils.kt"))
            assertTrue(lines[2].contains("App.kt"))
        }

    @Test
    fun `glob returns no matches message for non-matching pattern`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("pattern" to JsonPrimitive("**/*.xyz"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("No files matched"))
        }

    @Test
    fun `glob matches markdown files`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("pattern" to JsonPrimitive("**/*.md"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("README.md"))
            assertFalse(result.output.contains("App.kt"))
        }

    @Test
    fun `tool has correct name and parameters`() {
        assertEquals("glob", tool.name)
        assertTrue(tool.parameters.required.contains("pattern"))
        assertTrue(tool.parameters.properties.containsKey("pattern"))
    }
}
