package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.ToolCall
import dev.kotlinagent.llm.UsageMetadata
import dev.kotlinagent.tool.Tool
import dev.kotlinagent.tool.ToolParameters
import dev.kotlinagent.tool.ToolRegistry
import dev.kotlinagent.tool.ToolResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionRunnerPermissionTest {
    private fun makeFakeLlm(toolCallName: String): FakeLlmClient {
        var callCount = 0
        return FakeLlmClient(
            responseProvider = {
                callCount++
                if (callCount == 1) {
                    LlmResponse(
                        text = "",
                        toolCalls =
                            listOf(
                                ToolCall(
                                    name = toolCallName,
                                    arguments = JsonObject(mapOf("cmd" to JsonPrimitive("echo hi"))),
                                ),
                            ),
                        usageMetadata = UsageMetadata(promptTokenCount = 10, candidatesTokenCount = 5, totalTokenCount = 15),
                    )
                } else {
                    LlmResponse(
                        text = "Done",
                        usageMetadata = UsageMetadata(promptTokenCount = 5, candidatesTokenCount = 3, totalTokenCount = 8),
                    )
                }
            },
        )
    }

    private fun makeRegistry(): ToolRegistry {
        val registry = ToolRegistry()
        registry.register(
            object : Tool {
                override val name = "bash"
                override val description = "Run shell commands"
                override val parameters = ToolParameters(emptyMap())

                override suspend fun execute(arguments: JsonObject): ToolResult = ToolResult(output = "executed")
            },
        )
        return registry
    }

    @Test
    fun `auto-allow tool executes without prompting`() =
        runTest {
            val output = mutableListOf<String>()
            val config = AgentConfig(apiKey = "test", permissionModes = mapOf("bash" to "allow"))
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = makeFakeLlm("bash"),
                    toolRegistry = makeRegistry(),
                    outputWriter = { output.add(it) },
                    headless = true,
                )

            runner.runHeadless("run something")

            assertTrue(output.any { it.contains("Done") })
        }

    @Test
    fun `denied tool returns denial message to model without executing`() =
        runTest {
            val output = mutableListOf<String>()
            val config = AgentConfig(apiKey = "test", permissionModes = mapOf("bash" to "deny"))
            val fakeLlm = makeFakeLlm("bash")
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = fakeLlm,
                    toolRegistry = makeRegistry(),
                    outputWriter = { output.add(it) },
                    headless = false,
                )

            runner.runHeadless("run something")

            // The second LLM call should exist (model gets denial and responds)
            assertEquals(2, fakeLlm.calls.size)
            // Check that denial message was sent back in tool response
            val secondCall = fakeLlm.calls[1]
            val toolResponseMsg = secondCall.find { it.toolResponses.isNotEmpty() }
            assertTrue(toolResponseMsg != null)
            val responseJson = toolResponseMsg!!.toolResponses[0].response.toString()
            assertTrue(responseJson.contains("denied"))
        }

    @Test
    fun `prompt mode with user approval executes tool`() =
        runTest {
            val output = mutableListOf<String>()
            val config = AgentConfig(apiKey = "test", permissionModes = mapOf("bash" to "ask"))
            val promptInputs = mutableListOf("y")
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = makeFakeLlm("bash"),
                    toolRegistry = makeRegistry(),
                    outputWriter = { output.add(it) },
                    headless = false,
                    permissionPrompter = { _, _ ->
                        promptInputs.removeFirst() == "y"
                    },
                )

            runner.runHeadless("run something")

            assertTrue(output.any { it.contains("Done") })
        }

    @Test
    fun `prompt mode with user denial blocks tool`() =
        runTest {
            val output = mutableListOf<String>()
            val config = AgentConfig(apiKey = "test", permissionModes = mapOf("bash" to "ask"))
            val fakeLlm = makeFakeLlm("bash")
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = fakeLlm,
                    toolRegistry = makeRegistry(),
                    outputWriter = { output.add(it) },
                    headless = false,
                    permissionPrompter = { _, _ -> false },
                )

            runner.runHeadless("run something")

            assertEquals(2, fakeLlm.calls.size)
            val secondCall = fakeLlm.calls[1]
            val toolResponseMsg = secondCall.find { it.toolResponses.isNotEmpty() }
            assertTrue(toolResponseMsg != null)
            val responseJson = toolResponseMsg!!.toolResponses[0].response.toString()
            assertTrue(responseJson.contains("denied"))
        }

    @Test
    fun `headless mode auto-allows all tools regardless of config`() =
        runTest {
            val output = mutableListOf<String>()
            val config = AgentConfig(apiKey = "test", permissionModes = mapOf("bash" to "deny"))
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = makeFakeLlm("bash"),
                    toolRegistry = makeRegistry(),
                    outputWriter = { output.add(it) },
                    headless = true,
                )

            runner.runHeadless("run something")

            // Tool should execute despite deny config because headless mode
            assertTrue(output.any { it.contains("Done") })
        }

    @Test
    fun `unknown tool permission defaults to prompt`() =
        runTest {
            val config = AgentConfig(apiKey = "test", permissionModes = emptyMap())
            val promptCalled = mutableListOf<String>()
            val fakeLlm = makeFakeLlm("bash")
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = fakeLlm,
                    toolRegistry = makeRegistry(),
                    outputWriter = {},
                    headless = false,
                    permissionPrompter = { toolName, _ ->
                        promptCalled.add(toolName)
                        true
                    },
                )

            runner.runHeadless("run something")

            assertEquals(listOf("bash"), promptCalled)
        }
}
