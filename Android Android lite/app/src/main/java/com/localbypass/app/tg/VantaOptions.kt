package com.localbypass.app.tg

/**
 * Параметры запуска нативного ядра `libtgwsproxy.so` (раздел Vanta).
 *
 * В Android-сборке нет CLI: те же значения передаются через JNI-экспорты
 * StartProxy / SetCfProxyConfig / SetCfWorkerDomains / SetDisableSecure /
 * SetPoolSize. Формат `dc_ip` совпадает с `--dc-ip` десктопного ядра,
 * поэтому журнал запуска выглядит одинаково на обеих платформах.
 */
data class VantaConfig(
    val cfDisableTls: Boolean = true,
    val cfWorkerDomain: String = "",
    val dcIpOverrides: List<String> = VantaArgs.DEFAULT_DC_OVERRIDES,
    val preferDirectWs: Boolean = true,
)

object VantaArgs {

    val DEFAULT_DC_OVERRIDES: List<String> = listOf(
        "1:149.154.175.50",
        "2:149.154.167.220",
        "3:149.154.175.100",
        "4:149.154.167.220",
        "5:149.154.171.5",
    )

    val DEFAULT_DC_OVERRIDES_TEXT: String = DEFAULT_DC_OVERRIDES.joinToString(",")

    const val REDACTED = "***"

    fun parseDcOverrides(raw: String): List<String> {
        val result = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        for (token in raw.split(',', ';', ' ', '\n', '\r', '\t')) {
            val entry = token.trim()
            if (entry.isEmpty()) continue
            val normalized = normalizeDcOverride(entry) ?: continue
            if (seen.add(normalized)) result += normalized
        }
        return result
    }

    fun parseDcOverrides(raw: Iterable<String>): List<String> =
        parseDcOverrides(raw.joinToString(","))

    fun effectiveDcOverrides(raw: String): List<String> =
        parseDcOverrides(raw).ifEmpty { DEFAULT_DC_OVERRIDES }

    fun effectiveDcOverrides(raw: Iterable<String>): List<String> =
        effectiveDcOverrides(raw.joinToString(","))

    fun invalidDcTokens(raw: String): List<String> =
        raw.split(',', ';', ' ', '\n', '\r', '\t')
            .map { it.trim() }
            .filter { it.isNotEmpty() && normalizeDcOverride(it) == null }

    fun isValidDcOverrides(raw: String): Boolean = raw.isBlank() || invalidDcTokens(raw).isEmpty()

    fun normalizeDcOverride(entry: String): String? {
        val colon = entry.indexOf(':')
        if (colon <= 0 || colon == entry.lastIndex) return null
        val dcPart = entry.substring(0, colon).trim()
        val ipPart = entry.substring(colon + 1).trim()
        val dc = dcPart.toIntOrNull() ?: return null
        if (dc == 0 || dc < -999 || dc > 999) return null
        if (!isValidIpv4(ipPart)) return null
        return "$dc:$ipPart"
    }

    fun isValidIpv4(value: String): Boolean {
        val parts = value.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() &&
                part.length <= 3 &&
                part.all { it in '0'..'9' } &&
                (part.toIntOrNull()?.let { it in 0..255 } == true)
        }
    }

    fun isValidDomain(value: String): Boolean {
        val domain = value.trim().lowercase().trimEnd('.')
        if (domain.isEmpty() || domain.length > 253) return false
        val labels = domain.split('.')
        if (labels.size < 2) return false
        if (labels.any { it.isEmpty() || it.length > 63 }) return false
        if (labels.any { it.startsWith('-') || it.endsWith('-') }) return false
        if (labels.any { label -> label.any { !(it.isLetterOrDigit() || it == '-') } }) return false
        val tld = labels.last()
        return tld.length >= 2 && tld.any { it.isLetter() }
    }

    fun normalizeDomain(value: String): String = value.trim().lowercase().trimEnd('.')

    /**
     * Строка для журнала. JNI не принимает CLI, поэтому это не команда запуска,
     * а те же эквивалентные параметры ядра — без секрета.
     */
    fun describe(
        port: Int,
        secret: String,
        config: VantaConfig,
        host: String = "127.0.0.1",
    ): String = buildString {
        append("--host ").append(host)
        append(" --port ").append(port)
        append(" --secret ").append(REDACTED)
        effectiveDcOverrides(config.dcIpOverrides).forEach { append(" --dc-ip ").append(it) }
        if (config.cfDisableTls) append(" --no-secure")
        val worker = normalizeDomain(config.cfWorkerDomain)
        if (worker.isNotEmpty() && isValidDomain(worker)) {
            append(" --cfproxy-worker-domain ").append(worker)
        }
        if (!config.preferDirectWs) append(" --pool-size 0")
        append(" (JNI, secret=${secret.length} hex)")
    }
}
