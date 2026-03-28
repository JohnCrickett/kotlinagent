package dev.kotlinagent.tool

import dev.kotlinagent.cli.FakeLlmClient
import dev.kotlinagent.cli.LlmClient
import dev.kotlinagent.cli.SequentialFakeLlmClient
import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.ToolCall
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubagentToolTest {
    private val defaultConfig = AgentConfig(apiKey = "test", model = "test-model")

    private fun createSubagentTool(
        llmClient: LlmClient,
        config: AgentConfig = defaultConfig,
        toolRegistry: ToolRegistry = ToolRegistry(),
        currentDepth: Int = 0,
    ): SubagentTool =
        SubagentTool(
            config = config,
            llmClient = llmClient,
            parentToolRegistry = toolRegistry,
            currentDepth = currentDepth,
        )

    @Test
    fun `subagent spawns and returns final result`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "Subagent result: done"),
                )

            val tool = createSubagentTool(llmClient = fakeLlm)
            val result =
                tool.execute(
                    JsonObject(
                        mapOf("prompt" to JsonPrimitive("Do a task")),
                    ),
                )

            assertFalse(result.isError)
            assertEquals("Subagent result: done", result.output)
            // Verify the subagent received the prompt
            assertEquals(1, fakeLlm.calls.size)
            assertEquals("Do a task", fakeLlm.calls[0].first().content)
        }

    @Test
    fun `subagent has access to parent tools`() =
        runTest {
            val registry = ToolRegistry()
            var toolExecuted = false
            registry.register(
                object : Tool {
                    override val name = "test_tool"
                    override val description = "A test tool"
                    override val parameters =
                        ToolParameters(
                            properties =
                                mapOf(
                                    "input" to ToolProperty(type = "string", description = "input"),
                                ),
                        )

                    override suspend fun execute(arguments: JsonObject): ToolResult {
                        toolExecuted = true
                        return ToolResult(output = "tool output")
                    }
                },
            )

            val fakeLlm =
                SequentialFakeLlmClient(
                    responses =
                        listOf(
                            // First: subagent calls a tool
                            LlmResponse(
                                text = "",
                                toolCalls =
                                    listOf(
                                        ToolCall(
                                            name = "test_tool",
                                            arguments =
                                                JsonObject(
                                                    mapOf("input" to JsonPrimitive("hello")),
                                                ),
                                        ),
                                    ),
                            ),
                            // Second: subagent returns final text
                            LlmResponse(text = "Used the tool successfully"),
                        ),
                )

            val tool = createSubagentTool(llmClient = fakeLlm, toolRegistry = registry)
            val result =
                tool.execute(
                    JsonObject(
                        mapOf("prompt" to JsonPrimitive("Use the test tool")),
                    ),
                )

            assertTrue(toolExecuted)
            assertFalse(result.isError)
            assertEquals("Used the tool successfully", result.output)
        }

    @Test
    fun `nesting depth limit is enforced`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "Should not reach here"),
                )

            val config = defaultConfig.copy(maxSubagentDepth = 3)
            val tool = createSubagentTool(llmClient = fakeLlm, config = config, currentDepth = 3)
            val result =
                tool.execute(
                    JsonObject(
                        mapOf("prompt" to JsonPrimitive("Do something")),
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.output.contains("depth limit"))
            // LLM should never be called
            assertEquals(0, fakeLlm.calls.size)
        }

    @Test
    fun `nesting at depth less than max is allowed`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "Nested result"),
                )

            val config = defaultConfig.copy(maxSubagentDepth = 3)
            val tool = createSubagentTool(llmClient = fakeLlm, config = config, currentDepth = 2)
            val result =
                tool.execute(
                    JsonObject(
                        mapOf("prompt" to JsonPrimitive("Do something")),
                    ),
                )

            assertFalse(result.isError)
            assertEquals("Nested result", result.output)
        }

    @Test
    fun `subagent error is returned as error result`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    responseProvider = {
                        throw RuntimeException("LLM connection failed")
                    },
                )

            val tool = createSubagentTool(llmClient = fakeLlm)
            val result =
                tool.execute(
                    JsonObject(
                        mapOf("prompt" to JsonPrimitive("Do something")),
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.output.contains("LLM connection failed"))
        }

    @Test
    fun `subagent is registered as a tool with correct metadata`() {
        val fakeLlm =
            FakeLlmClient(
                response = LlmResponse(text = ""),
            )

        val tool = createSubagentTool(llmClient = fakeLlm)

        assertEquals("subagent", tool.name)
        assertTrue(tool.description.isNotEmpty())
        assertTrue(tool.parameters.required.contains("prompt"))
        assertTrue(tool.parameters.properties.containsKey("prompt"))
    }

    @Test
    fun `subagent uses independent conversation context`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "Result"),
                )

            val tool = createSubagentTool(llmClient = fakeLlm)

            // Run subagent twice
            tool.execute(
                JsonObject(
                    mapOf("prompt" to JsonPrimitive("First task")),
                ),
            )
            tool.execute(
                JsonObject(
                    mapOf("prompt" to JsonPrimitive("Second task")),
                ),
            )

            // Each call should start fresh (only 1 message each)
            assertEquals(2, fakeLlm.calls.size)
            assertEquals(1, fakeLlm.calls[0].size)
            assertEquals(1, fakeLlm.calls[1].size)
            assertEquals("First task", fakeLlm.calls[0].first().content)
            assertEquals("Second task", fakeLlm.calls[1].first().content)
        }

    @Test
    fun `default max depth is 3`() {
        assertEquals(3, AgentConfig().maxSubagentDepth)
    }

    @Test
    fun `missing prompt argument returns error`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "Should not reach here"),
                )

            val tool = createSubagentTool(llmClient = fakeLlm)
            val result = tool.execute(JsonObject(emptyMap()))

            assertTrue(result.isError)
            assertTrue(result.output.contains("prompt"))
            assertEquals(0, fakeLlm.calls.size)
        }
}
