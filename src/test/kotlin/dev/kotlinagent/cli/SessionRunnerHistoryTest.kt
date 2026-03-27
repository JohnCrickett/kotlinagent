package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.Role
import dev.kotlinagent.llm.UsageMetadata
import dev.kotlinagent.session.SessionStore
import dev.kotlinagent.tool.ToolRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SessionRunnerHistoryTest {
    @TempDir
    lateinit var tempDir: Path

    private val config = AgentConfig(apiKey = "test-key")
    private val usage = UsageMetadata(promptTokenCount = 10, candidatesTokenCount = 5, totalTokenCount = 15)

    private fun fakeLlm(response: LlmResponse = LlmResponse(text = "Hello!", usageMetadata = usage)) =
        object : LlmClient {
            val calls = mutableListOf<List<Message>>()

            override suspend fun generateContent(
                messages: List<Message>,
                systemPrompt: String?,
                toolRegistry: ToolRegistry?,
            ): LlmResponse {
                calls.add(messages.toList())
                return response
            }

            override fun streamGenerateContent(
                messages: List<Message>,
                systemPrompt: String?,
                toolRegistry: ToolRegistry?,
            ): Flow<LlmResponse> {
                calls.add(messages.toList())
                return flowOf(response)
            }
        }

    @Test
    fun `interactive session saves history on exit`() =
        runTest {
            val store = SessionStore(tempDir)
            val llm = fakeLlm()
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = llm,
                    outputWriter = {},
                    sessionStore = store,
                )

            val inputs = mutableListOf("Hi there", "exit")
            runner.runInteractive { inputs.removeFirstOrNull() }

            val sessions = store.list()
            assertEquals(1, sessions.size)
            assertEquals("Hi there", sessions[0].firstUserMessage)
        }

    @Test
    fun `headless session saves history on completion`() =
        runTest {
            val store = SessionStore(tempDir)
            val llm = fakeLlm(LlmResponse(text = "Response", usageMetadata = usage))
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = llm,
                    outputWriter = {},
                    sessionStore = store,
                )

            runner.runHeadless("Tell me a joke")

            val sessions = store.list()
            assertEquals(1, sessions.size)
        }

    @Test
    fun `resume loads previous session messages`() =
        runTest {
            val store = SessionStore(tempDir)
            val originalMessages =
                listOf(
                    Message(role = Role.USER, content = "What is 2+2?"),
                    Message(role = Role.MODEL, content = "4"),
                )
            val sessionId = store.save(originalMessages)

            val llm = fakeLlm(LlmResponse(text = "Continued", usageMetadata = usage))
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = llm,
                    outputWriter = {},
                    sessionStore = store,
                    resumeSessionId = sessionId,
                )

            val inputs = mutableListOf("What about 3+3?", "exit")
            runner.runInteractive { inputs.removeFirstOrNull() }

            // The LLM should have received the prior history plus the new message
            assertNotNull(llm.calls.firstOrNull())
            val firstCall = llm.calls[0]
            assertTrue(firstCall.size >= 3, "Expected prior history + new message, got ${firstCall.size}")
            assertEquals("What is 2+2?", firstCall[0].content)
            assertEquals("4", firstCall[1].content)
            assertEquals("What about 3+3?", firstCall[2].content)
        }

    @Test
    fun `session not saved when no messages exchanged`() =
        runTest {
            val store = SessionStore(tempDir)
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = fakeLlm(),
                    outputWriter = {},
                    sessionStore = store,
                )

            runner.runInteractive { null }

            assertEquals(0, store.list().size)
        }
}
