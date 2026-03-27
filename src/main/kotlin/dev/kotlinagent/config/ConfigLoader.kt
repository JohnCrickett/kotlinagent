package dev.kotlinagent.config

import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

object ConfigLoader {
    private val json = Json { ignoreUnknownKeys = true }

    private val defaultGlobalPath: Path = Path.of(System.getProperty("user.home"), ".agent", "config")
    private val defaultProjectPath: Path = Path.of(".agent", "config")
    private val defaultLocalPath: Path = Path.of(".agent", "config.local")

    fun loadFromFile(path: Path): AgentConfig? {
        if (!path.exists()) return null
        val text = path.readText()
        return json.decodeFromString<AgentConfig>(text)
    }

    fun loadAndMerge(
        globalConfigPath: Path = defaultGlobalPath,
        projectConfigPath: Path = defaultProjectPath,
        localConfigPath: Path = defaultLocalPath,
        envProvider: (String) -> String? = { System.getenv(it) },
    ): AgentConfig {
        val global = loadFromFile(globalConfigPath) ?: AgentConfig()
        val project = loadFromFile(projectConfigPath) ?: AgentConfig()
        val local = loadFromFile(localConfigPath) ?: AgentConfig()

        val merged = merge(global, project, local)
        return applyEnvOverrides(merged, envProvider)
    }

    private fun applyEnvOverrides(
        config: AgentConfig,
        envProvider: (String) -> String?,
    ): AgentConfig {
        val envApiKey = envProvider("GEMINI_API_KEY")
        return if (!envApiKey.isNullOrEmpty()) {
            config.copy(apiKey = envApiKey)
        } else {
            config
        }
    }

    private fun merge(
        global: AgentConfig,
        project: AgentConfig,
        local: AgentConfig,
    ): AgentConfig {
        val default = AgentConfig()
        return AgentConfig(
            apiKey = pickString(global.apiKey, project.apiKey, local.apiKey),
            model = pickString(global.model, project.model, local.model, default = default.model),
            permissionModes = mergeMaps(global.permissionModes, project.permissionModes, local.permissionModes),
            mcpServers = mergeLists(global.mcpServers, project.mcpServers, local.mcpServers),
            skillDirectories = mergeLists(global.skillDirectories, project.skillDirectories, local.skillDirectories),
            contextWindowMax =
                pickInt(
                    global.contextWindowMax,
                    project.contextWindowMax,
                    local.contextWindowMax,
                    default = default.contextWindowMax,
                ),
            contextWindowWarningThreshold =
                pickDouble(
                    global.contextWindowWarningThreshold,
                    project.contextWindowWarningThreshold,
                    local.contextWindowWarningThreshold,
                    default = default.contextWindowWarningThreshold,
                ),
            inputTokenRate =
                pickDouble(
                    global.inputTokenRate,
                    project.inputTokenRate,
                    local.inputTokenRate,
                    default = default.inputTokenRate,
                ),
            outputTokenRate =
                pickDouble(
                    global.outputTokenRate,
                    project.outputTokenRate,
                    local.outputTokenRate,
                    default = default.outputTokenRate,
                ),
            agentsMdPath = pickString(global.agentsMdPath, project.agentsMdPath, local.agentsMdPath),
        )
    }

    private fun pickString(
        global: String,
        project: String,
        local: String,
        default: String = "",
    ): String {
        if (local.isNotEmpty()) return local
        if (project.isNotEmpty()) return project
        if (global.isNotEmpty()) return global
        return default
    }

    private fun pickInt(
        global: Int,
        project: Int,
        local: Int,
        default: Int,
    ): Int {
        if (local != 0) return local
        if (project != 0) return project
        if (global != 0) return global
        return default
    }

    private fun pickDouble(
        global: Double,
        project: Double,
        local: Double,
        default: Double,
    ): Double {
        if (local != 0.0) return local
        if (project != 0.0) return project
        if (global != 0.0) return global
        return default
    }

    private fun <T> mergeLists(vararg lists: List<T>): List<T> {
        return lists.flatMap { it }
    }

    private fun <K, V> mergeMaps(vararg maps: Map<K, V>): Map<K, V> {
        val result = mutableMapOf<K, V>()
        for (map in maps) {
            result.putAll(map)
        }
        return result
    }
}
