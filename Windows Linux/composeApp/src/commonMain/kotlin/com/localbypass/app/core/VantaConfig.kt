package com.localbypass.app.core

/**
 * Параметры запуска ядра `tgwsproxy` (раздел Vanta), которые не зависят от
 * платформы. Один и тот же набор используется Android- и Desktop-контроллерами,
 * чтобы аргументы командной строки не расходились между сборками.
 */
data class VantaConfig(
    /** `--no-secure`: CF-прокси и CF Worker работают по `ws://` (порт 80), без TLS. */
    val cfDisableTls: Boolean = true,
    /** `--cfproxy-worker-domain`: свой домен Cloudflare Worker. Пусто — авто-подбор. */
    val cfWorkerDomain: String = "",
    /** `--dc-ip`: прямые IP дата-центров в формате `2:149.154.167.220`. */
    val dcIpOverrides: List<String> = VantaArgs.DEFAULT_DC_OVERRIDES,
    /** Приоритет прямого WebSocket к DC. `false` отключает пул прямого WS. */
    val preferDirectWs: Boolean = true,
)

/**
 * Единый генератор аргументов `tgwsproxy` для Android и Desktop.
 *
 * Поддерживаемые нашей версией ядра флаги (Python `proxy/tg_ws_proxy.py`):
 *   --host, --port, --secret, --dc-ip DC:IP (repeatable), --no-secure,
 *   --cfproxy-domain (repeatable), --cfproxy-worker-domain (repeatable),
 *   --no-cfproxy, --no-h2, --fake-tls-domain, --force-test-dc,
 *   --proxy-protocol, --pool-size, --buf-kb, -v/--verbose, --log-file.
 *
 * Rust-ядро Android (`libtgwsproxy.so`) принимает те же настройки через
 * экспорты StartProxy / SetCfProxyConfig / SetCfWorkerDomains / SetDisableSecure /
 * SetPoolSize.
 */
object VantaArgs {

    /** Рабочие прямые IP для DC1–DC5: CF-фолбэк остаётся только резервом. */
    val DEFAULT_DC_OVERRIDES: List<String> = listOf(
        "1:149.154.175.50",
        "2:149.154.167.220",
        "3:149.154.175.100",
        "4:149.154.167.220",
        "5:149.154.171.5",
    )

    val DEFAULT_DC_OVERRIDES_TEXT: String = DEFAULT_DC_OVERRIDES.joinToString(",")

    const val REDACTED = "***"
    const val DEFAULT_POOL_SIZE = 4

    /** Разбирает `dc_ip` строку/список, отбрасывает мусор и дубликаты. */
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

    /** Возвращает рабочие значения по умолчанию, если после фильтрации ничего не осталось. */
    fun effectiveDcOverrides(raw: String): List<String> =
        parseDcOverrides(raw).ifEmpty { DEFAULT_DC_OVERRIDES }

    fun effectiveDcOverrides(raw: Iterable<String>): List<String> =
        effectiveDcOverrides(raw.joinToString(","))

    /** Некорректные токены — для подсветки поля в UI. */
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

    fun normalizeDomain(value: String): String =
        value.trim().lowercase().trimEnd('.')

    /**
     * Собирает аргументы запуска (без имени исполняемого файла и без
     * `-m proxy.tg_ws_proxy`). Секрет передаётся как есть только в процесс,
     * в журнал попадает отредактированная версия ([describe]).
     */
    fun build(
        port: Int,
        secret: String,
        config: VantaConfig,
        host: String = "127.0.0.1",
        verbose: Boolean = false,
    ): List<String> {
        val args = mutableListOf(
            "--host", host,
            "--port", port.toString(),
            "--secret", secret,
        )
        for (entry in effectiveDcOverrides(config.dcIpOverrides)) {
            args += "--dc-ip"
            args += entry
        }
        if (config.cfDisableTls) args += "--no-secure"

        val worker = normalizeDomain(config.cfWorkerDomain)
        if (worker.isNotEmpty() && isValidDomain(worker)) {
            args += "--cfproxy-worker-domain"
            args += worker
        }
        // Ядро всегда сначала пробует прямое WS. pool-size=0 отключает пул и
        // оставляет только CF/TCP-фолбэк — это и есть режим «не приоритет».
        if (!config.preferDirectWs) {
            args += "--pool-size"
            args += "0"
        }
        if (verbose) args += "--verbose"
        return args
    }

    /** Скрывает значение `--secret` перед записью команды в журнал. */
    fun redact(args: List<String>): List<String> {
        val result = ArrayList<String>(args.size)
        var index = 0
        while (index < args.size) {
            val token = args[index]
            if (token == "--secret") {
                result += token
                if (index + 1 < args.size) {
                    result += REDACTED
                    index += 2
                    continue
                }
            } else if (token.startsWith("--secret=")) {
                result += "--secret=$REDACTED"
                index++
                continue
            }
            result += token
            index++
        }
        return result
    }

    fun describe(args: List<String>): String = redact(args).joinToString(" ")
}
