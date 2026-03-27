package dev.kotlinagent.llm

import dev.kotlinagent.config.AgentConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GeminiClientTest {
    private val json = Json { ignoreUnknownKeys = true }

    private val sampleResponse =
        """
        {
            "candidates": [{
                "content": {
                    "role": "model",
                    "parts": [{"text": "Hello! How can I help you?"}]
                }
            }],
            "usageMetadata": {
                "promptTokenCount": 10,
                "candidatesTokenCount": 8,
                "totalTokenCount": 18
            }
        }
        """.trimIndent()

    @Test
    fun `generateContent sends correct request format`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content = sampleResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val messages =
                listOf(
                    Message(role = Role.USER, content = "Hi there"),
                )

            client.generateContent(messages, systemPrompt = "You are a helpful assistant")

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            val contents = body["contents"]!!.jsonArray
            assertEquals(1, contents.size)

            val userMsg = contents[0].jsonObject
            assertEquals("user", userMsg["role"]!!.jsonPrimitive.content)
            assertEquals(
                "Hi there",
                userMsg["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content,
            )
        }

    @Test
    fun `generateContent includes system prompt`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content = sampleResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            client.generateContent(
                listOf(Message(role = Role.USER, content = "Hello")),
                systemPrompt = "You are a coding assistant",
            )

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            val systemInstruction = body["systemInstruction"]!!.jsonObject
            val parts = systemInstruction["parts"]!!.jsonArray
            assertEquals(
                "You are a coding assistant",
                parts[0].jsonObject["text"]!!.jsonPrimitive.content,
            )
        }

    @Test
    fun `generateContent uses correct API endpoint with model and key`() =
        runTest {
            var capturedUrl: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedUrl = request.url.toString()
                    assertEquals(HttpMethod.Post, request.method)
                    respond(
                        content = sampleResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "my-api-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            client.generateContent(
                listOf(Message(role = Role.USER, content = "test")),
            )

            assertTrue(capturedUrl!!.contains("gemini-2.0-flash"))
            assertTrue(capturedUrl!!.contains("generateContent"))
            assertTrue(capturedUrl!!.contains("key=my-api-key"))
        }

    @Test
    fun `generateContent parses response correctly`() =
        runTest {
            val mockEngine =
                MockEngine {
                    respond(
                        content = sampleResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val response =
                client.generateContent(
                    listOf(Message(role = Role.USER, content = "Hello")),
                )

            assertEquals("Hello! How can I help you?", response.text)
            assertEquals(10, response.usageMetadata?.promptTokenCount)
            assertEquals(8, response.usageMetadata?.candidatesTokenCount)
            assertEquals(18, response.usageMetadata?.totalTokenCount)
        }

    @Test
    fun `generateContent handles multi-turn conversation`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content = sampleResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val messages =
                listOf(
                    Message(role = Role.USER, content = "What is Kotlin?"),
                    Message(role = Role.MODEL, content = "Kotlin is a programming language."),
                    Message(role = Role.USER, content = "Tell me more."),
                )

            client.generateContent(messages)

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            val contents = body["contents"]!!.jsonArray
            assertEquals(3, contents.size)
            assertEquals("user", contents[0].jsonObject["role"]!!.jsonPrimitive.content)
            assertEquals("model", contents[1].jsonObject["role"]!!.jsonPrimitive.content)
            assertEquals("user", contents[2].jsonObject["role"]!!.jsonPrimitive.content)
        }

    @Test
    fun `generateContent throws on API error`() =
        runTest {
            val mockEngine =
                MockEngine {
                    respond(
                        content = """{"error": {"message": "Invalid API key", "code": 401}}""",
                        status = HttpStatusCode.Unauthorized,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "bad-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            assertFailsWith<GeminiApiException> {
                client.generateContent(
                    listOf(Message(role = Role.USER, content = "Hello")),
                )
            }
        }

    @Test
    fun `streamGenerateContent emits text chunks`() =
        runTest {
            val sseResponse =
                buildString {
                    append("data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"Hello\"}]}}]}\n\n")
                    append("data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\" world\"}]}}]}\n\n")
                    append("data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"!\"}]}}],")
                    append("\"usageMetadata\":{\"promptTokenCount\":5,\"candidatesTokenCount\":3,\"totalTokenCount\":8}}\n\n")
                }

            val mockEngine =
                MockEngine { request ->
                    assertTrue(request.url.toString().contains("streamGenerateContent"))
                    assertTrue(request.url.toString().contains("alt=sse"))
                    respond(
                        content = sseResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "text/event-stream"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val chunks =
                client.streamGenerateContent(
                    listOf(Message(role = Role.USER, content = "Hi")),
                ).toList()

            assertEquals(3, chunks.size)
            assertEquals("Hello", chunks[0].text)
            assertEquals(" world", chunks[1].text)
            assertEquals("!", chunks[2].text)
            assertEquals(8, chunks[2].usageMetadata?.totalTokenCount)
        }

    @Test
    fun `generateContent works without system prompt`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content = sampleResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            client.generateContent(
                listOf(Message(role = Role.USER, content = "Hello")),
                systemPrompt = null,
            )

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            assertTrue(body["systemInstruction"] == null)
        }

    @Test
    fun `message model has correct roles`() {
        val userMsg = Message(role = Role.USER, content = "hi")
        val modelMsg = Message(role = Role.MODEL, content = "hello")

        assertEquals(Role.USER, userMsg.role)
        assertEquals(Role.MODEL, modelMsg.role)
        assertEquals("hi", userMsg.content)
        assertEquals("hello", modelMsg.content)
    }
}
