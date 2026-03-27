package dev.kotlinagent.llm

import dev.kotlinagent.cli.LlmClient
import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.tool.ToolRegistry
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
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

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
        toolRegistry: ToolRegistry?,
    ): LlmResponse {
        val request = buildRequest(messages, systemPrompt, toolRegistry)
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
        toolRegistry: ToolRegistry?,
    ): Flow<LlmResponse> =
        flow {
            val request = buildRequest(messages, systemPrompt, toolRegistry)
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

    internal fun buildRequest(
        messages: List<Message>,
        systemPrompt: String?,
        toolRegistry: ToolRegistry? = null,
    ): GeminiRequest {
        val contents =
            messages.map { msg ->
                val parts = mutableListOf<GeminiPart>()

                if (msg.content.isNotEmpty()) {
                    parts.add(GeminiPart(text = msg.content))
                }

                msg.toolCalls.forEach { tc ->
                    parts.add(
                        GeminiPart(
                            functionCall = GeminiFunctionCall(name = tc.name, args = tc.arguments),
                        ),
                    )
                }

                msg.toolResponses.forEach { tr ->
                    parts.add(
                        GeminiPart(
                            functionResponse = GeminiFunctionResponse(name = tr.name, response = tr.response),
                        ),
                    )
                }

                GeminiContent(role = msg.role.toApi(), parts = parts)
            }

        val systemInstruction =
            systemPrompt?.let {
                GeminiContent(parts = listOf(GeminiPart(text = it)))
            }

        val tools = buildToolDeclarations(toolRegistry)

        return GeminiRequest(
            contents = contents,
            systemInstruction = systemInstruction,
            tools = tools,
        )
    }

    private fun buildToolDeclarations(toolRegistry: ToolRegistry?): List<GeminiToolDeclaration>? {
        if (toolRegistry == null) return null
        val allTools = toolRegistry.all()
        if (allTools.isEmpty()) return null

        val declarations =
            allTools.map { tool ->
                val schema =
                    if (tool.parameters.properties.isNotEmpty()) {
                        GeminiSchema(
                            type = "object",
                            properties =
                                tool.parameters.properties.mapValues { (_, prop) ->
                                    GeminiPropertySchema(
                                        type = prop.type,
                                        description = prop.description,
                                        enum = prop.enum,
                                    )
                                },
                            required = tool.parameters.required,
                        )
                    } else {
                        null
                    }

                GeminiFunctionDeclaration(
                    name = tool.name,
                    description = tool.description,
                    parameters = schema,
                )
            }

        return listOf(GeminiToolDeclaration(functionDeclarations = declarations))
    }

    private fun toLlmResponse(response: GeminiResponse): LlmResponse {
        val parts = response.candidates.firstOrNull()?.content?.parts ?: emptyList()

        val text = parts.mapNotNull { it.text }.joinToString("")

        val toolCalls =
            parts.mapNotNull { part ->
                part.functionCall?.let { fc ->
                    ToolCall(name = fc.name, arguments = fc.args)
                }
            }

        return LlmResponse(
            text = text,
            usageMetadata = response.usageMetadata,
            toolCalls = toolCalls,
        )
    }
}
