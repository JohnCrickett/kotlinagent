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

class FileReadToolTest {
    private lateinit var tool: FileReadTool
    private lateinit var tempDir: File
    private lateinit var testFile: File

    @BeforeTest
    fun setUp() {
        tempDir = createTempDirectory("file-read-test").toFile()
        testFile = File(tempDir, "test.txt")
        testFile.writeText("line one\nline two\nline three\nline four\nline five\n")
        tool = FileReadTool(workingDirectory = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `read full file returns contents with line numbers`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("file_path" to JsonPrimitive(testFile.absolutePath))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("1\tline one"))
            assertTrue(result.output.contains("2\tline two"))
            assertTrue(result.output.contains("5\tline five"))
        }

    @Test
    fun `read file with line range`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(
                        mapOf(
                            "file_path" to JsonPrimitive(testFile.absolutePath),
                            "start_line" to JsonPrimitive(2),
                            "end_line" to JsonPrimitive(4),
                        ),
                    ),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("2\tline two"))
            assertTrue(result.output.contains("3\tline three"))
            assertTrue(result.output.contains("4\tline four"))
            assertFalse(result.output.contains("1\tline one"))
            assertFalse(result.output.contains("5\tline five"))
        }

    @Test
    fun `read non-existent file returns error`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("file_path" to JsonPrimitive("/nonexistent/file.txt"))),
                )

            assertTrue(result.isError)
            assertTrue(result.output.contains("does not exist"))
        }

    @Test
    fun `read file with relative path`() =
        runTest {
            val result =
                tool.execute(
                    JsonObject(mapOf("file_path" to JsonPrimitive("test.txt"))),
                )

            assertFalse(result.isError)
            assertTrue(result.output.contains("1\tline one"))
        }

    @Test
    fun `tool has correct name and parameters`() {
        assertEquals("file_read", tool.name)
        assertTrue(tool.parameters.required.contains("file_path"))
    }
}
