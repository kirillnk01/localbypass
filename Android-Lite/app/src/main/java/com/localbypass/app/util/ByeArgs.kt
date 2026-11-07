package com.localbypass.app.util

object ByeArgs {
    private val forbidden = setOf("-i", "-p", "-h", "-v", "--ip", "--port", "--help", "--version", "--daemon")
    /** Опции, после которых идёт путь к файлу (без дефиса). */
    private val pathOptions = setOf("--hosts", "-H", "--ipset", "-j")

    /** Возвращает список аргументов, пустой список если строка пуста, или null если строка некорректна. */
    fun parse(text: String): List<String>? {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        for ((i, t) in tokens.withIndex()) {
            val isPath = i > 0 && tokens[i - 1] in pathOptions
            if (isPath) {
                if (t.startsWith("-")) return null
                continue
            }
            if (!t.startsWith("-") || t in forbidden || t.startsWith("--ip") || t.startsWith("--port")) return null
        }
        return tokens
    }
}
