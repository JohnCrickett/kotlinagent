package dev.kotlinagent.tool

import dev.kotlinagent.config.AgentConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class PermissionCheckerTest {
    @Test
    fun `auto-allow mode permits execution without prompting`() {
        val checker =
            PermissionChecker(
                config = AgentConfig(permissionModes = mapOf("bash" to "allow")),
                headless = false,
            )

        val result = checker.check("bash")

        assertEquals(PermissionResult.ALLOWED, result)
    }

    @Test
    fun `deny mode blocks execution and returns denial`() {
        val checker =
            PermissionChecker(
                config = AgentConfig(permissionModes = mapOf("bash" to "deny")),
                headless = false,
            )

        val result = checker.check("bash")

        assertEquals(PermissionResult.DENIED, result)
    }

    @Test
    fun `prompt mode requires user confirmation`() {
        val checker =
            PermissionChecker(
                config = AgentConfig(permissionModes = mapOf("bash" to "ask")),
                headless = false,
            )

        val result = checker.check("bash")

        assertEquals(PermissionResult.PROMPT, result)
    }

    @Test
    fun `unknown tools default to prompt mode`() {
        val checker =
            PermissionChecker(
                config = AgentConfig(permissionModes = emptyMap()),
                headless = false,
            )

        val result = checker.check("some_unknown_tool")

        assertEquals(PermissionResult.PROMPT, result)
    }

    @Test
    fun `headless mode treats all permissions as auto-allow`() {
        val checker =
            PermissionChecker(
                config = AgentConfig(permissionModes = mapOf("bash" to "deny", "file_read" to "ask")),
                headless = true,
            )

        assertEquals(PermissionResult.ALLOWED, checker.check("bash"))
        assertEquals(PermissionResult.ALLOWED, checker.check("file_read"))
        assertEquals(PermissionResult.ALLOWED, checker.check("unknown_tool"))
    }

    @Test
    fun `config merge precedence is respected via permissionModes map`() {
        // Simulate merged config where project overrides global
        val mergedConfig =
            AgentConfig(
                permissionModes =
                    mapOf(
                        "bash" to "deny",
                        "file_read" to "allow",
                        "grep" to "ask",
                    ),
            )
        val checker = PermissionChecker(config = mergedConfig, headless = false)

        assertEquals(PermissionResult.DENIED, checker.check("bash"))
        assertEquals(PermissionResult.ALLOWED, checker.check("file_read"))
        assertEquals(PermissionResult.PROMPT, checker.check("grep"))
    }

    @Test
    fun `each permission mode string is correctly mapped`() {
        val config =
            AgentConfig(
                permissionModes =
                    mapOf(
                        "tool_a" to "allow",
                        "tool_b" to "deny",
                        "tool_c" to "ask",
                    ),
            )
        val checker = PermissionChecker(config = config, headless = false)

        assertEquals(PermissionResult.ALLOWED, checker.check("tool_a"))
        assertEquals(PermissionResult.DENIED, checker.check("tool_b"))
        assertEquals(PermissionResult.PROMPT, checker.check("tool_c"))
    }
}
