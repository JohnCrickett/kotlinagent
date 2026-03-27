package dev.kotlinagent.llm

import kotlinx.serialization.json.JsonObject

enum class Role {
    USER,
    MODEL,
    ;

    fun toApi(): String = name.lowercase()
}

data class ToolCallContent(
    val name: String,
    val arguments: JsonObject = JsonObject(emptyMap()),
)

data class ToolResponseContent(
    val name: String,
    val response: JsonObject,
)

data class Message(
    val role: Role,
    val content: String = "",
    val toolCalls: List<ToolCallContent> = emptyList(),
    val toolResponses: List<ToolResponseContent> = emptyList(),
)
