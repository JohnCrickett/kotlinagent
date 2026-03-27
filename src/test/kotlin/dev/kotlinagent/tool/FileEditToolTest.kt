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

class FileEditToolTest {
    private lateinit var tool: FileEditTool
    private lateinit var tempDir: File
    private lateinit var testFile: File

    @BeforeTest
    fun setUp() {
        tempDir = createTempDirectory("file-edit-test").toFile()
        testFile = File(tempDir, "test.txt")
        testFile.writeText("hello world\nfoo bar\nhello world\n")
        tool = FileEditTool(workingDirectory = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `edit with unique match replaces successfully`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "file_path" to JsonPrimitive(testFile.absolutePath),
                            "old_string" to JsonPrimitive("foo bar"),
                            "new_string" to JsonPrimitive("baz qux"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertEquals("hello world\nbaz qux\nhello world\n", testFile.readText())
        }

    @Test
    fun `edit fails when old_string not found`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "file_path" to JsonPrimitive(testFile.absolutePath),
                            "old_string" to JsonPrimitive("not present"),
                            "new_string" to JsonPrimitive("replacement"),
                        ),
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.output.contains("not found"))
        }

    @Test
    fun `edit fails when old_string has multiple matches`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "file_path" to JsonPrimitive(testFile.absolutePath),
                            "old_string" to JsonPrimitive("hello world"),
                            "new_string" to JsonPrimitive("hi"),
                        ),
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.output.contains("multiple"))
            // File should be unchanged
            assertEquals("hello world\nfoo bar\nhello world\n", testFile.readText())
        }

    @Test
    fun `edit with replace_all replaces all occurrences`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "file_path" to JsonPrimitive(testFile.absolutePath),
                            "old_string" to JsonPrimitive("hello world"),
                            "new_string" to JsonPrimitive("hi"),
                            "replace_all" to JsonPrimitive(true),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertEquals("hi\nfoo bar\nhi\n", testFile.readText())
        }

    @Test
    fun `edit non-existent file returns error`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "file_path" to JsonPrimitive("/nonexistent/file.txt"),
                            "old_string" to JsonPrimitive("hello"),
                            "new_string" to JsonPrimitive("hi"),
                        ),
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.output.contains("does not exist"))
        }

    @Test
    fun `edit with relative path`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "file_path" to JsonPrimitive("test.txt"),
                            "old_string" to JsonPrimitive("foo bar"),
                            "new_string" to JsonPrimitive("baz qux"),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertEquals("hello world\nbaz qux\nhello world\n", testFile.readText())
        }

    @Test
    fun `tool has correct name and parameters`() {
        assertEquals("file_edit", tool.name)
        assertTrue(tool.parameters.required.contains("file_path"))
        assertTrue(tool.parameters.required.contains("old_string"))
        assertTrue(tool.parameters.required.contains("new_string"))
    }
}
