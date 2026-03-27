package dev.kotlinagent.llm

import dev.kotlinagent.cli.LlmClient
import dev.kotlinagent.tool.ToolRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContextManagerTest {
    private fun makeMessages(
        count: Int,
        contentSize: Int = 100,
    ): List<Message> {
        val content = "x".repeat(contentSize)
        return (0 until count).map { i ->
            Message(
                role = if (i % 2 == 0) Role.USER else Role.MODEL,
                content = content,
            )
        }
    }

    @Test
    fun `estimateTokens returns reasonable estimate for text messages`() {
        val manager = ContextManager(contextWindowMax = 100_000)
        val messages =
            listOf(
                Message(role = Role.USER, content = "Hello world"),
                Message(role = Role.MODEL, content = "Hi there, how can I help?"),
            )
        val estimate = manager.estimateTokens(messages)
        // ~36 chars total / 4 chars per token ≈ 9, but exact value depends on implementation
        assertTrue(estimate > 0)
        assertTrue(estimate < 100)
    }

    @Test
    fun `estimateTokens includes tool call and response content`() {
        val manager = ContextManager(contextWindowMax = 100_000)
        val messagesWithTools =
            listOf(
                Message(
                    role = Role.MODEL,
                    toolCalls =
                        listOf(
                            ToolCallContent(
                                name = "read_file",
                                arguments = JsonObject(mapOf("path" to JsonPrimitive("/foo/bar.kt"))),
                            ),
                        ),
                ),
                Message(
                    role = Role.USER,
                    toolResponses =
                        listOf(
                            ToolResponseContent(
                                name = "read_file",
                                response = JsonObject(mapOf("output" to JsonPrimitive("file content here"))),
                            ),
                        ),
                ),
            )
        val estimate = manager.estimateTokens(messagesWithTools)
        assertTrue(estimate > 0)
    }

    @Test
    fun `estimateTokens with system prompt adds to total`() {
        val manager = ContextManager(contextWindowMax = 100_000)
        val messages = listOf(Message(role = Role.USER, content = "Hello"))
        val withoutSystem = manager.estimateTokens(messages)
        val withSystem = manager.estimateTokens(messages, "You are a helpful assistant.")
        assertTrue(withSystem > withoutSystem)
    }

    @Test
    fun `needsCompression returns false when under threshold`() {
        val manager =
            ContextManager(
                contextWindowMax = 100_000,
                thresholdPercentage = 0.8,
            )
        // Small messages should be well under 80k tokens
        val messages = makeMessages(5, contentSize = 50)
        assertFalse(manager.needsCompression(messages))
    }

    @Test
    fun `needsCompression returns true when over threshold`() {
        val manager =
            ContextManager(
                // Very small window, threshold at 800 tokens
                contextWindowMax = 1000,
                thresholdPercentage = 0.8,
            )
        // Each message ~250 tokens (1000 chars / 4), 5 messages = ~1250 tokens > 800
        val messages = makeMessages(5, contentSize = 1000)
        assertTrue(manager.needsCompression(messages))
    }

    @Test
    fun `needsCompression respects custom threshold`() {
        val manager =
            ContextManager(
                contextWindowMax = 1000,
                // 50% = 500 tokens
                thresholdPercentage = 0.5,
            )
        // 3 messages of 800 chars each = ~600 tokens > 500
        val messages = makeMessages(3, contentSize = 800)
        assertTrue(manager.needsCompression(messages))
    }

    @Test
    fun `compress preserves AGENTS md first message`() =
        runTest {
            val summaryText = "Summary of prior conversation."
            val fakeLlm = FakeSummaryLlmClient(summaryText)
            val manager =
                ContextManager(
                    contextWindowMax = 1000,
                    thresholdPercentage = 0.8,
                    llmClient = fakeLlm,
                )

            val agentsMdMessage =
                Message(
                    role = Role.USER,
                    content = "Project instructions from AGENTS.md:\n\nBuild with gradle.",
                )
            val messages = mutableListOf(agentsMdMessage)
            messages.addAll(makeMessages(10, contentSize = 200))

            val compressed = manager.compress(messages)
            // First message should still be the AGENTS.md message
            assertEquals(agentsMdMessage.content, compressed.first().content)
            assertEquals(Role.USER, compressed.first().role)
        }

    @Test
    fun `compress preserves most recent user message`() =
        runTest {
            val summaryText = "Summary of conversation."
            val fakeLlm = FakeSummaryLlmClient(summaryText)
            val manager =
                ContextManager(
                    contextWindowMax = 1000,
                    thresholdPercentage = 0.8,
                    llmClient = fakeLlm,
                )

            val messages = makeMessages(10, contentSize = 200).toMutableList()
            val lastUserMessage = Message(role = Role.USER, content = "What is the latest status?")
            messages.add(lastUserMessage)

            val compressed = manager.compress(messages)
            // Last message should be the most recent user message
            assertEquals(lastUserMessage.content, compressed.last().content)
        }

    @Test
    fun `compress preserves active tool call results at end`() =
        runTest {
            val summaryText = "Summary of conversation."
            val fakeLlm = FakeSummaryLlmClient(summaryText)
            val manager =
                ContextManager(
                    contextWindowMax = 1000,
                    thresholdPercentage = 0.8,
                    llmClient = fakeLlm,
                )

            val messages = makeMessages(8, contentSize = 200).toMutableList()
            val toolCallMessage =
                Message(
                    role = Role.MODEL,
                    toolCalls =
                        listOf(
                            ToolCallContent(name = "bash", arguments = JsonObject(mapOf("command" to JsonPrimitive("ls")))),
                        ),
                )
            val toolResponseMessage =
                Message(
                    role = Role.USER,
                    toolResponses =
                        listOf(
                            ToolResponseContent(
                                name = "bash",
                                response = JsonObject(mapOf("output" to JsonPrimitive("file1.kt\nfile2.kt"))),
                            ),
                        ),
                )
            messages.add(toolCallMessage)
            messages.add(toolResponseMessage)

            val compressed = manager.compress(messages)
            // Tool call and response should be preserved at the end
            val lastTwo = compressed.takeLast(2)
            assertTrue(lastTwo[0].toolCalls.isNotEmpty())
            assertTrue(lastTwo[1].toolResponses.isNotEmpty())
        }

    @Test
    fun `compress replaces older messages with summary`() =
        runTest {
            val summaryText = "The user asked about Kotlin coroutines and I explained async/await patterns."
            val fakeLlm = FakeSummaryLlmClient(summaryText)
            val manager =
                ContextManager(
                    contextWindowMax = 1000,
                    thresholdPercentage = 0.8,
                    llmClient = fakeLlm,
                )

            val messages = makeMessages(10, contentSize = 200)
            val compressed = manager.compress(messages)

            // Should be fewer messages than original
            assertTrue(compressed.size < messages.size)
            // Should contain a summary message
            val summaryMessage = compressed.find { it.content.contains("Summary of prior conversation") }
            assertTrue(summaryMessage != null)
            assertTrue(summaryMessage!!.content.contains(summaryText))
        }

    @Test
    fun `compress uses LLM to generate summary`() =
        runTest {
            val summaryText = "Discussed project architecture."
            val fakeLlm = FakeSummaryLlmClient(summaryText)
            val manager =
                ContextManager(
                    contextWindowMax = 1000,
                    thresholdPercentage = 0.8,
                    llmClient = fakeLlm,
                )

            val messages = makeMessages(10, contentSize = 200)
            manager.compress(messages)

            // Verify the LLM was called for summarization
            assertTrue(fakeLlm.wasCalled)
            // Verify the prompt asked for a summary
            assertTrue(fakeLlm.lastPrompt.contains("summar", ignoreCase = true))
        }

    @Test
    fun `compress handles very short conversation without error`() =
        runTest {
            val fakeLlm = FakeSummaryLlmClient("Summary.")
            val manager =
                ContextManager(
                    contextWindowMax = 1000,
                    thresholdPercentage = 0.8,
                    llmClient = fakeLlm,
                )

            // Only 2 messages — nothing to compress
            val messages =
                listOf(
                    Message(role = Role.USER, content = "Hi"),
                    Message(role = Role.MODEL, content = "Hello!"),
                )
            val compressed = manager.compress(messages)
            // Should return messages as-is since there's nothing meaningful to compress
            assertEquals(messages.size, compressed.size)
        }

    @Test
    fun `compress without llmClient returns messages unchanged`() =
        runTest {
            val manager =
                ContextManager(
                    contextWindowMax = 1000,
                    thresholdPercentage = 0.8,
                    llmClient = null,
                )
            val messages = makeMessages(10, contentSize = 200)
            val compressed = manager.compress(messages)
            assertEquals(messages.size, compressed.size)
        }

    /**
     * Fake LLM client that returns a predetermined summary response.
     */
    private class FakeSummaryLlmClient(private val summaryResponse: String) : LlmClient {
        var wasCalled = false
        var lastPrompt = ""

        override suspend fun generateContent(
            messages: List<Message>,
            systemPrompt: String?,
            toolRegistry: ToolRegistry?,
        ): LlmResponse {
            wasCalled = true
            lastPrompt = messages.lastOrNull()?.content ?: ""
            return LlmResponse(text = summaryResponse)
        }

        override fun streamGenerateContent(
            messages: List<Message>,
            systemPrompt: String?,
            toolRegistry: ToolRegistry?,
        ): Flow<LlmResponse> {
            wasCalled = true
            lastPrompt = messages.lastOrNull()?.content ?: ""
            return flowOf(LlmResponse(text = summaryResponse))
        }
    }
}
