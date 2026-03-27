package dev.kotlinagent.llm

import dev.kotlinagent.cli.LlmClient
import dev.kotlinagent.config.AgentConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json

class GeminiClient(
    private val config: AgentConfig,
    engine: HttpClientEngine? = null,
) : LlmClient {
    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient: HttpClient =
        if (engine != null) {
            HttpClient(engine) {
                install(ContentNegotiation) {
                    json(this@GeminiClient.json)
                }
            }
        } else {
            HttpClient {
                install(ContentNegotiation) {
                    json(this@GeminiClient.json)
                }
            }
        }

    private val baseUrl = "https://generativelanguage.googleapis.com/v1beta/models"

    override suspend fun generateContent(
        messages: List<Message>,
        systemPrompt: String?,
    ): LlmResponse {
        val request = buildRequest(messages, systemPrompt)
        val url = "$baseUrl/${config.model}:generateContent?key=${config.apiKey}"

        val response =
            httpClient.post(url) {
                contentType(ContentType.Application.Json)
                setBody(request)
            }

        if (response.status.value !in 200..299) {
            throw GeminiApiException(
                "API request failed: ${response.status.value} ${response.bodyAsText()}",
                response.status.value,
            )
        }

        val geminiResponse = json.decodeFromString<GeminiResponse>(response.bodyAsText())
        return toLlmResponse(geminiResponse)
    }

    override fun streamGenerateContent(
        messages: List<Message>,
        systemPrompt: String?,
    ): Flow<LlmResponse> =
        flow {
            val request = buildRequest(messages, systemPrompt)
            val url = "$baseUrl/${config.model}:streamGenerateContent?key=${config.apiKey}&alt=sse"

            val response =
                httpClient.post(url) {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }

            if (response.status.value !in 200..299) {
                throw GeminiApiException(
                    "API request failed: ${response.status.value} ${response.bodyAsText()}",
                    response.status.value,
                )
            }

            val body = response.bodyAsText()
            body.lineSequence()
                .filter { it.startsWith("data: ") }
                .forEach { line ->
                    val data = line.removePrefix("data: ").trim()
                    if (data.isNotEmpty()) {
                        val chunk = json.decodeFromString<GeminiResponse>(data)
                        emit(toLlmResponse(chunk))
                    }
                }
        }

    private fun buildRequest(
        messages: List<Message>,
        systemPrompt: String?,
    ): GeminiRequest {
        val contents =
            messages.map { msg ->
                GeminiContent(
                    role = msg.role.toApi(),
                    parts = listOf(GeminiPart(text = msg.content)),
                )
            }

        val systemInstruction =
            systemPrompt?.let {
                GeminiContent(parts = listOf(GeminiPart(text = it)))
            }

        return GeminiRequest(
            contents = contents,
            systemInstruction = systemInstruction,
        )
    }

    private fun toLlmResponse(response: GeminiResponse): LlmResponse {
        val text =
            response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.mapNotNull { it.text }
                ?.joinToString("") ?: ""

        return LlmResponse(
            text = text,
            usageMetadata = response.usageMetadata,
        )
    }
}
