package dev.kotlinagent.cli

import dev.kotlinagent.config.AgentConfig
import dev.kotlinagent.llm.LlmResponse
import dev.kotlinagent.llm.UsageMetadata
import dev.kotlinagent.skill.SkillLoader
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionRunnerSkillTest {
    @TempDir
    lateinit var tempDir: Path

    private fun createFakeLlm(text: String = "Done") =
        FakeLlmClient(
            response =
                LlmResponse(
                    text = text,
                    usageMetadata =
                        UsageMetadata(
                            promptTokenCount = 5,
                            candidatesTokenCount = 3,
                            totalTokenCount = 8,
                        ),
                ),
        )

    @Test
    fun `skill invocation injects prompt into conversation`() =
        runTest {
            val skillsDir = tempDir.resolve(".agent/skills")
            skillsDir.resolve("commit").createDirectories()
            skillsDir.resolve("commit/prompt.md").writeText("Create a git commit with a good message")

            val skillLoader = SkillLoader(defaultSkillsDir = skillsDir)
            skillLoader.discoverSkills()

            val fakeLlm = createFakeLlm()
            val inputs = mutableListOf("/commit", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                    skillLoader = skillLoader,
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(1, fakeLlm.calls.size)
            val firstMessage = fakeLlm.calls[0].first()
            assertTrue(firstMessage.content.contains("Create a git commit with a good message"))
        }

    @Test
    fun `unknown skill shows error message`() =
        runTest {
            val skillLoader = SkillLoader(defaultSkillsDir = tempDir.resolve("nonexistent"))
            skillLoader.discoverSkills()

            val fakeLlm = createFakeLlm()
            val output = mutableListOf<String>()
            val inputs = mutableListOf("/unknown", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = { output.add(it) },
                    skillLoader = skillLoader,
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(0, fakeLlm.calls.size)
            assertTrue(output.any { it.contains("Unknown skill") })
        }

    @Test
    fun `skills listed in system context`() =
        runTest {
            val skillsDir = tempDir.resolve(".agent/skills")
            skillsDir.resolve("commit").createDirectories()
            skillsDir.resolve("commit/prompt.md").writeText("Commit prompt")

            val skillLoader = SkillLoader(defaultSkillsDir = skillsDir)
            skillLoader.discoverSkills()

            val fakeLlm = createFakeLlm()
            val inputs = mutableListOf("Hello", "exit")

            val runner =
                SessionRunner(
                    config = AgentConfig(apiKey = "test", model = "gemini-2.0-flash"),
                    llmClient = fakeLlm,
                    outputWriter = {},
                    skillLoader = skillLoader,
                )

            runner.runInteractive(inputReader = { if (inputs.isNotEmpty()) inputs.removeFirst() else null })

            assertEquals(1, fakeLlm.calls.size)
            // System prompt should contain skill list - check via the fakeLlm's captured system prompts
            assertTrue(fakeLlm.systemPrompts.any { it != null && it.contains("/commit") })
        }
}
