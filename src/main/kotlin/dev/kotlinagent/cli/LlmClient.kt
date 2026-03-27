package dev.kotlinagent.cli

import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.Message
import kotlinx.coroutines.flow.Flow

interface LlmClient {
    suspend fun generateContent(
        messages: List<Message>,
        systemPrompt: String? = null,
    ): LlmResponse

    fun streamGenerateContent(
        messages: List<Message>,
        systemPrompt: String? = null,
    ): Flow<LlmResponse>
}
