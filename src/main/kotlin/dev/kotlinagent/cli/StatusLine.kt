package dev.kotlinagent.cli

object StatusLine {
    fun format(
        model: String,
        promptTokens: Int,
        completionTokens: Int,
        cost: Double,
    ): String = "[$model] tokens: $promptTokens in / $completionTokens out | cost: ${"$%.4f".format(cost)}"
}
