package com.localbypass.app

import com.localbypass.app.ui.ReceiveOfferIfFresh
import com.localbypass.app.state.trNow
import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.tg.VantaController
import com.localbypass.app.ui.AboutScreen
import com.localbypass.app.ui.AetherScreen
import com.localbypass.app.ui.AppPickerScreen
import com.localbypass.app.ui.OnboardingScreen
import com.localbypass.app.ui.SettingsScreen
import com.localbypass.app.ui.StatsScreen
import com.localbypass.app.ui.VantaScreen
import com.localbypass.app.ui.theme.LocalBypassTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import com.localbypass.app.util.clipboardText
import com.localbypass.app.util.copyToClipboard
import com.localbypass.app.util.Updater
import com.localbypass.app.ui.AnnounceBar
import com.localbypass.app.ui.DebugScreen
import com.localbypass.app.ui.CustomizeScreen
import com.localbypass.app.ui.DiagnosticsScreen
import com.localbypass.app.ui.UpdateCheckScreen
import com.localbypass.app.ui.UpdateScreen
import com.localbypass.app.ui.LocalFormFactor
import com.localbypass.app.ui.FormFactor
import com.localbypass.app.ui.KeepScreenOn
import com.localbypass.app.ui.LiteGate
import com.localbypass.app.ui.NavPanel
import com.localbypass.app.ui.NavPanelItem
import com.localbypass.app.ui.tr
import com.localbypass.app.ui.EditBanner
import com.localbypass.app.ui.Backdrop
import com.localbypass.app.util.openTelegramLink
import com.localbypass.app.vpn.AetherController
import com.localbypass.app.vpn.ServiceSync
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_REQUEST_VPN = "request_vpn"
        const val EXTRA_SHORTCUT = "shortcut"
    }

    private val vpnLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) startAetherChecked()
    }

    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val mode by AppState.theme.collectAsState()
            val palette by AppState.palette.collectAsState()
            val dynamic by AppState.dynamicColor.collectAsState()
            val corner by AppState.cornerStyle.collectAsState()
            val scale by AppState.textScale.collectAsState()
            val reduce by AppState.reduceMotion.collectAsState()
            if (BuildConfig.LITE && Build.VERSION.SDK_INT >= 28) {
                LocalBypassTheme(mode = mode, paletteId = palette, dynamic = dynamic, cornerStyle = corner, textScale = scale, reduceMotion = reduce) {
                    LiteGate()
                }
                return@setContent
            }
            LocalBypassTheme(mode = mode, paletteId = palette, dynamic = dynamic, cornerStyle = corner, textScale = scale, reduceMotion = reduce) {
                // Компактный режим и форм-фактор задаёт AdaptiveRoot внутри темы.
                LocalBypassRoot(
                    onAetherToggle = ::toggleAether,
                    onVantaToggle = ::toggleVanta,
                    onConfirmReplace = ::confirmReplaceVpn
                )
            }
        }
        if (savedInstanceState == null) {
            handleLaunchIntent(intent)
            if (AppState.vantaOnLaunch.value && AppState.vanta.value != Status.ON) VantaController.start(this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_REQUEST_VPN, false)) {
            window.decorView.post { toggleAether() }
        }
        when (intent.getStringExtra(EXTRA_SHORTCUT)) {
            "aether" -> window.decorView.post { toggleAether() }
            "vanta" -> window.decorView.post { toggleVanta() }
            "copy_tg" -> copyToClipboard(this, telegramLinkText())
        }
    }

    override fun onResume() {
        super.onResume()
        ServiceSync.refresh(this)
        Updater.checkInBackground(this)
    }

    private fun telegramLinkText(): String =
        "tg://proxy?server=127.0.0.1&port=${AppState.vantaPort.value}&secret=dd${AppState.vantaSecret.value}"

    private fun toggleAether() {
        val s = AppState.aether.value
        if (s == Status.STOPPING) return
        if (s == Status.ON || s == Status.STARTING) {
            AetherController.stop(this)
            return
        }
        val prepare = VpnService.prepare(this)
        if (prepare != null) vpnLauncher.launch(prepare) else startAetherChecked()
    }

    private fun startAetherChecked() {
        if (ServiceSync.otherVpnActive(this)) {
            AppState.replaceVpnPrompt.value = true
        } else {
            AetherController.start(this)
        }
    }

    private fun confirmReplaceVpn() {
        AppState.replaceVpnPrompt.value = false
        AetherController.start(this)
    }

    private fun toggleVanta() {
        val s = AppState.vanta.value
        if (s == Status.STOPPING) return
        if (s == Status.ON || s == Status.STARTING) {
            VantaController.stop(this)
        } else {
            VantaController.start(this)
        }
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    AETHER("Aether", Icons.Rounded.Shield),
    VANTA("Vanta", Icons.AutoMirrored.Rounded.Send),
    SETTINGS(trNow("Настройки", "Settings"), Icons.Rounded.Settings)
}

enum class Overlay { NONE, ONBOARDING, APPS, ABOUT, STATS, UPDATE, UPDATE_CHECK, CUSTOMIZE, DIAGNOSTICS, DEBUG }

@Composable
fun LocalBypassRoot(
    onAetherToggle: () -> Unit,
    onVantaToggle: () -> Unit,
    onConfirmReplace: () -> Unit
) {
    ReceiveOfferIfFresh()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val notify: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }

    val aether by AppState.aether.collectAsState()
    val aetherError by AppState.aetherError.collectAsState()
    val aetherSince by AppState.aetherSince.collectAsState()
    val vanta by AppState.vanta.collectAsState()
    val vantaError by AppState.vantaError.collectAsState()
    val vantaSince by AppState.vantaSince.collectAsState()
    val port by AppState.vantaPort.collectAsState()
    val dc by AppState.dcIp.collectAsState()
    val excluded by AppState.bypassApps.collectAsState()
    val secret by AppState.vantaSecret.collectAsState()
    val onboarded by AppState.onboarded.collectAsState()
    val replace by AppState.replaceVpnPrompt.collectAsState()
    val message by AppState.message.collectAsState()

    LaunchedEffect(aether) {
        if (aether == Status.ERROR && AppState.haptics.value) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val pendingUpdate by AppState.updateInfo.collectAsState()

    LaunchedEffect(message) {
        val text = message
        if (text != null) {
            AppState.consumeMessage()
            snackbar.showSnackbar(text)
        }
    }

    val showLabels by AppState.showLabels.collectAsState()
    val form = LocalFormFactor.current
    val verticalPanel = form != FormFactor.PHONE
    // На ТВ подписи под иконками показываем всегда: с дивана иконки без текста не читаются.
    // На телефоне и планшете подписи включены по умолчанию (как в настольной версии)
    // и отключаются в настройках персонализации.
    val panelLabels = form == FormFactor.TV || showLabels
    val panelReserve = if (form == FormFactor.PHONE) (if (panelLabels) 124.dp else 104.dp) else 0.dp
    val panelItems = Tab.entries.map { NavPanelItem(it.name, tr(it.label, tabEn(it.label)), it.icon) }
    val rememberTab by AppState.rememberTab.collectAsState()
    var tab by rememberSaveable {
        mutableStateOf(
            if (rememberTab) runCatching { Tab.valueOf(AppState.lastTab.value) }.getOrDefault(Tab.AETHER) else Tab.AETHER
        )
    }
    LaunchedEffect(tab, rememberTab) {
        if (rememberTab) AppState.setLastTab(tab.name)
    }
    var overlay by rememberSaveable {
        mutableStateOf(
            when {
                !AppState.onboarded.value -> Overlay.ONBOARDING
                AppState.lastSeenVersion().let { it.isNotEmpty() && it != BuildConfig.VERSION_NAME } -> Overlay.UPDATE
                else -> Overlay.NONE
            }
        )
    }

    val requestedScreen by AppState.requestedScreen.collectAsState()
    // Откуда открыта проверка обновлений: чтобы «назад» вернуло в список изменений, а не на главный.
    var updateCheckBack by rememberSaveable { mutableStateOf(Overlay.NONE) }
    LaunchedEffect(requestedScreen) {
        when (requestedScreen) {
            null -> Unit
            else -> {
                AppState.consumeRequestedScreen()
                overlay = when (requestedScreen) {
                    "onboarding" -> Overlay.ONBOARDING
                    "update" -> Overlay.UPDATE
                    "update_check" -> {
                        updateCheckBack = Overlay.NONE
                        Overlay.UPDATE_CHECK
                    }
                    "customize" -> Overlay.CUSTOMIZE
                    "diagnostics" -> Overlay.DIAGNOSTICS
                    "debug" -> Overlay.DEBUG
                    else -> overlay
                }
            }
        }
    }

    val telegramLink = "tg://proxy?server=127.0.0.1&port=$port&secret=dd$secret"

    fun buzz() {
        if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun closeOverlay() {
        when (overlay) {
            Overlay.UPDATE -> {
                AppState.setLastSeenVersion(BuildConfig.VERSION_NAME)
                AppState.markWhatsNewSeen()
            }
            Overlay.CUSTOMIZE -> {
                AppState.selectElement(null)
                AppState.saveElements()
            }
            Overlay.UPDATE_CHECK -> {
                val back = updateCheckBack
                updateCheckBack = Overlay.NONE
                overlay = back
                return
            }
            else -> Unit
        }
        overlay = Overlay.NONE
    }

    BackHandler(enabled = overlay != Overlay.NONE && overlay != Overlay.ONBOARDING) {
        closeOverlay()
    }

    if (replace) {
        AlertDialog(
            onDismissRequest = { AppState.replaceVpnPrompt.value = false },
            title = { Text(tr("Другое VPN активно", "Another VPN is active")) },
            text = { Text(tr("Сейчас включено другое VPN-подключение. Aether заменит его. Продолжить?", "Another VPN is active now. Aether will replace it. Continue?")) },
            confirmButton = { TextButton(onClick = onConfirmReplace) { Text(text = tr("Заменить", "Replace"), maxLines = 1, softWrap = false) } },
            dismissButton = { TextButton(onClick = { AppState.replaceVpnPrompt.value = false }) { Text(text = tr("Отмена", "Cancel"), maxLines = 1, softWrap = false) } }
        )
    }

    val ready = pendingUpdate
    if (ready != null && ready.localPath != null && AppState.dismissedUpdate.value != ready.version && onboarded && overlay == Overlay.NONE) {
        AlertDialog(
            onDismissRequest = { AppState.dismissUpdate(ready.version) },
            title = { Text(trNow("Доступна версия ${ready.version}", "Version ${ready.version} is available")) },
            text = {
                Text(
                    ready.notes.lines().take(6).joinToString("\n").ifBlank { trNow("Новая версия скачана и проверена.", "New version downloaded and verified.") },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val file = java.io.File(ready.localPath)
                    if (Updater.canInstall(context)) {
                        Updater.install(context, file)
                    } else {
                        Updater.openInstallPermission(context)
                    }
                }) { Text(text = tr("Установить", "Install"), maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { AppState.dismissUpdate(ready.version) }) { Text(text = tr("Позже", "Later"), maxLines = 1, softWrap = false) }
            }
        )
    }

    if (overlay == Overlay.ONBOARDING || (!onboarded && overlay == Overlay.NONE)) {
        Backdrop {
            OnboardingScreen(onFinish = {
                AppState.setOnboarded(true)
                // Первый запуск: сразу после знакомства ищем рабочую конфигурацию.
                AppState.startFirstRunAutopick(context)
                overlay = Overlay.NONE
            })
        }
        return
    }

    // Поля под панель держим постоянными, чтобы контент не прыгал при открытии окон.
    // С подписями панель шире, поэтому оставляем чуть больше места.
    val contentReserve = if (overlay != Overlay.NONE) 0.dp else when {
        form == FormFactor.PHONE -> 0.dp
        panelLabels -> 134.dp
        else -> 112.dp
    }
    // Главные экраны и персонализация — на всю ширину, как в настольной версии.
    val fullBleed = overlay == Overlay.CUSTOMIZE ||
        (overlay == Overlay.NONE && (tab == Tab.AETHER || tab == Tab.VANTA))
    Box(Modifier.fillMaxSize()) {
        // В персонализации элементы рисует редактируемый слой внутри самого экрана,
        // поэтому фоновый слой на это время выключаем.
        Backdrop(
            panelReserve = contentReserve,
            showElements = overlay != Overlay.CUSTOMIZE,
            limitContentWidth = !fullBleed,
        ) {
            Scaffold(
                topBar = {
                    if (overlay == Overlay.NONE) AnnounceBar()
                    KeepScreenOn()
                    if (overlay == Overlay.NONE) EditBanner()
                },
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.systemBars,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    // Место под плавающую панель на телефоне: контент не уходит под неё.
                    if (overlay == Overlay.NONE && form == FormFactor.PHONE) {
                        Spacer(Modifier.fillMaxWidth().height(panelReserve))
                    }
                }
            ) { inner ->
                Box(Modifier.padding(inner).fillMaxSize()) {
                    AnimatedContent(
                        targetState = if (overlay == Overlay.NONE) tab else overlay,
                        transitionSpec = {
                            val isTargetOverlay = targetState is Overlay && targetState != Overlay.NONE

                            if (isTargetOverlay) {
                                // Окна (Настройки, Диагностика) - выпрыгивают снизу вверх с пружиной
                                (slideInVertically(
                                    initialOffsetY = { it / 3 },
                                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
                                ) + fadeIn(tween(250)) + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.65f))) togetherWith
                                        (fadeOut(tween(200)) + scaleOut(targetScale = 0.95f, animationSpec = tween(200)))
                            } else {
                                // Вкладки (Aether, Vanta, Настройки) - "выпрыгивают" на месте (Pop) без сдвига.
                                // Никаких черных полос, фон не двигается.
                                (scaleIn(
                                    initialScale = 0.85f, // Начинает с 85% размера
                                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow) // Пружина с перелетом
                                ) + fadeIn(tween(250))) togetherWith
                                        (scaleOut(
                                            targetScale = 1.1f, // Старый экран немного разлетается в стороны
                                            animationSpec = tween(200)
                                        ) + fadeOut(tween(200)))
                            }
                        },
                        modifier = Modifier.fillMaxSize(), // Важно для корректного масштабирования
                        label = "ScreenTransition"
                    ) { target ->
                        when (target) {
                            Overlay.APPS -> AppPickerScreen(onDone = { overlay = Overlay.NONE })
                            Overlay.ABOUT -> AboutScreen(
                                onBack = { overlay = Overlay.NONE },
                                onOpenDebug = { overlay = Overlay.DEBUG }
                            )
                            Overlay.STATS -> StatsScreen(onBack = { overlay = Overlay.NONE })
                            Overlay.UPDATE -> UpdateScreen(
                                onBack = {
                                    AppState.setLastSeenVersion(BuildConfig.VERSION_NAME)
                                    AppState.markWhatsNewSeen()
                                    overlay = Overlay.NONE
                                },
                                onOpenCheck = {
                                    updateCheckBack = Overlay.UPDATE
                                    overlay = Overlay.UPDATE_CHECK
                                },
                            )
                            Overlay.UPDATE_CHECK -> UpdateCheckScreen(
                                onBack = { closeOverlay() },
                                onOpenWhatsNew = { overlay = Overlay.UPDATE },
                            )
                            Overlay.CUSTOMIZE -> CustomizeScreen(onDone = {
                                AppState.selectElement(null)
                                AppState.saveElements()
                                overlay = Overlay.NONE
                            })
                            Overlay.DIAGNOSTICS -> DiagnosticsScreen(
                                onBack = { overlay = Overlay.NONE },
                                notify = notify
                            )
                            Overlay.DEBUG -> DebugScreen(onBack = { overlay = Overlay.NONE })
                            Tab.AETHER -> AetherScreen(
                                status = aether,
                                error = aetherError,
                                since = aetherSince,
                                excludedCount = excluded.size,
                                onToggle = { buzz(); onAetherToggle() },
                                onOpenSettings = { tab = Tab.SETTINGS },
                                onOpenApps = { overlay = Overlay.APPS }
                            )
                            Tab.VANTA -> VantaScreen(
                                status = vanta,
                                error = vantaError,
                                since = vantaSince,
                                port = port,
                                dcIp = dc,
                                link = telegramLink,
                                onPort = { AppState.setPort(it) },
                                onRegenerate = { AppState.regenerateSecret() },
                                onToggle = { buzz(); onVantaToggle() },
                                onOpenTelegram = {
                                    if (!openTelegramLink(context, telegramLink)) {
                                        notify(trNow("Telegram не установлен. Скопируйте ссылку.", "Telegram is not installed. Copy the link."))
                                    }
                                },
                                onCopyLink = {
                                    copyToClipboard(context, telegramLink)
                                    notify(trNow("Ссылка скопирована", "Link copied"))
                                },
                                onOpenSettings = { tab = Tab.SETTINGS }
                            )
                            Tab.SETTINGS -> SettingsScreen(
                                onOpenApps = { overlay = Overlay.APPS },
                                onOpenAbout = { overlay = Overlay.ABOUT },
                                onOpenStats = { overlay = Overlay.STATS },
                                onReplayOnboarding = { overlay = Overlay.ONBOARDING },
                                onOpenDiagnostics = { overlay = Overlay.DIAGNOSTICS },
                                onOpenUpdate = { overlay = Overlay.UPDATE },
                                onOpenDebug = { overlay = Overlay.DEBUG },
                                onOpenCustomize = { overlay = Overlay.CUSTOMIZE },
                                onOpenUpdateCheck = {
                                    updateCheckBack = Overlay.NONE
                                    overlay = Overlay.UPDATE_CHECK
                                },
                                onOpenBattery = {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                },
                                onCopy = {
                                    copyToClipboard(context, AppState.exportText())
                                    notify(trNow("Настройки скопированы", "Settings copied"))
                                },
                                onPaste = {
                                    val text = clipboardText(context)
                                    notify(if (text == null) trNow("В буфере нет текста", "Clipboard is empty") else trNow("Применено настроек: ${AppState.importText(text)}", "Settings applied: ${AppState.importText(text)}"))
                                },
                                notify = notify
                            )
                        }
                    }
                }
            }
        }

        if (overlay == Overlay.NONE) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                NavPanel(
                    items = panelItems,
                    selectedKey = tab.name,
                    onSelect = { key -> tab = Tab.valueOf(key) },
                    vertical = verticalPanel,
                    showLabels = panelLabels,
                    modifier = if (verticalPanel) {
                        Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = if (form == FormFactor.TV) 48.dp else 14.dp)
                    } else {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    }
                )
            }
        }
    }
}

private fun tabEn(ru: String): String = when (ru) {
    trNow("Настройки", "Settings") -> "Settings"
    else -> ru
}