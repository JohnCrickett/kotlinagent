package dev.kotlinagent.skill

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SkillLoaderTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `discovers skills from default directory`() {
        val skillsDir = tempDir.resolve(".agent/skills")
        val commitSkill = skillsDir.resolve("commit")
        commitSkill.createDirectories()
        commitSkill.resolve("prompt.md").writeText("Create a git commit")

        val loader = SkillLoader(defaultSkillsDir = skillsDir)
        val skills = loader.discoverSkills()

        assertEquals(1, skills.size)
        assertEquals("commit", skills[0].name)
        assertEquals("Create a git commit", skills[0].prompt)
    }

    @Test
    fun `discovers multiple skills`() {
        val skillsDir = tempDir.resolve(".agent/skills")
        skillsDir.resolve("commit").createDirectories()
        skillsDir.resolve("commit/prompt.md").writeText("Commit prompt")
        skillsDir.resolve("review").createDirectories()
        skillsDir.resolve("review/prompt.md").writeText("Review prompt")

        val loader = SkillLoader(defaultSkillsDir = skillsDir)
        val skills = loader.discoverSkills()

        assertEquals(2, skills.size)
        val names = skills.map { it.name }.toSet()
        assertTrue("commit" in names)
        assertTrue("review" in names)
    }

    @Test
    fun `discovers skills from configured directories`() {
        val extraDir = tempDir.resolve("extra-skills")
        extraDir.resolve("deploy").createDirectories()
        extraDir.resolve("deploy/prompt.md").writeText("Deploy prompt")

        val loader =
            SkillLoader(
                defaultSkillsDir = tempDir.resolve(".agent/skills"),
                additionalDirs = listOf(extraDir),
            )
        val skills = loader.discoverSkills()

        assertEquals(1, skills.size)
        assertEquals("deploy", skills[0].name)
        assertEquals("Deploy prompt", skills[0].prompt)
    }

    @Test
    fun `merges skills from default and configured directories`() {
        val defaultDir = tempDir.resolve(".agent/skills")
        defaultDir.resolve("commit").createDirectories()
        defaultDir.resolve("commit/prompt.md").writeText("Commit prompt")

        val extraDir = tempDir.resolve("extra-skills")
        extraDir.resolve("deploy").createDirectories()
        extraDir.resolve("deploy/prompt.md").writeText("Deploy prompt")

        val loader =
            SkillLoader(
                defaultSkillsDir = defaultDir,
                additionalDirs = listOf(extraDir),
            )
        val skills = loader.discoverSkills()

        assertEquals(2, skills.size)
        val names = skills.map { it.name }.toSet()
        assertTrue("commit" in names)
        assertTrue("deploy" in names)
    }

    @Test
    fun `ignores directories without prompt md`() {
        val skillsDir = tempDir.resolve(".agent/skills")
        skillsDir.resolve("valid").createDirectories()
        skillsDir.resolve("valid/prompt.md").writeText("Valid prompt")
        skillsDir.resolve("invalid").createDirectories()
        skillsDir.resolve("invalid/readme.md").writeText("Not a skill")

        val loader = SkillLoader(defaultSkillsDir = skillsDir)
        val skills = loader.discoverSkills()

        assertEquals(1, skills.size)
        assertEquals("valid", skills[0].name)
    }

    @Test
    fun `returns empty list when default directory does not exist`() {
        val loader = SkillLoader(defaultSkillsDir = tempDir.resolve("nonexistent"))
        val skills = loader.discoverSkills()

        assertTrue(skills.isEmpty())
    }

    @Test
    fun `getSkill returns skill by name`() {
        val skillsDir = tempDir.resolve(".agent/skills")
        skillsDir.resolve("commit").createDirectories()
        skillsDir.resolve("commit/prompt.md").writeText("Commit prompt")

        val loader = SkillLoader(defaultSkillsDir = skillsDir)
        loader.discoverSkills()

        val skill = loader.getSkill("commit")
        assertEquals("commit", skill?.name)
        assertEquals("Commit prompt", skill?.prompt)
    }

    @Test
    fun `getSkill returns null for unknown skill`() {
        val loader = SkillLoader(defaultSkillsDir = tempDir.resolve("nonexistent"))
        loader.discoverSkills()

        assertNull(loader.getSkill("unknown"))
    }

    @Test
    fun `formatSkillList returns formatted list for system context`() {
        val skillsDir = tempDir.resolve(".agent/skills")
        skillsDir.resolve("commit").createDirectories()
        skillsDir.resolve("commit/prompt.md").writeText("Commit prompt")
        skillsDir.resolve("review").createDirectories()
        skillsDir.resolve("review/prompt.md").writeText("Review prompt")

        val loader = SkillLoader(defaultSkillsDir = skillsDir)
        loader.discoverSkills()

        val list = loader.formatSkillList()
        assertTrue(list.contains("/commit"))
        assertTrue(list.contains("/review"))
    }

    @Test
    fun `formatSkillList returns empty string when no skills`() {
        val loader = SkillLoader(defaultSkillsDir = tempDir.resolve("nonexistent"))
        loader.discoverSkills()

        assertEquals("", loader.formatSkillList())
    }
}
