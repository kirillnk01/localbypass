package com.localbypass.app.core

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Small persisted settings facade. Every value is a StateFlow so the UI and the
 * process managers observe the same source without callbacks or event buses.
 */
class SettingsRepository(private val store: KeyValueStore) {

    val theme = MutableStateFlow(store.get("theme") ?: "dark")
    val palette = MutableStateFlow(store.get("palette") ?: "lavender")
    val language = MutableStateFlow(store.get("language") ?: "ru")
    val cornerStyle = MutableStateFlow((store.get("corner") ?: "1").toIntOrNull() ?: 1)
    val textScale = MutableStateFlow((store.get("text_scale") ?: "1.0").toFloatOrNull() ?: 1.0f)
    val reduceMotion = MutableStateFlow(store.get("reduce_motion")?.toBoolean() ?: false)

    val byeConfigId = MutableStateFlow(store.get("bye_config") ?: "")
    val socksPort = MutableStateFlow((store.get("socks_port") ?: "1080").toIntOrNull() ?: 1080)
    val tgPort = MutableStateFlow((store.get("tg_port") ?: "1443").toIntOrNull() ?: 1443)
    val tgSecret = MutableStateFlow(
        store.get("tg_secret")?.takeIf { it.length == 32 && it.all { ch -> ch.isDigit() || ch.lowercaseChar() in 'a'..'f' } }
            ?: randomHex(16).also { store.put("tg_secret", it) }
    )

    /** `--no-secure`: Cloudflare-фолбэк и Worker идут по ws:// (порт 80). */
    val vantaCfDisableTls = MutableStateFlow(
        store.get("vanta_cf_disable_tls")?.toBoolean() ?: true
    )

    /** `--cfproxy-worker-domain`: собственный домен Cloudflare Worker. */
    val vantaCfWorkerDomain = MutableStateFlow(
        store.get("vanta_cf_worker_domain")?.let { VantaArgs.normalizeDomain(it) } ?: ""
    )

    /** `--dc-ip`: прямые IP дата-центров, по умолчанию рабочие DC1–DC5. */
    val vantaDcIpOverrides = MutableStateFlow(
        store.get("vanta_dc_ip_overrides") ?: VantaArgs.DEFAULT_DC_OVERRIDES_TEXT
    )

    /** Приоритет прямого WebSocket к дата-центрам перед CF-фолбэком. */
    val vantaPreferDirectWs = MutableStateFlow(
        store.get("vanta_prefer_direct_ws")?.toBoolean() ?: true
    )

    fun vantaConfig(): VantaConfig = VantaConfig(
        cfDisableTls = vantaCfDisableTls.value,
        cfWorkerDomain = vantaCfWorkerDomain.value,
        dcIpOverrides = VantaArgs.effectiveDcOverrides(vantaDcIpOverrides.value),
        preferDirectWs = vantaPreferDirectWs.value,
    )

    val autoRestart = MutableStateFlow(store.get("auto_restart")?.toBoolean() ?: true)
    val confirmStop = MutableStateFlow(store.get("confirm_stop")?.toBoolean() ?: false)
    val closeToTray = MutableStateFlow(store.get("close_to_tray")?.toBoolean() ?: false)
    val startMinimized = MutableStateFlow(store.get("start_minimized")?.toBoolean() ?: false)
    /** Фоновый режим: приложение стартует скрытым и сворачивается в трей вместо выхода. */
    val backgroundMode = MutableStateFlow(store.get("background_mode")?.toBoolean() ?: false)
    val showLogs = MutableStateFlow(store.get("show_logs")?.toBoolean() ?: true)

    /** Empty means "use bundled/dev dop". A non-empty value is an absolute folder. */
    val dopPath = MutableStateFlow(store.get("dop_path") ?: "")

    fun setTheme(value: String) {
        theme.value = value
        store.put("theme", value)
    }

    fun setPalette(value: String) {
        palette.value = value
        store.put("palette", value)
    }

    fun setLanguage(value: String) {
        language.value = value
        store.put("language", value)
    }

    fun setCornerStyle(value: Int) {
        cornerStyle.value = value.coerceIn(0, 2)
        store.put("corner", cornerStyle.value.toString())
    }

    fun setTextScale(value: Float) {
        textScale.value = value.coerceIn(0.85f, 1.3f)
        store.put("text_scale", textScale.value.toString())
    }

    fun setReduceMotion(value: Boolean) {
        reduceMotion.value = value
        store.put("reduce_motion", value.toString())
    }

    fun setByeConfigId(value: String) {
        byeConfigId.value = value
        store.put("bye_config", value)
    }

    fun setSocksPort(value: Int) {
        socksPort.value = value.coerceIn(1, 65535)
        store.put("socks_port", socksPort.value.toString())
    }

    fun setTgPort(value: Int) {
        tgPort.value = value.coerceIn(1, 65535)
        store.put("tg_port", tgPort.value.toString())
    }

    fun setTgSecret(value: String) {
        val clean = value.trim().lowercase()
        if (clean.length == 32 && clean.all { it.isDigit() || it in 'a'..'f' }) {
            tgSecret.value = clean
            store.put("tg_secret", clean)
        }
    }

    fun regenerateTgSecret() = setTgSecret(randomHex(16))

    fun setVantaCfDisableTls(value: Boolean) {
        vantaCfDisableTls.value = value
        store.put("vanta_cf_disable_tls", value.toString())
    }

    fun setVantaCfWorkerDomain(value: String) {
        val domain = VantaArgs.normalizeDomain(value)
        vantaCfWorkerDomain.value = domain
        store.put("vanta_cf_worker_domain", domain)
    }

    fun setVantaDcIpOverrides(value: String) {
        // Храним введённую строку целиком: недописанный адрес не должен
        // затирать уже настроенные рабочие IP. При запуске мусор отфильтруется.
        vantaDcIpOverrides.value = value
        store.put("vanta_dc_ip_overrides", value)
    }

    fun resetVantaDcIpOverrides() = setVantaDcIpOverrides(VantaArgs.DEFAULT_DC_OVERRIDES_TEXT)

    fun setVantaPreferDirectWs(value: Boolean) {
        vantaPreferDirectWs.value = value
        store.put("vanta_prefer_direct_ws", value.toString())
    }

    fun setAutoRestart(value: Boolean) {
        autoRestart.value = value
        store.put("auto_restart", value.toString())
    }

    fun setConfirmStop(value: Boolean) {
        confirmStop.value = value
        store.put("confirm_stop", value.toString())
    }

    fun setCloseToTray(value: Boolean) {
        closeToTray.value = value
        store.put("close_to_tray", value.toString())
    }

    fun setStartMinimized(value: Boolean) {
        startMinimized.value = value
        store.put("start_minimized", value.toString())
    }

    fun setBackgroundMode(value: Boolean) {
        backgroundMode.value = value
        store.put("background_mode", value.toString())
    }

    fun setShowLogs(value: Boolean) {
        showLogs.value = value
        store.put("show_logs", value.toString())
    }

    fun setDopPath(value: String) {
        dopPath.value = value
        store.put("dop_path", value)
    }
}
