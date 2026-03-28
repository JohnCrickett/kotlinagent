package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.ContextManager
import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.Role
import dev.kotlinagent.llm.TokenTracker
import dev.kotlinagent.llm.ToolCall
import dev.kotlinagent.llm.ToolCallContent
import dev.kotlinagent.llm.ToolResponseContent
import dev.kotlinagent.session.SessionStore
import dev.kotlinagent.skill.SkillLoader
import dev.kotlinagent.tool.PermissionChecker
import dev.kotlinagent.tool.PermissionResult
import dev.kotlinagent.tool.ToolRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class SessionRunner(
    private val config: AgentConfig,
    private val llmClient: LlmClient,
    private val toolRegistry: ToolRegistry = ToolRegistry(),
    private val outputWriter: (String) -> Unit = { print(it) },
    private val systemPrompt: String = "You are a helpful coding assistant.",
    val tokenTracker: TokenTracker =
        TokenTracker(
            inputTokenRate = config.inputTokenRate,
            outputTokenRate = config.outputTokenRate,
        ),
    private val headless: Boolean = false,
    private val permissionPrompter: (toolName: String, arguments: JsonObject) -> Boolean = { _, _ -> true },
    private val agentsMdContent: String? = null,
    private val sessionStore: SessionStore? = null,
    private val resumeSessionId: String? = null,
    private val skillLoader: SkillLoader? = null,
) {
    private val conversationHistory = mutableListOf<Message>()
    private var agentsMdInjected = false
    private val permissionChecker = PermissionChecker(config, headless)
    private val contextManager =
        ContextManager(
            contextWindowMax = config.contextWindowMax,
            thresholdPercentage = config.contextWindowWarningThreshold,
            llmClient = llmClient,
        )

    private fun effectiveSystemPrompt(): String {
        val skillList = skillLoader?.formatSkillList() ?: ""
        return if (skillList.isNotEmpty()) {
            "$systemPrompt\n\nAvailable skills:\n$skillList"
        } else {
            systemPrompt
        }
    }

    init {
        if (resumeSessionId != null && sessionStore != null) {
            val loaded = sessionStore.load(resumeSessionId)
            if (loaded != null) {
                conversationHistory.addAll(loaded.messages)
            }
        }
    }

    private fun injectAgentsMd() {
        if (!agentsMdInjected && agentsMdContent != null) {
            conversationHistory.add(
                0,
                Message(
                    role = Role.USER,
                    content = "Project instructions from AGENTS.md:\n\n$agentsMdContent",
                ),
            )
            agentsMdInjected = true
        }
    }

    suspend fun runHeadless(prompt: String) {
        injectAgentsMd()
        conversationHistory.add(Message(role = Role.USER, content = prompt))

        while (true) {
            compressIfNeeded()
            val response = llmClient.generateContent(conversationHistory, effectiveSystemPrompt(), toolRegistry)
            tokenTracker.recordUsage(response.usageMetadata)

            if (response.toolCalls.isEmpty()) {
                outputWriter(response.text)
                break
            }

            executeToolCalls(response.toolCalls)
        }
        saveSession()
    }

    suspend fun runInteractive(inputReader: () -> String?) {
        injectAgentsMd()
        while (true) {
            val input = inputReader() ?: break
            if (input.isBlank()) continue
            val trimmed = input.trim().lowercase()
            if (trimmed in listOf("exit", "/exit", "/quit")) break

            // Handle skill invocation
            if (trimmed.startsWith("/") && skillLoader != null) {
                val skillName = trimmed.removePrefix("/")
                val skill = skillLoader.getSkill(skillName)
                if (skill != null) {
                    conversationHistory.add(Message(role = Role.USER, content = skill.prompt))
                } else {
                    outputWriter(Ansi.red("Unknown skill: /$skillName") + "\n")
                    continue
                }
            } else if (trimmed.startsWith("/") && skillLoader == null) {
                outputWriter(Ansi.red("Unknown skill: $trimmed") + "\n")
                continue
            } else {
                conversationHistory.add(Message(role = Role.USER, content = input))
            }

            // Agentic loop: keep calling LLM until it returns text without tool calls
            while (true) {
                compressIfNeeded()
                val chunks = llmClient.streamGenerateContent(conversationHistory, effectiveSystemPrompt(), toolRegistry).toList()
                val fullText = StringBuilder()
                val allToolCalls = mutableListOf<ToolCall>()

                for (chunk in chunks) {
                    if (chunk.text.isNotEmpty()) {
                        outputWriter(chunk.text)
                        fullText.append(chunk.text)
                    }
                    allToolCalls.addAll(chunk.toolCalls)
                    tokenTracker.recordUsage(chunk.usageMetadata)
                }

                if (allToolCalls.isEmpty()) {
                    outputWriter("\n")
                    conversationHistory.add(Message(role = Role.MODEL, content = fullText.toString()))
                    break
                }

                executeToolCalls(allToolCalls)
            }

            outputWriter(Ansi.dim(tokenTracker.formatSessionStats(config.model)) + "\n")
        }
        saveSession()
    }

    private suspend fun compressIfNeeded() {
        if (contextManager.needsCompression(conversationHistory, systemPrompt)) {
            val compressed = contextManager.compress(conversationHistory)
            conversationHistory.clear()
            conversationHistory.addAll(compressed)
        }
    }

    private fun saveSession() {
        if (sessionStore != null && conversationHistory.isNotEmpty()) {
            try {
                sessionStore.save(conversationHistory)
            } catch (_: Exception) {
                // Session save is best-effort; don't crash on permission or I/O errors
            }
        }
    }

    private suspend fun executeToolCalls(toolCalls: List<ToolCall>) {
        // Add model message with tool calls to history
        conversationHistory.add(
            Message(
                role = Role.MODEL,
                toolCalls =
                    toolCalls.map { tc ->
                        ToolCallContent(name = tc.name, arguments = tc.arguments)
                    },
            ),
        )

        // Execute each tool and collect responses (with permission checks)
        val toolResponses =
            toolCalls.map { tc ->
                if (!headless) {
                    outputWriter(Ansi.dim("  [tool: ${tc.name}]") + "\n")
                }
                val tool = toolRegistry.get(tc.name)
                if (tool == null) {
                    ToolResponseContent(
                        name = tc.name,
                        response =
                            JsonObject(
                                mapOf(
                                    "error" to JsonPrimitive("Unknown tool: ${tc.name}"),
                                ),
                            ),
                    )
                } else {
                    when (permissionChecker.check(tc.name)) {
                        PermissionResult.DENIED -> {
                            ToolResponseContent(
                                name = tc.name,
                                response =
                                    JsonObject(
                                        mapOf(
                                            "error" to JsonPrimitive("Permission denied: tool '${tc.name}' is not allowed"),
                                        ),
                                    ),
                            )
                        }
                        PermissionResult.PROMPT -> {
                            val approved = permissionPrompter(tc.name, tc.arguments)
                            if (approved) {
                                val result = tool.execute(tc.arguments)
                                ToolResponseContent(
                                    name = tc.name,
                                    response =
                                        JsonObject(
                                            mapOf(
                                                "output" to JsonPrimitive(result.output),
                                                "isError" to JsonPrimitive(result.isError),
                                            ),
                                        ),
                                )
                            } else {
                                ToolResponseContent(
                                    name = tc.name,
                                    response =
                                        JsonObject(
                                            mapOf(
                                                "error" to JsonPrimitive("Permission denied: user rejected tool '${tc.name}'"),
                                            ),
                                        ),
                                )
                            }
                        }
                        PermissionResult.ALLOWED -> {
                            val result = tool.execute(tc.arguments)
                            ToolResponseContent(
                                name = tc.name,
                                response =
                                    JsonObject(
                                        mapOf(
                                            "output" to JsonPrimitive(result.output),
                                            "isError" to JsonPrimitive(result.isError),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }

        // Add tool responses to history
        conversationHistory.add(
            Message(
                role = Role.USER,
                toolResponses = toolResponses,
            ),
        )
    }
}
