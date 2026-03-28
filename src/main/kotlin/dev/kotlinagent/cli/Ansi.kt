package dev.kotlinagent.cli

object Ansi {
    private const val ESC = "\u001b["
    private const val RESET = "${ESC}0m"

    fun bold(text: String): String = "${ESC}1m$text$RESET"

    fun dim(text: String): String = "${ESC}2m$text$RESET"

    fun green(text: String): String = "${ESC}32m$text$RESET"

    fun yellow(text: String): String = "${ESC}33m$text$RESET"

    fun red(text: String): String = "${ESC}31m$text$RESET"

    fun cyan(text: String): String = "${ESC}36m$text$RESET"
}
