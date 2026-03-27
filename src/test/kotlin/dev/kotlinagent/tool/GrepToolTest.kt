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

class GrepToolTest {
    private lateinit var tool: GrepTool
    private lateinit var tempDir: File

    @BeforeTest
    fun setUp() {
        tempDir = createTempDirectory("grep-tool-test").toFile()

        File(tempDir, "src").mkdirs()

        File(tempDir, "src/App.kt").writeText(
            """
            |package com.example
            |
            |fun main() {
            |    println("Hello World")
            |}
            |
            |fun helper() {
            |    println("helper called")
            |}
            """.trimMargin(),
        )

        File(tempDir, "src/Utils.kt").writeText(
            """
            |package com.example
            |
            |object Utils {
            |    fun format(text: String): String {
            |        return text.trim()
            |    }
            |}
            """.trimMargin(),
        )

        File(tempDir, "README.md").writeText(
            """
            |# Project
            |This is a sample project.
            |It has some functions.
            """.trimMargin(),
        )

        tool = GrepTool(workingDirectory = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `grep finds matching lines with regex`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "pattern" to JsonPrimitive("fun \\w+\\("),
                            "output_mode" to JsonPrimitive("content"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("fun main("))
            assertTrue(result.output.contains("fun helper("))
            assertTrue(result.output.contains("fun format("))
        }

    @Test
    fun `grep with file type filter`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "pattern" to JsonPrimitive("fun \\w+"),
                            "glob" to JsonPrimitive("*.kt"),
                            "output_mode" to JsonPrimitive("content"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("fun main"))
            assertFalse(result.output.contains("README"))
        }

    @Test
    fun `grep files_with_matches mode returns only file paths`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "pattern" to JsonPrimitive("println"),
                            "output_mode" to JsonPrimitive("files_with_matches"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("App.kt"))
            // Should not contain line content in files_with_matches mode
            assertFalse(result.output.contains("Hello World"))
        }

    @Test
    fun `grep with context lines`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "pattern" to JsonPrimitive("Hello World"),
                            "output_mode" to JsonPrimitive("content"),
                            "context_lines" to JsonPrimitive(1),
                        ),
                    ),
                )

            assertFalse(result.isError)
            // Should contain the matching line and surrounding context
            assertTrue(result.output.contains("Hello World"))
            assertTrue(result.output.contains("fun main()"))
        }

    @Test
    fun `grep returns no matches message for non-matching pattern`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "pattern" to JsonPrimitive("zzzznonexistent"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("No matches found"))
        }

    @Test
    fun `grep with line numbers in content mode`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "pattern" to JsonPrimitive("package com.example"),
                            "output_mode" to JsonPrimitive("content"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            // Line numbers should be present
            assertTrue(result.output.contains("1:"))
        }

    @Test
    fun `grep default output mode is files_with_matches`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "pattern" to JsonPrimitive("println"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("App.kt"))
            // Default mode should not include line content
            assertFalse(result.output.contains("Hello World"))
        }

    @Test
    fun `tool has correct name and parameters`() {
        assertEquals("grep", tool.name)
        assertTrue(tool.parameters.required.contains("pattern"))
        assertTrue(tool.parameters.properties.containsKey("pattern"))
        assertTrue(tool.parameters.properties.containsKey("glob"))
        assertTrue(tool.parameters.properties.containsKey("output_mode"))
        assertTrue(tool.parameters.properties.containsKey("context_lines"))
    }
}
