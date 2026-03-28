package dev.kotlinagent.mcp

import dev.kotlinagent.config.McpServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter

class McpServer(
    private val config: McpServerConfig,
    private val json: Json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        },
) : McpServerInterface {
    val name: String get() = config.name

    private var process: Process? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null
    private var nextId = 1

    suspend fun launch() {
        withContext(Dispatchers.IO) {
            val command = mutableListOf(config.command) + config.args
            val processBuilder = ProcessBuilder(command)
            processBuilder.redirectErrorStream(false)

            if (config.env.isNotEmpty()) {
                processBuilder.environment().putAll(config.env)
            }

            val proc =
                try {
                    processBuilder.start()
                } catch (e: Exception) {
                    throw McpException("Failed to start MCP server '${config.name}': ${e.message}", e)
                }

            // Check if process died immediately
            if (!proc.isAlive) {
                throw McpException(
                    "MCP server '${config.name}' exited immediately with code ${proc.exitValue()}",
                )
            }

            process = proc
            reader = BufferedReader(InputStreamReader(proc.inputStream))
            writer = BufferedWriter(OutputStreamWriter(proc.outputStream))

            // Send initialize request
            val initResult =
                sendRequest(
                    "initialize",
                    buildJsonObject {
                        put("protocolVersion", "2024-11-05")
                        put(
                            "capabilities",
                            JsonObject(emptyMap()),
                        )
                        put(
                            "clientInfo",
                            buildJsonObject {
                                put("name", "kotlin-agent")
                                put("version", "0.1.0")
                            },
                        )
                    },
                )

            if (initResult == null) {
                proc.destroyForcibly()
                throw McpException("MCP server '${config.name}' did not respond to initialize")
            }

            // Send initialized notification
            sendNotification("notifications/initialized")
        }
    }

    suspend fun discoverTools(): List<McpToolInfo> {
        val result =
            sendRequest("tools/list")
                ?: throw McpException("MCP server '${config.name}' did not respond to tools/list")

        val toolsArray =
            result.jsonObject["tools"]?.jsonArray
                ?: return emptyList()

        return toolsArray.map { element ->
            json.decodeFromJsonElement(McpToolInfo.serializer(), element)
        }
    }

    override suspend fun callTool(
        name: String,
        arguments: JsonObject,
    ): JsonObject {
        val result =
            sendRequest(
                "tools/call",
                buildJsonObject {
                    put("name", name)
                    put("arguments", arguments)
                },
            ) ?: throw McpException("MCP server '${config.name}' did not respond to tools/call for '$name'")

        return result.jsonObject
    }

    suspend fun shutdown() {
        withContext(Dispatchers.IO) {
            val proc = process ?: return@withContext
            try {
                // Try graceful shutdown
                val shutdownResult =
                    withTimeoutOrNull(5000L) {
                        sendRequest("shutdown")
                    }
                if (shutdownResult != null) {
                    // Wait briefly for process to exit
                    withTimeoutOrNull(2000L) {
                        withContext(Dispatchers.IO) {
                            proc.waitFor()
                        }
                    }
                }
            } catch (_: Exception) {
                // Ignore errors during shutdown
            } finally {
                if (proc.isAlive) {
                    proc.destroyForcibly()
                }
                reader?.close()
                writer?.close()
                process = null
                reader = null
                writer = null
            }
        }
    }

    fun isRunning(): Boolean = process?.isAlive == true

    private suspend fun sendRequest(
        method: String,
        params: JsonObject? = null,
    ): JsonObject? {
        return withContext(Dispatchers.IO) {
            val w = writer ?: throw McpException("MCP server '${config.name}' is not running")
            val r = reader ?: throw McpException("MCP server '${config.name}' is not running")

            val id = nextId++
            val request = JsonRpcRequest(id = id, method = method, params = params)
            val requestJson = json.encodeToString(JsonRpcRequest.serializer(), request)

            w.write(requestJson)
            w.newLine()
            w.flush()

            val responseLine =
                r.readLine()
                    ?: throw McpException("MCP server '${config.name}' closed connection")

            val response = json.decodeFromString(JsonRpcResponse.serializer(), responseLine)
            if (response.error != null) {
                throw McpException(
                    "MCP server '${config.name}' returned error: ${response.error.message} (code: ${response.error.code})",
                )
            }

            response.result?.jsonObject
        }
    }

    private suspend fun sendNotification(
        method: String,
        params: JsonObject? = null,
    ) {
        withContext(Dispatchers.IO) {
            val w = writer ?: throw McpException("MCP server '${config.name}' is not running")
            val notification = JsonRpcNotification(method = method, params = params)
            val notificationJson = json.encodeToString(JsonRpcNotification.serializer(), notification)
            w.write(notificationJson)
            w.newLine()
            w.flush()
        }
    }
}
