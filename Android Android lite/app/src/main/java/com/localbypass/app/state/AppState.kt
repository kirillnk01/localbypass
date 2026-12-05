package com.localbypass.app.state

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import android.content.Context
import android.content.SharedPreferences
import com.localbypass.app.tg.VantaArgs
import com.localbypass.app.tg.VantaConfig
import com.localbypass.app.util.ByeArgs
import com.localbypass.app.util.Validate
import com.localbypass.app.vpn.AetherPresets
import com.localbypass.app.vpn.Autopick
import com.localbypass.app.vpn.AutopickService
import com.localbypass.app.vpn.ResolvedConfig
import com.localbypass.app.vpn.UserConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

/** Все настройки и статусы. Инициализируется в LocalBypassApp.onCreate. */
private const val DEFAULT_STICKER_X = 0.72f
private const val DEFAULT_STICKER_Y = 0.12f

object AppState {
    const val DEFAULT_PORT = 1443
    const val DEFAULT_DNS = "1.1.1.1"
    const val DEFAULT_DC = "149.154.167.220"
    private const val PREFS = "localbypass"
    private lateinit var prefs: SharedPreferences

    private val _aether = MutableStateFlow(Status.OFF)
    val aether: StateFlow<Status> = _aether.asStateFlow()
    private val _aetherError = MutableStateFlow<String?>(null)
    val aetherError: StateFlow<String?> = _aetherError.asStateFlow()
    private val _aetherSince = MutableStateFlow(0L)
    val aetherSince: StateFlow<Long> = _aetherSince.asStateFlow()

    private val _vanta = MutableStateFlow(Status.OFF)
    val vanta: StateFlow<Status> = _vanta.asStateFlow()
    private val _vantaError = MutableStateFlow<String?>(null)
    val vantaError: StateFlow<String?> = _vantaError.asStateFlow()
    private val _vantaSince = MutableStateFlow(0L)
    val vantaSince: StateFlow<Long> = _vantaSince.asStateFlow()

    val aetherPreset = MutableStateFlow(AetherPresets.DEFAULT_ID)
    val customConfigs = MutableStateFlow<List<UserConfig>>(emptyList())
    val favorites = MutableStateFlow<Set<String>>(emptySet())
    val vantaPort = MutableStateFlow(DEFAULT_PORT)
    val vantaSecret = MutableStateFlow("")
    val dns = MutableStateFlow(DEFAULT_DNS)
    val extraArgs = MutableStateFlow("")
    /** Устаревшее поле одного IP: оставлено для совместимости и диагностики. */
    val dcIp = MutableStateFlow(DEFAULT_DC)
    /** `--no-secure`: CF-прокси и Worker по ws:// (порт 80). */
    val vantaCfDisableTls = MutableStateFlow(true)
    /** `--cfproxy-worker-domain`: свой домен Cloudflare Worker. */
    val vantaCfWorkerDomain = MutableStateFlow("")
    /** `--dc-ip`: прямые IP дата-центров, по умолчанию рабочие DC1–DC5. */
    val vantaDcIpOverrides = MutableStateFlow(VantaArgs.DEFAULT_DC_OVERRIDES_TEXT)
    /** Приоритет прямого WebSocket к DC перед CF-фолбэком. */
    val vantaPreferDirectWs = MutableStateFlow(true)
    val bypassApps = MutableStateFlow<Set<String>>(emptySet())
    val autostart = MutableStateFlow(false)
    val autoReconnect = MutableStateFlow(true)
    val theme = MutableStateFlow("system")
    val haptics = MutableStateFlow(true)
    val palette = MutableStateFlow("lavender")
    val powerShape = MutableStateFlow("cookie")
    /** 0 — мягкое (16 dp), 1 — выразительное (28 dp), 2 — максимальное (40 dp). */
    val cornerStyle = MutableStateFlow(1)
    val textScale = MutableStateFlow(1.0f)
    val showUptime = MutableStateFlow(true)
    val showTraffic = MutableStateFlow(true)
    val reduceMotion = MutableStateFlow(false)
    val onboarded = MutableStateFlow(false)
    /** Показывать запрос «заменить активное VPN?» перед запуском Aether. */
    val replaceVpnPrompt = MutableStateFlow(false)
    /** Фигуры на фоне: cookie (по умолчанию), flower, squircle, circle, none. */
    val bgShape = MutableStateFlow("cookie")
    /** Яркость фигур на фоне: 0 слабая, 1 средняя, 2 сильная. */
    val bgOpacity = MutableStateFlow(1)
    /** Подписи под иконками в панели навигации. По умолчанию включены, как в настольной версии. */
    val showLabels = MutableStateFlow(true)
    /** Автоотключение Aether в минутах, 0 — выключено. */
    val autoOffMinutes = MutableStateFlow(0)
    /** Момент, когда Aether выключится сам (epoch ms), 0 — не запланировано. */
    val autoOffAt = MutableStateFlow(0L)
    val vantaOnLaunch = MutableStateFlow(false)
    val rememberTab = MutableStateFlow(true)
    val lastTab = MutableStateFlow("AETHER")
    val accent = MutableStateFlow("indigo")
    val dynamicColor = MutableStateFlow(false)
    val confirmStop = MutableStateFlow(false)
    val probeAfterStart = MutableStateFlow(false)
    /** Последний замер: null — не было, -1 — не удалось, иначе миллисекунды. */
    val lastProbeMs = MutableStateFlow<Long?>(null)

    /** Нужно ли запустить Aether снова после остановки (смена конфигурации на лету). */
    @Volatile var pendingRestart = false

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        appContext = context.applicationContext
        testHost.value = prefs.getString("test_host", "www.google.com") ?: "www.google.com"
        compactMode.value = prefs.getString("compact_mode", "auto") ?: "auto"
        bgAnimate.value = prefs.getBoolean("bg_animate", true)
        notifyErrors.value = prefs.getBoolean("notify_errors", true)
        starsParallax.value = prefs.getBoolean("stars_parallax", false)
        autopickYouTube.value = prefs.getBoolean("autopick_youtube", true)
        autopickDiscord.value = prefs.getBoolean("autopick_discord", true)
        autopickCloudflare.value = prefs.getBoolean("autopick_cloudflare", true)
        autopickSocial.value = prefs.getBoolean("autopick_social", true)
        autopickThreshold.value = prefs.getInt("autopick_threshold", 70).coerceIn(40, 100)
        autopickOnFirstRun.value = prefs.getBoolean("autopick_first_run", true)
        val legacy = prefs.getInt("aether_strategy", -1)
        aetherPreset.value = prefs.getString("aether_preset", null)
            ?: legacy.takeIf { it in 0..2 }?.let { AetherPresets.builtin[it].id }
            ?: AetherPresets.DEFAULT_ID
        customConfigs.value = parseCustom(prefs.getString("custom_configs", "") ?: "")
        favorites.value = HashSet(prefs.getStringSet("favorites", emptySet()) ?: emptySet())
        vantaPort.value = prefs.getInt("vanta_port", DEFAULT_PORT)
        vantaSecret.value = prefs.getString("vanta_secret", null) ?: newSecret().also {
            prefs.edit().putString("vanta_secret", it).apply()
        }
        dns.value = prefs.getString("dns", DEFAULT_DNS) ?: DEFAULT_DNS
        extraArgs.value = prefs.getString("extra_args", "") ?: ""
        dcIp.value = prefs.getString("dc_ip", DEFAULT_DC) ?: DEFAULT_DC
        vantaCfDisableTls.value = prefs.getBoolean("vanta_cf_disable_tls", true)
        vantaCfWorkerDomain.value = prefs.getString("vanta_cf_worker_domain", "") ?: ""
        vantaDcIpOverrides.value = prefs.getString("vanta_dc_ip_overrides", null)
            ?: VantaArgs.DEFAULT_DC_OVERRIDES_TEXT
        vantaPreferDirectWs.value = prefs.getBoolean("vanta_prefer_direct_ws", true)
        bypassApps.value = HashSet(prefs.getStringSet("bypass_apps", emptySet()) ?: emptySet())
        autostart.value = prefs.getBoolean("autostart", false)
        autoReconnect.value = prefs.getBoolean("auto_reconnect", true)
        theme.value = prefs.getString("theme", "system") ?: "system"
        haptics.value = prefs.getBoolean("haptics", true)
        accent.value = prefs.getString("accent", "indigo") ?: "indigo"
        dynamicColor.value = prefs.getBoolean("dynamic", false)
        confirmStop.value = prefs.getBoolean("confirm_stop", false)
        probeAfterStart.value = prefs.getBoolean("probe_after_start", false)
        palette.value = prefs.getString("palette", "lavender") ?: "lavender"
        powerShape.value = prefs.getString("power_shape", "cookie") ?: "cookie"
        cornerStyle.value = prefs.getInt("corner", 1).coerceIn(0, 2)
        textScale.value = prefs.getFloat("text_scale", 1.0f)
        showUptime.value = prefs.getBoolean("show_uptime", true)
        showTraffic.value = prefs.getBoolean("show_traffic", true)
        reduceMotion.value = prefs.getBoolean("reduce_motion", false)
        onboarded.value = prefs.getBoolean("onboarded", false)
        autoUpdate.value = prefs.getBoolean("auto_update", true)
        keepScreenOn.value = prefs.getBoolean("keep_screen_on", false)
        // Сезонные эффекты по умолчанию выключены. Сохранённый «auto» (авто по календарю)
        // больше не поддерживается и сбрасывается на «default».
        seasonMode.value = prefs.getString("season_mode", "default")
            ?.takeUnless { it == "auto" } ?: "default"
        if (prefs.getString("season_mode", null) == "auto") prefs.edit().putString("season_mode", "default").apply()
        effects.value = prefs.getString("effects", "mid") ?: "mid"
        batterySaver.value = prefs.getBoolean("battery_saver", true)
        customOn.value = prefs.getBoolean("custom_on", true)
        language.value = prefs.getString("language", "auto") ?: "auto"
        stickerX.value = prefs.getFloat("sticker_x", DEFAULT_STICKER_X)
        stickerY.value = prefs.getFloat("sticker_y", DEFAULT_STICKER_Y)
        whatsNewVersion.value = prefs.getString("whats_new_v", "") ?: ""
        whatsNew.value = prefs.getString("whats_new_t", "") ?: ""
        wallpaperPath.value = prefs.getString("wallpaper", "") ?: ""
        stickerPath.value = prefs.getString("sticker", "") ?: ""
        stickerShape.value = prefs.getString("sticker_shape", "cookie") ?: "cookie"
        elements.value = Element.listFromJson(prefs.getString("elements_json", "[]") ?: "[]")
        val legacySticker = prefs.getString("sticker", "") ?: ""
        if (elements.value.isEmpty() && legacySticker.isNotEmpty()) {
            elements.value = listOf(
                Element(
                    id = "sticker", kind = "photo",
                    x = prefs.getFloat("sticker_x", DEFAULT_STICKER_X),
                    y = prefs.getFloat("sticker_y", DEFAULT_STICKER_Y),
                    sizeDp = 150,
                    shape = prefs.getString("sticker_shape", "cookie") ?: "cookie",
                    path = legacySticker,
                )
            )
        }
        betaUpdates.value = prefs.getBoolean("beta_updates", false)
        updateIntervalHours.value = prefs.getInt("update_interval_h", 12)
        dismissedUpdate.value = prefs.getString("dismissed_update", "") ?: ""
        announcementDismissed.value = prefs.getString("announce_dismissed", "") ?: ""
        foundEaster.value = HashSet(prefs.getStringSet("easter", emptySet()) ?: emptySet())
        bgShape.value = prefs.getString("bg_shape", "cookie") ?: "cookie"
        bgOpacity.value = prefs.getInt("bg_opacity", 1).coerceIn(0, 2)
        showLabels.value = prefs.getBoolean("show_labels", true)
        autoOffMinutes.value = prefs.getInt("auto_off", 0)
        vantaOnLaunch.value = prefs.getBoolean("vanta_on_launch", false)
        rememberTab.value = prefs.getBoolean("remember_tab", true)
        lastTab.value = prefs.getString("last_tab", "AETHER") ?: "AETHER"
    }

    /** Аргументы, которые получит ByeDPI при следующем запуске. */
    fun activeConfig(): ResolvedConfig = AetherPresets.resolve(aetherPreset.value, customConfigs.value)

    fun setPreset(id: String) {
        aetherPreset.value = id
        prefs.edit().putString("aether_preset", id).apply()
    }

    /** Сохраняет текущие параметры под именем. Возвращает текст ошибки или null при успехе. */
    fun saveCustom(name: String, args: String): String? {
        val n = name.trim()
        if (n.isEmpty() || n.length > 32 || n.contains('\t') || n.contains('\n')) return trNow("Имя от 1 до 32 символов", "Name must be 1 to 32 characters")
        if (ByeArgs.parse(args).let { it == null || it.isEmpty() }) return trNow("Параметры некорректны или пусты", "Parameters are invalid or empty")
        val list = customConfigs.value.toMutableList()
        val existing = list.indexOfFirst { it.name == n }
        if (existing < 0 && list.size >= AetherPresets.MAX_CUSTOM) return trNow("Можно сохранить не больше ${AetherPresets.MAX_CUSTOM} конфигураций", "You can save up to ${AetherPresets.MAX_CUSTOM} configurations")
        val item = UserConfig(n, args.trim())
        if (existing >= 0) list[existing] = item else list += item
        customConfigs.value = list
        prefs.edit().putString("custom_configs", serializeCustom(list)).apply()
        return null
    }

    fun deleteCustom(name: String) {
        val list = customConfigs.value.filterNot { it.name == name }
        customConfigs.value = list
        prefs.edit().putString("custom_configs", serializeCustom(list)).apply()
        if (aetherPreset.value == AetherPresets.CUSTOM_PREFIX + name) setPreset(AetherPresets.DEFAULT_ID)
        toggleFavorite(AetherPresets.CUSTOM_PREFIX + name, force = false)
    }

    fun toggleFavorite(id: String, force: Boolean? = null) {
        val current = favorites.value
        val next = if (force == null) {
            if (id in current) current - id else current + id
        } else {
            if (force) current + id else current - id
        }
        favorites.value = next
        prefs.edit().putStringSet("favorites", HashSet(next)).apply()
    }

    private fun serializeCustom(list: List<UserConfig>): String =
        list.joinToString("\n") { "${it.name}\t${it.args}" }

    private fun parseCustom(s: String): List<UserConfig> =
        s.lines().mapNotNull { line ->
            val p = line.split("\t")
            if (p.size == 2 && p[0].isNotBlank()) UserConfig(p[0], p[1]) else null
        }

    fun setDns(value: String) { dns.value = value; prefs.edit().putString("dns", value).apply() }
    fun setExtraArgs(value: String) { extraArgs.value = value; prefs.edit().putString("extra_args", value).apply() }
    fun setDcIp(value: String) { dcIp.value = value; prefs.edit().putString("dc_ip", value).apply() }
    fun setPort(port: Int) { vantaPort.value = port; prefs.edit().putInt("vanta_port", port).apply() }

    fun setVantaCfDisableTls(value: Boolean) {
        vantaCfDisableTls.value = value
        prefs.edit().putBoolean("vanta_cf_disable_tls", value).apply()
    }

    fun setVantaCfWorkerDomain(value: String) {
        val domain = VantaArgs.normalizeDomain(value)
        vantaCfWorkerDomain.value = domain
        prefs.edit().putString("vanta_cf_worker_domain", domain).apply()
    }

    fun setVantaDcIpOverrides(value: String) {
        vantaDcIpOverrides.value = value
        prefs.edit().putString("vanta_dc_ip_overrides", value).apply()
    }

    fun resetVantaDcIpOverrides() = setVantaDcIpOverrides(VantaArgs.DEFAULT_DC_OVERRIDES_TEXT)

    fun setVantaPreferDirectWs(value: Boolean) {
        vantaPreferDirectWs.value = value
        prefs.edit().putBoolean("vanta_prefer_direct_ws", value).apply()
    }

    /** Снимок параметров ядра для передачи в JNI. */
    fun vantaConfig(): VantaConfig = VantaConfig(
        cfDisableTls = vantaCfDisableTls.value,
        cfWorkerDomain = vantaCfWorkerDomain.value,
        dcIpOverrides = VantaArgs.effectiveDcOverrides(vantaDcIpOverrides.value),
        preferDirectWs = vantaPreferDirectWs.value,
    )

    fun regenerateSecret() {
        val secret = newSecret()
        vantaSecret.value = secret
        prefs.edit().putString("vanta_secret", secret).apply()
    }

    fun setBypassApps(value: Set<String>) {
        bypassApps.value = HashSet(value)
        prefs.edit().putStringSet("bypass_apps", HashSet(value)).apply()
    }

    fun setAutostart(value: Boolean) { autostart.value = value; prefs.edit().putBoolean("autostart", value).apply() }
    fun setAutoReconnect(value: Boolean) { autoReconnect.value = value; prefs.edit().putBoolean("auto_reconnect", value).apply() }
    fun setTheme(value: String) { theme.value = value; prefs.edit().putString("theme", value).apply() }
    fun setHaptics(value: Boolean) { haptics.value = value; prefs.edit().putBoolean("haptics", value).apply() }
    fun setAccent(value: String) { accent.value = value; prefs.edit().putString("accent", value).apply() }
    fun setDynamicColor(value: Boolean) { dynamicColor.value = value; prefs.edit().putBoolean("dynamic", value).apply() }
    fun setConfirmStop(value: Boolean) { confirmStop.value = value; prefs.edit().putBoolean("confirm_stop", value).apply() }
    fun setProbeAfterStart(value: Boolean) { probeAfterStart.value = value; prefs.edit().putBoolean("probe_after_start", value).apply() }
    fun setLastProbe(ms: Long?) { lastProbeMs.value = ms }

    fun setPalette(v: String) { palette.value = v; prefs.edit().putString("palette", v).apply() }
    fun setPowerShape(v: String) { powerShape.value = v; prefs.edit().putString("power_shape", v).apply() }
    fun setCornerStyle(v: Int) { cornerStyle.value = v; prefs.edit().putInt("corner", v).apply() }
    fun setTextScale(v: Float) { textScale.value = v; prefs.edit().putFloat("text_scale", v).apply() }
    fun setShowUptime(v: Boolean) { showUptime.value = v; prefs.edit().putBoolean("show_uptime", v).apply() }
    fun setShowTraffic(v: Boolean) { showTraffic.value = v; prefs.edit().putBoolean("show_traffic", v).apply() }
    fun setReduceMotion(v: Boolean) { reduceMotion.value = v; prefs.edit().putBoolean("reduce_motion", v).apply() }
    fun setOnboarded(v: Boolean) { onboarded.value = v; prefs.edit().putBoolean("onboarded", v).apply() }

    fun setBgShape(v: String) { bgShape.value = v; prefs.edit().putString("bg_shape", v).apply() }
    fun setBgOpacity(v: Int) { bgOpacity.value = v; prefs.edit().putInt("bg_opacity", v).apply() }
    fun setShowLabels(v: Boolean) { showLabels.value = v; prefs.edit().putBoolean("show_labels", v).apply() }
    fun setAutoOffMinutes(v: Int) { autoOffMinutes.value = v; prefs.edit().putInt("auto_off", v).apply() }
    fun setVantaOnLaunch(v: Boolean) { vantaOnLaunch.value = v; prefs.edit().putBoolean("vanta_on_launch", v).apply() }
    fun setRememberTab(v: Boolean) { rememberTab.value = v; prefs.edit().putBoolean("remember_tab", v).apply() }
    fun setLastTab(v: String) { lastTab.value = v; prefs.edit().putString("last_tab", v).apply() }

    /** Сбрасывает счётчики статистики. История сеансов очищается отдельно. */
    fun resetCounters() {
        val e = prefs.edit()
        prefs.all.keys.filter { it.startsWith("use_") || it == "aether_starts" || it == "aether_fails" }.forEach { e.remove(it) }
        e.apply()
    }

    /** Обои: путь к файлу в папке приложения, пустая строка — без обоев. */
    val wallpaperPath = MutableStateFlow("")
    fun setWallpaper(p: String) { wallpaperPath.value = p; prefs.edit().putString("wallpaper", p).apply() }

    /** Стикер из фото: путь и форма обрезки (cookie, circle, squircle, flower). */
    val stickerPath = MutableStateFlow("")
    val stickerShape = MutableStateFlow("cookie")
    fun setSticker(p: String) { stickerPath.value = p; prefs.edit().putString("sticker", p).apply() }
    fun setStickerShape(s: String) { stickerShape.value = s; prefs.edit().putString("sticker_shape", s).apply() }

    /** Тема по сезону: default (выключено), autumn или winter. Автопереключения нет. */
    val seasonMode = MutableStateFlow("default")
    fun setSeasonMode(m: String) {
        val v = if (m == "auto") "default" else m
        seasonMode.value = v
        prefs.edit().putString("season_mode", v).apply()
    }

    /** Текст «что нового» и версия, к которой он относится. Показывается один раз после обновления. */
    val whatsNew = MutableStateFlow("")
    val whatsNewVersion = MutableStateFlow("")
    fun setWhatsNew(version: String, text: String) {
        whatsNewVersion.value = version
        whatsNew.value = text
        prefs.edit().putString("whats_new_v", version).putString("whats_new_t", text).putString("whats_new_seen", "").apply()
    }
    fun markWhatsNewSeen() { prefs.edit().putString("whats_new_seen", whatsNewVersion.value).apply() }
    fun whatsNewSeen(): Boolean = prefs.getString("whats_new_seen", "") == whatsNewVersion.value

    /** Позиция стикера: доли ширины и высоты экрана (верхний левый угол). */
    val stickerX = MutableStateFlow(DEFAULT_STICKER_X)
    val stickerY = MutableStateFlow(DEFAULT_STICKER_Y)
    /** Режим расстановки: стикер можно перетаскивать. Не сохраняется. */
    val layoutEdit = MutableStateFlow(false)

    fun moveSticker(x: Float, y: Float) {
        stickerX.value = x.coerceIn(0f, 0.9f)
        stickerY.value = y.coerceIn(0f, 0.9f)
    }

    fun saveStickerPosition() {
        prefs.edit().putFloat("sticker_x", stickerX.value).putFloat("sticker_y", stickerY.value).apply()
    }

    fun setLayoutEdit(v: Boolean) { layoutEdit.value = v }

    /** Сброс расстановки: все элементы удаляются, режим расстановки выключается. */
    fun resetLayout() {
        layoutEdit.value = false
        saveElements(emptyList())
    }

    /** Элементы главного экрана: фото-стикеры и текст. */
    val elements = MutableStateFlow<List<Element>>(emptyList())

    fun saveElements(list: List<Element> = elements.value) {
        elements.value = list
        prefs.edit().putString("elements_json", Element.listToJson(list)).apply()
    }

    fun addElement(e: Element) = saveElements(elements.value + e)

    fun removeElement(id: String) = saveElements(elements.value.filterNot { it.id == id })

    fun changeElement(id: String, f: (Element) -> Element) =
        saveElements(elements.value.map { if (it.id == id) f(it) else it })

    /** Сдвиг во время перетаскивания: без записи в хранилище, сохраняется в конце жеста. */
    fun moveElement(id: String, dx: Float, dy: Float) {
        elements.value = elements.value.map {
            if (it.id == id) it.copy(x = (it.x + dx).coerceIn(0f, 0.9f), y = (it.y + dy).coerceIn(0f, 0.9f)) else it
        }
    }

    /** Язык интерфейса: auto (по системе), ru, en. */
    val language = MutableStateFlow("auto")
    fun setLanguage(l: String) { language.value = l; prefs.edit().putString("language", l).apply() }

    /** Интенсивность дождя и снега: off, low, mid, high. */
    val effects = MutableStateFlow("mid")
    fun setEffects(v: String) { effects.value = v; prefs.edit().putString("effects", v).apply() }

    /** Сброс визуальной персонализации: палитра, тема, сезон, обои, эффекты. Расстановка остаётся. */
    fun resetVisuals() {
        setPalette("lavender")
        setTheme("system")
        setSeasonMode("default")
        setWallpaper("")
        setEffects("mid")
    }

    /** Персонализация включена: обои, элементы и сезонные эффекты на главном экране. */
    val customOn = MutableStateFlow(true)
    fun setCustomOn(v: Boolean) { customOn.value = v; prefs.edit().putBoolean("custom_on", v).apply() }

    /** Экономия батареи: при заряде ниже 20% дождь и снег выключаются. */
    val batterySaver = MutableStateFlow(true)
    fun setBatterySaver(v: Boolean) { batterySaver.value = v; prefs.edit().putBoolean("battery_saver", v).apply() }

    /** Выбранный элемент на главном экране (не сохраняется). */
    val selectedElement = MutableStateFlow<String?>(null)
    fun selectElement(id: String?) { selectedElement.value = id }

    /** Не гасить экран, пока работает Aether. */
    val keepScreenOn = MutableStateFlow(false)
    fun setKeepScreenOn(v: Boolean) { keepScreenOn.value = v; prefs.edit().putBoolean("keep_screen_on", v).apply() }

    val autoUpdate = MutableStateFlow(true)
    val betaUpdates = MutableStateFlow(false)
    /** Интервал фоновой проверки обновлений, в часах: 6, 12, 24 или 168 (неделя). */
    val updateIntervalHours = MutableStateFlow(12)
    val updateInfo = MutableStateFlow<com.localbypass.app.util.ReleaseInfo?>(null)
    val updateStatus = MutableStateFlow("")
    val dismissedUpdate = MutableStateFlow("")
    /** Однократное сообщение для показа в снэкбаре (пасхалки, обновления). */
    val message = MutableStateFlow<String?>(null)
    val foundEaster = MutableStateFlow<Set<String>>(emptySet())
    /** Прогресс скачивания 0..100, -1 — загрузки нет. */
    val dlPercent = MutableStateFlow(-1)
    /** Объявление из Google-документа или null. */
    val announcement = MutableStateFlow<String?>(null)
    /** Текст объявления, который пользователь скрыл. Скрытое не показываем, пока текст не изменится. */
    val announcementDismissed = MutableStateFlow("")
    private var announceTaps = 0

    fun dismissAnnouncement(text: String) {
        announcementDismissed.value = text
        prefs.edit().putString("announce_dismissed", text).apply()
    }

    /** Пасхалка: пять нажатий на текст объявления. */
    fun announceTapped() {
        announceTaps++
        if (announceTaps == 5) markEaster("announce5", trNow("Вы дочитали объявление до конца. Спасибо.", "You read the announcement to the end. Thanks."))
    }
    /** Адрес для проверки соединения в Aether. */
    val testHost = MutableStateFlow("www.google.com")
    /** Компактный интерфейс: "auto" по размеру экрана, "always" или "never". */
    val compactMode = MutableStateFlow("auto")
    /** Медленное вращение фигур на фоне. Включено по умолчанию. */
    val bgAnimate = MutableStateFlow(true)

    fun setCompactMode(v: String) { compactMode.value = v; prefs.edit().putString("compact_mode", v).apply() }
    fun setBgAnimate(v: Boolean) { bgAnimate.value = v; prefs.edit().putBoolean("bg_animate", v).apply() }
    /** Показывать уведомление, если Aether не запустился. */
    val notifyErrors = MutableStateFlow(true)

    /** Звёзды и параллакс на фоне главного экрана. По умолчанию выключены. */
    val starsParallax = MutableStateFlow(false)
    /** Отладочный режим: полностью отключает анимации, не трогая пользовательские настройки. */
    val debugNoMotion = MutableStateFlow(false)

    /** Группы автоподбора. По умолчанию включены все. */
    val autopickYouTube = MutableStateFlow(true)
    val autopickDiscord = MutableStateFlow(true)
    val autopickCloudflare = MutableStateFlow(true)
    val autopickSocial = MutableStateFlow(true)
    /** Порог успешности автоподбора, 40..100 с шагом 5. */
    val autopickThreshold = MutableStateFlow(70)
    /** Подбирать конфигурацию автоматически сразу после первого знакомства. */
    val autopickOnFirstRun = MutableStateFlow(true)
    /** Автоподбор идёт в фоне (сервис). */
    val autopickRunning = MutableStateFlow(false)
    /** Строка прогресса автоподбора для интерфейса и уведомления. */
    val autopickProgress = MutableStateFlow("")
    /** Процент выполненного автоподбора, 0..100. */
    val autopickPercent = MutableStateFlow(0)

    /** Объявление ещё загружается: показываем скелетон. */
    val announcementLoading = MutableStateFlow(true)

    /** Экран, который нужно открыть поверх вкладок. Обрабатывается в MainActivity. */
    val requestedScreen = MutableStateFlow<String?>(null)

    fun requestScreen(id: String) { requestedScreen.value = id }
    fun consumeRequestedScreen(): String? = requestedScreen.value.also { requestedScreen.value = null }

    /** Сбрасывает знакомство и отметку последней версии: при следующем запуске всё покажется снова. */
    fun resetIntroFlags() {
        onboarded.value = false
        prefs.edit()
            .remove("onboarded")
            .remove("onboarding_completed")
            .remove("last_seen_version")
            .remove("first_run_autopick_done")
            .apply()
    }

    fun setStarsParallax(v: Boolean) { starsParallax.value = v; prefs.edit().putBoolean("stars_parallax", v).apply() }
    fun setDebugNoMotion(v: Boolean) { debugNoMotion.value = v }
    fun setAutopickYouTube(v: Boolean) { autopickYouTube.value = v; prefs.edit().putBoolean("autopick_youtube", v).apply() }
    fun setAutopickDiscord(v: Boolean) { autopickDiscord.value = v; prefs.edit().putBoolean("autopick_discord", v).apply() }
    fun setAutopickCloudflare(v: Boolean) { autopickCloudflare.value = v; prefs.edit().putBoolean("autopick_cloudflare", v).apply() }
    fun setAutopickSocial(v: Boolean) { autopickSocial.value = v; prefs.edit().putBoolean("autopick_social", v).apply() }
    fun setAutopickThreshold(v: Int) {
        val clamped = ((v + 2) / 5 * 5).coerceIn(40, 100)
        autopickThreshold.value = clamped
        prefs.edit().putInt("autopick_threshold", clamped).apply()
    }

    fun setAutopickOnFirstRun(v: Boolean) {
        autopickOnFirstRun.value = v
        prefs.edit().putBoolean("autopick_first_run", v).apply()
    }

    /** Группы проверки без Compose: нужны для запуска подбора из обычного кода. */
    fun autopickGroupsNow(): Set<Autopick.Group> = buildSet {
        if (autopickYouTube.value) add(Autopick.Group.YOUTUBE)
        if (autopickDiscord.value) add(Autopick.Group.DISCORD)
        if (autopickCloudflare.value) add(Autopick.Group.CLOUDFLARE)
        if (autopickSocial.value) add(Autopick.Group.OTHER)
    }

    /**
     * Автоподбор при первом запуске: срабатывает один раз, после завершения знакомства.
     * Повторные прохождения знакомства подбор не запускают.
     */
    fun startFirstRunAutopick(context: Context) {
        if (!autopickOnFirstRun.value) return
        if (prefs.getBoolean("first_run_autopick_done", false)) return
        val groups = autopickGroupsNow()
        if (groups.isEmpty()) return
        // Флаг ставим только после успешного запуска: если старт не удался, попробуем в следующий раз.
        val started = runCatching {
            AutopickService.start(context, groups, autopickThreshold.value, fullScan = false)
        }.isSuccess
        if (started) prefs.edit().putBoolean("first_run_autopick_done", true).apply()
    }

    fun setTestHost(v: String) { testHost.value = v; prefs.edit().putString("test_host", v).apply() }
    fun setNotifyErrors(v: Boolean) { notifyErrors.value = v; prefs.edit().putBoolean("notify_errors", v).apply() }
    fun lastSeenVersion(): String = prefs.getString("last_seen_version", "") ?: ""
    fun setLastSeenVersion(v: String) { prefs.edit().putString("last_seen_version", v).apply() }

    /**
     * Сбрасывает настройки к значениям по умолчанию. Сохраняются секрет Vanta, свои конфигурации,
     * статистика, пасхалки, признак знакомства и текущий активный сеанс.
     */
    fun resetSettings() {
        val keep = setOf(
            "vanta_secret", "custom_configs", "onboarded", "easter", "last_seen_version", "last_update_check",
            "aether_starts", "aether_fails", "aether_session", "vanta_start"
        )
        val saved = prefs.all.filter { (k, _) -> k in keep || k.startsWith("use_") }
        prefs.edit().clear().apply()
        val e = prefs.edit()
        saved.forEach { (k, v) ->
            when (v) {
                is String -> e.putString(k, v)
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is Float -> e.putFloat(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
            }
        }
        e.apply()
        appContext?.let { init(it) }
    }

    private var appContext: Context? = null


    fun setAutoUpdate(v: Boolean) { autoUpdate.value = v; prefs.edit().putBoolean("auto_update", v).apply() }
    fun setBetaUpdates(v: Boolean) { betaUpdates.value = v; prefs.edit().putBoolean("beta_updates", v).apply() }
    fun setUpdateIntervalHours(h: Int) { updateIntervalHours.value = h; prefs.edit().putInt("update_interval_h", h).apply() }
    fun setUpdate(v: com.localbypass.app.util.ReleaseInfo?) { updateInfo.value = v }
    fun dismissUpdate(version: String) {
        dismissedUpdate.value = version
        prefs.edit().putString("dismissed_update", version).apply()
        updateInfo.value = null
    }
    fun lastUpdateCheck(): Long = prefs.getLong("last_update_check", 0L)
    fun setLastUpdateCheck(ms: Long) { prefs.edit().putLong("last_update_check", ms).apply() }

    fun postMessage(text: String) { message.value = text }
    fun consumeMessage() { message.value = null }

    /** Пасхалка: при первом нахождении показывает сообщение. Возвращает true, если найдена впервые. */
    private var powerTaps = 0
    private var statsOpens = 0

    /** Пасхалка: 15 нажатий на кнопку питания. */
    private val headerTaps = mutableMapOf<String, Int>()

    /** Пасхалка: пять нажатий на заголовок экрана (aether или vanta). */
    fun headerTapped(screen: String) {
        val n = (headerTaps[screen] ?: 0) + 1
        headerTaps[screen] = n
        if (n == 5) {
            val name = if (screen == "aether") "Aether" else "Vanta"
            markEaster("tap5_$screen", trNow("Пасхалка на экране $name найдена.", "Easter egg on the $name screen found."))
        }
    }

    fun powerTapped() {
        powerTaps++
        if (powerTaps == 15) markEaster("power15", trNow("Печенька устала. Отдохните минутку.", "The cookie is tired. Take a short break."))
    }

    /** Пасхалка: третье открытие статистики. */
    fun statsOpened() {
        statsOpens++
        if (statsOpens == 3) markEaster("stats3", trNow("Вы любите цифры. Статистика ждёт.", "You love numbers. Statistics are waiting."))
    }

    fun markEaster(id: String, text: String): Boolean {
        if (id in foundEaster.value) return false
        foundEaster.value = foundEaster.value + id
        prefs.edit().putStringSet("easter", HashSet(foundEaster.value)).apply()
        postMessage(text)
        return true
    }

    /** Сеанс Aether: [старт мс, rx на старте, tx на старте]. Хранится на диске, чтобы пережить выгрузку процесса. */
    fun saveAetherSession(start: Long, rx: Long, tx: Long) {
        prefs.edit().putString("aether_session", "$start,$rx,$tx").apply()
    }

    fun aetherSession(): LongArray? {
        val parts = prefs.getString("aether_session", null)?.split(",") ?: return null
        val values = parts.mapNotNull { it.toLongOrNull() }
        return if (values.size == 3) values.toLongArray() else null
    }

    fun clearAetherSession() { prefs.edit().remove("aether_session").apply() }

    fun saveVantaStart(start: Long) { prefs.edit().putLong("vanta_start", start).apply() }
    fun vantaStartSaved(): Long = prefs.getLong("vanta_start", 0L)
    fun clearVantaStart() { prefs.edit().remove("vanta_start").apply() }

    /** Счётчики для статистики: хранятся только на устройстве. */
    fun bump(key: String) {
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    fun counter(key: String): Int = prefs.getInt(key, 0)

    /** Сколько раз запускалась каждая конфигурация Aether, по идентификатору. */
    fun usage(): Map<String, Int> = prefs.all
        .filterKeys { it.startsWith("use_") }
        .mapKeys { it.key.removePrefix("use_") }
        .mapValues { (it.value as? Int) ?: 0 }

    /** Текст резервной копии. Секрет Vanta намеренно не выгружается. */
    fun exportLines(): String = buildString {
        appendLine("preset=${aetherPreset.value}")
        appendLine("port=${vantaPort.value}")
        appendLine("dns=${dns.value}")
        appendLine("args=${extraArgs.value}")
        appendLine("dc=${dcIp.value}")
        appendLine("bypass=${bypassApps.value.joinToString(",")}")
        appendLine("autostart=${autostart.value}")
        appendLine("autoreconnect=${autoReconnect.value}")
        appendLine("theme=${theme.value}")
        appendLine("haptics=${haptics.value}")
        appendLine("accent=${accent.value}")
        appendLine("dynamic=${dynamicColor.value}")
        appendLine("confirmstop=${confirmStop.value}")
        appendLine("probe=${probeAfterStart.value}")
        appendLine("palette=${palette.value}")
        appendLine("shape=${powerShape.value}")
        appendLine("corner=${cornerStyle.value}")
        appendLine("textscale=${textScale.value}")
        appendLine("uptime=${showUptime.value}")
        appendLine("traffic=${showTraffic.value}")
        appendLine("reducemotion=${reduceMotion.value}")
        appendLine("bgshape=${bgShape.value}")
        appendLine("bgopacity=${bgOpacity.value}")
        appendLine("labels=${showLabels.value}")
        appendLine("autooff=${autoOffMinutes.value}")
        appendLine("vantalaunch=${vantaOnLaunch.value}")
        appendLine("remembertab=${rememberTab.value}")
        customConfigs.value.forEach { appendLine("custom=${it.name}\t${it.args}") }
    }

    /** Ключи общего формата резервной копии (camelCase, как на ПК) и соответствующие строки importText. */
    private val BACKUP_KEYS = listOf(
        "palette" to "palette", "theme" to "theme", "bgShape" to "bgshape", "bgOpacity" to "bgopacity",
        "powerShape" to "shape", "cornerStyle" to "corner", "textScale" to "textscale", "showLabels" to "labels",
        "reduceMotion" to "reducemotion", "autoOffMinutes" to "autooff", "vantaOnLaunch" to "vantalaunch",
        "rememberTab" to "remembertab", "confirmStop" to "confirmstop", "probeAfterStart" to "probe",
        "showUptime" to "uptime", "haptics" to "haptics",
    )

    /** Резервная копия в общем JSON-формате: читается и на ПК, и на Android. */
    fun exportText(filesDir: File? = null): String {
        val lines = exportLines().lines().filter { it.contains('=') }.associate { it.substringBefore('=') to it.substringAfter('=') }
        val settings = JSONObject()
        for ((camel, line) in BACKUP_KEYS) {
            val v = lines[line] ?: continue
            when {
                v == "true" || v == "false" -> settings.put(camel, v.toBoolean())
                v.toIntOrNull() != null -> settings.put(camel, v.toInt())
                v.toDoubleOrNull() != null -> settings.put(camel, v.toDouble())
                else -> settings.put(camel, v)
            }
        }
        // Сезон, эффекты и экономия батареи: тот же формат, что на ПК
        settings.put("season", seasonMode.value)
        settings.put("effects", effects.value)
        settings.put("batterySaver", batterySaver.value)
        val customs = JSONArray()
        exportLines().lines().filter { it.startsWith("custom=") }.forEach { l ->
            val parts = l.removePrefix("custom=").split('\t', limit = 2)
            customs.put(JSONObject().put("name", parts[0]).put("args", parts.getOrElse(1) { "" }))
        }
        val android = JSONObject()
            .put("seasonMode", seasonMode.value)
            .put("language", language.value)
        val root = JSONObject()
            .put("format", "localbypass-backup")
            .put("version", 1)
            .put("platform", "android")
            .put("settings", settings)
            .put("customConfigs", customs)
            .put("android", android)
        if (filesDir != null) addImages(root)
        return root.toString(2)
    }

    /** Изображения (обои, фото элементов) кладём прямо в файл копии, в base64. */
    private fun addImages(root: JSONObject) {
        val images = JSONObject()
        fun add(path: String) {
            if (path.isEmpty()) return
            val f = File(path)
            if (f.exists()) images.put(f.name, android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP))
        }
        add(wallpaperPath.value)
        elements.value.forEach { if (it.kind == "photo") add(it.path) }
        root.put("images", images)
        root.put("wallpaper", if (wallpaperPath.value.isEmpty()) "" else File(wallpaperPath.value).name)
        root.put("elements", JSONArray(Element.listToJson(elements.value)))
    }

    /** Восстанавливает изображения из копии в папку приложения и переписывает пути. Возвращает число файлов. */
    private fun restoreImages(root: JSONObject, dir: File): Int {
        val images = root.optJSONObject("images") ?: return 0
        val map = mutableMapOf<String, String>()
        var n = 0
        val names = images.keys()
        while (names.hasNext()) {
            val name = names.next()
            val bytes = try { android.util.Base64.decode(images.getString(name), android.util.Base64.DEFAULT) } catch (_: Exception) { continue }
            val f = File(dir, name)
            f.writeBytes(bytes)
            map[name] = f.absolutePath
            n++
        }
        map[root.optString("wallpaper")]?.let { setWallpaper(it) }
        root.optJSONArray("elements")?.toString()?.let { js ->
            val restored = Element.listFromJson(js).map { e ->
                if (e.path.isEmpty()) e else e.copy(path = map[File(e.path).name] ?: e.path)
            }
            saveElements(restored)
        }
        return n
    }

    /** Загрузка копии из JSON: общие ключи переводятся в строки и применяются тем же кодом, что и раньше. */
    private fun importJson(text: String, filesDir: File?): Int {
        val root = try { JSONObject(text) } catch (_: Exception) { return 0 }
        if (root.optString("format") != "localbypass-backup") return 0
        val settings = root.optJSONObject("settings") ?: JSONObject()
        val sb = StringBuilder()
        for ((camel, line) in BACKUP_KEYS) {
            if (settings.has(camel)) sb.append(line).append('=').append(settings.get(camel)).append('\n')
        }
        root.optJSONArray("customConfigs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                sb.append("custom=").append(o.optString("name")).append('\t').append(o.optString("args")).append('\n')
            }
        }
        var applied = importText(sb.toString())
        if (settings.has("season")) { setSeasonMode(settings.getString("season")); applied++ }
        if (settings.has("effects")) { setEffects(settings.getString("effects")); applied++ }
        if (settings.has("batterySaver")) { setBatterySaver(settings.getBoolean("batterySaver")); applied++ }
        if (filesDir != null) applied += restoreImages(root, filesDir)
        root.optJSONObject("android")?.let { a ->
            if (a.has("seasonMode")) { setSeasonMode(a.getString("seasonMode")); applied++ }
            if (a.has("language")) { setLanguage(a.getString("language")); applied++ }
        }
        return applied
    }

    /** Применяет строки key=value или резервную копию в JSON. Возвращает количество применённых значений. */
    fun importText(text: String, filesDir: File? = null): Int {
        if (text.trimStart().startsWith("{")) return importJson(text, filesDir)
        var applied = 0
        for (raw in text.lines()) {
            val line = raw.trim()
            if (!line.contains('=')) continue
            val key = line.substringBefore('=').trim()
            val value = line.substringAfter('=').trim()
            when (key) {
                "preset" -> if (value == AetherPresets.DEFAULT_ID || AetherPresets.builtin.any { it.id == value }) { setPreset(value); applied++ }
                "port" -> if (Validate.isPort(value)) { setPort(value.toInt()); applied++ }
                "dns" -> if (Validate.isIpv4(value)) { setDns(value); applied++ }
                "args" -> if (ByeArgs.parse(value) != null) { setExtraArgs(value); applied++ }
                "dc" -> if (Validate.isIpv4(value)) { setDcIp(value); applied++ }
                "bypass" -> { setBypassApps(value.split(",").filter { it.isNotBlank() }.toSet()); applied++ }
                "autostart" -> { setAutostart(value.toBoolean()); applied++ }
                "autoreconnect" -> { setAutoReconnect(value.toBoolean()); applied++ }
                "theme" -> if (value in listOf("system", "dark", "light", "amoled", "schedule")) { setTheme(value); applied++ }
                "haptics" -> { setHaptics(value.toBoolean()); applied++ }
                "accent" -> if (value in listOf("indigo", "teal", "rose", "amber")) { setAccent(value); applied++ }
                "dynamic" -> { setDynamicColor(value.toBoolean()); applied++ }
                "confirmstop" -> { setConfirmStop(value.toBoolean()); applied++ }
                "probe" -> { setProbeAfterStart(value.toBoolean()); applied++ }
                "palette" -> if (value in listOf("lavender", "coral", "mint", "ocean", "sunset", "rose", "forest", "sand", "aurora", "graphite", "midnight")) { setPalette(value); applied++ }
                "shape" -> if (value in listOf("cookie", "circle", "squircle", "flower")) { setPowerShape(value); applied++ }
                "corner" -> value.toIntOrNull()?.takeIf { it in 0..2 }?.let { setCornerStyle(it); applied++ }
                "textscale" -> value.toFloatOrNull()?.takeIf { it in 0.8f..1.3f }?.let { setTextScale(it); applied++ }
                "uptime" -> { setShowUptime(value.toBoolean()); applied++ }
                "traffic" -> { setShowTraffic(value.toBoolean()); applied++ }
                "reducemotion" -> { setReduceMotion(value.toBoolean()); applied++ }
                "bgshape" -> if (value in listOf("cookie", "circle", "squircle", "flower", "none")) { setBgShape(value); applied++ }
                "bgopacity" -> value.toIntOrNull()?.takeIf { it in 0..2 }?.let { setBgOpacity(it); applied++ }
                "labels" -> { setShowLabels(value.toBoolean()); applied++ }
                "autooff" -> value.toIntOrNull()?.takeIf { it in listOf(0, 30, 60, 120) }?.let { setAutoOffMinutes(it); applied++ }
                "vantalaunch" -> { setVantaOnLaunch(value.toBoolean()); applied++ }
                "remembertab" -> { setRememberTab(value.toBoolean()); applied++ }
                "custom" -> {
                    val parts = value.split("\t")
                    if (parts.size == 2 && saveCustom(parts[0], parts[1]) == null) applied++
                }
            }
        }
        return applied
    }

    /** Вызывается из приёмника статусов. */
    fun onStatus(kind: String?, status: Status, error: String?, since: Long) {
        when (kind) {
            StatusBus.KIND_AETHER -> {
                _aether.value = status
                _aetherError.value = error
                _aetherSince.value = since
            }
            StatusBus.KIND_VANTA -> {
                _vanta.value = status
                _vantaError.value = error
                _vantaSince.value = since
            }
        }
    }

    private fun newSecret(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
