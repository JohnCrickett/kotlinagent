package dev.kotlinagent.config

import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

object AgentsMdLoader {
    private const val DEFAULT_FILENAME = "AGENTS.md"

    fun load(
        workingDirectory: Path = Path.of("."),
        configOverridePath: String? = null,
    ): String? {
        val path =
            if (configOverridePath != null) {
                Path.of(configOverridePath)
            } else {
                workingDirectory.resolve(DEFAULT_FILENAME)
            }

        if (!path.exists()) return null

        val content = path.readText()
        return content.ifEmpty { null }
    }
}
