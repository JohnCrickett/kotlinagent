package dev.kotlinagent.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.parse
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option

data class CliOptions(
    val headless: Boolean = false,
    val prompt: String? = null,
    val configPath: String? = null,
    val resumeSessionId: String? = null,
) {
    companion object {
        fun parse(args: Array<String>): CliOptions {
            val command = CliParser()
            command.parse(args)
            return command.toOptions()
        }
    }
}

private class CliParser : CliktCommand(name = "kotlinagent") {
    val headless by option("--headless", help = "Run in headless mode").flag(default = false)
    val prompt by option("--prompt", help = "Prompt text (implies headless mode)")
    val configPath by option("--config", help = "Path to config file")
    val resumeSessionId by option("--resume", help = "Resume a previous session by ID")

    override fun run() {
        // Parsing only — execution happens in main
    }

    fun toOptions(): CliOptions =
        CliOptions(
            headless = headless || prompt != null,
            prompt = prompt,
            configPath = configPath,
            resumeSessionId = resumeSessionId,
        )
}
