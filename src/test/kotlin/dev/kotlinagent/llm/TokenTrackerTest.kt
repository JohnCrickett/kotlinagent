package dev.kotlinagent.llm

import kotlin.test.Test
import kotlin.test.assertEquals

class TokenTrackerTest {
    @Test
    fun `tracks single API call usage`() {
        val tracker = TokenTracker()
        val usage = UsageMetadata(promptTokenCount = 100, candidatesTokenCount = 50, totalTokenCount = 150)

        tracker.recordUsage(usage)

        assertEquals(100, tracker.totalInputTokens)
        assertEquals(50, tracker.totalOutputTokens)
        assertEquals(150, tracker.totalTokens)
        assertEquals(1, tracker.callCount)
    }

    @Test
    fun `accumulates usage across multiple calls`() {
        val tracker = TokenTracker()

        tracker.recordUsage(UsageMetadata(promptTokenCount = 100, candidatesTokenCount = 50, totalTokenCount = 150))
        tracker.recordUsage(UsageMetadata(promptTokenCount = 200, candidatesTokenCount = 80, totalTokenCount = 280))
        tracker.recordUsage(UsageMetadata(promptTokenCount = 50, candidatesTokenCount = 30, totalTokenCount = 80))

        assertEquals(350, tracker.totalInputTokens)
        assertEquals(160, tracker.totalOutputTokens)
        assertEquals(510, tracker.totalTokens)
        assertEquals(3, tracker.callCount)
    }

    @Test
    fun `starts with zero totals`() {
        val tracker = TokenTracker()

        assertEquals(0, tracker.totalInputTokens)
        assertEquals(0, tracker.totalOutputTokens)
        assertEquals(0, tracker.totalTokens)
        assertEquals(0, tracker.callCount)
    }

    @Test
    fun `calculates cost with default rates`() {
        val tracker = TokenTracker()

        tracker.recordUsage(UsageMetadata(promptTokenCount = 1_000_000, candidatesTokenCount = 1_000_000, totalTokenCount = 2_000_000))

        // Default rates: input $0.15/1M tokens, output $0.60/1M tokens for flash
        val expectedCost = (1_000_000 * 0.15 / 1_000_000) + (1_000_000 * 0.60 / 1_000_000)
        assertEquals(expectedCost, tracker.totalCost, 0.0001)
    }

    @Test
    fun `calculates cost with custom rates`() {
        val tracker =
            TokenTracker(
                inputTokenRate = 1.0 / 1_000_000,
                outputTokenRate = 2.0 / 1_000_000,
            )

        tracker.recordUsage(UsageMetadata(promptTokenCount = 500, candidatesTokenCount = 200, totalTokenCount = 700))

        val expectedCost = (500 * 1.0 / 1_000_000) + (200 * 2.0 / 1_000_000)
        assertEquals(expectedCost, tracker.totalCost, 0.0000001)
    }

    @Test
    fun `accumulates cost across multiple calls`() {
        val tracker =
            TokenTracker(
                inputTokenRate = 1.0 / 1_000_000,
                outputTokenRate = 2.0 / 1_000_000,
            )

        tracker.recordUsage(UsageMetadata(promptTokenCount = 100, candidatesTokenCount = 50, totalTokenCount = 150))
        tracker.recordUsage(UsageMetadata(promptTokenCount = 200, candidatesTokenCount = 100, totalTokenCount = 300))

        val expectedCost = (300 * 1.0 / 1_000_000) + (150 * 2.0 / 1_000_000)
        assertEquals(expectedCost, tracker.totalCost, 0.0000001)
    }

    @Test
    fun `handles null usage metadata gracefully`() {
        val tracker = TokenTracker()

        tracker.recordUsage(null)

        assertEquals(0, tracker.totalInputTokens)
        assertEquals(0, tracker.totalOutputTokens)
        assertEquals(0, tracker.totalTokens)
        assertEquals(0, tracker.callCount)
        assertEquals(0.0, tracker.totalCost)
    }

    @Test
    fun `formats session stats string`() {
        val tracker =
            TokenTracker(
                inputTokenRate = 0.15 / 1_000_000,
                outputTokenRate = 0.60 / 1_000_000,
            )

        tracker.recordUsage(UsageMetadata(promptTokenCount = 1500, candidatesTokenCount = 500, totalTokenCount = 2000))

        val formatted = tracker.formatSessionStats("gemini-2.5-flash")

        assert(formatted.contains("gemini-2.5-flash")) { "Should contain model name" }
        assert(formatted.contains("1500")) { "Should contain input tokens" }
        assert(formatted.contains("500")) { "Should contain output tokens" }
        assert(formatted.contains("$")) { "Should contain cost indicator" }
    }

    @Test
    fun `reset clears all tracking data`() {
        val tracker = TokenTracker()

        tracker.recordUsage(UsageMetadata(promptTokenCount = 100, candidatesTokenCount = 50, totalTokenCount = 150))
        tracker.reset()

        assertEquals(0, tracker.totalInputTokens)
        assertEquals(0, tracker.totalOutputTokens)
        assertEquals(0, tracker.totalTokens)
        assertEquals(0, tracker.callCount)
        assertEquals(0.0, tracker.totalCost)
    }

    @Test
    fun `last call usage tracks most recent call`() {
        val tracker = TokenTracker()

        tracker.recordUsage(UsageMetadata(promptTokenCount = 100, candidatesTokenCount = 50, totalTokenCount = 150))
        tracker.recordUsage(UsageMetadata(promptTokenCount = 200, candidatesTokenCount = 80, totalTokenCount = 280))

        assertEquals(200, tracker.lastCallInputTokens)
        assertEquals(80, tracker.lastCallOutputTokens)
    }

    @Test
    fun `last call usage is zero before any calls`() {
        val tracker = TokenTracker()

        assertEquals(0, tracker.lastCallInputTokens)
        assertEquals(0, tracker.lastCallOutputTokens)
    }
}
