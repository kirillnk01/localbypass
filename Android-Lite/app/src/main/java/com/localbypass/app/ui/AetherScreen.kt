package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteFilterChipShape
import com.localbypass.app.ui.lite.liteAssistChipShape
import androidx.compose.foundation.background
import com.localbypass.app.ui.lite.LiteButton
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.net.Probe
import com.localbypass.app.state.AppState
import com.localbypass.app.state.History
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.ui.theme.LocalCompact
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar
import com.localbypass.app.state.Status
import com.localbypass.app.util.ByeArgs
import com.localbypass.app.util.copyToClipboard
import com.localbypass.app.vpn.AetherPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Цвет значка качества по последнему замеру. */
fun qualityColor(ms: Long?): Color = when {
    ms == null -> Color(0xFF9AA3C7)
    ms < 0 -> Color(0xFFFF5252)
    ms < 300 -> Color(0xFF2E7D32)
    ms < 800 -> Color(0xFFF9A825)
    else -> Color(0xFFEF6C00)
}

fun qualityText(ms: Long?): String = when {
    ms == null -> trNow("Качество не проверено", "Quality not checked")
    ms < 0 -> trNow("Последняя проверка не удалась", "Last check failed")
    else -> trNow("Задержка $ms мс", "Latency $ms ms")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AetherScreen(
    status: Status,
    error: String?,
    since: Long,
    excludedCount: Int,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenApps: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preset by AppState.aetherPreset.collectAsState()
    val customs by AppState.customConfigs.collectAsState()
    val favorites by AppState.favorites.collectAsState()
    val quality by AppState.lastProbeMs.collectAsState()
    val confirmStop by AppState.confirmStop.collectAsState()
    val probeAfter by AppState.probeAfterStart.collectAsState()
    val showUptime by AppState.showUptime.collectAsState()
    val showTraffic by AppState.showTraffic.collectAsState()
    val autoOffAt by AppState.autoOffAt.collectAsState()
    val active = status == Status.ON
    val current = AetherPresets.resolve(preset, customs)

    var showConfigs by rememberSaveable { mutableStateOf(false) }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    var showSave by rememberSaveable { mutableStateOf(false) }
    var showConfirm by rememberSaveable { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testText by remember { mutableStateOf<String?>(null) }

    fun runProbe() {
        testing = true
        testText = null
        scope.launch {
            val ms = withContext(Dispatchers.IO) { Probe.viaSocks(AppState.testHost.value, 443) }
            AppState.setLastProbe(ms ?: -1L)
            testText = if (ms == null) trNow("Сайт не открылся через обход. Попробуйте другую конфигурацию.", "The site did not open through bypass. Try another configuration.") else trNow("Сайт открылся за $ms мс", "Site opened in $ms ms")
            testing = false
        }
    }

    // Автопроверка через пять секунд после включения (настройка)
    LaunchedEffect(status, probeAfter) {
        if (status == Status.ON && probeAfter) {
            delay(5_000)
            if (AppState.aether.value == Status.ON) runProbe()
        }
    }

    Backdrop {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (LocalCompact.current) 16.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScreenHeader(
                title = "Aether",
                subtitle = trNow("Конфигурация: ${AppState.activeConfig().title}", "Configuration: ${AppState.activeConfig().title}"),
                onTitleTap = { AppState.headerTapped("aether") },
            )
            Spacer(Modifier.height(6.dp))
            if (active && since > 0) {
                if (showUptime) UptimeText(since)
                if (showTraffic) TrafficMeter()
                if (autoOffAt > 0) CountdownText(autoOffAt)
            }

            TodayCard(status)
            Spacer(Modifier.height(24.dp))

            PowerButton(
                status = status,
                accent = MaterialTheme.colorScheme.primary,
                onLongPress = { if (status == Status.OFF) AppState.markEaster("hold", trNow("Печенька говорит: держись!", "The cookie says: hang in there!")) }
            ) {
                AppState.powerTapped()
                if (active && confirmStop) showConfirm = true else onToggle()
            }
            Spacer(Modifier.height(18.dp))
            StatusText(status, trNow("Защищённое соединение активно", "Protected connection is active"), trNow("Нажмите, чтобы включить", "Tap to turn on"))
            if (error != null && status == Status.ERROR) {
                Spacer(Modifier.height(16.dp))
                ErrorCard(error)
            }

            Spacer(Modifier.height(24.dp))

            // Текущая конфигурация
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { showConfigs = true },
                shape = RoundedCornerShape(if (BuildConfig.LITE) 0.dp else 20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (BuildConfig.LITE) 1f else 0.92f),
                shadowElevation = if (BuildConfig.LITE) 2.dp else 0.dp
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("Конфигурация", "Configuration"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(current.title, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    }
                    IconButton(onClick = { showDetails = true }) {
                        Icon(Icons.Rounded.Info, contentDescription = trNow("Подробности", "Details"))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (BuildConfig.LITE) {
                        LiteButton(text = trNow("Следующая", "Next"), onClick = {
                            val next = AetherPresets.nextBuiltinId(current.id)
                            AppState.setPreset(next)
                            if (status == Status.ON || status == Status.STARTING) {
                                AppState.pendingRestart = true
                                onToggle()
                            }
                        })
                        LiteButton(text = trNow("Исключено: $excludedCount", "Excluded: $excludedCount"), onClick = onOpenApps)
                    } else {
                        AssistChip(shape = liteAssistChipShape(), 
                            onClick = {
                            val next = AetherPresets.nextBuiltinId(current.id)
                            AppState.setPreset(next)
                            if (status == Status.ON || status == Status.STARTING) {
                                AppState.pendingRestart = true
                                onToggle()
                            }
                            },
                            label = { Text(tr("Следующая", "Next")) },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) }
                        )
                        AssistChip(shape = liteAssistChipShape(), 
                            onClick = onOpenApps,
                            label = { Text(trNow("Исключено: $excludedCount", "Excluded: $excludedCount")) },
                            leadingIcon = { Icon(Icons.Rounded.Apps, contentDescription = null) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(10.dp),
                    shape = RoundedCornerShape(5.dp),
                    color = qualityColor(quality)
                ) {}
                Spacer(Modifier.width(8.dp))
                Text(qualityText(quality), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(enabled = active && !testing, onClick = { runProbe() }) {
                Text(if (testing) trNow("Проверяю…", "Checking…") else trNow("Проверить соединение", "Check connection"))
            }
            testText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr("Трафик всех приложений идёт через обход, кроме LocalBypass и исключённых", "All apps go through bypass except LocalBypass and excluded ones"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showConfigs) {
        ConfigSheet(
            selectedId = current.id,
            customs = customs,
            favorites = favorites,
            onSelect = { id ->
                AppState.setPreset(id)
                showConfigs = false
                if (status == Status.ON || status == Status.STARTING) {
                    AppState.pendingRestart = true
                    onToggle()
                }
            },
            onNewFromCurrent = { showSave = true },
            onDismiss = { showConfigs = false }
        )
    }

    if (showDetails) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = { Text(current.title) },
            text = {
                Column {
                    Text(
                        AetherPresets.builtin.firstOrNull { it.id == current.id }?.description
                            ?: trNow("Своя конфигурация", "Custom configuration"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Параметры ByeDPI:", "ByeDPI parameters:"), style = MaterialTheme.typography.labelMedium)
                    Text(current.args, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copyToClipboard(context, current.args)
                    showDetails = false
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Копировать", "Copy"))
                }
            },
            dismissButton = { TextButton(onClick = { showDetails = false }) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) } }
        )
    }

    if (showSave) {
        SaveConfigDialog(
            initialArgs = current.args,
            onDismiss = { showSave = false }
        )
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text(tr("Выключить Aether?", "Turn off Aether?")) },
            text = { Text(tr("Все приложения вернутся к обычному интернету без обхода.", "All apps will return to regular internet without bypass.")) },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    onToggle()
                }) { Text(text = tr("Выключить", "Turn off"), maxLines = 1, softWrap = false) }
            },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text(text = tr("Отмена", "Cancel"), maxLines = 1, softWrap = false) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigSheet(
    selectedId: String,
    customs: List<com.localbypass.app.vpn.UserConfig>,
    favorites: Set<String>,
    onSelect: (String) -> Unit,
    onNewFromCurrent: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf(setOf<String>()) }
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }

    val rows: List<Triple<String, String, String>> =
        AetherPresets.builtin.map { Triple(it.id, it.name, it.description) } +
            customs.map { Triple(AetherPresets.CUSTOM_PREFIX + it.name, it.name, trNow("Своя конфигурация", "Custom configuration")) }

    val filtered = rows
        .filter { (id, name, _) ->
            (query.isBlank() || name.contains(query, ignoreCase = true)) &&
                (!onlyFavorites || id in favorites) &&
                (selectedTags.isEmpty() || selectedTags.all { tag ->
                    val args = if (id.startsWith(AetherPresets.CUSTOM_PREFIX)) {
                        customs.firstOrNull { it.name == name }?.args.orEmpty()
                    } else {
                        AetherPresets.builtin.first { it.id == id }.args
                    }
                    tag in AetherPresets.tagsOf(args)
                })
        }
        .sortedByDescending { it.first in favorites }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(tr("Конфигурации", "Configurations"), style = MaterialTheme.typography.titleLarge)
            AutopickButton(Modifier.padding(vertical = 8.dp))
            Text(
                tr("Выбор применится сразу: если сервис работает, он перезапустится с новой конфигурацией.", "The choice applies immediately: if the service is running, it restarts with the new configuration."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(tr("Поиск", "Search")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(shape = liteFilterChipShape(), 
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    label = { Text(tr("Избранные", "Favorites")) }
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AetherPresets.allTags.take(3).forEach { tag ->
                    FilterChip(shape = liteFilterChipShape(), 
                        selected = tag in selectedTags,
                        onClick = { selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag },
                        label = { Text(tag) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AetherPresets.allTags.drop(3).forEach { tag ->
                    FilterChip(shape = liteFilterChipShape(), 
                        selected = tag in selectedTags,
                        onClick = { selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag },
                        label = { Text(tag) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.fillMaxWidth().height(380.dp)) {
                items(filtered, key = { it.first }) { (id, name, desc) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(id) }
                            .then(
                                if (BuildConfig.LITE && id == selectedId) Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                                else Modifier
                            )
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = id == selectedId, onClick = null)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleSmall)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { AppState.toggleFavorite(id) }) {
                            Icon(
                                if (id in favorites) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = trNow("Избранное", "Favorites")
                            )
                        }
                        if (!id.startsWith(AetherPresets.CUSTOM_PREFIX)) {
                            IconButton(onClick = {
                                val base = AetherPresets.builtin.first { it.id == id }
                                AppState.saveCustom(trNow("${base.name} (копия)", "${base.name} (copy)"), base.args)
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = trNow("Копировать как свою", "Copy as my own"))
                            }
                        }
                        if (id.startsWith(AetherPresets.CUSTOM_PREFIX)) {
                            IconButton(onClick = { AppState.deleteCustom(name) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = trNow("Удалить", "Delete"))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onNewFromCurrent, enabled = customs.size < AetherPresets.MAX_CUSTOM) {
                Text(tr("Сохранить текущие параметры как свою (${customs.size}/${AetherPresets.MAX_CUSTOM})", "Save current parameters as custom (${customs.size}/${AetherPresets.MAX_CUSTOM})"))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SaveConfigDialog(initialArgs: String, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var args by remember { mutableStateOf(initialArgs) }
    var error by remember { mutableStateOf<String?>(null) }
    val argsOk = ByeArgs.parse(args).let { it != null && it.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Своя конфигурация", "Custom config")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(tr("Название", "Name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = args,
                    onValueChange = { args = it; error = null },
                    label = { Text(tr("Параметры ByeDPI", "ByeDPI parameters")) },
                    isError = !argsOk,
                    supportingText = { Text(if (argsOk) trNow("Например: -d1 -s1+s -a1", "For example: -d1 -s1+s -a1") else trNow("Строка некорректна", "Invalid line")) },
                    keyboardOptions = KeyboardOptions(),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val err = AppState.saveCustom(name, args)
                if (err == null) {
                    AppState.setPreset(AetherPresets.CUSTOM_PREFIX + name.trim())
                    onDismiss()
                } else {
                    error = err
                }
            }) { Text(text = tr("Сохранить", "Save"), maxLines = 1, softWrap = false) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = tr("Отмена", "Cancel"), maxLines = 1, softWrap = false) } }
    )
}

/** Сводка за сегодня: сеансы и трафик. Обновляется при смене статуса. */
@Composable
private fun TodayCard(status: Status) {
    val sessions = remember(status) { History.all() }
    val now = Calendar.getInstance()
    val today = sessions.filter { it.kind == "aether" && sameDayAs(it.start, now) }
    val rx = today.sumOf { it.rx }
    val tx = today.sumOf { it.tx }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LocalCorner.current),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (BuildConfig.LITE) 1f else 0.94f),
        shadowElevation = if (BuildConfig.LITE) 2.dp else 0.dp
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val lastEnd = sessions.firstOrNull { it.kind == "aether" }?.end
                Text(
                    if (lastEnd == null) trNow("Сегодня", "Today") else "Сегодня · последний в ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastEnd))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(trNow("${today.size} сеансов", "${today.size} sessions"), style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
            Text(
                "↓ ${formatBytes(rx)}  ↑ ${formatBytes(tx)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun sameDayAs(millis: Long, day: Calendar): Boolean {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.YEAR) == day.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR)
}
