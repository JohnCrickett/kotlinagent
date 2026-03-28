package dev.kotlinagent

import dev.kotlinagent.cli.Ansi
import dev.kotlinagent.cli.CliOptions
import dev.kotlinagent.cli.SessionRunner
import dev.kotlinagent.config.AgentsMdLoader
import dev.kotlinagent.config.ConfigLoader
import dev.kotlinagent.llm.GeminiClient
import dev.kotlinagent.mcp.McpManager
import dev.kotlinagent.session.SessionStore
import dev.kotlinagent.skill.SkillLoader
import dev.kotlinagent.tool.BashTool
import dev.kotlinagent.tool.FileEditTool
import dev.kotlinagent.tool.FileReadTool
import dev.kotlinagent.tool.FileWriteTool
import dev.kotlinagent.tool.GlobTool
import dev.kotlinagent.tool.GrepTool
import dev.kotlinagent.tool.SubagentTool
import dev.kotlinagent.tool.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.jline.reader.EndOfFileException
import org.jline.reader.LineReaderBuilder
import org.jline.reader.UserInterruptException
import org.jline.terminal.TerminalBuilder
import java.io.File
import java.nio.file.Path

fun main(args: Array<String>) {
    val opts = CliOptions.parse(args)
    val workingDir = File(System.getProperty("user.working.dir", System.getProperty("user.dir")))

    val config =
        if (opts.configPath != null) {
            ConfigLoader.loadFromFile(Path.of(opts.configPath)) ?: ConfigLoader.loadAndMerge()
        } else {
            ConfigLoader.loadAndMerge()
        }

    val toolRegistry =
        ToolRegistry().apply {
            register(BashTool(workingDir))
            register(FileReadTool(workingDir))
            register(FileEditTool(workingDir))
            register(FileWriteTool(workingDir))
            register(GlobTool(workingDir))
            register(GrepTool(workingDir))
        }

    val agentsMdContent =
        AgentsMdLoader.load(
            configOverridePath = config.agentsMdPath.ifEmpty { null },
        )

    val sessionStore =
        SessionStore(
            Path.of(System.getProperty("user.home"), ".agent", "sessions"),
        )

    val defaultSkillsDir = Path.of(".agent", "skills")
    val additionalSkillDirs = config.skillDirectories.map { Path.of(it) }
    val skillLoader =
        SkillLoader(
            defaultSkillsDir = defaultSkillsDir,
            additionalDirs = additionalSkillDirs,
        )
    skillLoader.discoverSkills()

    val mcpManager = McpManager(config.mcpServers)

    val llmClient = GeminiClient(config)
    toolRegistry.register(
        SubagentTool(
            config = config,
            llmClient = llmClient,
            parentToolRegistry = toolRegistry,
        ),
    )
    val runner =
        SessionRunner(
            config = config,
            llmClient = llmClient,
            toolRegistry = toolRegistry,
            headless = opts.headless,
            permissionPrompter = { toolName, arguments ->
                print(Ansi.yellow("Allow tool '$toolName' with arguments $arguments? [y/N] "))
                val answer = readlnOrNull()?.trim()?.lowercase()
                answer == "y" || answer == "yes"
            },
            agentsMdContent = agentsMdContent,
            sessionStore = sessionStore,
            resumeSessionId = opts.resumeSessionId,
            skillLoader = skillLoader,
        )

    runBlocking {
        // Start MCP servers and register their tools
        mcpManager.startAll()
        mcpManager.registerTools(toolRegistry)

        try {
            if (opts.headless) {
                val prompt = opts.prompt ?: readlnOrNull() ?: return@runBlocking
                runner.runHeadless(prompt)
            } else {
                val terminal = TerminalBuilder.builder().dumb(true).build()
                val lineReader = LineReaderBuilder.builder().terminal(terminal).build()
                runner.runInteractive {
                    try {
                        lineReader.readLine(Ansi.bold(Ansi.green("> ")))
                    } catch (e: UserInterruptException) {
                        null
                    } catch (e: EndOfFileException) {
                        null
                    }
                }
            }
        } finally {
            mcpManager.shutdownAll()
        }
    }
}
