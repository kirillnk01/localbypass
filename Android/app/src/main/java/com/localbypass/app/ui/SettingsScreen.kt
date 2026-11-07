package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteFilterChipShape
import com.localbypass.app.ui.lite.liteButtonShape
import android.content.Context

import com.localbypass.app.BuildConfig

import com.localbypass.app.state.trNow
import android.os.PowerManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.History
import com.localbypass.app.ui.theme.Palettes
import com.localbypass.app.util.ByeArgs
import com.localbypass.app.util.Diagnostics
import com.localbypass.app.util.Links
import com.localbypass.app.util.Updater
import com.localbypass.app.util.Validate
import com.localbypass.app.util.openUrl
import com.localbypass.app.util.shareText
import com.localbypass.app.util.copyToClipboard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    onOpenApps: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenStats: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenBattery: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    notify: (String) -> Unit
) {
    val context = LocalContext.current
    val theme by AppState.theme.collectAsState()
    val palette by AppState.palette.collectAsState()
    val dynamic by AppState.dynamicColor.collectAsState()
    val shape by AppState.powerShape.collectAsState()
    val corner by AppState.cornerStyle.collectAsState()
    val textScale by AppState.textScale.collectAsState()
    val showUptime by AppState.showUptime.collectAsState()
    val showTraffic by AppState.showTraffic.collectAsState()
    val reduceMotion by AppState.reduceMotion.collectAsState()
    val bgShape by AppState.bgShape.collectAsState()
    val bgOpacity by AppState.bgOpacity.collectAsState()
    val showLabels by AppState.showLabels.collectAsState()
    val autoOff by AppState.autoOffMinutes.collectAsState()
    val vantaOnLaunch by AppState.vantaOnLaunch.collectAsState()
    val rememberTab by AppState.rememberTab.collectAsState()
    var confirmReset by remember { mutableStateOf(false) }
    val autoUpdate by AppState.autoUpdate.collectAsState()
    val compactMode by AppState.compactMode.collectAsState()
    val bgAnimate by AppState.bgAnimate.collectAsState()
    val testHost by AppState.testHost.collectAsState()
    val notifyErrors by AppState.notifyErrors.collectAsState()
    val betaUpdates by AppState.betaUpdates.collectAsState()
    val updateInterval by AppState.updateIntervalHours.collectAsState()
    val updateStatus by AppState.updateStatus.collectAsState()
    val update by AppState.updateInfo.collectAsState()
    val found by AppState.foundEaster.collectAsState()
    var versionTaps by remember { mutableStateOf(0) }
    val haptics by AppState.haptics.collectAsState()
    val dns by AppState.dns.collectAsState()
    val args by AppState.extraArgs.collectAsState()
    val dc by AppState.dcIp.collectAsState()
    val autostart by AppState.autostart.collectAsState()
    val autoReconnect by AppState.autoReconnect.collectAsState()
    val confirmStop by AppState.confirmStop.collectAsState()
    val probeAfter by AppState.probeAfterStart.collectAsState()
    val excluded by AppState.bypassApps.collectAsState()
    val history = remember { History.recent() }
    var showLogs by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showHealth by rememberSaveable { mutableStateOf(false) }
    var showDebug by rememberSaveable { mutableStateOf(false) }
    if (showDebug) DebugDialog { showDebug = false }
    if (showHealth) HealthCheckDialog { showHealth = false }
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    // isIgnoringBatteryOptimizations есть с Android 6 (API 23): на старых версиях проверку не делаем
    val batteryOk = if (android.os.Build.VERSION.SDK_INT >= 23) powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true else true

    Backdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(tr("Настройки", "Settings"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            ChannelCard(onOpen = { openUrl(context, Links.CHANNEL) })
            Spacer(Modifier.height(12.dp))
            WindowsBanner()

            SectionTitle(tr("Персонализация", "Personalization"))
            SurfaceCard {
                LanguageRow()
                if (!BuildConfig.LITE) CustomizeEntry()
            }

            SectionTitle("Aether")
            SurfaceCard {
                Text(tr("Быстрый выбор DNS", "Quick DNS choice"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                ChoiceRow(
                    listOf("1.1.1.1" to "Cloudflare", "8.8.8.8" to "Google", "9.9.9.9" to "Quad9", "94.140.14.14" to "AdGuard"),
                    dns
                ) { AppState.setDns(it) }
                ValidatedField(
                    label = trNow("DNS-сервер (IPv4)", "DNS server (IPv4)"),
                    value = dns,
                    hint = trNow("Например 1.1.1.1 или 8.8.8.8", "For example 1.1.1.1 or 8.8.8.8"),
                    isValid = { Validate.isIpv4(it) },
                    onValid = { AppState.setDns(it) }
                )
                ValidatedField(
                    label = trNow("Свои параметры ByeDPI (поверх конфигурации)", "Custom ByeDPI parameters (on top of the configuration)"),
                    value = args,
                    hint = trNow("Пусто — используется выбранная конфигурация", "Empty — the selected configuration is used"),
                    isValid = { ByeArgs.parse(it) != null },
                    onValid = { AppState.setExtraArgs(it) }
                )
                Text(tr("Автоотключение", "Auto-off"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                ChoiceRow(listOf(0 to trNow("Выкл", "Off"), 30 to trNow("30 мин", "30 min"), 60 to trNow("1 ч", "1 h"), 120 to trNow("2 ч", "2 h")), autoOff) { AppState.setAutoOffMinutes(it) }
                ValidatedField(
                    label = trNow("Адрес для проверки соединения", "Address for connection check"),
                    value = testHost,
                    hint = trNow("Сайт, который открывается через обход. Например www.google.com", "A site that opens through bypass. For example www.google.com"),
                    isValid = { Regex("^[A-Za-z0-9.-]{3,253}$").matches(it) },
                    onValid = { AppState.setTestHost(it) }
                )
                ToggleRow(trNow("Уведомлять об ошибках", "Notify about errors"), trNow("Показывать уведомление, если Aether не запустился", "Show a notification if Aether failed to start"), notifyErrors) { AppState.setNotifyErrors(it) }
                ToggleRow(trNow("Не гасить экран", "Keep screen on"), trNow("Экран не гаснет, пока работает Aether", "The screen does not turn off while Aether runs"), AppState.keepScreenOn.collectAsState().value) { AppState.setKeepScreenOn(it) }
                ToggleRow(trNow("Подтверждать выключение", "Confirm turn off"), trNow("Спрашивать перед остановкой Aether", "Ask before stopping Aether"), confirmStop) { AppState.setConfirmStop(it) }
                ToggleRow(trNow("Проверка через 5 секунд", "Check after 5 seconds"), trNow("Замер задержки сразу после включения", "Measure latency right after turning on"), probeAfter) { AppState.setProbeAfterStart(it) }
                ToggleRow(trNow("Включать Aether и Vanta при запуске телефона", "Turn on Aether and Vanta when the phone starts"), trNow("Aether и Vanta при включении телефона", "Aether and Vanta on phone start"), autostart) { AppState.setAutostart(it) }
                ToggleRow(trNow("Переподключение", "Reconnect"), trNow("До 3 попыток, если туннель оборвался", "Up to 3 attempts if the tunnel dropped"), autoReconnect) { AppState.setAutoReconnect(it) }
                OutlinedButton(shape = liteButtonShape(), onClick = onOpenApps, modifier = Modifier.fillMaxWidth()) {
                    Text(trNow("Исключить приложения (${excluded.size})", "Exclude apps (${excluded.size})"))
                }
            }

            SectionTitle("Vanta")

            SurfaceCard {
                ToggleRow(trNow("Запускать Vanta с приложением", "Start Vanta with the app"), trNow("Прокси включается сам при открытии LocalBypass", "The proxy turns on by itself when LocalBypass opens"), vantaOnLaunch) { AppState.setVantaOnLaunch(it) }
            }

            SectionTitle(tr("Фон и батарея", "Background and battery"))
            SurfaceCard {
                Text(
                    if (batteryOk) trNow("Оптимизация батареи отключена. Сервисы работают стабильнее.", "Battery optimization is off. Services run more reliably.")
                    else trNow("Android может усыплять приложение в фоне. Отключите оптимизацию батареи.", "Android may put the app to sleep in the background. Turn off battery optimization."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(shape = liteButtonShape(), onClick = onOpenBattery, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Открыть настройки батареи", "Open battery settings"))
                }
            }

            SectionTitle(tr("Журнал и история", "Log and history"))
            SurfaceCard {
                OutlinedButton(shape = liteButtonShape(), onClick = { AppState.statsOpened(); onOpenStats() }, modifier = Modifier.fillMaxWidth()) { Text(text = tr("Статистика использования", "Usage statistics"), maxLines = 1, softWrap = false) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = liteButtonShape(), onClick = { showLogs = true }, modifier = Modifier.fillMaxWidth()) { Text(text = tr("Журнал", "Log"), maxLines = 1, softWrap = false) }
                    OutlinedButton(shape = liteButtonShape(), onClick = { showDiagnostics = true }, modifier = Modifier.fillMaxWidth()) { Text(text = tr("Диагностика", "Diagnostics"), maxLines = 1, softWrap = false) }
                }
                OutlinedButton(shape = liteButtonShape(), onClick = { showHealth = true }, modifier = Modifier.fillMaxWidth()) { Text(text = tr("Проверка работы", "Health check"), maxLines = 1, softWrap = false) }
                Text(tr("Последние сеансы Aether", "Recent Aether sessions"), style = MaterialTheme.typography.titleSmall)
                if (history.isEmpty()) {
                    Text(tr("Пока нет записей", "No entries yet"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val fmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
                    history.forEach { s ->
                        Text(
                            "${fmt.format(Date(s.start))} · ${s.durationSec / 60} мин ${s.durationSec % 60} с · " +
                                "↓ ${formatBytes(s.rx)} ↑ ${formatBytes(s.tx)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        AppLog.clear()
                        notify(trNow("Журнал очищен", "Log cleared"))
                    }) { Text(text = tr("Очистить журнал", "Clear log"), maxLines = 1, softWrap = false) }
                    TextButton(onClick = {
                        History.clear()
                        notify(trNow("История очищена", "History cleared"))
                    }) { Text(text = tr("Очистить историю", "Clear history"), maxLines = 1, softWrap = false) }
                }
            }

            SectionTitle(tr("Установка на другое устройство", "Install on another device"))
            SurfaceCard { ShareToDeviceCard() }
            SectionTitle(tr("Резервная копия", "Backup"))
            BackupRows()
            SurfaceCard {
                Text(
                    tr("Резервная копия в одном файле: настройки, конфигурации, обои и фото. Секрет прокси Vanta не входит.", "One backup file: settings, configurations, wallpaper and photos. The Vanta proxy secret is not included."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(shape = liteButtonShape(), 
                    onClick = { confirmReset = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Сбросить настройки", "Reset settings")) }
                if (confirmReset) {
                    AlertDialog(
                        onDismissRequest = { confirmReset = false },
                        title = { Text(tr("Сбросить настройки?", "Reset settings?")) },
                        text = { Text(tr("Все настройки вернутся к значениям по умолчанию. Действие нельзя отменить.", "All settings will return to defaults. This action cannot be undone.")) },
                        confirmButton = {
                            TextButton(onClick = {
                                AppState.resetSettings()
                                notify(trNow("Настройки сброшены к значениям по умолчанию", "Settings reset to defaults"))
                                confirmReset = false
                            }) { Text(text = tr("Сбросить", "Reset"), maxLines = 1, softWrap = false) }
                        },
                        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(text = tr("Отмена", "Cancel"), maxLines = 1, softWrap = false) } },
                    )
                }
                OutlinedButton(shape = liteButtonShape(), 
                    onClick = {
                        java.io.File(context.cacheDir, "updates").deleteRecursively()
                        notify(trNow("Кэш обновлений очищен", "Update cache cleared"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Очистить кэш обновлений", "Clear update cache")) }
            }

            if (BuildConfig.FDROID) {
                FdroidNotice()
            } else {
            SectionTitle(tr("Обновления", "Updates"))
            SurfaceCard {
                Text(
                    trNow("Установлена версия ${Diagnostics.APP_VERSION}", "Installed version ${Diagnostics.APP_VERSION}"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ToggleRow(
                    trNow("Автообновление", "Auto update"),
                    trNow("Проверяет релизы на GitLab, скачивает их и предлагает установить", "Checks releases on GitLab, downloads them and offers to install"),
                    autoUpdate
                ) { AppState.setAutoUpdate(it) }
                ToggleRow(
                    trNow("Бета-версии", "Beta versions"),
                    trNow("Показывать бета-версии. Они не ставятся сами, только по кнопке", "Show beta versions. They are not installed automatically, only by button"),
                    betaUpdates
                ) { AppState.setBetaUpdates(it) }
                Text(tr("Проверять обновления", "Check for updates"), style = MaterialTheme.typography.titleSmall)
                ChoiceRow(listOf("6" to trNow("6 ч", "6 h"), "12" to trNow("12 ч", "12 h"), "24" to trNow("24 ч", "24 h"), "168" to trNow(trNow("неделя", "week"), "week")), updateInterval.toString()) { AppState.setUpdateIntervalHours(it.toInt()) }
                Button(shape = liteButtonShape(), 
                    onClick = {
                        AppState.updateDialogOpen.value = true
                        Updater.check(context, beta = betaUpdates, manual = true) { AppState.updateStatus.value = it }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Проверить сейчас", "Check now")) }
                if (updateStatus.isNotBlank()) {
                    Text(updateStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val pending = update
                if (pending != null && pending.localPath == null) {
                    OutlinedButton(shape = liteButtonShape(), 
                        onClick = {
                            Updater.downloadAndInstall(context, pending) { AppState.updateStatus.value = it }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(trNow("Скачать и установить ${pending.version}", "Download and install ${pending.version}")) }
                }
            }

            OutlinedButton(shape = liteButtonShape(), onClick = { showDebug = true }, modifier = Modifier.fillMaxWidth()) { Text(text = tr("Отладка", "Debug"), maxLines = 1, softWrap = false) }
            }
            SectionTitle(tr("О приложении", "About"))
            SurfaceCard {
                Button(shape = liteButtonShape(), onClick = onReplayOnboarding, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Пройти первоначальную настройку снова", "Run the introduction again"))
                }
                OutlinedButton(shape = liteButtonShape(), onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Лицензии и исходный код", "Licenses and source code"))
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "LocalBypass ${Diagnostics.APP_VERSION}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        versionTaps++
                        if (versionTaps == 7) AppState.markEaster("tap", trNow("Палитра «Полночь» открыта в настройках", "Midnight palette unlocked in settings"))
                    }
            )
            Spacer(Modifier.height(96.dp))
        }
    }

    if (showLogs) {
        LogsDialog(
            onDismiss = { showLogs = false },
            onShare = { shareText(context, AppLog.readLines(2000).joinToString("\n"), trNow("Журнал LocalBypass", "LocalBypass log")) }
        )
    }
    if (showDiagnostics) {
        val report = remember { Diagnostics.build() }
        AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            title = { Text(tr("Диагностика", "Diagnostics")) },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(report.lines()) { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copyToClipboard(context, report)
                    notify(trNow("Диагностика скопирована", "Diagnostics copied"))
                    showDiagnostics = false
                }) { Text(text = tr("Копировать", "Copy"), maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { shareText(context, report, trNow("Диагностика LocalBypass", "LocalBypass diagnostics")) }) { Text(text = tr("Поделиться", "Share"), maxLines = 1, softWrap = false) }
            }
        )
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f КБ".format(bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> "%.1f МБ".format(bytes / 1024.0 / 1024.0)
    else -> "%.2f ГБ".format(bytes / 1024.0 / 1024.0 / 1024.0)
}

/** Поле с проверкой: сохраняется только корректное значение, ошибка показывается сразу. */
@Composable
fun ValidatedField(
    label: String,
    value: String,
    hint: String,
    isValid: (String) -> Boolean,
    onValid: (String) -> Unit
) {
    var text by remember(value) { mutableStateOf(value) }
    val ok = isValid(text)
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            if (isValid(it)) onValid(it)
        },
        label = { Text(label) },
        supportingText = { Text(if (ok) hint else trNow("Некорректное значение", "Invalid value")) },
        isError = !ok,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun LogsDialog(onDismiss: () -> Unit, onShare: () -> Unit) {
    val all = remember { AppLog.readLines() }
    var onlyErrors by remember { mutableStateOf(false) }
    val lines = if (onlyErrors) all.filter { " E/" in it } else all
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Журнал", "Log")) },
        text = {
            Column {
                FilterChip(shape = liteFilterChipShape(), 
                    selected = onlyErrors,
                    onClick = { onlyErrors = !onlyErrors },
                    label = { Text(tr("Только ошибки", "Errors only")) }
                )
                Spacer(Modifier.height(8.dp))
                if (lines.isEmpty()) {
                    Text(tr("Ничего не найдено", "Nothing found"))
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp)) {
                        items(lines) { line ->
                            Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onShare) { Text(text = tr("Поделиться", "Share"), maxLines = 1, softWrap = false) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) } }
    )
}
