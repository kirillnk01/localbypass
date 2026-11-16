package com.localbypass.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow

private const val STEPS = 6

/**
 * Первоначальная настройка: шесть шагов без вертикальной прокрутки.
 * Приветствие, Aether, автоподбор, Vanta, диагностика и финальный совет.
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
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (step + 1).toFloat() / STEPS },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
            Text(
                "${step + 1} / $STEPS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    if (reduce) {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(140))
                    } else {
                        (
                            slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 3 } +
                                fadeIn(tween(300))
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
            "Работает для всех приложений. Нажмите кнопку на главном экране, и Android один раз спросит разрешение на VPN. Если сайт не открылся — выберите другую конфигурацию или запустите подбор.",
            "Works for all apps. Tap the button on the home screen and Android asks for VPN permission once. If a site does not open, choose another configuration or run picking."
        )
    )
}

@Composable
private fun StepAutopick() {
    StepPage(
        visual = { BigIcon(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.secondary) },
        title = trNow("Подбор рабочей конфигурации", "Pick a working configuration"),
        text = trNow(
            "Приложение само проверит конфигурации на YouTube, Discord, Cloudflare и соцсетях и оставит лучшую. Подбор работает в фоне даже с погашенным экраном.",
            "The app checks configurations against YouTube, Discord, Cloudflare and social networks and keeps the best one. Picking keeps working in the background even with the screen off."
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
            "Без VPN и без влияния на другие приложения. Нажмите «Применить в Telegram», и Telegram сам добавит прокси. Прокси работает только на этом телефоне: он слушает адрес 127.0.0.1.",
            "No VPN and no effect on other apps. Tap “Apply in Telegram” and Telegram adds the proxy itself. The proxy works only on this phone: it listens on 127.0.0.1."
        )
    )
}

@Composable
private fun StepDiagnostics() {
    Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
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
        DiagnosticsList(modifier = Modifier.weight(1f), compact = true)
    }
}

@Composable
private fun StepFinal() {
    StepPage(
        visual = { BigIcon(Icons.Rounded.RocketLaunch, MaterialTheme.colorScheme.primary) },
        title = trNow("Всё готово", "All set"),
        text = trNow(
            "Жми «Подобрать» на главном — приложение само найдёт рабочую конфигурацию. Внизу три вкладки: Aether, Vanta и настройки. Новости — в Telegram-канале t.me/localbypassfuckrkn.",
            "Tap “Pick” on the home screen — the app will find a working configuration itself. There are three tabs at the bottom: Aether, Vanta and settings. News is in the Telegram channel t.me/localbypassfuckrkn."
        )
    )
}

@Composable
private fun StepPage(
    visual: @Composable () -> Unit,
    title: String,
    text: String,
    extra: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) { visual() }
        Spacer(Modifier.height(20.dp))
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
