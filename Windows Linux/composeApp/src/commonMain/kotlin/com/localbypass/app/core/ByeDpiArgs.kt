package com.localbypass.app.core

/**
 * ByeDPI argument validation. The application owns the listen address and port,
 * therefore any preset that tries to override `--ip`/`--port` is rejected instead
 * of being silently rewritten. Tokens are passed to ProcessBuilder directly, never
 * through a shell, so quoting/injection cannot escape the argument list.
 */
object ByeDpiArgs {

    private val forbidden = setOf(
        "-i", "--ip",
        "-p", "--port",
        "-h", "--help",
        "-v", "--version",
        "--daemon",
    )

    private val forbiddenPrefixes = listOf(
        "--ip=",
        "--port=",
        "-i",
        "-p",
    )

    fun tokenize(input: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var escaped = false
        var tokenStarted = false

        fun flush() {
            if (tokenStarted) {
                tokens += current.toString()
                current.clear()
                tokenStarted = false
            }
        }

        for (ch in input) {
            when {
                escaped -> {
                    current.append(ch)
                    escaped = false
                    tokenStarted = true
                }
                ch == '\\' -> {
                    escaped = true
                    tokenStarted = true
                }
                quote != null -> {
                    if (ch == quote) quote = null else current.append(ch)
                    tokenStarted = true
                }
                ch == '\'' || ch == '"' -> {
                    quote = ch
                    tokenStarted = true
                }
                ch.isWhitespace() -> flush()
                ch == '\u0000' || ch == '\n' || ch == '\r' -> return emptyList()
                else -> {
                    current.append(ch)
                    tokenStarted = true
                }
            }
        }
        if (escaped || quote != null) return emptyList()
        flush()
        return tokens
    }

    /** Returns null when a preset is invalid or tries to change the listen endpoint. */
    fun sanitize(raw: String): List<String>? {
        val tokens = tokenize(raw)
        if (tokens.isEmpty()) return null
        for (token in tokens) {
            if (token in forbidden) return null
            if (forbiddenPrefixes.any { prefix ->
                    token.startsWith(prefix) && prefix.length > 2
                }
            ) {
                return null
            }
            if (token.startsWith("--ip=") || token.startsWith("--port=")) return null
            if (token.length > 2 && token.startsWith("-") && !token.startsWith("--")) {
                val short = token.substring(1)
                if (short.startsWith("i") || short.startsWith("p")) return null
            }
        }
        return tokens
    }

    /**
     * Flags that the bundled `ciadpi` build does not understand. Android strategies
     * (and the extended catalogue) use them, and ciadpi exits immediately when it
     * sees an unknown option — which used to make most autopick candidates fail
     * before they could even be tested. They are dropped here so the same preset
     * works both in the probe and in the live Aether process.
     */
    private val unsupported = setOf("-S", "-Y", "--md5sig")

    /**
     * Builds the final command line: preset strategy + forced loopback endpoint.
     * `--debug 1` is appended only when the preset does not request its own level,
     * so the UI always has something useful in the log window. Autopick probes pass
     * `debug = false`: their output is discarded and would only slow the check down.
     */
    fun build(raw: String, host: String, port: Int, debug: Boolean = true): List<String>? {
        val preset = (sanitize(raw) ?: return null).filterNot { it in unsupported }
        if (preset.isEmpty()) return null
        val hasDebug = preset.any {
            it == "--debug" || it == "-x" || it.startsWith("--debug=") ||
                (it.startsWith("-x") && it.length > 2)
        }
        val withDebug = if (!debug || hasDebug) preset else preset + listOf("--debug", "1")
        return withDebug + listOf("--ip", host, "--port", port.toString())
    }
}
