package dev.kotlinagent.config

import kotlinx.serialization.Serializable

@Serializable
data class AgentConfig(
    val apiKey: String = "",
    val model: String = "gemini-2.5-flash",
    val permissionModes: Map<String, String> = emptyMap(),
    val mcpServers: List<McpServerConfig> = emptyList(),
    val skillDirectories: List<String> = emptyList(),
    val contextWindowMax: Int = 128_000,
    val contextWindowWarningThreshold: Double = 0.8,
    val inputTokenRate: Double = 0.15 / 1_000_000,
    val outputTokenRate: Double = 0.60 / 1_000_000,
    val agentsMdPath: String = "",
    val maxSubagentDepth: Int = 3,
)

@Serializable
data class McpServerConfig(
    val name: String,
    val command: String,
    val args: List<String> = emptyList(),
    val env: Map<String, String> = emptyMap(),
)
