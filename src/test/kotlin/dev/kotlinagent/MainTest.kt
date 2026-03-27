package dev.kotlinagent

import kotlin.test.Test
import kotlin.test.assertNotNull

class MainTest {
    @Test
    fun `application entry point exists`() {
        val mainMethod = Class.forName("dev.kotlinagent.MainKt").methods.find { it.name == "main" }
        assertNotNull(mainMethod, "main function should exist")
    }
}
