package dev.kotlinagent.config

import kotlinx.serialization.Serializable

@Serializable
data class AgentConfig(
    val apiKey: String = "",
    val model: String = "gemini-2.0-flash",
    val permissionModes: Map<String, String> = emptyMap(),
    val mcpServers: List<McpServerConfig> = emptyList(),
    val skillDirectories: List<String> = emptyList(),
    val contextWindowMax: Int = 128_000,
    val contextWindowWarningThreshold: Double = 0.8,
)

@Serializable
data class McpServerConfig(
    val name: String,
    val url: String,
)
