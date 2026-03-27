package dev.kotlinagent.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ToolRegistryTest {
    private fun createTestTool(
        name: String,
        description: String = "A test tool",
    ): Tool =
        object : Tool {
            override val name = name
            override val description = description
            override val parameters = ToolParameters(properties = emptyMap())

            override suspend fun execute(arguments: JsonObject): ToolResult = ToolResult(output = "result from $name")
        }

    @Test
    fun `register and retrieve tool by name`() {
        val registry = ToolRegistry()
        val tool = createTestTool("read_file")
        registry.register(tool)

        val retrieved = registry.get("read_file")
        assertEquals("read_file", retrieved?.name)
    }

    @Test
    fun `get returns null for unregistered tool`() {
        val registry = ToolRegistry()
        assertNull(registry.get("nonexistent"))
    }

    @Test
    fun `has returns true for registered tool`() {
        val registry = ToolRegistry()
        registry.register(createTestTool("bash"))
        assertTrue(registry.has("bash"))
    }

    @Test
    fun `has returns false for unregistered tool`() {
        val registry = ToolRegistry()
        assertFalse(registry.has("bash"))
    }

    @Test
    fun `all returns all registered tools`() {
        val registry = ToolRegistry()
        registry.register(createTestTool("tool_a"))
        registry.register(createTestTool("tool_b"))
        registry.register(createTestTool("tool_c"))

        val all = registry.all()
        assertEquals(3, all.size)
        assertEquals(setOf("tool_a", "tool_b", "tool_c"), all.map { it.name }.toSet())
    }

    @Test
    fun `all returns empty list when no tools registered`() {
        val registry = ToolRegistry()
        assertEquals(0, registry.all().size)
    }

    @Test
    fun `register overwrites tool with same name`() {
        val registry = ToolRegistry()
        registry.register(createTestTool("tool", description = "first"))
        registry.register(createTestTool("tool", description = "second"))

        assertEquals(1, registry.all().size)
        assertEquals("second", registry.get("tool")?.description)
    }

    @Test
    fun `tool with parameters has correct schema`() {
        val tool =
            object : Tool {
                override val name = "write_file"
                override val description = "Write content to a file"
                override val parameters =
                    ToolParameters(
                        properties =
                            mapOf(
                                "path" to ToolProperty(type = "string", description = "File path"),
                                "content" to ToolProperty(type = "string", description = "File content"),
                            ),
                        required = listOf("path", "content"),
                    )

                override suspend fun execute(arguments: JsonObject): ToolResult = ToolResult(output = "written")
            }

        assertEquals(2, tool.parameters.properties.size)
        assertEquals(listOf("path", "content"), tool.parameters.required)
        assertEquals("string", tool.parameters.properties["path"]?.type)
    }

    @Test
    fun `tool execute returns result`() =
        kotlinx.coroutines.test.runTest {
            val tool =
                object : Tool {
                    override val name = "echo"
                    override val description = "Echo input"
                    override val parameters = ToolParameters(properties = emptyMap())

                    override suspend fun execute(arguments: JsonObject): ToolResult {
                        val input = arguments["text"]?.toString()?.trim('"') ?: ""
                        return ToolResult(output = input)
                    }
                }

            val args = JsonObject(mapOf("text" to JsonPrimitive("hello")))
            val result = tool.execute(args)
            assertEquals("hello", result.output)
            assertFalse(result.isError)
        }

    @Test
    fun `tool execute can return error`() =
        kotlinx.coroutines.test.runTest {
            val tool =
                object : Tool {
                    override val name = "fail"
                    override val description = "Always fails"
                    override val parameters = ToolParameters(properties = emptyMap())

                    override suspend fun execute(arguments: JsonObject): ToolResult =
                        ToolResult(output = "something went wrong", isError = true)
                }

            val result = tool.execute(JsonObject(emptyMap()))
            assertTrue(result.isError)
            assertEquals("something went wrong", result.output)
        }
}
