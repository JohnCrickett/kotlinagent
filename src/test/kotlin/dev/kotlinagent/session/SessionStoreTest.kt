package dev.kotlinagent.session

import dev.kotlinagent.llm.Message
import dev.kotlinagent.llm.Role
import dev.kotlinagent.llm.ToolCallContent
import dev.kotlinagent.llm.ToolResponseContent
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionStoreTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `save creates a JSON file with session data`() {
        val store = SessionStore(tempDir)
        val messages =
            listOf(
                Message(role = Role.USER, content = "Hello"),
                Message(role = Role.MODEL, content = "Hi there!"),
            )
        val sessionId = store.save(messages)

        val file = tempDir.resolve("$sessionId.json").toFile()
        assertTrue(file.exists())
        assertTrue(file.readText().contains("Hello"))
    }

    @Test
    fun `save generates unique session IDs`() {
        val store = SessionStore(tempDir)
        val messages = listOf(Message(role = Role.USER, content = "Hello"))
        val id1 = store.save(messages)
        val id2 = store.save(messages)

        assertNotEquals(id1, id2)
    }

    @Test
    fun `load restores messages from a saved session`() {
        val store = SessionStore(tempDir)
        val messages =
            listOf(
                Message(role = Role.USER, content = "What is Kotlin?"),
                Message(role = Role.MODEL, content = "Kotlin is a programming language."),
            )
        val sessionId = store.save(messages)

        val loaded = store.load(sessionId)
        assertNotNull(loaded)
        assertEquals(2, loaded.messages.size)
        assertEquals("What is Kotlin?", loaded.messages[0].content)
        assertEquals(Role.USER, loaded.messages[0].role)
        assertEquals("Kotlin is a programming language.", loaded.messages[1].content)
        assertEquals(Role.MODEL, loaded.messages[1].role)
    }

    @Test
    fun `load returns null for nonexistent session`() {
        val store = SessionStore(tempDir)
        assertNull(store.load("nonexistent-id"))
    }

    @Test
    fun `load handles corrupted session files gracefully`() {
        val store = SessionStore(tempDir)
        // Write a corrupted file
        tempDir.resolve("corrupted.json").toFile().writeText("not valid json{{{")

        assertNull(store.load("corrupted"))
    }

    @Test
    fun `list returns all saved sessions sorted by timestamp descending`() {
        val store = SessionStore(tempDir)

        val id1 = store.save(listOf(Message(role = Role.USER, content = "First conversation")))
        Thread.sleep(50) // Ensure different timestamps
        val id2 = store.save(listOf(Message(role = Role.USER, content = "Second conversation")))

        val sessions = store.list()
        assertEquals(2, sessions.size)
        // Most recent first
        assertEquals(id2, sessions[0].id)
        assertEquals(id1, sessions[1].id)
    }

    @Test
    fun `list includes first user message preview`() {
        val store = SessionStore(tempDir)
        store.save(
            listOf(
                Message(role = Role.USER, content = "Help me write a function"),
                Message(role = Role.MODEL, content = "Sure!"),
            ),
        )

        val sessions = store.list()
        assertEquals(1, sessions.size)
        assertEquals("Help me write a function", sessions[0].firstUserMessage)
    }

    @Test
    fun `list skips corrupted session files`() {
        val store = SessionStore(tempDir)
        store.save(listOf(Message(role = Role.USER, content = "Valid session")))
        tempDir.resolve("bad-session.json").toFile().writeText("corrupted")

        val sessions = store.list()
        assertEquals(1, sessions.size)
        assertEquals("Valid session", sessions[0].firstUserMessage)
    }

    @Test
    fun `save preserves tool call and tool response messages`() {
        val store = SessionStore(tempDir)
        val messages =
            listOf(
                Message(role = Role.USER, content = "Run a command"),
                Message(
                    role = Role.MODEL,
                    toolCalls =
                        listOf(
                            ToolCallContent(
                                name = "bash",
                                arguments = JsonObject(mapOf("command" to JsonPrimitive("ls"))),
                            ),
                        ),
                ),
                Message(
                    role = Role.USER,
                    toolResponses =
                        listOf(
                            ToolResponseContent(
                                name = "bash",
                                response = JsonObject(mapOf("output" to JsonPrimitive("file.txt"))),
                            ),
                        ),
                ),
                Message(role = Role.MODEL, content = "I see file.txt"),
            )
        val sessionId = store.save(messages)

        val loaded = store.load(sessionId)
        assertNotNull(loaded)
        assertEquals(4, loaded.messages.size)
        assertEquals("bash", loaded.messages[1].toolCalls[0].name)
        assertEquals("bash", loaded.messages[2].toolResponses[0].name)
    }

    @Test
    fun `session has timestamp`() {
        val store = SessionStore(tempDir)
        val before = System.currentTimeMillis()
        val sessionId = store.save(listOf(Message(role = Role.USER, content = "Hello")))
        val after = System.currentTimeMillis()

        val loaded = store.load(sessionId)
        assertNotNull(loaded)
        assertTrue(loaded.timestamp in before..after)
    }

    @Test
    fun `list returns empty for empty directory`() {
        val store = SessionStore(tempDir)
        assertEquals(emptyList(), store.list())
    }
}
