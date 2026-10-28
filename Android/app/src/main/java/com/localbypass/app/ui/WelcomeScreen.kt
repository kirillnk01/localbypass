package com.localbypass.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val PAGES = 4

/** Стартовая страница: четыре шага знакомства с приложением. */
@Composable
fun WelcomeScreen(onStart: () -> Unit, onSettings: () -> Unit) {
    val pager = rememberPagerState(pageCount = { PAGES })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == PAGES - 1

    Backdrop {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Настройки")
                }
            }

            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> WelcomePage(
                        icon = Icons.Rounded.Shield,
                        title = "LocalBypass",
                        subtitle = "Доступ к Telegram и сайтам без лишних настроек",
                        body = listOf(
                            "Приложение работает на вашем телефоне. Ничего не отправляется на сторонние серверы, кроме датацентров Telegram и сайтов, которые вы открываете.",
                            "Проведите пальцем влево, чтобы узнать, как всё устроено."
                        )
                    )
                    1 -> WelcomePage(
                        icon = Icons.Rounded.Shield,
                        title = "Aether — VPN-обход",
                        subtitle = "Для сайтов и любых приложений",
                        body = listOf(
                            "Большая кнопка включает обход. Android один раз спросит разрешение на VPN.",
                            "Если сайт не открывается, выберите другую конфигурацию. В библиотеке их десять, и одну можно сохранить как свою.",
                            "Приложения, которым VPN мешает (банки, некоторые игры), можно исключить из обхода."
                        )
                    )
                    2 -> WelcomePage(
                        icon = Icons.AutoMirrored.Rounded.Send,
                        title = "Vanta — прокси для Telegram",
                        subtitle = "Без VPN и без влияния на другие приложения",
                        body = listOf(
                            "Включите кнопку и нажмите «Применить в Telegram». Telegram сам добавит прокси.",
                            "Если Telegram установлен на другом устройстве, отсканируйте QR-код или скопируйте ссылку."
                        )
                    )
                    else -> ButtonGuidePage()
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
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (active) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { scope.launch { pager.animateScrollToPage(0) } },
                    enabled = pager.currentPage > 0
                ) { Text("Сначала") }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (last) onStart() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(if (last) "Начать" else "Далее", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun WelcomePage(icon: ImageVector, title: String, subtitle: String, body: List<String>) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), Color.Transparent))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        SurfaceCard {
            body.forEach { line ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(line, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun ButtonGuidePage() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.height(12.dp))
        Text("Кнопки и первый запуск", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        SurfaceCard {
            HelpItem("Большая кнопка", "Включает или выключает сервис. Серая — выключено, цветная — работает, пульсирует — переходит в другое состояние.")
            HelpItem("Шестерёнка", "Настройки приложения. На вкладках Aether и Vanta тоже открывает настройки.")
            HelpItem("Конфигурации (Aether)", "Выбор приёмов обхода. Звёздочка добавляет в избранное, «Следующая» переключает по кругу.")
            HelpItem("Проверить соединение", "Замер задержки. Цвет значка под кнопкой показывает качество последней проверки.")
            HelpItem("Применить в Telegram / QR", "Vanta: открывает Telegram с прокси или показывает QR-код для другого устройства.")
            HelpItem("Уведомление и плитка", "Уведомление показывает, что сервис работает. Кнопка «Выключить» в нём останавливает сервис. Плитка в шторке включает Aether.")
        }
        Spacer(Modifier.height(12.dp))
        SurfaceCard {
            Text("С чего начать", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            HelpItem("1. Aether", "Нажмите большую кнопку и подтвердите VPN. Если сайт не открылся — выберите другую конфигурацию.")
            HelpItem("2. Vanta", "Только Telegram? Включите прокси и нажмите «Применить в Telegram».")
            HelpItem("3. Не работает?", "Откройте Настройки → Журнал или скопируйте диагностику и отправьте её разработчику.")
        }
        Spacer(Modifier.height(16.dp))
    }
}
