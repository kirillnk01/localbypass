package com.localbypass.app.ui

import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.ui.theme.Palettes
import kotlinx.coroutines.launch

private val PAGES = if (BuildConfig.LITE) 4 else 5

/** Первоначальная настройка: показывается при первом запуске и по кнопке в настройках. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pager = rememberPagerState(pageCount = { PAGES })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == PAGES - 1
    val accent = MaterialTheme.colorScheme.primary

    Backdrop {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Знакомство", "Introduction"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onFinish) { Text(text = tr("Пропустить", "Skip"), maxLines = 1, softWrap = false) }
            }

            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> OnboardPage(
                        title = trNow("Привет, это LocalBypass", "Hi, this is LocalBypass"),
                        text = trNow("Доступ к Telegram и сайтам без лишних настроек. Знакомство займёт минуту, и его можно пропустить.", "Access to Telegram and websites without extra setup. The introduction takes a minute and can be skipped.")
                    ) {
                        PowerButton(status = Status.OFF, accent = accent) {}
                    }
                    1 -> OnboardPage(
                        title = trNow("Aether — VPN-обход", "Aether — VPN bypass"),
                        text = trNow("Работает для всех приложений. Нажмите кнопку, и Android один раз спросит разрешение на VPN. Не работает сайт — выберите другую конфигурацию из десяти.", "Works for all apps. Tap the button, and Android will ask for VPN permission once. If a site does not work, choose another configuration.")
                    ) {
                        BigIcon(Icons.Rounded.Shield, accent)
                        AutopickButton(Modifier.padding(top = 12.dp))
                    }
                    2 -> OnboardPage(
                        title = trNow("Vanta — прокси для Telegram", "Vanta — Telegram proxy"),
                        text = trNow("Без VPN и без влияния на другие приложения. Нажмите «Применить в Telegram», и Telegram сам добавит прокси. Прокси работает только на этом телефоне: он слушает адрес 127.0.0.1.", "No VPN and no effect on other apps. Tap “Apply in Telegram” and Telegram adds the proxy itself. The proxy works only on this phone: it listens on 127.0.0.1.")
                    ) {
                        BigIcon(Icons.AutoMirrored.Rounded.Send, MaterialTheme.colorScheme.tertiary)
                    }
                    3 -> if (BuildConfig.LITE) FinalPage() else PersonalizeStep()
                    else -> FinalPage()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(PAGES) { i ->
                    val active = i == pager.currentPage
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (active) 12.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            )
                    )
                }
            }

            Button(
                onClick = {
                    if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(50)
            ) {
                Text(if (last) trNow("Начать", "Start") else trNow("Далее", "Next"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OnboardPage(title: String, text: String, visual: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(top = 12.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        visual()
        Spacer(Modifier.height(28.dp))
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BigIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(180.dp)
            .clip(ExpressiveShapes.byId("flower"))
            .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.9f), tint.copy(alpha = 0.5f)))),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(84.dp), tint = Color.White)
    }
}

/** Шаг персонализации: палитра и форма кнопки выбираются сразу, с предпросмотром. */
@Composable
private fun PersonalizeStep() {
    val palette by AppState.palette.collectAsState()
    val shape by AppState.powerShape.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize().padding(top = 8.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(10.dp))
        Text(tr("Выберите стиль", "Choose a style"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            tr("Это можно поменять в любой момент.", "You can change this at any time."),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        SurfaceCard {
            Text(tr("Палитра", "Palette"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ChoiceRow(
                options = Palettes.all.map { it.id to it.name },
                selected = palette,
                onSelect = { AppState.setPalette(it) }
            )
            Text(tr("Форма кнопки", "Button shape"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ChoiceRow(options = ExpressiveShapes.options, selected = shape, onSelect = { AppState.setPowerShape(it) })
        }
    }
}

/** Последняя страница первоначальной настройки (без страницы персонализации в lite). */
@Composable
private fun FinalPage() {
                    OnboardPage(
                        title = trNow("Всё готово", "All set"),
                        text = trNow("Внизу три вкладки: Aether, Vanta и настройки. Новости — в нашем Telegram-канале: t.me/localbypassfuckrkn.", "There are three tabs at the bottom: Aether, Vanta and settings. News is in our Telegram channel: t.me/localbypassfuckrkn.")
                    ) {
                        BigIcon(Icons.Rounded.Star, MaterialTheme.colorScheme.secondary)
                    }
}
