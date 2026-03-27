package dev.kotlinagent.llm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val tools: List<GeminiToolDeclaration>? = null,
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>,
)

@Serializable
data class GeminiPart(
    val text: String? = null,
    val functionCall: GeminiFunctionCall? = null,
    val functionResponse: GeminiFunctionResponse? = null,
)

@Serializable
data class GeminiFunctionCall(
    val name: String,
    val args: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class GeminiFunctionResponse(
    val name: String,
    val response: JsonObject,
)

@Serializable
data class GeminiToolDeclaration(
    val functionDeclarations: List<GeminiFunctionDeclaration>,
)

@Serializable
data class GeminiFunctionDeclaration(
    val name: String,
    val description: String,
    val parameters: GeminiSchema? = null,
)

@Serializable
data class GeminiSchema(
    val type: String = "object",
    val properties: Map<String, GeminiPropertySchema> = emptyMap(),
    val required: List<String> = emptyList(),
)

@Serializable
data class GeminiPropertySchema(
    val type: String,
    val description: String,
    val enum: List<String>? = null,
)

@Serializable
data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val usageMetadata: UsageMetadata? = null,
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null,
)

@Serializable
data class UsageMetadata(
    val promptTokenCount: Int = 0,
    val candidatesTokenCount: Int = 0,
    val totalTokenCount: Int = 0,
)

data class ToolCall(
    val name: String,
    val arguments: JsonObject = JsonObject(emptyMap()),
)

data class LlmResponse(
    val text: String,
    val usageMetadata: UsageMetadata? = null,
    val toolCalls: List<ToolCall> = emptyList(),
)

class GeminiApiException(message: String, val statusCode: Int) : RuntimeException(message)
