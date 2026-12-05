package com.localbypass.app

import android.content.res.Configuration
import android.net.TrafficStats
import androidx.activity.compose.BackDispatcher
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import com.localbypass.app.core.DesktopHost
import com.localbypass.app.core.Services
import com.localbypass.app.core.SingleInstance
import com.localbypass.app.core.Status
import com.localbypass.app.core.WindowStateStore
import com.localbypass.app.core.appDataDir
import com.localbypass.app.core.createKeyValueStore
import com.localbypass.app.core.openInFileManager
import com.localbypass.app.core.showNotification
import com.localbypass.app.net.Probe
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.History
import com.localbypass.app.state.trNow
import com.localbypass.app.tg.VantaController
import com.localbypass.app.ui.LocalBypassRoot
import com.localbypass.app.ui.LocalBypassTitleBar
import com.localbypass.app.ui.WindowFrame
import com.localbypass.app.ui.WindowResizeBorders
import com.localbypass.app.ui.formatBytes
import com.localbypass.app.ui.theme.LocalBypassTheme
import com.localbypass.app.util.Updater
import com.localbypass.app.vpn.AetherController
import com.localbypass.app.vpn.Autopick
import com.localbypass.app.vpn.AutopickService
import com.localbypass.app.vpn.ServiceSync
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.awt.GraphicsDevice
import java.awt.GraphicsEnvironment
import java.awt.SystemTray
import java.io.File

private fun statusText(status: Status): String = when (status) {
    Status.OFF -> trNow("выключен", "off")
    Status.STARTING -> trNow("запуск", "starting")
    Status.ON -> trNow("работает", "running")
    Status.STOPPING -> trNow("остановка", "stopping")
    Status.ERROR -> trNow("ошибка", "error")
}

/**
 * Desktop entry point.
 *
 * The Android application is a single activity plus background services; here the
 * same state and UI are hosted in a desktop window, and the services are child
 * processes managed by [Services].
 */
fun main(args: Array<String>) {
    // A shortcut click while LocalBypass is already running must not create a
    // second copy: the existing instance is asked to show its window instead.
    if (!SingleInstance.acquire()) {
        if (args.none { it == "--autostart" }) SingleInstance.notifyExisting()
        return
    }

    val context = DesktopHost.context

    AppState.init(context)
    AppLog.init(context)
    History.init(context)
    DesktopHost.markLaunch()
    Services.init()

    val windowStore = WindowStateStore(createKeyValueStore())
    val traySupported = runCatching { SystemTray.isSupported() }.getOrDefault(false)
    // A transparent undecorated window has no native white frame. Per-pixel
    // translucency is not available everywhere (some X11 setups, remote desktop),
    // so fall back to a normal opaque window instead of failing to start.
    val transparentSupported = runCatching {
        GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
            .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)
    }.getOrDefault(false)

    fun toggleAether() {
        val status = AppState.aether.value
        if (status == com.localbypass.app.state.Status.STOPPING) return
        if (status == com.localbypass.app.state.Status.ON || status == com.localbypass.app.state.Status.STARTING) {
            AetherController.stop(context)
        } else {
            AetherController.start(context)
        }
    }

    fun toggleVanta() {
        val status = AppState.vanta.value
        if (status == com.localbypass.app.state.Status.STOPPING) return
        if (status == com.localbypass.app.state.Status.ON || status == com.localbypass.app.state.Status.STARTING) {
            VantaController.stop(context)
        } else {
            VantaController.start(context)
        }
    }

    fun restartAether() {
        val status = AppState.aether.value
        if (status == com.localbypass.app.state.Status.STOPPING) return
        if (status == com.localbypass.app.state.Status.ON || status == com.localbypass.app.state.Status.STARTING) {
            // Services restarts Aether once the old process has exited.
            AppState.pendingRestart = true
            AetherController.stop(context)
        } else {
            AetherController.start(context)
        }
    }

    fun restartVanta() {
        val status = AppState.vanta.value
        if (status == com.localbypass.app.state.Status.STOPPING) return
        if (status == com.localbypass.app.state.Status.ON || status == com.localbypass.app.state.Status.STARTING) {
            VantaController.stop(context)
            Services.scope.launch {
                delay(1_000)
                VantaController.start(context)
            }
        } else {
            VantaController.start(context)
        }
    }

    fun toggleAutopick() {
        if (AppState.autopickRunning.value) {
            AutopickService.stop(context)
        } else {
            AutopickService.start(
                context = context,
                groups = Autopick.Group.entries.toSet(),
                threshold = AppState.autopickThreshold.value,
                fullScan = false,
            )
        }
    }

    fun toggleAutostart() {
        AppState.setAutostart(!AppState.autostart.value)
    }

    fun openLogs() {
        AppLog.flush()
        openInFileManager(File(context.filesDir, "app.log").absolutePath)
    }

    // Mirror MainActivity.onResume().
    ServiceSync.refresh(context)
    Updater.checkInBackground(context)
    // Mirror BootReceiver: the login entry point passes --autostart, then Aether and
    // Vanta are started together with the system.
    val launchedAtLogin = args.any { it == "--autostart" } && AppState.autostart.value
    if (launchedAtLogin && AppState.aether.value != com.localbypass.app.state.Status.ON) {
        AetherController.start(context)
    }
    if ((launchedAtLogin || AppState.vantaOnLaunch.value) && AppState.vanta.value != com.localbypass.app.state.Status.ON) {
        VantaController.start(context)
    }

    fun flushState() {
        runCatching { AppLog.flush() }
        runCatching { android.content.SharedPrefs.flushAll() }
    }

    Runtime.getRuntime().addShutdownHook(
        Thread {
            flushState()
            runCatching { Services.shutdown() }
            runCatching { SingleInstance.release() }
        }
    )

    application {
        val saved = remember { windowStore.load() }
        // The custom frame only offers minimize and close. A window saved
        // maximized/fullscreen by an older build is restored as a normal
        // centered window instead of a screen-sized floating one.
        val legacyMaximized = saved != null && saved.placement != WindowPlacement.Floating
        val defaultSize = DpSize(1180.dp, 780.dp)
        val windowState = rememberWindowState(
            size = if (legacyMaximized) defaultSize else saved?.size ?: defaultSize,
            position = if (legacyMaximized) WindowPosition(Alignment.Center)
            else saved?.position ?: WindowPosition(Alignment.Center),
        )
        if (saved != null) windowState.placement = WindowPlacement.Floating

        val startHidden = (Services.settings.startMinimized.value || Services.settings.backgroundMode.value) && traySupported
        var visible by remember { mutableStateOf(!startHidden) }
        // Incremented when another launch asks this instance to come back from
        // the tray. Even an already visible window is then raised and focused.
        var showRequest by remember { mutableStateOf(0) }

        fun persistWindow() {
            runCatching { windowStore.save(windowState) }
        }

        fun showWindow() {
            visible = true
            if (windowState.isMinimized) windowState.isMinimized = false
            showRequest++
        }

        fun quitApp() {
            persistWindow()
            flushState()
            Services.shutdown()
            exitApplication()
        }

        /**
         * Minimize always goes to the taskbar. Close hides to the tray while
         * Aether/Vanta keep running; without a tray the close button really
         * exits. Only the tray "Quit" item (or Ctrl+Shift+Q) ends the process.
         */
        fun requestMinimize() {
            persistWindow()
            windowState.isMinimized = true
        }

        fun requestClose() {
            persistWindow()
            if (traySupported) {
                visible = false
            } else {
                quitApp()
            }
        }

        fun openSettings() {
            AppState.requestTab("SETTINGS")
            showWindow()
        }

        fun openDataFolder() {
            AppLog.flush()
            openInFileManager(appDataDir())
        }

        fun probeAether() {
            val port = Services.aetherPort()
            Services.scope.launch {
                val ms = Probe.viaSocks(AppState.testHost.value, 443, port)
                AppState.setLastProbe(ms ?: -1L)
                showNotification(
                    trNow("Проверка Aether", "Aether check"),
                    if (ms != null) trNow("Соединение работает: $ms мс", "Connection works: $ms ms")
                    else trNow("Соединение не установлено", "Connection failed")
                )
            }
        }

        LaunchedEffect(Unit) { SingleInstance.setShowHandler(::showWindow) }

        Window(
            onCloseRequest = ::requestClose,
            state = windowState,
            visible = visible,
            title = "LocalBypass ${BuildConfig.VERSION_NAME}",
            icon = painterResource("icon.png"),
            undecorated = true,
            transparent = transparentSupported,
            onPreviewKeyEvent = { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else if (event.key == Key.Escape) {
                    BackDispatcher.dispatch()
                } else if (event.isCtrlPressed) {
                    when {
                        event.key == Key.Enter -> {
                            toggleAether()
                            true
                        }
                        event.key == Key.T -> {
                            toggleVanta()
                            true
                        }
                        event.key == Key.One || event.key == Key.NumPad1 -> {
                            AppState.requestTab("AETHER")
                            true
                        }
                        event.key == Key.Two || event.key == Key.NumPad2 -> {
                            AppState.requestTab("VANTA")
                            true
                        }
                        event.key == Key.Three || event.key == Key.NumPad3 || event.key == Key.Comma -> {
                            AppState.requestTab("SETTINGS")
                            true
                        }
                        event.key == Key.M -> {
                            requestMinimize()
                            true
                        }
                        event.key == Key.Q && event.isShiftPressed -> {
                            quitApp()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        ) {
            LaunchedEffect(visible, showRequest) {
                if (visible) {
                    runCatching { window.toFront() }
                    runCatching { window.requestFocus() }
                }
            }

            Column(Modifier.fillMaxSize()) {
                // No maximize/fullscreen: Win+Up or a legacy saved placement is
                // immediately reverted to the normal floating window. Minimized
                // is a legitimate state (the taskbar button), so it must stay.
                LaunchedEffect(Unit) {
                    snapshotFlow { windowState.placement }
                        .distinctUntilChanged()
                        .collectLatest { placement ->
                            if (placement == WindowPlacement.Maximized ||
                                placement == WindowPlacement.Fullscreen
                            ) {
                                windowState.placement = WindowPlacement.Floating
                            }
                        }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    // Keep the two-panel layout usable instead of letting the window
                    // collapse until the UI starts clipping.
                    LaunchedEffect(Unit) {
                        runCatching {
                            // minimumSize is in pixels; keep the logical minimum at 900x620 dp.
                            val scale = window.graphicsConfiguration?.defaultTransform?.scaleX ?: 1.0
                            window.minimumSize = java.awt.Dimension((900 * scale).toInt(), (620 * scale).toInt())
                        }
                    }

                    LaunchedEffect(Unit) {
                        snapshotFlow {
                            Triple(windowState.size, windowState.position, windowState.placement)
                        }
                            .distinctUntilChanged()
                            .collectLatest {
                                delay(600)
                                persistWindow()
                            }
                    }

                    val mode by AppState.theme.collectAsState()
                    val palette by AppState.palette.collectAsState()
                    val dynamic by AppState.dynamicColor.collectAsState()
                    val corner by AppState.cornerStyle.collectAsState()
                    val scale by AppState.textScale.collectAsState()
                    val reduce by AppState.reduceMotion.collectAsState()

                    val size = windowState.size
                    val configuration = remember(size) {
                        Configuration(
                            screenWidthDp = size.width.value.toInt().coerceAtLeast(1),
                            screenHeightDp = size.height.value.toInt().coerceAtLeast(1),
                        )
                    }

                    CompositionLocalProvider(LocalConfiguration provides configuration) {
                        LocalBypassTheme(
                            mode = mode,
                            paletteId = palette,
                            dynamic = dynamic,
                            cornerStyle = corner,
                            textScale = scale,
                            reduceMotion = reduce,
                        ) {
                            WindowFrame(
                                window = window,
                                transparent = transparentSupported,
                            ) {
                                LocalBypassRoot(
                                    onAetherToggle = ::toggleAether,
                                    onVantaToggle = ::toggleVanta,
                                    topBarHeight = 42.dp,
                                    topBar = {
                                        LocalBypassTitleBar(
                                            onMinimize = ::requestMinimize,
                                            onClose = ::requestClose,
                                        )
                                    },
                                )
                                WindowResizeBorders(window)
                            }
                        }
                    }
                }
            }
        }

        if (traySupported) {
            TrayMenu(
                onShow = ::showWindow,
                onMinimize = ::requestMinimize,
                onOpenSettings = ::openSettings,
                onToggleAether = ::toggleAether,
                onRestartAether = ::restartAether,
                onToggleVanta = ::toggleVanta,
                onRestartVanta = ::restartVanta,
                onToggleAutopick = ::toggleAutopick,
                onToggleAutostart = ::toggleAutostart,
                onToggleBackground = {
                    Services.settings.setBackgroundMode(!Services.settings.backgroundMode.value)
                },
                onProbeAether = ::probeAether,
                onOpenLogs = ::openLogs,
                onOpenData = ::openDataFolder,
                onQuit = ::quitApp,
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun ApplicationScope.TrayMenu(
    onShow: () -> Unit,
    onMinimize: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleAether: () -> Unit,
    onRestartAether: () -> Unit,
    onToggleVanta: () -> Unit,
    onRestartVanta: () -> Unit,
    onToggleAutopick: () -> Unit,
    onToggleAutostart: () -> Unit,
    onToggleBackground: () -> Unit,
    onProbeAether: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenData: () -> Unit,
    onQuit: () -> Unit,
) {
    val aether by Services.byeDpi.state.collectAsState()
    val vanta by Services.tgWs.state.collectAsState()
    val autopickRunning by AppState.autopickRunning.collectAsState()
    val autopickPercent by AppState.autopickPercent.collectAsState()
    val preset by AppState.aetherPreset.collectAsState()
    val customs by AppState.customConfigs.collectAsState()
    val autostart by AppState.autostart.collectAsState()
    val backgroundMode by Services.settings.backgroundMode.collectAsState()
    val configTitle = remember(preset, customs) { AppState.activeConfig().title }
    val aetherBusy = aether.status == Status.ON || aether.status == Status.STARTING
    val vantaBusy = vanta.status == Status.ON || vanta.status == Status.STARTING
    val aetherCanRestart = aether.status != Status.STOPPING
    val vantaCanRestart = vanta.status != Status.STOPPING

    // Keep the tray counters fresh while the window is hidden: the sampler is a
    // daemon thread, the UI only reads its cached snapshot.
    var traffic by remember { mutableStateOf(longArrayOf(-1L, -1L)) }
    LaunchedEffect(Unit) {
        TrafficStats.start()
        while (true) {
            traffic = TrafficStats.totals()
            delay(2_000)
        }
    }
    val trafficText = trNow(
        "Трафик на ПК: ↓ ${formatBytes(traffic[0])}  ↑ ${formatBytes(traffic[1])}",
        "PC traffic: ↓ ${formatBytes(traffic[0])}  ↑ ${formatBytes(traffic[1])}",
    )

    fun statusDot(status: Status): String = when (status) {
        Status.ON -> "●"
        Status.STARTING, Status.STOPPING -> "◐"
        Status.ERROR -> "✕"
        else -> "○"
    }

    fun statusLine(name: String, status: Status, port: Int?): String =
        buildString {
            append(statusDot(status)).append(' ').append(name).append(" · ").append(statusText(status))
            port?.let { append(" · 127.0.0.1:").append(it) }
        }

    val aetherLine = statusLine("Aether", aether.status, aether.port)
    val vantaLine = statusLine("Vanta", vanta.status, vanta.port)

    Tray(
        icon = painterResource("icon.png"),
        state = rememberTrayState(),
        tooltip = buildString {
            append("LocalBypass ").append(BuildConfig.VERSION_NAME)
            append("\n").append(aetherLine)
            append("\n").append(vantaLine)
            append("\n").append(trNow("Конфигурация", "Configuration")).append(": ").append(configTitle)
            append("\n").append(trafficText)
            if (autopickRunning) {
                append("\n").append(trNow("Подбор", "Picking")).append(": ").append(autopickPercent).append('%')
            }
        },
        onAction = onShow,
        menu = {
            Item("LocalBypass ${BuildConfig.VERSION_NAME}", enabled = false) {}
            Item(aetherLine, enabled = false) {}
            Item(vantaLine, enabled = false) {}
            Item(trafficText, enabled = false) {}
            if (autopickRunning) {
                Item(trNow("Подбор: $autopickPercent%", "Picking: $autopickPercent%"), enabled = false) {}
            }
            Separator()
            Item(trNow("Показать окно", "Show window")) { onShow() }
            Item(trNow("Свернуть в панель задач", "Minimize to taskbar")) { onMinimize() }
            Item(trNow("Настройки", "Settings")) { onOpenSettings() }
            Separator()
            Menu("Aether · ${statusText(aether.status)}") {
                CheckboxItem(
                    text = trNow("Включить Aether", "Enable Aether"),
                    checked = aetherBusy,
                    enabled = aether.status != Status.STOPPING,
                    onCheckedChange = { onToggleAether() },
                )
                Item(trNow("Перезапустить", "Restart"), enabled = aetherCanRestart) { onRestartAether() }
                Item(
                    trNow("Проверить соединение", "Check connection"),
                    enabled = aether.status == Status.ON,
                ) { onProbeAether() }
                Separator()
                Item("${trNow("Конфигурация", "Configuration")}: $configTitle", enabled = false) {}
            }
            Menu("Vanta · ${statusText(vanta.status)}") {
                CheckboxItem(
                    text = trNow("Включить Vanta", "Enable Vanta"),
                    checked = vantaBusy,
                    enabled = vanta.status != Status.STOPPING,
                    onCheckedChange = { onToggleVanta() },
                )
                Item(trNow("Перезапустить", "Restart"), enabled = vantaCanRestart) { onRestartVanta() }
            }
            Menu(trNow("Инструменты", "Tools")) {
                CheckboxItem(
                    text = if (autopickRunning) {
                        trNow("Подбор · $autopickPercent%", "Picking · $autopickPercent%")
                    } else {
                        trNow("Подобрать конфигурацию", "Pick a configuration")
                    },
                    checked = autopickRunning,
                    onCheckedChange = { onToggleAutopick() },
                )
                Separator()
                CheckboxItem(
                    text = trNow("Автозапуск", "Autostart"),
                    checked = autostart,
                    onCheckedChange = { onToggleAutostart() },
                )
                CheckboxItem(
                    text = trNow("Старт в трее", "Start in tray"),
                    checked = backgroundMode,
                    onCheckedChange = { onToggleBackground() },
                )
            }
            Separator()
            Item(trNow("Открыть журнал", "Open log")) { onOpenLogs() }
            Item(trNow("Открыть папку данных", "Open data folder")) { onOpenData() }
            Separator()
            Item(trNow("Выход", "Quit")) { onQuit() }
        },
    )
}
