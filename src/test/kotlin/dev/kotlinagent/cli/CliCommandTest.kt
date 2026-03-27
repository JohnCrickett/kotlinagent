package dev.kotlinagent.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CliCommandTest {
    @Test
    fun `default options have correct values`() {
        val opts = CliOptions.parse(emptyArray())

        assertFalse(opts.headless)
        assertNull(opts.prompt)
        assertNull(opts.configPath)
        assertNull(opts.resumeSessionId)
    }

    @Test
    fun `parses headless flag`() {
        val opts = CliOptions.parse(arrayOf("--headless"))

        assertTrue(opts.headless)
    }

    @Test
    fun `parses prompt option`() {
        val opts = CliOptions.parse(arrayOf("--prompt", "Hello world"))

        assertEquals("Hello world", opts.prompt)
    }

    @Test
    fun `parses config path option`() {
        val opts = CliOptions.parse(arrayOf("--config", "/path/to/config"))

        assertEquals("/path/to/config", opts.configPath)
    }

    @Test
    fun `parses resume session id`() {
        val opts = CliOptions.parse(arrayOf("--resume", "abc-123"))

        assertEquals("abc-123", opts.resumeSessionId)
    }

    @Test
    fun `parses all options together`() {
        val opts =
            CliOptions.parse(
                arrayOf(
                    "--headless",
                    "--prompt",
                    "Fix the bug",
                    "--config",
                    "/my/config",
                    "--resume",
                    "session-42",
                ),
            )

        assertTrue(opts.headless)
        assertEquals("Fix the bug", opts.prompt)
        assertEquals("/my/config", opts.configPath)
        assertEquals("session-42", opts.resumeSessionId)
    }

    @Test
    fun `prompt implies headless mode`() {
        val opts = CliOptions.parse(arrayOf("--prompt", "Do something"))

        assertTrue(opts.headless)
    }
}
