package com.localbypass.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import java.awt.Cursor
import com.localbypass.app.BuildConfig
import com.localbypass.app.core.DesktopHost
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.state.trNow
import com.localbypass.app.ui.theme.LocalBypassTheme
import com.localbypass.app.util.clipboardText
import com.localbypass.app.util.copyToClipboard
import com.localbypass.app.util.openTelegramLink
import com.localbypass.app.util.Updater
import kotlinx.coroutines.launch

/**
 * Root shell ported from the Android `MainActivity.LocalBypassRoot`.
 *
 * It keeps the exact same tabs, overlays, transitions, dialogs and navigation
 * behaviour; only the platform entry points (VPN permission, install intent)
 * are supplied by the desktop process (`Main.kt`).
 */
enum class Tab(val label: String, val icon: ImageVector) {
    AETHER("Aether", Icons.Rounded.Shield),
    VANTA("Vanta", Icons.AutoMirrored.Rounded.Send),
    SETTINGS(trNow("Настройки", "Settings"), Icons.Rounded.Settings)
}

enum class Overlay { NONE, ONBOARDING, ABOUT, STATS, UPDATE, UPDATE_CHECK, CUSTOMIZE, DIAGNOSTICS, DEBUG }

@Composable
fun LocalBypassRoot(
    onAetherToggle: () -> Unit,
    onVantaToggle: () -> Unit,
    topBarHeight: Dp = 0.dp,
    topBar: (@Composable () -> Unit)? = null,
) {
    ReceiveOfferIfFresh()
    val context = DesktopHost.context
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
    val secret by AppState.vantaSecret.collectAsState()
    val onboarded by AppState.onboarded.collectAsState()
    val message by AppState.message.collectAsState()
    val reduceMotion = effectiveReduceMotion()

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

    // Android Toast is routed to the same snackbar on desktop.
    val toast by DesktopHost.toasts.collectAsState()
    LaunchedEffect(toast) {
        val text = toast
        if (text != null) {
            DesktopHost.consumeToast()
            snackbar.showSnackbar(text)
        }
    }

    val showLabels by AppState.showLabels.collectAsState()
    // На ТВ подписи под иконками показываем всегда: с дивана иконки без текста не читаются.
    val withLabels = showLabels || LocalFormFactor.current == FormFactor.TV
    val rememberTab by AppState.rememberTab.collectAsState()
    var tab by remember {
        mutableStateOf(
            if (rememberTab) runCatching { Tab.valueOf(AppState.lastTab.value) }.getOrDefault(Tab.AETHER) else Tab.AETHER
        )
    }
    LaunchedEffect(tab, rememberTab) {
        if (rememberTab) AppState.setLastTab(tab.name)
    }
    var overlay by remember {
        mutableStateOf(
            when {
                !AppState.onboarded.value -> Overlay.ONBOARDING
                AppState.lastSeenVersion().let { it.isNotEmpty() && it != BuildConfig.VERSION_NAME } -> Overlay.UPDATE
                else -> Overlay.NONE
            }
        )
    }

    // Desktop keyboard shortcuts (Ctrl+1/2/3, Ctrl+,) ask the root to switch tabs.
    val requestedTab by AppState.requestedTab.collectAsState()
    LaunchedEffect(requestedTab) {
        val id = requestedTab ?: return@LaunchedEffect
        AppState.consumeRequestedTab()
        val target = runCatching { Tab.valueOf(id) }.getOrNull() ?: return@LaunchedEffect
        overlay = Overlay.NONE
        tab = target
    }

    val requestedScreen by AppState.requestedScreen.collectAsState()
    // Откуда открыта проверка обновлений: чтобы «назад» вернуло в список изменений, а не на главный.
    var updateCheckBack by remember { mutableStateOf(Overlay.NONE) }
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
        Backdrop(topInset = topBarHeight, topBar = topBar) {
            OnboardingScreen(onFinish = {
                AppState.setOnboarded(true)
                // Первый запуск: сразу после знакомства ищем рабочую конфигурацию.
                AppState.startFirstRunAutopick(context)
                overlay = Overlay.NONE
            })
        }
        return
    }

    Backdrop(limitContentWidth = false, topInset = topBarHeight, topBar = topBar) {
        Scaffold(
            topBar = {
                if (overlay == Overlay.NONE) AnnounceBar()
                if (overlay == Overlay.NONE) EditBanner()
            },
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                val form = LocalFormFactor.current
                val rail = form != FormFactor.PHONE
                if (overlay == Overlay.NONE && !rail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        Tab.entries.forEach { t ->
                            val slot: @Composable () -> Unit = { Text(tr(t.label, tabEn(t.label))) }
                            NavigationBarItem(
                                selected = tab == t,
                                onClick = { tab = t },
                                icon = { Icon(t.icon, contentDescription = t.label) },
                                label = if (withLabels) slot else null
                            )
                        }
                    }
                }
            }
        ) { inner ->
            Row(Modifier.padding(inner)) {
                if (LocalFormFactor.current != FormFactor.PHONE && overlay == Overlay.NONE) {
                    FloatingTabRail(
                        selected = tab,
                        // На ТВ подписи нужны всегда, на десктопе — только иконки с подсказками.
                        showLabels = LocalFormFactor.current == FormFactor.TV,
                        onSelect = { tab = it },
                    )
                }

                Box(Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = if (overlay == Overlay.NONE) tab else overlay,
                        transitionSpec = {
                            if (reduceMotion) {
                                // Reduce motion / performance mode: a short fade
                                // instead of springy scaling.
                                fadeIn(tween(90)) togetherWith fadeOut(tween(90))
                            } else {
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
                            }
                        },
                        modifier = Modifier.fillMaxSize(), // Важно для корректного масштабирования
                        label = "ScreenTransition"
                    ) { target ->
                        // Главные экраны и персонализация занимают всю ширину (две панели, элементы по всему окну).
                        // Остальные — читаемая колонка по центру, как в портрете.
                        val fullBleed = target == Tab.AETHER || target == Tab.VANTA || target == Overlay.CUSTOMIZE
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Box(
                                Modifier
                                    .then(if (fullBleed) Modifier.fillMaxSize() else Modifier.widthIn(max = LocalFormFactor.current.contentMaxWidth).fillMaxHeight())
                            ) {
                                when (target) {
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
                                        onToggle = { buzz(); onAetherToggle() },
                                        onOpenSettings = { tab = Tab.SETTINGS }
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
            }
        }
    }
}

/**
 * Плавающая навигация: «капсула» по центру левого края, внутри — иконки
 * в скруглённых квадратах. Заменяет длинный NavigationRail на всю высоту окна.
 */
@Composable
private fun FloatingTabRail(
    selected: Tab,
    showLabels: Boolean,
    onSelect: (Tab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(if (showLabels) 114.dp else 86.dp)
            .padding(start = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Tab.entries.forEach { t ->
                    FloatingRailItem(
                        tab = t,
                        selected = selected == t,
                        showLabel = showLabels,
                        onClick = { onSelect(t) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingRailItem(
    tab: Tab,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val label = tr(tab.label, tabEn(tab.label))
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.primaryContainer
            hovered -> colors.onSurface.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = tween(160),
        label = "railItemBackground",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        animationSpec = tween(160),
        label = "railItemTint",
    )
    val scale by animateFloatAsState(
        targetValue = if (hovered && !selected) 1.06f else 1f,
        label = "railItemScale",
    )

    val base = Modifier
        .then(if (showLabel) Modifier.width(84.dp) else Modifier.size(56.dp))
        .scale(scale)
        .clip(RoundedCornerShape(18.dp))
        .background(background)
        .hoverable(interaction)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)))

    val item: @Composable () -> Unit = {
        if (showLabel) {
            Column(
                modifier = base.padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(tab.icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(24.dp))
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = iconTint, maxLines = 1, softWrap = false)
            }
        } else {
            Box(base, contentAlignment = Alignment.Center) {
                Icon(tab.icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(24.dp))
            }
        }
    }

    if (showLabel) {
        item()
    } else {
        TooltipArea(
            tooltip = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.inverseSurface,
                    shadowElevation = 4.dp,
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inverseOnSurface,
                        maxLines = 1,
                    )
                }
            },
            delayMillis = 350,
            tooltipPlacement = TooltipPlacement.ComponentRect(
                anchor = Alignment.CenterEnd,
                alignment = Alignment.CenterStart,
                offset = DpOffset(10.dp, 0.dp),
            ),
        ) { item() }
    }
}

private fun tabEn(ru: String): String = when (ru) {
    trNow("Настройки", "Settings") -> "Settings"
    else -> ru
}
