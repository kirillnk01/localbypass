package com.localbypass.app.core

/**
 * Parser for `dop/presets.js`.
 *
 * The file is a plain CommonJS array, not JSON, so it is kept verbatim as the
 * single source of truth and parsed with one tolerant object-level regex. This
 * keeps updates to `dop/` zero-effort: replace the file, press "Reload" in the UI.
 */
object PresetParser {

    private val objectRegex = Regex(
        pattern = """\{\s*id:\s*'([^']*)'\s*,\s*platforms:\s*\[([^\]]*)]\s*,\s*name:\s*'([^']*)'\s*,\s*description:\s*'([^']*)'\s*,\s*args:\s*'([^']*)'\s*}""",
        options = setOf(RegexOption.DOT_MATCHES_ALL),
    )

    fun parse(source: String): List<ByeDpiConfig> {
        val result = mutableListOf<ByeDpiConfig>()
        objectRegex.findAll(source).forEach { match ->
            val platforms = match.groupValues[2]
                .split(',')
                .map { it.trim().trim('\'', '"') }
                .filter { it.isNotEmpty() }
            result += ByeDpiConfig(
                id = match.groupValues[1].trim(),
                platforms = platforms,
                name = match.groupValues[3].trim(),
                description = match.groupValues[4].trim(),
                args = match.groupValues[5].trim(),
            )
        }
        return result.distinctBy { it.id }
    }

    fun tagsOf(args: String): Set<String> {
        val tags = linkedSetOf<String>()
        ByeDpiArgs.tokenize(args).forEach { token ->
            when {
                token == "--split" || token.startsWith("-s") -> tags += "split"
                token == "--disorder" || token.startsWith("-d") -> tags += "disorder"
                token.startsWith("-o") || token == "--oob" || token == "--disoob" -> tags += "oob"
                token == "--fake" || token.startsWith("-f") -> tags += "fake"
                token == "--ttl" || token.startsWith("-t") -> tags += "ttl"
                token.startsWith("-r") || token == "--tlsrec" -> tags += "tlsrec"
                token.startsWith("--auto") || token.startsWith("-A") -> tags += "auto"
            }
        }
        return tags
    }

    fun defaultFor(os: DesktopOs, configs: List<ByeDpiConfig>): ByeDpiConfig? {
        val preferredId = when (os) {
            DesktopOs.WINDOWS -> "w1"
            DesktopOs.LINUX -> "l1"
            else -> null
        }
        return configs.firstOrNull { it.id == preferredId }
            ?: configs.firstOrNull { it.supports(os) }
            ?: configs.firstOrNull()
    }
}
