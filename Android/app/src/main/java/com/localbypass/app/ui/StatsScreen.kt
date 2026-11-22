package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.ui.lite.LiteButton
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.History
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.util.Updater
import com.localbypass.app.util.shareText
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.localbypass.app.vpn.AetherPresets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Статистика использования. Данные берутся из истории сеансов и локальных счётчиков, наружу не уходят. */
@Composable
fun StatsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var version by rememberSaveable { mutableStateOf(0) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(7) }
    var downloads by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        downloads = withContext(Dispatchers.IO) {
            runCatching { Updater.fetchDownloadCount().toString() }.getOrElse { trNow("нет данных", "no data") }
        }
    }
    val sessions = remember(version) { History.all() }
    val aether = sessions.filter { it.kind == "aether" }
    val vanta = sessions.filter { it.kind == "vanta" }
    val usage = remember(version) { AppState.usage().toList().sortedByDescending { it.second } }
    val starts = remember(version) { AppState.counter("aether_starts") }
    val fails = remember(version) { AppState.counter("aether_fails") }

    val totalSec = aether.sumOf { it.durationSec }
    val rx = aether.sumOf { it.rx }
    val tx = aether.sumOf { it.tx }
    val avgSec = if (aether.isEmpty()) 0L else totalSec / aether.size
    val favourite = usage.firstOrNull()

    val today = Calendar.getInstance()
    val days = (period - 1 downTo 0).map { back ->
        (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -back) }
    }
    val dayCounts = days.map { day -> aether.count { sameDay(it.start, day) } }
    val maxCount = (dayCounts.maxOrNull() ?: 0).coerceAtLeast(1)
    val dayFormat = SimpleDateFormat("EE", Locale("ru"))

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = trNow("Назад", "Back")) }
                Text(tr("Статистика", "Statistics"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            }
            Text(
                tr("Данные хранятся только на этом телефоне и никуда не отправляются.", "Data is stored only on this phone and is not sent anywhere."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(trNow("Сеансов Aether", "Aether sessions"), "${aether.size}", Modifier.weight(1f))
                StatTile(trNow("Время работы", "Uptime"), formatDuration(totalSec), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(trNow("Загружено", "Downloaded"), formatBytes(rx), Modifier.weight(1f))
                StatTile(trNow("Отправлено", "Uploaded"), formatBytes(tx), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(trNow("Средний сеанс", "Average session"), formatDuration(avgSec), Modifier.weight(1f))
                StatTile(trNow("Ошибок запуска", "Start errors"), trNow("$fails из $starts", "$fails of $starts"), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(trNow("Сеансов Vanta", "Vanta sessions"), "${vanta.size}", Modifier.weight(1f))
                StatTile(
                    trNow("Любимая конфигурация", "Favorite configuration"),
                    favourite?.let { "${nameOf(it.first)} · ${it.second}" } ?: trNow("Пока нет", "None yet"),
                    Modifier.weight(1f)
                )
            }

            SectionTitle(tr("За последние $period дней", "Last $period days"))
            ChoiceRow(listOf(7 to trNow("7 дней", "7 days"), 30 to trNow("30 дней", "30 days")), period) { period = it }
            SurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth().height(160.dp).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    days.forEachIndexed { i, day ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${dayCounts[i]}", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .width(if (period > 7) 8.dp else 22.dp)
                                    .height((10 + 110 * dayCounts[i] / maxCount).dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text((if (period > 7) SimpleDateFormat("dd", Locale("ru")) else dayFormat).format(day.time), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            SectionTitle(tr("Конфигурации Aether", "Aether configurations"))
            SurfaceCard {
                if (usage.isEmpty()) {
                    Text(tr("Конфигурации ещё не запускались.", "Configurations have not been run yet."), style = MaterialTheme.typography.bodyMedium)
                } else {
                    val top = usage.first().second.coerceAtLeast(1)
                    usage.forEach { (id, count) ->
                        Column {
                            Row(Modifier.fillMaxWidth()) {
                                Text(nameOf(id), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("$count", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(count.toFloat() / top)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }

            SectionTitle(tr("Скачивания", "Downloads"))
            SurfaceCard {
                Text(
                    trNow("Скачиваний APK по всем релизам GitLab: ${downloads ?: trNow("загрузка…", "loading…")}", "APK downloads across all GitLab releases: ${downloads ?: trNow("loading…", "loading…")}"),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    tr("Это число скачиваний файла, а не активных пользователей. Пользователей мы не отслеживаем.", "This is the number of file downloads, not active users. We do not track users."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionTitle(tr("Данные", "Data"))
            SurfaceCard {
                if (BuildConfig.LITE) {
                    LiteButton(
                        text = tr("Экспортировать в CSV", "Export to CSV"),
                        onClick = { shareText(context, toCsv(History.all()), trNow("Статистика LocalBypass", "LocalBypass statistics")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedButton(shape = liteButtonShape(), 
                        onClick = { shareText(context, toCsv(History.all()), trNow("Статистика LocalBypass", "LocalBypass statistics")) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Экспортировать в CSV", "Export to CSV")) }
                }
                OutlinedButton(shape = liteButtonShape(), onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Сбросить статистику", "Reset statistics"))
                }
            }
            Spacer(Modifier.height(96.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(tr("Сбросить статистику?", "Reset statistics?")) },
            text = { Text(tr("Удалятся история сеансов и счётчики. Настройки и конфигурации останутся.", "Session history and counters will be deleted. Settings and configurations stay.")) },
            confirmButton = {
                TextButton(onClick = {
                    History.clear()
                    AppState.resetCounters()
                    version++
                    confirmReset = false
                }) { Text(text = tr("Сбросить", "Reset"), maxLines = 1, softWrap = false) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(text = tr("Отмена", "Cancel"), maxLines = 1, softWrap = false) } }
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    // Lite: цветная плитка с тенью, как в Material Design 1; основная версия — прежний вид
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(LocalCorner.current),
        color = if (BuildConfig.LITE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = if (BuildConfig.LITE) 2.dp else 0.dp
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (BuildConfig.LITE) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

/** CSV с разделителем «;», понятный Excel в русской локали. */
fun toCsv(sessions: List<History.Session>): String = buildString {
    appendLine("вид;начало;конец;длительность_с;загружено_байт;отправлено_байт")
    sessions.sortedBy { it.start }.forEach {
        appendLine("${it.kind};${it.start};${it.end};${it.durationSec};${it.rx};${it.tx}")
    }
}

private fun sameDay(millis: Long, day: Calendar): Boolean {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.YEAR) == day.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR)
}

private fun nameOf(id: String): String {
    if (id.startsWith(AetherPresets.CUSTOM_PREFIX)) return id.removePrefix(AetherPresets.CUSTOM_PREFIX)
    return AetherPresets.builtin.firstOrNull { it.id == id }?.name ?: id
}

private fun formatDuration(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return if (h > 0) trNow("$h ч $m мин", "$h h $m min") else trNow("$m мин", "$m min")
}
