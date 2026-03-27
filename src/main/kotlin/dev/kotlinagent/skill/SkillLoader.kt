package dev.kotlinagent.skill

import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

data class Skill(
    val name: String,
    val prompt: String,
)

class SkillLoader(
    private val defaultSkillsDir: Path = Path.of(".agent", "skills"),
    private val additionalDirs: List<Path> = emptyList(),
) {
    private val skills = mutableMapOf<String, Skill>()

    fun discoverSkills(): List<Skill> {
        skills.clear()
        val allDirs = listOf(defaultSkillsDir) + additionalDirs
        for (dir in allDirs) {
            if (!dir.exists() || !dir.isDirectory()) continue
            for (entry in dir.listDirectoryEntries()) {
                if (!entry.isDirectory()) continue
                val promptFile = entry.resolve("prompt.md")
                if (!promptFile.exists()) continue
                val name = entry.name
                skills[name] = Skill(name = name, prompt = promptFile.readText())
            }
        }
        return skills.values.toList()
    }

    fun getSkill(name: String): Skill? = skills[name]

    fun formatSkillList(): String {
        if (skills.isEmpty()) return ""
        return skills.keys.sorted().joinToString("\n") { "- /$it" }
    }
}
