package dev.kotlinagent.session

import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.Role
import dev.kotlinagent.llm.ToolCallContent
import dev.kotlinagent.llm.ToolResponseContent
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

@Serializable
data class SerializableMessage(
    val role: String,
    val content: String = "",
    val toolCalls: List<SerializableToolCall> = emptyList(),
    val toolResponses: List<SerializableToolResponse> = emptyList(),
)

@Serializable
data class SerializableToolCall(
    val name: String,
    val arguments: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class SerializableToolResponse(
    val name: String,
    val response: JsonObject,
)

@Serializable
data class SessionData(
    val id: String,
    val timestamp: Long,
    val messages: List<SerializableMessage>,
)

data class SessionSummary(
    val id: String,
    val timestamp: Long,
    val firstUserMessage: String?,
)

data class LoadedSession(
    val id: String,
    val timestamp: Long,
    val messages: List<Message>,
)

class SessionStore(private val baseDir: Path) {
    private val json =
        Json {
            prettyPrint = true
            ignoreUnknownKeys = true
        }

    init {
        baseDir.toFile().mkdirs()
    }

    fun save(messages: List<Message>): String {
        val sessionId = UUID.randomUUID().toString()
        val sessionData =
            SessionData(
                id = sessionId,
                timestamp = System.currentTimeMillis(),
                messages = messages.map { it.toSerializable() },
            )
        Files.createDirectories(baseDir)
        val file = baseDir.resolve("$sessionId.json").toFile()
        file.writeText(json.encodeToString(SessionData.serializer(), sessionData))
        return sessionId
    }

    fun load(sessionId: String): LoadedSession? {
        val file = baseDir.resolve("$sessionId.json").toFile()
        if (!file.exists()) return null
        return try {
            val data = json.decodeFromString(SessionData.serializer(), file.readText())
            LoadedSession(
                id = data.id,
                timestamp = data.timestamp,
                messages = data.messages.map { it.toMessage() },
            )
        } catch (_: Exception) {
            null
        }
    }

    fun list(): List<SessionSummary> {
        val dir = baseDir.toFile()
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file ->
                try {
                    val data = json.decodeFromString(SessionData.serializer(), file.readText())
                    val firstUserMsg =
                        data.messages
                            .firstOrNull { it.role == "USER" && it.content.isNotEmpty() }
                            ?.content
                    SessionSummary(
                        id = data.id,
                        timestamp = data.timestamp,
                        firstUserMessage = firstUserMsg,
                    )
                } catch (_: Exception) {
                    null
                }
            }
            ?.sortedByDescending { it.timestamp }
            ?: emptyList()
    }

    private fun Message.toSerializable() =
        SerializableMessage(
            role = role.name,
            content = content,
            toolCalls = toolCalls.map { SerializableToolCall(it.name, it.arguments) },
            toolResponses = toolResponses.map { SerializableToolResponse(it.name, it.response) },
        )

    private fun SerializableMessage.toMessage() =
        Message(
            role = Role.valueOf(role),
            content = content,
            toolCalls = toolCalls.map { ToolCallContent(it.name, it.arguments) },
            toolResponses = toolResponses.map { ToolResponseContent(it.name, it.response) },
        )
}
