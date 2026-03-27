package dev.kotlinagent.llm

import dev.kotlinagent.cli.LlmClient

class ContextManager(
    private val contextWindowMax: Int = 128_000,
    private val thresholdPercentage: Double = 0.8,
    private val llmClient: LlmClient? = null,
) {
    private val charsPerToken = 4

    fun estimateTokens(
        messages: List<Message>,
        systemPrompt: String? = null,
    ): Int {
        var totalChars = 0
        systemPrompt?.let { totalChars += it.length }
        for (msg in messages) {
            totalChars += msg.content.length
            for (tc in msg.toolCalls) {
                totalChars += tc.name.length
                totalChars += tc.arguments.toString().length
            }
            for (tr in msg.toolResponses) {
                totalChars += tr.name.length
                totalChars += tr.response.toString().length
            }
        }
        return totalChars / charsPerToken
    }

    fun needsCompression(
        messages: List<Message>,
        systemPrompt: String? = null,
    ): Boolean {
        val tokenEstimate = estimateTokens(messages, systemPrompt)
        val threshold = (contextWindowMax * thresholdPercentage).toInt()
        return tokenEstimate > threshold
    }

    suspend fun compress(messages: List<Message>): List<Message> {
        if (llmClient == null || messages.size <= 3) return messages

        // Identify preserved sections
        val preserved = mutableListOf<Message>()
        var startOfOldMessages = 0

        // Preserve AGENTS.md message if it's the first message
        if (messages.isNotEmpty() && messages[0].role == Role.USER &&
            messages[0].content.startsWith("Project instructions from AGENTS.md:")
        ) {
            preserved.add(messages[0])
            startOfOldMessages = 1
        }

        // Find tail messages to preserve: recent user message + any trailing tool call/response pairs
        val tailStart = findTailStart(messages)
        val tailMessages = messages.subList(tailStart, messages.size)

        // Messages to summarize are between preserved head and preserved tail
        val toSummarize = messages.subList(startOfOldMessages, tailStart)
        if (toSummarize.isEmpty()) return messages

        // Generate summary via LLM
        val summaryText = generateSummary(toSummarize)

        // Build compressed conversation
        val result = mutableListOf<Message>()
        result.addAll(preserved)
        result.add(
            Message(
                role = Role.USER,
                content = "[Summary of prior conversation]\n$summaryText",
            ),
        )
        result.addAll(tailMessages)
        return result
    }

    private fun findTailStart(messages: List<Message>): Int {
        // Walk backwards from the end, preserving:
        // 1. Trailing tool call + response pairs
        // 2. The most recent user text message
        var i = messages.size - 1

        // Preserve trailing tool response + tool call pairs
        while (i >= 1 &&
            messages[i].toolResponses.isNotEmpty() &&
            messages[i - 1].toolCalls.isNotEmpty()
        ) {
            i -= 2
        }

        // Preserve the most recent user text message
        if (i >= 0 && messages[i].role == Role.USER && messages[i].content.isNotEmpty()) {
            return i
        }

        // If we walked past tool pairs but didn't find a user text message,
        // just preserve from the tool pairs
        return i + 1
    }

    private suspend fun generateSummary(messages: List<Message>): String {
        val conversationText =
            buildString {
                for (msg in messages) {
                    val role = if (msg.role == Role.USER) "User" else "Assistant"
                    if (msg.content.isNotEmpty()) {
                        appendLine("$role: ${msg.content}")
                    }
                    for (tc in msg.toolCalls) {
                        appendLine("Assistant called tool: ${tc.name}(${tc.arguments})")
                    }
                    for (tr in msg.toolResponses) {
                        appendLine("Tool ${tr.name} returned: ${tr.response}")
                    }
                }
            }

        val summaryPrompt =
            buildString {
                appendLine("Please summarize the following conversation concisely.")
                appendLine("Preserve key decisions, file paths, code changes, and important context.")
                appendLine("Be brief but complete.")
                appendLine()
                appendLine(conversationText)
            }

        val response =
            llmClient!!.generateContent(
                messages = listOf(Message(role = Role.USER, content = summaryPrompt)),
                systemPrompt = "You are a conversation summarizer. Produce a concise summary.",
            )
        return response.text
    }
}
