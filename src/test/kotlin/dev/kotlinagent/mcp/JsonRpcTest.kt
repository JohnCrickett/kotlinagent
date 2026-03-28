package dev.kotlinagent.mcp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonRpcTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

    @Test
    fun `request serializes with jsonrpc version`() {
        val request =
            JsonRpcRequest(
                id = 1,
                method = "initialize",
                params =
                    buildJsonObject {
                        put("protocolVersion", "2024-11-05")
                    },
            )
        val serialized = json.encodeToString(JsonRpcRequest.serializer(), request)
        assertTrue(serialized.contains("\"jsonrpc\":\"2.0\""))
        assertTrue(serialized.contains("\"method\":\"initialize\""))
        assertTrue(serialized.contains("\"id\":1"))
    }

    @Test
    fun `request serializes without params when null`() {
        val request = JsonRpcRequest(id = 1, method = "tools/list")
        val serialized = json.encodeToString(JsonRpcRequest.serializer(), request)
        assertTrue(!serialized.contains("\"params\""))
    }

    @Test
    fun `response deserializes result`() {
        val responseJson =
            """
            {
                "jsonrpc": "2.0",
                "id": 1,
                "result": {"tools": []}
            }
            """.trimIndent()
        val response = json.decodeFromString(JsonRpcResponse.serializer(), responseJson)
        assertEquals(1, response.id)
        assertTrue(response.result is JsonObject)
        assertNull(response.error)
    }

    @Test
    fun `response deserializes error`() {
        val responseJson =
            """
            {
                "jsonrpc": "2.0",
                "id": 1,
                "error": {"code": -32601, "message": "Method not found"}
            }
            """.trimIndent()
        val response = json.decodeFromString(JsonRpcResponse.serializer(), responseJson)
        assertEquals(1, response.id)
        assertNull(response.result)
        assertEquals(-32601, response.error?.code)
        assertEquals("Method not found", response.error?.message)
    }

    @Test
    fun `notification has no id`() {
        val notification =
            JsonRpcNotification(
                method = "notifications/initialized",
            )
        val serialized = json.encodeToString(JsonRpcNotification.serializer(), notification)
        assertTrue(serialized.contains("\"jsonrpc\":\"2.0\""))
        assertTrue(serialized.contains("\"method\":\"notifications/initialized\""))
        assertTrue(!serialized.contains("\"id\""))
    }
}
