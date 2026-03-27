package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.Role
import dev.kotlinagent.llm.UsageMetadata
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionRunnerAgentsMdTest {
    @Test
    fun `headless mode includes agents md as first message`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response =
                        LlmResponse(
                            text = "OK",
                            usageMetadata = UsageMetadata(promptTokenCount = 10, candidatesTokenCount = 5, totalTokenCount = 15),
                        ),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                    agentsMdContent = "## Commands\n- Build: ./gradlew build",
                )

            runner.runHeadless("Help me build")

            val messages = fakeLlm.calls[0]
            assertEquals(2, messages.size)
            assertEquals(Role.USER, messages[0].role)
            assertTrue(messages[0].content.contains("## Commands"))
            assertTrue(messages[0].content.contains("AGENTS.md"))
            assertEquals("Help me build", messages[1].content)
        }

    @Test
    fun `interactive mode includes agents md as first message`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response =
                        LlmResponse(
                            text = "OK",
                            usageMetadata = UsageMetadata(promptTokenCount = 10, candidatesTokenCount = 5, totalTokenCount = 15),
                        ),
                )

            val inputs = mutableListOf("Hello", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                    agentsMdContent = "Build instructions here",
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            val messages = fakeLlm.calls[0]
            assertEquals(Role.USER, messages[0].role)
            assertTrue(messages[0].content.contains("Build instructions here"))
            assertEquals("Hello", messages[1].content)
        }

    @Test
    fun `no agents md content does not inject message`() =
        runTest {
            val fakeLlm =
                FakeLlmClient(
                    response =
                        LlmResponse(
                            text = "OK",
                            usageMetadata = UsageMetadata(promptTokenCount = 10, candidatesTokenCount = 5, totalTokenCount = 15),
                        ),
                )

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                    agentsMdContent = null,
                )

            runner.runHeadless("Help me")

            val messages = fakeLlm.calls[0]
            assertEquals(1, messages.size)
            assertEquals("Help me", messages[0].content)
        }

    @Test
    fun `agents md is only injected once across multiple interactions`() =
        runTest {
            var callCount = 0
            val fakeLlm =
                FakeLlmClient(
                    responseProvider = {
                        callCount++
                        LlmResponse(
                            text = "Response $callCount",
                            usageMetadata = UsageMetadata(promptTokenCount = 5, candidatesTokenCount = 3, totalTokenCount = 8),
                        )
                    },
                )

            val inputs = mutableListOf("First", "Second", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                    agentsMdContent = "Instructions",
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            // Both calls should have agents md as first message
            assertEquals(Role.USER, fakeLlm.calls[0][0].role)
            assertTrue(fakeLlm.calls[0][0].content.contains("Instructions"))

            // Second call should still have agents md as first, not duplicated
            assertEquals(Role.USER, fakeLlm.calls[1][0].role)
            assertTrue(fakeLlm.calls[1][0].content.contains("Instructions"))

            // Count how many messages contain "Instructions" - should be exactly 1
            val agentsMdMessages = fakeLlm.calls[1].count { it.content.contains("Instructions") }
            assertEquals(1, agentsMdMessages)
        }
}
