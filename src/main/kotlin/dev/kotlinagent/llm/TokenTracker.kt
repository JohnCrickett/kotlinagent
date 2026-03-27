package dev.kotlinagent.llm

import dev.kotlinagent.cli.StatusLine

class TokenTracker(
    private val inputTokenRate: Double = DEFAULT_INPUT_RATE,
    private val outputTokenRate: Double = DEFAULT_OUTPUT_RATE,
) {
    var totalInputTokens: Int = 0
        private set

    var totalOutputTokens: Int = 0
        private set

    var totalTokens: Int = 0
        private set

    var callCount: Int = 0
        private set

    var totalCost: Double = 0.0
        private set

    var lastCallInputTokens: Int = 0
        private set

    var lastCallOutputTokens: Int = 0
        private set

    fun recordUsage(usage: UsageMetadata?) {
        if (usage == null) return

        totalInputTokens += usage.promptTokenCount
        totalOutputTokens += usage.candidatesTokenCount
        totalTokens += usage.totalTokenCount
        callCount++

        lastCallInputTokens = usage.promptTokenCount
        lastCallOutputTokens = usage.candidatesTokenCount

        totalCost += (usage.promptTokenCount * inputTokenRate) +
            (usage.candidatesTokenCount * outputTokenRate)
    }

    fun reset() {
        totalInputTokens = 0
        totalOutputTokens = 0
        totalTokens = 0
        callCount = 0
        totalCost = 0.0
        lastCallInputTokens = 0
        lastCallOutputTokens = 0
    }

    fun formatSessionStats(model: String): String =
        StatusLine.format(
            model = model,
            promptTokens = totalInputTokens,
            completionTokens = totalOutputTokens,
            cost = totalCost,
        )

    companion object {
        // Gemini 2.5 Flash default rates (per token)
        const val DEFAULT_INPUT_RATE: Double = 0.15 / 1_000_000
        const val DEFAULT_OUTPUT_RATE: Double = 0.60 / 1_000_000
    }
}
