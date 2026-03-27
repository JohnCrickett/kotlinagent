package dev.kotlinagent.cli

import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.Message
import dev.kotlinagent.tool.ToolRegistry
import kotlinx.coroutines.flow.Flow

interface LlmClient {
    suspend fun generateContent(
        messages: List<Message>,
        systemPrompt: String? = null,
        toolRegistry: ToolRegistry? = null,
    ): LlmResponse

    fun streamGenerateContent(
        messages: List<Message>,
        systemPrompt: String? = null,
        toolRegistry: ToolRegistry? = null,
    ): Flow<LlmResponse>
}
