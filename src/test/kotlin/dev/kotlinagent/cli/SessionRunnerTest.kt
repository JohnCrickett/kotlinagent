package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.UsageMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionRunnerTest {
    @Test
    fun `headless mode sends prompt and returns response`() =
        runTest {
            val responses = mutableListOf<String>()
            val fakeLlm =
                FakeLlmClient(
                    response =
                        LlmResponse(
                            text = "The answer is 42",
                            usageMetadata =
                                UsageMetadata(
                                    promptTokenCount = 10,
                                    candidatesTokenCount = 5,
                                    totalTokenCount = 15,
                                ),
                        ),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = { responses.add(it) },
                )

            runner.runHeadless("What is the meaning of life?")

            assertEquals(1, fakeLlm.calls.size)
            assertEquals("What is the meaning of life?", fakeLlm.calls[0].first().content)
            assertTrue(responses.any { it.contains("The answer is 42") })
        }

    @Test
    fun `interactive mode processes messages from input source`() =
        runTest {
            val responses = mutableListOf<String>()
            val inputs = mutableListOf("Hello", "exit")
            val fakeLlm =
                FakeLlmClient(
                    response =
                        LlmResponse(
                            text = "Hi there!",
                            usageMetadata =
                                UsageMetadata(
                                    promptTokenCount = 5,
                                    candidatesTokenCount = 3,
                                    totalTokenCount = 8,
                                ),
                        ),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = { responses.add(it) },
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(1, fakeLlm.calls.size)
            assertTrue(responses.any { it.contains("Hi there!") })
        }

    @Test
    fun `interactive mode maintains conversation history`() =
        runTest {
            var callCount = 0
            val fakeLlm =
                FakeLlmClient(
                    responseProvider = {
                        callCount++
                        LlmResponse(
                            text = "Response $callCount",
                            usageMetadata =
                                UsageMetadata(
                                    promptTokenCount = 5,
                                    candidatesTokenCount = 3,
                                    totalTokenCount = 8,
                                ),
                        )
                    },
                )

            val inputs = mutableListOf("First message", "Second message", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(2, fakeLlm.calls.size)
            // Second call should have full history: user1, model1, user2
            assertEquals(3, fakeLlm.calls[1].size)
        }

    @Test
    fun `interactive mode exits on null input (EOF)`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "hi"),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                )

            // Returns null immediately (simulates Ctrl+D / EOF)
            runner.runInteractive(inputReader = { null })

            assertEquals(0, fakeLlm.calls.size)
        }

    @Test
    fun `interactive mode skips empty input`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response = LlmResponse(text = "hi"),
                )

            val inputs = mutableListOf("", "  ", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(0, fakeLlm.calls.size)
        }

    @Test
    fun `interactive mode exits on slash exit`() =
        runTest {
            val fakeLlm = FakeLlmClient(response = LlmResponse(text = "hi"))
            val inputs = mutableListOf("/exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.5-flash"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(0, fakeLlm.calls.size)
        }

    @Test
    fun `interactive mode exits on slash quit`() =
        runTest {
            val fakeLlm = FakeLlmClient(response = LlmResponse(text = "hi"))
            val inputs = mutableListOf("/quit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.5-flash"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(0, fakeLlm.calls.size)
        }
}

class FakeLlmClient(
    private val response: LlmResponse? = null,
    private val responseProvider: (() -> LlmResponse)? = null,
) : LlmClient {
    val calls = mutableListOf<List<Message>>()
    val systemPrompts = mutableListOf<String?>()

    override suspend fun generateContent(
        messages: List<Message>,
        systemPrompt: String?,
        toolRegistry: dev.kotlinagent.tool.ToolRegistry?,
    ): LlmResponse {
        calls.add(messages.toList())
        systemPrompts.add(systemPrompt)
        return responseProvider?.invoke() ?: response!!
    }

    override fun streamGenerateContent(
        messages: List<Message>,
        systemPrompt: String?,
        toolRegistry: dev.kotlinagent.tool.ToolRegistry?,
    ): Flow<LlmResponse> {
        calls.add(messages.toList())
        systemPrompts.add(systemPrompt)
        val resp = responseProvider?.invoke() ?: response!!
        return flowOf(resp)
    }
}
