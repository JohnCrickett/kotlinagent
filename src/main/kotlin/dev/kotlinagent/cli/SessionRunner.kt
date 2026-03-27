package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.Role
import dev.kotlinagent.llm.TokenTracker
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach

class SessionRunner(
    private val config: AgentConfig,
    private val llmClient: LlmClient,
    private val outputWriter: (String) -> Unit = { print(it) },
    private val systemPrompt: String = "You are a helpful coding assistant.",
    val tokenTracker: TokenTracker =
        TokenTracker(
            inputTokenRate = config.inputTokenRate,
            outputTokenRate = config.outputTokenRate,
        ),
) {
    private val conversationHistory = mutableListOf<Message>()

    suspend fun runHeadless(prompt: String) {
        conversationHistory.add(Message(role = Role.USER, content = prompt))

        val response = llmClient.generateContent(conversationHistory, systemPrompt)
        outputWriter(response.text)

        tokenTracker.recordUsage(response.usageMetadata)
    }

    suspend fun runInteractive(inputReader: () -> String?) {
        while (true) {
            val input = inputReader() ?: break
            if (input.isBlank()) continue
            val trimmed = input.trim().lowercase()
            if (trimmed in listOf("exit", "/exit", "/quit")) break

            conversationHistory.add(Message(role = Role.USER, content = input))

            val fullResponse = StringBuilder()
            llmClient.streamGenerateContent(conversationHistory, systemPrompt)
                .onEach { chunk ->
                    outputWriter(chunk.text)
                    fullResponse.append(chunk.text)
                    tokenTracker.recordUsage(chunk.usageMetadata)
                }
                .collect()

            outputWriter("\n")
            conversationHistory.add(Message(role = Role.MODEL, content = fullResponse.toString()))

            outputWriter(tokenTracker.formatSessionStats(config.model) + "\n")
        }
    }
}
