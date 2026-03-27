package dev.kotlinagent

import dev.kotlinagent.cli.CliOptions
import dev.kotlinagent.cli.SessionRunner
import dev.kotlinagent.config.ConfigLoader
import dev.kotlinagent.llm.GeminiClient
import kotlinx.coroutines.runBlocking
import org.jline.reader.EndOfFileException
import org.jline.reader.LineReaderBuilder
import org.jline.reader.UserInterruptException
import java.nio.file.Path

fun main(args: Array<String>) {
    val opts = CliOptions.parse(args)

    val config =
        if (opts.configPath != null) {
            ConfigLoader.loadFromFile(Path.of(opts.configPath)) ?: ConfigLoader.loadAndMerge()
        } else {
            ConfigLoader.loadAndMerge()
        }

    val llmClient = GeminiClient(config)
    val runner = SessionRunner(config = config, llmClient = llmClient)

    runBlocking {
        if (opts.headless) {
            val prompt = opts.prompt ?: readlnOrNull() ?: return@runBlocking
            runner.runHeadless(prompt)
        } else {
            val lineReader = LineReaderBuilder.builder().build()
            runner.runInteractive {
                try {
                    lineReader.readLine("> ")
                } catch (e: UserInterruptException) {
                    null
                } catch (e: EndOfFileException) {
                    null
                }
            }
        }
    }
}
