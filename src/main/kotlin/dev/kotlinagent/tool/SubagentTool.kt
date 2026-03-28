package dev.kotlinagent.tool

import dev.kotlinagent.cli.LlmClient
import dev.kotlinagent.cli.SessionRunner
import dev.kotlinagent.config.AgentConfig
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

class SubagentTool(
    private val config: AgentConfig,
    private val llmClient: LlmClient,
    private val parentToolRegistry: ToolRegistry,
    private val currentDepth: Int = 0,
) : Tool {
    override val name = "subagent"
    override val description =
        "Spawn an independent sub-agent to handle a task. " +
            "The sub-agent has its own conversation context and access to the same tools."
    override val parameters =
        ToolParameters(
            properties =
                mapOf(
                    "prompt" to
                        ToolProperty(
                            type = "string",
                            description = "The task or prompt for the sub-agent to execute",
                        ),
                ),
            required = listOf("prompt"),
        )

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val prompt =
            arguments["prompt"]?.jsonPrimitive?.content
                ?: return ToolResult(
                    output = "Missing required argument: prompt",
                    isError = true,
                )

        if (currentDepth >= config.maxSubagentDepth) {
            return ToolResult(
                output =
                    "Subagent nesting depth limit exceeded " +
                        "(current: $currentDepth, max: ${config.maxSubagentDepth})",
                isError = true,
            )
        }

        return try {
            val childRegistry = buildChildRegistry()
            val output = StringBuilder()
            val runner =
                SessionRunner(
                    config = config,
                    llmClient = llmClient,
                    toolRegistry = childRegistry,
                    outputWriter = { output.append(it) },
                    headless = true,
                )

            runner.runHeadless(prompt)
            ToolResult(output = output.toString())
        } catch (e: Exception) {
            ToolResult(
                output = "Subagent failed: ${e.message}",
                isError = true,
            )
        }
    }

    private fun buildChildRegistry(): ToolRegistry {
        val childRegistry = ToolRegistry()
        for (tool in parentToolRegistry.all()) {
            if (tool.name == "subagent") {
                // Re-register subagent with incremented depth
                childRegistry.register(
                    SubagentTool(
                        config = config,
                        llmClient = llmClient,
                        parentToolRegistry = parentToolRegistry,
                        currentDepth = currentDepth + 1,
                    ),
                )
            } else {
                childRegistry.register(tool)
            }
        }
        // If parent didn't have a subagent tool, add one at incremented depth
        if (!parentToolRegistry.has("subagent")) {
            childRegistry.register(
                SubagentTool(
                    config = config,
                    llmClient = llmClient,
                    parentToolRegistry = parentToolRegistry,
                    currentDepth = currentDepth + 1,
                ),
            )
        }
        return childRegistry
    }
}
