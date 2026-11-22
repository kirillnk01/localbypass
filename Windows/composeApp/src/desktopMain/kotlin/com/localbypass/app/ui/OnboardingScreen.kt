package com.localbypass.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow

private const val STEPS = 6

/**
 * Первоначальная настройка: шесть шагов с каскадными пружинными появлениями.
 * Приветствие, Aether, автоподбор, Vanta, диагностика и финальный совет.
 * На низких экранах и ТВ содержимое прокручивается, чтобы ничего не обрезалось.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val reduce = effectiveReduceMotion()
    var step by rememberSaveable { mutableStateOf(0) }
    val last = step == STEPS - 1

    fun buzz() {
        if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun next() {
        buzz()
        if (last) onFinish() else step++
    }

    // Системная «назад» работает как «Пропустить»: знакомство всегда можно закрыть.
    BackHandler { onFinish() }

    Backdrop {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 22.dp, vertical = 14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("Знакомство", "Introduction"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onFinish) {
                    Text(text = tr("Пропустить", "Skip"), maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.height(8.dp))
            StepDots(step)
            Text(
                "${step + 1} / $STEPS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                textAlign = TextAlign.Center,
            )

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    if (reduce) {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(140))
                    } else {
                        (
                            slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } +
                                fadeIn(tween(320))
                        ) togetherWith (
                            slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 3 } +
                                fadeOut(tween(160))
                        )
                    }
                },
                label = "onboardingStep"
            ) { page ->
                when (page) {
                    0 -> StepWelcome()
                    1 -> StepAether()
                    2 -> StepAutopick()
                    3 -> StepVanta()
                    4 -> StepDiagnostics()
                    else -> StepFinal()
                }
            }

            Button(
                onClick = { next() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    if (last) trNow("Начать", "Start") else trNow("Далее", "Next"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Полоска шагов: активный шаг растягивается в «таблетку». */
@Composable
private fun StepDots(step: Int) {
    val reduce = effectiveReduceMotion()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(STEPS) { index ->
            val active = index == step
            val width by animateDpAsState(
                targetValue = if (active) 26.dp else 8.dp,
                animationSpec = if (reduce) tween(1) else spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                label = "dot$index",
            )
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                    )
            )
        }
    }
}

@Composable
private fun StepWelcome() {
    StepPage(
        visual = { AnimatedLogo(size = 156.dp) },
        title = trNow("Привет, это LocalBypass", "Hi, this is LocalBypass"),
        text = trNow(
            "Доступ к Telegram и сайтам без лишних настроек. Знакомство займёт минуту, и его можно пропустить.",
            "Access to Telegram and websites without extra setup. The introduction takes a minute and can be skipped."
        )
    )
}

@Composable
private fun StepAether() {
    StepPage(
        visual = { BigIcon(Icons.Rounded.Shield, MaterialTheme.colorScheme.primary) },
        title = trNow("Aether — VPN-обход", "Aether — VPN bypass"),
        text = trNow(
            "Запускает ByeDPI на вашем компьютере: локальный SOCKS-прокси 127.0.0.1:1080. Нажмите кнопку на главном экране, а затем укажите этот прокси в браузере или программе. Если сайт не открылся — выберите другую конфигурацию или запустите подбор.",
            "Runs ByeDPI on your computer: a local SOCKS proxy on 127.0.0.1:1080. Press the button on the home screen, then point your browser or app at this proxy. If a site does not open, choose another configuration or run picking."
        )
    )
}

@Composable
private fun StepAutopick() {
    StepPage(
        visual = { BigIcon(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.secondary) },
        title = trNow("Подбор рабочей конфигурации", "Pick a working configuration"),
        text = trNow(
            "После знакомства приложение само проверит конфигурации на YouTube, Discord, Cloudflare и соцсетях и оставит лучшую. Подбор идёт в фоне: окно можно свернуть.",
            "After the introduction the app checks configurations against YouTube, Discord, Cloudflare and social networks and keeps the best one. Picking runs in the background: you can minimize the window."
        ),
        extra = {
            Box(Modifier.padding(top = 12.dp)) {
                AutopickButton(Modifier.fillMaxWidth(0.9f))
            }
        }
    )
}

@Composable
private fun StepVanta() {
    StepPage(
        visual = { BigIcon(Icons.AutoMirrored.Rounded.Send, MaterialTheme.colorScheme.tertiary) },
        title = trNow("Vanta — прокси для Telegram", "Vanta — Telegram proxy"),
        text = trNow(
            "Без VPN и без влияния на другие программы. Нажмите «Применить в Telegram», и Telegram сам добавит прокси. Прокси работает только на этом компьютере: он слушает адрес 127.0.0.1.",
            "No VPN and no effect on other programs. Press “Apply in Telegram” and Telegram adds the proxy itself. The proxy works only on this computer: it listens on 127.0.0.1."
        )
    )
}

@Composable
private fun StepDiagnostics() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 10.dp)
    ) {
        Icon(
            Icons.Rounded.HealthAndSafety,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp).align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            trNow("Быстрая диагностика", "Quick diagnostics"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            trNow(
                "Проверим то, что нужно для стабильной работы. Это можно открыть в любой момент в настройках.",
                "Let's check what is needed for stable work. You can open this anytime in settings."
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp)
        )
        DiagnosticsList(compact = true)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StepFinal() {
    StepPage(
        visual = { BigIcon(Icons.Rounded.RocketLaunch, MaterialTheme.colorScheme.primary) },
        title = trNow("Всё готово", "All set"),
        text = trNow(
            "Жми «Подобрать» на главном — приложение само найдёт рабочую конфигурацию. После знакомства подбор уже запустится сам. Внизу три вкладки: Aether, Vanta и настройки. Новости — в Telegram-канале t.me/localbypassfuckrkn.",
            "Tap “Pick” on the home screen — the app will find a working configuration itself. Picking starts right after the introduction. There are three tabs at the bottom: Aether, Vanta and settings. News is in the Telegram channel t.me/localbypassfuckrkn."
        )
    )
}

/** Страница шага: сначала «выпрыгивает» картинка, затем мягко поднимается текст. */
@Composable
private fun StepPage(
    visual: @Composable () -> Unit,
    title: String,
    text: String,
    extra: @Composable (() -> Unit)? = null,
) {
    val reduce = effectiveReduceMotion()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(360, delayMillis = 60),
        label = "pageAlpha",
    )
    val lift by animateFloatAsState(
        targetValue = if (shown) 0f else 24f,
        animationSpec = tween(420, delayMillis = 80, easing = FastOutSlowInEasing),
        label = "pageLift",
    )
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.74f,
        animationSpec = if (reduce) tween(1) else spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "pageScale",
    )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scrollable = maxHeight < 460.dp
        Column(
            Modifier
                .fillMaxSize()
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (scrollable) Arrangement.Top else Arrangement.Center,
        ) {
            Box(
                Modifier.graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                    translationY = lift
                }
            ) { visual() }
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.graphicsLayer {
                    this.alpha = alpha
                    translationY = lift
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                extra?.invoke()
            }
        }
    }
}

@Composable
private fun BigIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(148.dp)
            .clip(ExpressiveShapes.byId("flower"))
            .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.9f), tint.copy(alpha = 0.5f)))),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(68.dp), tint = Color.White)
    }
}
