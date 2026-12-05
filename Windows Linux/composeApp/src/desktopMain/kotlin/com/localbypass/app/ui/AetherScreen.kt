package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteFilterChipShape
import com.localbypass.app.ui.lite.liteAssistChipShape
import androidx.compose.foundation.background
import com.localbypass.app.ui.lite.LiteButton
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.localbypass.app.net.Probe
import com.localbypass.app.core.Services
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.ui.theme.LocalCompact
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.util.ByeArgs
import com.localbypass.app.util.copyToClipboard
import com.localbypass.app.vpn.AetherPresets
import com.localbypass.app.vpn.AutopickService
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AetherScreen(
    status: Status,
    error: String?,
    since: Long,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
    interactive: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val byeState by Services.byeDpi.state.collectAsState()
    val preset by AppState.aetherPreset.collectAsState()
    val customs by AppState.customConfigs.collectAsState()
    val favorites by AppState.favorites.collectAsState()
    val quality by AppState.lastProbeMs.collectAsState()
    val confirmStop by AppState.confirmStop.collectAsState()
    val probeAfter by AppState.probeAfterStart.collectAsState()
    val showUptime by AppState.showUptime.collectAsState()
    val showTraffic by AppState.showTraffic.collectAsState()
    val autoOffAt by AppState.autoOffAt.collectAsState()
    val autopickRunning by AppState.autopickRunning.collectAsState()
    val autopickProgress by AppState.autopickProgress.collectAsState()
    val autopickPercent by AppState.autopickPercent.collectAsState()
    val autopickGroupsValue = autopickGroups()
    var pendingAutopick by remember { mutableStateOf(false) }
    val active = status == Status.ON

    // Автоподбор не может идти при включённом Aether: сначала дожидаемся полной остановки.
    LaunchedEffect(status, pendingAutopick) {
        if (pendingAutopick && (status == Status.OFF || status == Status.ERROR)) {
            pendingAutopick = false
            AutopickService.start(
                context,
                autopickGroupsValue,
                AppState.autopickThreshold.value,
                fullScan = false
            )
        }
    }
    val current = AetherPresets.resolve(preset, customs)
    val compact = LocalCompact.current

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

    val configuration = LocalConfiguration.current
    // Решаем по реальному окну, а не по ширине колонки: на планшете контент ограничен 640 dp.
    val wideScreen = configuration.screenWidthDp > configuration.screenHeightDp &&
        configuration.screenWidthDp >= 600

    val header: @Composable () -> Unit = {
        ScreenHeader(
            title = "Aether",
            subtitle = trNow("Конфигурация: ${AppState.activeConfig().title}", "Configuration: ${AppState.activeConfig().title}"),
            onTitleTap = { if (interactive) AppState.headerTapped("aether") },
        )
    }

    // Левая половина в горизонтали (и центр в портрете): статус, большая кнопка и статистика.
    val powerPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Column(
            modifier = paneModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            StatusText(
                status = status,
                onText = trNow("Защищённое соединение активно", "Protected connection is active"),
                offText = trNow("Нажмите, чтобы включить", "Tap to turn on")
            )
            // На телефоне трафик перехватывает VPN, на компьютере — локальный прокси:
            // показываем адрес, чтобы его можно было указать в браузере или клиенте.
            val proxyPort = byeState.port
            if (interactive && proxyPort != null && (status == Status.ON || status == Status.STARTING)) {
                Spacer(Modifier.height(6.dp))
                Text(
                    trNow("Прокси 127.0.0.1:$proxyPort — нажмите, чтобы скопировать", "Proxy 127.0.0.1:$proxyPort — tap to copy"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clickable { copyToClipboard(context, "127.0.0.1:$proxyPort") }
                )
            }
            Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
            // В горизонтали круг крупнее: на макете он главный акцент левой половины.
            val powerSize = when {
                wideScreen -> if (compact) 268.dp else 320.dp
                compact -> 172.dp
                else -> 218.dp
            }
            Box(contentAlignment = Alignment.Center) {
                // Мягкое свечение под кнопкой: включается вместе с соединением
                Box(
                    Modifier
                        .size(powerSize + if (compact) 40.dp else 50.dp)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (active) 0.24f else 0.10f),
                                    Color.Transparent,
                                )
                            ),
                            CircleShape,
                        )
                )
                PowerButton(
                    status = status,
                    accent = MaterialTheme.colorScheme.primary,
                    size = powerSize,
                    onLongPress = if (interactive) {
                        {
                            if (status == Status.OFF) AppState.markEaster(
                                "hold",
                                trNow("Печенька говорит: держись!", "The cookie says: hang in there!")
                            )
                        }
                    } else null,
                    onClick = {
                        if (interactive) {
                            AppState.powerTapped()
                            if (active && confirmStop) showConfirm = true else onToggle()
                        }
                    }
                )
            }
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (active && since > 0 && showUptime) UptimeText(since)
                if (active && showTraffic) TrafficMeter()
            }
            if (autoOffAt > 0) {
                Spacer(Modifier.height(4.dp))
                CountdownText(autoOffAt)
            }
            if (error != null && status == Status.ERROR) {
                Spacer(Modifier.height(10.dp))
                ErrorCard(error)
            }
        }
    }

    // Правая половина в горизонтали (и нижний блок в портрете): конфигурация, кнопки, проверка.
    val actionsPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Column(paneModifier) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = interactive) { showConfigs = true },
                shape = RoundedCornerShape(if (BuildConfig.LITE) 0.dp else 18.dp),
                // Непрозрачный фон: иначе сквозь карточку видны фигуры и она кажется «пятнистой».
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (BuildConfig.LITE) 2.dp else 0.dp
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("Конфигурация", "Configuration"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            current.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { if (interactive) showDetails = true }) {
                        Icon(Icons.Rounded.Info, contentDescription = trNow("Подробности", "Details"))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            // Чипы переносятся на новую строку: в горизонтали они не обрезаются о край панели.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val autopickInteraction = rememberPressSource()
                AssistChip(
                    onClick = {
                        if (interactive) when {
                            autopickRunning -> AutopickService.stop(context)
                            status == Status.ON || status == Status.STARTING || status == Status.STOPPING -> {
                                pendingAutopick = true
                                AppState.postMessage(
                                    trNow(
                                        "Выключаю Aether и запускаю подбор",
                                        "Turning off Aether and starting picking"
                                    )
                                )
                                onToggle()
                            }
                            else -> AutopickService.start(
                                context,
                                autopickGroupsValue,
                                AppState.autopickThreshold.value,
                                fullScan = false
                            )
                        }
                    },
                    label = {
                        Text(
                            if (autopickRunning) trNow("Остановить подбор", "Stop picking") else trNow("Подобрать", "Pick"),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (autopickRunning) Icons.Rounded.Stop else Icons.Rounded.AutoAwesome,
                            contentDescription = null
                        )
                    },
                    shape = liteAssistChipShape(),
                    modifier = Modifier.pressScale(autopickInteraction)
                )
                AssistChip(
                    shape = liteAssistChipShape(),
                    onClick = {
                        if (interactive) {
                            val next = AetherPresets.nextBuiltinId(current.id)
                            AppState.setPreset(next)
                            if (status == Status.ON || status == Status.STARTING) {
                                AppState.pendingRestart = true
                                onToggle()
                            }
                        }
                    },
                    label = { Text(tr("Следующая", "Next"), maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) }
                )
            }

            if (autopickRunning) {
                Spacer(Modifier.height(4.dp))
                Text(
                    autopickProgress.ifBlank { trNow("Подбираю конфигурацию…", "Picking a configuration…") },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(9.dp),
                    shape = RoundedCornerShape(5.dp),
                    color = qualityColor(quality)
                ) {}
                Spacer(Modifier.width(8.dp))
                Text(
                    qualityText(quality),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val probeInteraction = rememberPressSource()
                OutlinedButton(
                    enabled = active && !testing,
                    onClick = { if (interactive) runProbe() },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.pressScale(probeInteraction, disabled = !active || testing)
                ) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            testing -> trNow("Проверяю…", "Checking…")
                            compact || wideScreen -> trNow("Проверить", "Check")
                            else -> trNow("Проверить соединение", "Check connection")
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            testText?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    Backdrop(showElements = interactive) {
        Box(Modifier.fillMaxSize()) {
            // Горизонталь: большой круг слева, карточки справа — как в макете.
            if (wideScreen) {
                Row(
                    Modifier.fillMaxSize().padding(
                        start = if (compact) 16.dp else 22.dp,
                        end = if (compact) 16.dp else 22.dp,
                        top = if (compact) 8.dp else 12.dp,
                        bottom = if (compact) 8.dp else 12.dp
                    )
                ) {
                    powerPane(Modifier.weight(0.95f).fillMaxHeight())
                    Spacer(Modifier.width(if (compact) 12.dp else 28.dp))
                    Column(
                        Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        header()
                        Spacer(Modifier.height(10.dp))
                        actionsPane(Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (compact) 16.dp else 22.dp, vertical = if (compact) 8.dp else 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    header()
                    powerPane(Modifier.weight(1f).fillMaxWidth())
                    actionsPane(Modifier.fillMaxWidth())
                }
            }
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

private data class ConfigRow(
    val id: String,
    val name: String,
    val description: String,
    val args: String,
    val tags: Set<String>,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    // Каталог собирается один раз на язык и набор своих конфигураций: 224 строки с разбором
    // тегов при каждой перерисовке заметно тормозили список.
    val language by AppState.language.collectAsState()
    val rows = remember(language, customs) {
        val builtins = AetherPresets.builtin
        builtins.map {
            ConfigRow(it.id, it.name, it.description, it.args, AetherPresets.tagsOf(it.args))
        } + customs.map {
            ConfigRow(
                AetherPresets.CUSTOM_PREFIX + it.name,
                it.name,
                trNow("Своя конфигурация", "Custom configuration"),
                it.args,
                AetherPresets.tagsOf(it.args),
            )
        }
    }

    val filtered = remember(rows, query, selectedTags, onlyFavorites, favorites) {
        rows.asSequence()
            .filter { row ->
                val matches = query.isBlank() ||
                    row.name.contains(query, ignoreCase = true) ||
                    row.description.contains(query, ignoreCase = true) ||
                    row.args.contains(query, ignoreCase = true)
                matches &&
                    (!onlyFavorites || row.id in favorites) &&
                    selectedTags.all { it in row.tags }
            }
            .sortedByDescending { it.id in favorites }
            .toList()
    }

    // skipPartiallyExpanded: иначе лист открывается на половину экрана, и список конфигураций
    // вместе с кнопкой сохранения оказывается за нижним краем.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // Высота ограничена экраном, список забирает остаток: иначе на низких экранах
        // (планшет/телефон в горизонтали) кнопка «Сохранить» уезжала за нижний край.
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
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
                FilterChip(
                    shape = liteFilterChipShape(),
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    label = { Text(tr("Избранные", "Favorites")) }
                )
            }
            Spacer(Modifier.height(6.dp))
            // Теги переносятся: на узком экране второй ряд чипов обрезался о край.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AetherPresets.allTags.forEach { tag ->
                    FilterChip(
                        shape = liteFilterChipShape(),
                        selected = tag in selectedTags,
                        onClick = { selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag },
                        label = { Text(tag) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                items(filtered, key = { it.id }) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(row.id) }
                            .then(
                                if (BuildConfig.LITE && row.id == selectedId) Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                                else Modifier
                            )
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = row.id == selectedId, onClick = null)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                row.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                row.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { AppState.toggleFavorite(row.id) }) {
                            Icon(
                                if (row.id in favorites) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = trNow("Избранное", "Favorites")
                            )
                        }
                        if (!row.id.startsWith(AetherPresets.CUSTOM_PREFIX)) {
                            IconButton(onClick = {
                                AppState.saveCustom(trNow("${row.name} (копия)", "${row.name} (copy)"), row.args)
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = trNow("Копировать как свою", "Copy as my own"))
                            }
                        }
                        if (row.id.startsWith(AetherPresets.CUSTOM_PREFIX)) {
                            IconButton(onClick = { AppState.deleteCustom(row.id.removePrefix(AetherPresets.CUSTOM_PREFIX)) }) {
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
