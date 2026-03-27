package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.Role
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach

class SessionRunner(
    private val config: AgentConfig,
    private val llmClient: LlmClient,
    private val outputWriter: (String) -> Unit = { print(it) },
    private val systemPrompt: String = "You are a helpful coding assistant.",
) {
    private val conversationHistory = mutableListOf<Message>()
    private var totalPromptTokens = 0
    private var totalCompletionTokens = 0

    suspend fun runHeadless(prompt: String) {
        conversationHistory.add(Message(role = Role.USER, content = prompt))

        val response = llmClient.generateContent(conversationHistory, systemPrompt)
        outputWriter(response.text)

        trackUsage(response)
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
                    trackUsage(chunk)
                }
                .collect()

            outputWriter("\n")
            conversationHistory.add(Message(role = Role.MODEL, content = fullResponse.toString()))

            outputWriter(
                StatusLine.format(
                    model = config.model,
                    promptTokens = totalPromptTokens,
                    completionTokens = totalCompletionTokens,
                    cost = 0.0,
                ) + "\n",
            )
        }
    }

    private fun trackUsage(response: LlmResponse) {
        response.usageMetadata?.let {
            totalPromptTokens += it.promptTokenCount
            totalCompletionTokens += it.candidatesTokenCount
        }
    }
}
