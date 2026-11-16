package com.localbypass.app.util

/**
 * Разбор строки аргументов ByeDPI.
 *
 * Отсекает опасное: подмену адреса и порта (`--ip`, `--port`), справку и демон.
 * Значения опций при этом могут быть записаны и слитно (`-t4`), и через пробел (`-t 4`),
 * а также как отрицательные числа (`-f -1`) — иначе половина готовых наборов считалась бы некорректной.
 */
object ByeArgs {
    private val forbidden = setOf("-i", "-p", "-h", "-v", "--help", "--version", "--daemon")

    /** Длинные опции, которым нужно значение: следующий токен — не новый флаг. */
    private val longValueOptions = setOf(
        "--conn-ip", "--buf-size", "--max-conn", "--debug",
        "--auto", "--auto-mode", "--cache-ttl", "--timeout", "--copy", "--cache-file",
        "--proto", "--hosts", "--pf", "--round", "--split", "--disorder", "--oob",
        "--disoob", "--fake", "--fake-sni", "--ttl", "--fake-data", "--fake-offset",
        "--fake-tls-mod", "--oob-data", "--mod-http", "--tlsrec", "--tlsminor",
        "--udp-fake", "--def-ttl", "--await-int", "--ipset", "--connect-to", "--comment",
        "--cache-merge", "--pidfile",
    )

    /** Короткие опции со значением. Опции без значения сюда не входят (например, -S, -Y). */
    private const val SHORT_VALUE = "ILuTByVsdoqfntlOeMrmaKgWCHj"

    /** Значение опции: не флаг, либо отрицательное число (-1, -2.5, -1+s). */
    private val valueLike = Regex("-?(\\d+(\\.\\d+)?|[A-Za-z].*)([+sS].*)?")

    /** Возвращает список аргументов, пустой список если строка пуста, или null если строка некорректна. */
    fun parse(text: String): List<String>? {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        var expectsValue = false
        for (t in tokens) {
            if (expectsValue) {
                if (t in forbidden || (t.startsWith("--ip") && !t.startsWith("--ipset"))) return null
                if (t.startsWith("-") && !valueLike.matches(t)) return null
                expectsValue = false
                continue
            }
            if (!t.startsWith("-")) return null
            if (t in forbidden) return null
            // Адрес и порт задаёт приложение: запрещаем и слитную запись -i127.0.0.1, -p8080.
            if (t.length >= 2 && t[1] != '-' && (t[1] == 'i' || t[1] == 'p')) return null
            if (t == "--ip" || t.startsWith("--ip=") || t == "--port" || t.startsWith("--port=")) return null

            if (t.startsWith("--")) {
                val name = t.substringBefore('=')
                if ('=' !in t && name in longValueOptions) expectsValue = true
            } else if (t.length == 2 && t[1] in SHORT_VALUE) {
                expectsValue = true
            }
            // Иначе значение приклеено к флагу: -t4, -a1, -f-1 — разбирать не нужно.
        }
        // Флаг со значением в самом конце строки — ошибка.
        return if (expectsValue) null else tokens
    }
}
