package dev.kotlinagent.tool

import dev.kotlinagent.config.AgentConfig

enum class PermissionResult {
    ALLOWED,
    DENIED,
    PROMPT,
}

class PermissionChecker(
    private val config: AgentConfig,
    private val headless: Boolean,
) {
    fun check(toolName: String): PermissionResult {
        if (headless) return PermissionResult.ALLOWED

        return when (config.permissionModes[toolName]) {
            "allow" -> PermissionResult.ALLOWED
            "deny" -> PermissionResult.DENIED
            "ask" -> PermissionResult.PROMPT
            else -> PermissionResult.PROMPT
        }
    }
}
