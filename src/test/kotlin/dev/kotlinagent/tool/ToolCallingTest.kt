package dev.kotlinagent.tool

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.GeminiClient
import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.Role
import dev.kotlinagent.llm.ToolCallContent
import dev.kotlinagent.llm.ToolResponseContent
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ToolCallingTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun createMockTool(
        name: String,
        description: String,
        params: ToolParameters = ToolParameters(properties = emptyMap()),
        handler: suspend (JsonObject) -> ToolResult = { ToolResult(output = "ok") },
    ): Tool =
        object : Tool {
            override val name = name
            override val description = description
            override val parameters = params

            override suspend fun execute(arguments: JsonObject): ToolResult = handler(arguments)
        }

    @Test
    fun `tool declarations sent in API request`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"candidates":[{"content":{"role":"model","parts":[{"text":"Hello"}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val registry = ToolRegistry()
            registry.register(
                createMockTool(
                    name = "read_file",
                    description = "Read a file from disk",
                    params =
                        ToolParameters(
                            properties =
                                mapOf(
                                    "path" to ToolProperty(type = "string", description = "File path to read"),
                                ),
                            required = listOf("path"),
                        ),
                ),
            )

            client.generateContent(
                listOf(Message(role = Role.USER, content = "Read my file")),
                toolRegistry = registry,
            )

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            val tools = body["tools"]!!.jsonArray
            assertEquals(1, tools.size)

            val declarations = tools[0].jsonObject["functionDeclarations"]!!.jsonArray
            assertEquals(1, declarations.size)

            val decl = declarations[0].jsonObject
            assertEquals("read_file", decl["name"]!!.jsonPrimitive.content)
            assertEquals("Read a file from disk", decl["description"]!!.jsonPrimitive.content)

            val params = decl["parameters"]!!.jsonObject
            assertEquals("object", params["type"]!!.jsonPrimitive.content)
            val props = params["properties"]!!.jsonObject
            assertEquals("string", props["path"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        }

    @Test
    fun `multiple tool declarations sent in request`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"candidates":[{"content":{"role":"model","parts":[{"text":"ok"}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val registry = ToolRegistry()
            registry.register(createMockTool("tool_a", "Tool A"))
            registry.register(createMockTool("tool_b", "Tool B"))

            client.generateContent(
                listOf(Message(role = Role.USER, content = "test")),
                toolRegistry = registry,
            )

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            val declarations = body["tools"]!!.jsonArray[0].jsonObject["functionDeclarations"]!!.jsonArray
            assertEquals(2, declarations.size)
        }

    @Test
    fun `no tools field when registry is null`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"candidates":[{"content":{"role":"model","parts":[{"text":"ok"}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            client.generateContent(
                listOf(Message(role = Role.USER, content = "Hello")),
                toolRegistry = null,
            )

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            assertTrue(body["tools"] == null)
        }

    @Test
    fun `parse single tool call from response`() =
        runTest {
            val functionCallResponse =
                """
                {
                    "candidates": [{
                        "content": {
                            "role": "model",
                            "parts": [{
                                "functionCall": {
                                    "name": "read_file",
                                    "args": {"path": "/tmp/test.txt"}
                                }
                            }]
                        }
                    }]
                }
                """.trimIndent()

            val mockEngine =
                MockEngine {
                    respond(
                        content = functionCallResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val response =
                client.generateContent(
                    listOf(Message(role = Role.USER, content = "Read my file")),
                )

            assertEquals(1, response.toolCalls.size)
            assertEquals("read_file", response.toolCalls[0].name)
            assertEquals("/tmp/test.txt", response.toolCalls[0].arguments["path"]?.jsonPrimitive?.content)
            assertEquals("", response.text)
        }

    @Test
    fun `parse multiple tool calls from response`() =
        runTest {
            val multiToolResponse =
                """
                {
                    "candidates": [{
                        "content": {
                            "role": "model",
                            "parts": [
                                {
                                    "functionCall": {
                                        "name": "read_file",
                                        "args": {"path": "/tmp/a.txt"}
                                    }
                                },
                                {
                                    "functionCall": {
                                        "name": "read_file",
                                        "args": {"path": "/tmp/b.txt"}
                                    }
                                }
                            ]
                        }
                    }]
                }
                """.trimIndent()

            val mockEngine =
                MockEngine {
                    respond(
                        content = multiToolResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val response =
                client.generateContent(
                    listOf(Message(role = Role.USER, content = "Read both files")),
                )

            assertEquals(2, response.toolCalls.size)
            assertEquals("read_file", response.toolCalls[0].name)
            assertEquals("read_file", response.toolCalls[1].name)
            assertEquals("/tmp/a.txt", response.toolCalls[0].arguments["path"]?.jsonPrimitive?.content)
            assertEquals("/tmp/b.txt", response.toolCalls[1].arguments["path"]?.jsonPrimitive?.content)
        }

    @Test
    fun `response with text and tool call`() =
        runTest {
            val mixedResponse =
                """
                {
                    "candidates": [{
                        "content": {
                            "role": "model",
                            "parts": [
                                {"text": "Let me read that file."},
                                {
                                    "functionCall": {
                                        "name": "read_file",
                                        "args": {"path": "/tmp/test.txt"}
                                    }
                                }
                            ]
                        }
                    }]
                }
                """.trimIndent()

            val mockEngine =
                MockEngine {
                    respond(
                        content = mixedResponse,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val response =
                client.generateContent(
                    listOf(Message(role = Role.USER, content = "Read my file")),
                )

            assertEquals("Let me read that file.", response.text)
            assertEquals(1, response.toolCalls.size)
            assertEquals("read_file", response.toolCalls[0].name)
        }

    @Test
    fun `dispatch tool call to correct handler`() =
        runTest {
            val registry = ToolRegistry()
            var executedWith: JsonObject? = null

            registry.register(
                createMockTool("read_file", "Read a file") { args ->
                    executedWith = args
                    ToolResult(output = "file contents here")
                },
            )

            val toolCall =
                dev.kotlinagent.llm.ToolCall(
                    name = "read_file",
                    arguments = JsonObject(mapOf("path" to JsonPrimitive("/tmp/test.txt"))),
                )

            val tool = registry.get(toolCall.name)
            assertNotNull(tool)

            val result = tool.execute(toolCall.arguments)
            assertEquals("file contents here", result.output)
            assertNotNull(executedWith)
            assertEquals("/tmp/test.txt", executedWith!!["path"]?.jsonPrimitive?.content)
        }

    @Test
    fun `tool call and response messages serialized in request`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"candidates":[{"content":{"role":"model","parts":[{"text":"The file contains hello"}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val messages =
                listOf(
                    Message(role = Role.USER, content = "Read /tmp/test.txt"),
                    Message(
                        role = Role.MODEL,
                        toolCalls =
                            listOf(
                                ToolCallContent(
                                    name = "read_file",
                                    arguments = JsonObject(mapOf("path" to JsonPrimitive("/tmp/test.txt"))),
                                ),
                            ),
                    ),
                    Message(
                        role = Role.USER,
                        toolResponses =
                            listOf(
                                ToolResponseContent(
                                    name = "read_file",
                                    response = JsonObject(mapOf("result" to JsonPrimitive("hello world"))),
                                ),
                            ),
                    ),
                )

            client.generateContent(messages)

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            val contents = body["contents"]!!.jsonArray

            assertEquals(3, contents.size)

            // First message: user text
            val userParts = contents[0].jsonObject["parts"]!!.jsonArray
            assertEquals("Read /tmp/test.txt", userParts[0].jsonObject["text"]!!.jsonPrimitive.content)

            // Second message: model with functionCall
            val modelParts = contents[1].jsonObject["parts"]!!.jsonArray
            val functionCall = modelParts[0].jsonObject["functionCall"]!!.jsonObject
            assertEquals("read_file", functionCall["name"]!!.jsonPrimitive.content)

            // Third message: user with functionResponse
            val responseParts = contents[2].jsonObject["parts"]!!.jsonArray
            val functionResponse = responseParts[0].jsonObject["functionResponse"]!!.jsonObject
            assertEquals("read_file", functionResponse["name"]!!.jsonPrimitive.content)
        }

    @Test
    fun `tool with no parameters omits parameters schema`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"candidates":[{"content":{"role":"model","parts":[{"text":"ok"}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val registry = ToolRegistry()
            registry.register(createMockTool("no_params_tool", "A tool with no params"))

            client.generateContent(
                listOf(Message(role = Role.USER, content = "test")),
                toolRegistry = registry,
            )

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            val decl = body["tools"]!!.jsonArray[0].jsonObject["functionDeclarations"]!!.jsonArray[0].jsonObject
            assertTrue(decl["parameters"] == null)
        }

    @Test
    fun `empty registry does not send tools field`() =
        runTest {
            var capturedBody: String? = null

            val mockEngine =
                MockEngine { request ->
                    capturedBody = (request.body as TextContent).text
                    respond(
                        content =
                            """{"candidates":[{"content":{"role":"model","parts":[{"text":"ok"}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

            val config = AgentConfig(apiKey = "test-key", model = "gemini-2.0-flash")
            val client = GeminiClient(config, mockEngine)

            val registry = ToolRegistry()

            client.generateContent(
                listOf(Message(role = Role.USER, content = "test")),
                toolRegistry = registry,
            )

            val body = json.parseToJsonElement(capturedBody!!).jsonObject
            assertTrue(body["tools"] == null)
        }
}
