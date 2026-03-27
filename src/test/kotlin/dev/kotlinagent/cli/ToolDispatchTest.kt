package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.ToolCall
import dev.kotlinagent.tool.Tool
import dev.kotlinagent.tool.ToolParameters
import dev.kotlinagent.tool.ToolProperty
import dev.kotlinagent.tool.ToolRegistry
import dev.kotlinagent.tool.ToolResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ToolDispatchTest {
    @Test
    fun `headless mode executes tool calls and returns final text`() =
        runTest {
            val registry = ToolRegistry()
            registry.register(
                createTestTool("read_file") { ToolResult(output = "file contents here") },
            )

            var callIndex = 0
            val fakeLlm =
                FakeLlmClient(
                    responseProvider = {
                        callIndex++
                        if (callIndex == 1) {
                            // First call: LLM requests a tool call
                            LlmResponse(
                                text = "",
                                toolCalls =
                                    listOf(
                                        ToolCall(
                                            name = "read_file",
                                            arguments = JsonObject(mapOf("path" to JsonPrimitive("test.txt"))),
                                        ),
                                    ),
                            )
                        } else {
                            // Second call: LLM returns final text
                            LlmResponse(text = "The file contains: file contents here")
                        }
                    },
                )

            val output = mutableListOf<String>()
            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "test-model"),
                    llmClient = fakeLlm,
                    toolRegistry = registry,
                    outputWriter = { output.add(it) },
                )

            runner.runHeadless("Read test.txt")

            assertEquals(2, fakeLlm.calls.size)
            assertTrue(output.any { it.contains("The file contains") })
        }

    @Test
    fun `interactive mode executes tool calls in agentic loop`() =
        runTest {
            val registry = ToolRegistry()
            var toolExecuted = false
            registry.register(
                createTestTool("bash") {
                    toolExecuted = true
                    ToolResult(output = "hello world")
                },
            )

            var callIndex = 0
            val fakeLlm =
                SequentialFakeLlmClient(
                    responses =
                        listOf(
                            // First: LLM calls the bash tool
                            LlmResponse(
                                text = "",
                                toolCalls =
                                    listOf(
                                        ToolCall(
                                            name = "bash",
                                            arguments = JsonObject(mapOf("command" to JsonPrimitive("echo hello"))),
                                        ),
                                    ),
                            ),
                            // Second: LLM returns final text after seeing tool result
                            LlmResponse(text = "The command output: hello world"),
                        ),
                )

            val output = mutableListOf<String>()
            val inputs = mutableListOf("Run echo hello", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "test-model"),
                    llmClient = fakeLlm,
                    toolRegistry = registry,
                    outputWriter = { output.add(it) },
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertTrue(toolExecuted)
            assertTrue(output.any { it.contains("The command output") })
        }

    @Test
    fun `tool results are added to conversation history`() =
        runTest {
            val registry = ToolRegistry()
            registry.register(
                createTestTool("read_file") { ToolResult(output = "contents") },
            )

            val fakeLlm =
                SequentialFakeLlmClient(
                    responses =
                        listOf(
                            LlmResponse(
                                text = "",
                                toolCalls =
                                    listOf(
                                        ToolCall(
                                            name = "read_file",
                                            arguments = JsonObject(mapOf("path" to JsonPrimitive("a.txt"))),
                                        ),
                                    ),
                            ),
                            LlmResponse(text = "Done"),
                        ),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "test-model"),
                    llmClient = fakeLlm,
                    toolRegistry = registry,
                    outputWriter = {},
                )

            runner.runHeadless("Read a.txt")

            // Second call should include tool response in history
            val secondCallMessages = fakeLlm.calls[1]
            val hasToolResponse = secondCallMessages.any { it.toolResponses.isNotEmpty() }
            assertTrue(hasToolResponse, "Tool response should be in conversation history")
        }

    @Test
    fun `multiple tool calls in single response are all executed`() =
        runTest {
            val registry = ToolRegistry()
            val executedTools = mutableListOf<String>()
            registry.register(
                createTestTool("read_file") {
                    executedTools.add("read_file")
                    ToolResult(output = "file A")
                },
            )
            registry.register(
                createTestTool("bash") {
                    executedTools.add("bash")
                    ToolResult(output = "command output")
                },
            )

            val fakeLlm =
                SequentialFakeLlmClient(
                    responses =
                        listOf(
                            LlmResponse(
                                text = "",
                                toolCalls =
                                    listOf(
                                        ToolCall(
                                            name = "read_file",
                                            arguments = JsonObject(mapOf("path" to JsonPrimitive("a.txt"))),
                                        ),
                                        ToolCall(
                                            name = "bash",
                                            arguments = JsonObject(mapOf("command" to JsonPrimitive("ls"))),
                                        ),
                                    ),
                            ),
                            LlmResponse(text = "All done"),
                        ),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "test-model"),
                    llmClient = fakeLlm,
                    toolRegistry = registry,
                    outputWriter = {},
                )

            runner.runHeadless("Do two things")

            assertEquals(listOf("read_file", "bash"), executedTools)
        }

    @Test
    fun `unknown tool returns error to model`() =
        runTest {
            val registry = ToolRegistry()

            val fakeLlm =
                SequentialFakeLlmClient(
                    responses =
                        listOf(
                            LlmResponse(
                                text = "",
                                toolCalls =
                                    listOf(
                                        ToolCall(
                                            name = "nonexistent_tool",
                                            arguments = JsonObject(emptyMap()),
                                        ),
                                    ),
                            ),
                            LlmResponse(text = "Sorry, I cannot do that."),
                        ),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "test-model"),
                    llmClient = fakeLlm,
                    toolRegistry = registry,
                    outputWriter = {},
                )

            runner.runHeadless("Do something impossible")

            // Should still make 2 calls — second with error tool response
            assertEquals(2, fakeLlm.calls.size)
            val secondCallMessages = fakeLlm.calls[1]
            val toolResponse = secondCallMessages.flatMap { it.toolResponses }.first()
            assertTrue(toolResponse.response.toString().contains("error"))
        }

    @Test
    fun `no tool calls produces direct output without looping`() =
        runTest {
            val registry = ToolRegistry()
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "Just a plain answer"),
                )

            val output = mutableListOf<String>()
            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "test-model"),
                    llmClient = fakeLlm,
                    toolRegistry = registry,
                    outputWriter = { output.add(it) },
                )

            runner.runHeadless("What is 2+2?")

            assertEquals(1, fakeLlm.calls.size)
            assertTrue(output.any { it.contains("Just a plain answer") })
        }

    private fun createTestTool(
        toolName: String,
        handler: suspend (JsonObject) -> ToolResult,
    ): Tool =
        object : Tool {
            override val name = toolName
            override val description = "Test tool: $toolName"
            override val parameters =
                ToolParameters(
                    properties = mapOf("path" to ToolProperty(type = "string", description = "test param")),
                )

            override suspend fun execute(arguments: JsonObject): ToolResult = handler(arguments)
        }
}

/**
 * A fake LLM client that returns responses sequentially across all calls.
 * For non-streaming (generateContent), returns one response per call.
 * For streaming (streamGenerateContent), wraps each response in a single-element flow.
 */
class SequentialFakeLlmClient(
    private val responses: List<LlmResponse>,
) : LlmClient {
    val calls = mutableListOf<List<Message>>()
    private var callIndex = 0

    override suspend fun generateContent(
        messages: List<Message>,
        systemPrompt: String?,
        toolRegistry: ToolRegistry?,
    ): LlmResponse {
        calls.add(messages.toList())
        return responses[callIndex++]
    }

    override fun streamGenerateContent(
        messages: List<Message>,
        systemPrompt: String?,
        toolRegistry: ToolRegistry?,
    ): Flow<LlmResponse> {
        calls.add(messages.toList())
        return flowOf(responses[callIndex++])
    }
}
