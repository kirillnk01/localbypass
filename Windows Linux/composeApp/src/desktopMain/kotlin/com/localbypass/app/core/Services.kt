package com.localbypass.app.core

import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.History
import com.localbypass.app.state.StatusBus
import com.localbypass.app.state.trNow
import com.localbypass.app.vpn.AetherPresets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Wires the ported Android state layer to the desktop process managers.
 *
 * `AppState` is the single source of truth for the UI; the ByeDPI and TGWSproxy
 * child processes publish their own `ServiceState` flows, which are translated
 * into `AppState.onStatus` updates.
 */
object Services {

    const val AETHER_PORT = 1080

    lateinit var settings: SettingsRepository
        private set

    lateinit var byeDpi: ByeDpiController
        private set

    lateinit var tgWs: TgWsProxyController
        private set

    lateinit var scope: CoroutineScope
        private set

    @Volatile private var started = false

    fun init() {
        if (started) return
        started = true
        settings = SettingsRepository(createKeyValueStore())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        byeDpi = createByeDpiController(scope, settings)
        tgWs = createTgWsProxyController(scope, settings)
        settings.setDopPath(settings.dopPath.value)
        settings.setTgSecret(AppState.vantaSecret.value)
        settings.setAutoRestart(AppState.autoReconnect.value)
        // If the previous run was killed while Aether was on, the OS may still point
        // at a dead loopback proxy. Restore the user's settings before anything starts.
        runCatching { WindowsProxy.cleanupStale() }
        runCatching { LinuxProxy.cleanupStale() }
        observe()
    }

    private fun observe() {
        scope.launch {
            byeDpi.state.collect { state -> applyAether(state) }
        }
        scope.launch {
            tgWs.state.collect { state -> applyVanta(state) }
        }
        scope.launch {
            byeDpi.logs.collect { lines ->
                lines.takeLast(1).forEach { AppLog.i("ByeDPI", it.text) }
            }
        }
        scope.launch {
            tgWs.logs.collect { lines ->
                lines.takeLast(1).forEach { AppLog.i("TGWSproxy", it.text) }
            }
        }
        // Desktop adaptation of the Android Application class: settings that used
        // to be applied by services/receivers are mirrored onto the process layer.
        scope.launch {
            AppState.autoReconnect.collect { settings.setAutoRestart(it) }
        }
        scope.launch {
            AppState.autostart.collect { Autostart.setEnabled(it) }
        }
        // Safety net: if a state transition is ever missed (process killed,
        // controller restarted, tray action raced with a shutdown), the system
        // proxy must not keep pointing at a dead loopback port.
        scope.launch {
            while (true) {
                delay(3_000)
                if (systemProxyActive && byeDpi.state.value.status != Status.ON) {
                    disableSystemProxy()
                }
            }
        }
    }

    private var lastAether = Status.OFF
    private var lastVanta = Status.OFF
    /** True while WinINET/GSettings points at our local HTTP bridge. */
    @Volatile private var systemProxyActive = false
    private var autoOffJob: Job? = null
    /** Флаг, чтобы не пытаться переключиться на резервную конфигурацию бесконечно. */
    @Volatile private var fallbackAttempted = false

    private fun applyAether(state: ServiceState) {
        val mapped = state.status
        val uiStatus = when (mapped) {
            Status.OFF -> com.localbypass.app.state.Status.OFF
            Status.STARTING -> com.localbypass.app.state.Status.STARTING
            Status.ON -> com.localbypass.app.state.Status.ON
            Status.STOPPING -> com.localbypass.app.state.Status.STOPPING
            Status.ERROR -> com.localbypass.app.state.Status.ERROR
        }
        if (uiStatus == com.localbypass.app.state.Status.ON && lastAether != Status.ON) {
            val start = if (state.since > 0) state.since else System.currentTimeMillis()
            // Fresh counters are only needed when a session starts/stops. This
            // collector runs on Dispatchers.Default, so the blocking sample is safe.
            // Keep -1 when the platform cannot provide a sample: coercing it to 0
            // made the session diff equal to the whole system counter.
            val traffic = android.net.TrafficStats.sampleNow()
            AppState.saveAetherSession(start, traffic[0], traffic[1])
            AppState.bump("aether_starts")
            AppState.bump("use_${AppState.activeConfig().id}")
            if (AppState.counter("aether_starts") == 10) {
                AppState.markEaster("ten", trNow("Десять запусков. Вы почти профи!", "Ten launches. You're almost a pro!"))
            }
            scheduleAutoOff()
            // When Aether is really running, point the system proxy at it.
            enableSystemProxy()
        }
        if (uiStatus == com.localbypass.app.state.Status.OFF) {
            cancelAutoOff()
            // A normal stop goes ON -> STOPPING -> OFF, so the session must be
            // closed on OFF (not only when the previous state was ON), otherwise
            // the history and session traffic were lost on every clean stop.
            if (lastAether == Status.ON || lastAether == Status.STOPPING) {
                recordAetherSession()
            } else {
                AppState.clearAetherSession()
            }
            // Aether stopped: remove the system proxy so traffic no longer goes through it.
            disableSystemProxy()
            if (AppState.pendingRestart) {
                AppState.pendingRestart = false
                // Let the old process finish before the new one binds the same port.
                scope.launch {
                    delay(1_500)
                    startAether()
                }
            }
        }
        if (uiStatus == com.localbypass.app.state.Status.STOPPING) {
            cancelAutoOff()
            // Drop the system proxy as soon as stopping begins: the SOCKS port
            // is already about to close, and a browser must not hang on it.
            disableSystemProxy()
        }
        if (uiStatus == com.localbypass.app.state.Status.ERROR) {
            cancelAutoOff()
            // The tunnel is gone: record the partial session and restore the
            // proxy, otherwise every browser shows "no internet".
            if (lastAether == Status.ON || lastAether == Status.STOPPING) {
                recordAetherSession()
            }
            disableSystemProxy()
            AppState.bump("aether_fails")
            if (AppState.notifyErrors.value && state.error != null) {
                showNotification(trNow("Aether", "Aether"), state.error)
            }
            // Конфигурация содержит флаги, которые ciadpi не понимает —
            // переключаемся на безопасную конфигурацию по умолчанию и пробуем ещё раз.
            if (!fallbackAttempted) {
                fallbackAttempted = true
                AppLog.i("AetherFallback", "Конфигурация ${state.configId ?: "?"} не запустилась, переключаемся на безопасную ${AetherPresets.DEFAULT_ID}")
                AppState.setPreset(AetherPresets.DEFAULT_ID)
                scope.launch {
                    delay(1_000)
                    startAether()
                }
            }
        }
        lastAether = mapped
        AppState.onStatus(StatusBus.KIND_AETHER, uiStatus, state.error, state.since)
    }

    /** Desktop replacement for the handler-based auto-off in the Android `Application`. */
    private fun scheduleAutoOff() {
        cancelAutoOff()
        val minutes = AppState.autoOffMinutes.value
        if (minutes <= 0) return
        val delayMs = minutes * 60_000L
        AppState.autoOffAt.value = System.currentTimeMillis() + delayMs
        autoOffJob = scope.launch {
            delay(delayMs)
            AppLog.i("AutoOff", trNow("Автоотключение через $minutes мин", "Auto-off in $minutes min"))
            AppState.autoOffAt.value = 0L
            autoOffJob = null
            stopAether()
        }
    }

    private fun cancelAutoOff() {
        autoOffJob?.cancel()
        autoOffJob = null
        AppState.autoOffAt.value = 0L
    }

    /**
     * Closes the current Aether session: records the traffic delta and clears
     * the snapshot. A session is only measurable when both samples are valid;
     * cumulative counters can wrap or reset, so a negative diff is stored as 0.
     */
    private fun recordAetherSession() {
        AppState.aetherSession()?.let { session ->
            val traffic = android.net.TrafficStats.sampleNow()
            val rx = if (session[1] >= 0 && traffic[0] >= session[1]) traffic[0] - session[1] else 0L
            val tx = if (session[2] >= 0 && traffic[1] >= session[2]) traffic[1] - session[2] else 0L
            History.append("aether", session[0], System.currentTimeMillis(), rx, tx)
        }
        AppState.clearAetherSession()
    }

    /** Points WinINET/GSettings at the local bridge. Idempotent. */
    private fun enableSystemProxy() {
        runCatching { setSystemProxy(true, aetherPort()) }
            .onFailure { AppLog.e("SystemProxy", "Включение прокси: ${it.message}") }
        systemProxyActive = true
    }

    /** Restores the user's proxy. Safe to call when nothing is owned. */
    private fun disableSystemProxy() {
        systemProxyActive = false
        runCatching { setSystemProxy(false, aetherPort()) }
            .onFailure { AppLog.e("SystemProxy", "Выключение прокси: ${it.message}") }
    }

    private fun applyVanta(state: ServiceState) {
        val uiStatus = when (state.status) {
            Status.OFF -> com.localbypass.app.state.Status.OFF
            Status.STARTING -> com.localbypass.app.state.Status.STARTING
            Status.ON -> com.localbypass.app.state.Status.ON
            Status.STOPPING -> com.localbypass.app.state.Status.STOPPING
            Status.ERROR -> com.localbypass.app.state.Status.ERROR
        }
        if (uiStatus == com.localbypass.app.state.Status.ON && lastVanta != Status.ON) {
            AppState.saveVantaStart(if (state.since > 0) state.since else System.currentTimeMillis())
        }
        if (uiStatus == com.localbypass.app.state.Status.OFF || uiStatus == com.localbypass.app.state.Status.ERROR) {
            val start = AppState.vantaStartSaved()
            if (start > 0) History.append("vanta", start, System.currentTimeMillis(), 0L, 0L)
            AppState.clearVantaStart()
        }
        lastVanta = state.status
        AppState.onStatus(StatusBus.KIND_VANTA, uiStatus, state.error, state.since)
    }

    fun aetherConfig(): ByeDpiConfig {
        val resolved = AppState.activeConfig()
        return ByeDpiConfig(
            id = resolved.id,
            name = resolved.title,
            description = "",
            args = resolved.args,
            platforms = listOf("win32", "linux", "darwin"),
        )
    }

    fun startAether() {
        val config = aetherConfig()
        AppState.bump("use_${config.id}")
        AppState.setPreset(config.id)
        byeDpi.start(config, AETHER_PORT)
    }

    fun stopAether() {
        byeDpi.stop()
    }

    fun startVanta() {
        settings.setTgSecret(AppState.vantaSecret.value)
        settings.setTgPort(AppState.vantaPort.value)
        tgWs.start(AppState.vantaPort.value)
    }

    fun stopVanta() {
        tgWs.stop()
    }

    fun aetherOn(): Boolean = byeDpi.state.value.status == Status.ON

    fun aetherBusy(): Boolean {
        val status = byeDpi.state.value.status
        return status == Status.STARTING || status == Status.ON || status == Status.STOPPING
    }

    fun vantaBusy(): Boolean {
        val status = tgWs.state.value.status
        return status == Status.STARTING || status == Status.ON || status == Status.STOPPING
    }

    fun refresh() {
        applyAether(byeDpi.state.value)
        applyVanta(tgWs.state.value)
    }

    fun shutdown() {
        // Remove the system proxy on every shutdown (app close, tray quit, PC shutdown).
        // prepareShutdown() skips the slow WinINET broadcast: the registry value is
        // already persisted, and the process may be terminated at any moment.
        runCatching { WindowsProxy.prepareShutdown() }
        disableSystemProxy()
        runCatching { byeDpi.close() }
        runCatching { tgWs.close() }
    }

    /** Current ByeDPI port, used by the UI to show the local SOCKS endpoint. */
    fun aetherPort(): Int = byeDpi.state.value.port ?: AETHER_PORT

    @Suppress("unused")
    private fun presetTitle(id: String): String = AetherPresets.resolve(id, AppState.customConfigs.value).title
}
