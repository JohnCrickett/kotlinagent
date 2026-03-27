package dev.kotlinagent.llm

enum class Role {
    USER,
    MODEL,
    ;

    fun toApi(): String = name.lowercase()
}

data class Message(
    val role: Role,
    val content: String,
)
