package dev.kotlinagent.cli

import kotlin.test.Test
import kotlin.test.assertTrue

class StatusLineTest {
    @Test
    fun `formats status line with model name`() {
        val status =
            StatusLine.format(
                model = "gemini-2.0-flash",
                promptTokens = 0,
                completionTokens = 0,
                cost = 0.0,
            )

        assertTrue(status.contains("gemini-2.0-flash"))
    }

    @Test
    fun `formats status line with token counts`() {
        val status =
            StatusLine.format(
                model = "gemini-2.0-flash",
                promptTokens = 1500,
                completionTokens = 500,
                cost = 0.0,
            )

        assertTrue(status.contains("1500"))
        assertTrue(status.contains("500"))
    }

    @Test
    fun `formats status line with cost`() {
        val status =
            StatusLine.format(
                model = "gemini-2.0-flash",
                promptTokens = 0,
                completionTokens = 0,
                cost = 0.0042,
            )

        assertTrue(status.contains("$0.0042"))
    }

    @Test
    fun `formats zero cost`() {
        val status =
            StatusLine.format(
                model = "gemini-2.0-flash",
                promptTokens = 0,
                completionTokens = 0,
                cost = 0.0,
            )

        assertTrue(status.contains("$0.0000"))
    }
}
