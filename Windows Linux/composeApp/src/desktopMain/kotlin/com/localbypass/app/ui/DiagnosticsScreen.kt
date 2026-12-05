package com.localbypass.app.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localbypass.app.core.Autostart
import com.localbypass.app.core.DopRuntime
import com.localbypass.app.core.Services
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.state.trNow
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.util.Diagnostics
import com.localbypass.app.util.copyToClipboard
import com.localbypass.app.util.shareText
import com.localbypass.app.vpn.ServiceSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

enum class DiagStatus { OK, WARN, FAIL }

/** Один пункт диагностики. action доступен, если проблему можно исправить кнопкой. */
data class DiagItem(
    val title: String,
    val status: DiagStatus,
    val detail: String,
    val actionLabel: String? = null,
    val action: ((Context) -> Unit)? = null,
)

data class DiagnosticsState(
    val items: List<DiagItem> = emptyList(),
    val loading: Boolean = true,
    val report: String = "",
)

private fun networkTcpOk(): Boolean = try {
    Socket().use { it.connect(InetSocketAddress("1.1.1.1", 443), 1800); true }
} catch (_: Exception) {
    false
}

private fun networkDnsOk(): Boolean = try {
    InetAddress.getByName("cloudflare.com") != null
} catch (_: Exception) {
    false
}

private suspend fun buildDiagnostics(context: Context): List<DiagItem> = coroutineScope {
    val tcp = async(Dispatchers.IO) { networkTcpOk() }
    val dns = async(Dispatchers.IO) { networkDnsOk() }

    val engineOk = withContext(Dispatchers.IO) { DopRuntime.byeDpiBinary(Services.settings.dopPath.value) != null }
    val engineItem = DiagItem(
        title = trNow("Движок ByeDPI", "ByeDPI engine"),
        status = if (engineOk) DiagStatus.OK else DiagStatus.FAIL,
        detail = if (engineOk) {
            trNow("ciadpi найден. Aether сможет включиться.", "ciadpi found. Aether can start.")
        } else {
            trNow(
                "ciadpi не найден. Положите ciadpi.exe в папку dop рядом с приложением или укажите путь в настройках.",
                "ciadpi not found. Put ciadpi.exe into the dop folder next to the app or set the path in settings."
            )
        }
    )

    val aetherOn = AppState.aether.value == Status.ON || AppState.aether.value == Status.STARTING
    val probeAlive = withContext(Dispatchers.IO) { ServiceSync.aetherProcessRunning(context) }
    val autopickItem = DiagItem(
        title = trNow("Автоподбор", "Autopick"),
        status = if (aetherOn || probeAlive) DiagStatus.WARN else DiagStatus.OK,
        detail = when {
            aetherOn -> trNow("Aether включён. Для подбора его нужно выключить.", "Aether is on. Turn it off before picking.")
            probeAlive -> trNow("Процесс Aether ещё завершается. Подождите пару секунд.", "The Aether process is still stopping. Wait a few seconds.")
            else -> trNow("Можно запускать подбор: Aether выключен.", "Picking can start: Aether is off.")
        }
    )

    val tcpOk = tcp.await()
    val dnsOk = dns.await()
    val networkItem = DiagItem(
        title = trNow("Сеть", "Network"),
        status = when {
            tcpOk && dnsOk -> DiagStatus.OK
            !tcpOk && !dnsOk -> DiagStatus.FAIL
            else -> DiagStatus.WARN
        },
        detail = when {
            tcpOk && dnsOk -> trNow("TCP 1.1.1.1 и DNS отвечают.", "TCP 1.1.1.1 and DNS respond.")
            !tcpOk && !dnsOk -> trNow("Нет ответа ни по TCP, ни по DNS. Проверьте интернет.", "No response over TCP or DNS. Check your internet.")
            !tcpOk -> trNow("DNS работает, но TCP 1.1.1.1:443 не отвечает. Возможен фильтр сети.", "DNS works, but TCP 1.1.1.1:443 does not respond. The network may be filtered.")
            else -> trNow("TCP работает, а DNS не отвечает. Проверьте DNS-сервер.", "TCP works, but DNS does not respond. Check the DNS server.")
        }
    )

    val tgwsOk = withContext(Dispatchers.IO) { DopRuntime.tgWsProject(Services.settings.dopPath.value) != null }
    val tgwsItem = DiagItem(
        title = trNow("Vanta (TGWSproxy)", "Vanta (TGWSproxy)"),
        status = if (tgwsOk) DiagStatus.OK else DiagStatus.WARN,
        detail = if (tgwsOk) {
            trNow("Проект TGWSproxy на месте. Для запуска нужен Python 3.", "The TGWSproxy project is present. Python 3 is required to run it.")
        } else {
            trNow("Проект TGWSproxy не найден в папке dop.", "The TGWSproxy project was not found in the dop folder.")
        }
    )

    val autostartOn = AppState.autostart.value
    val autostartOk = !autostartOn || Autostart.isEnabled()
    val autostartItem = DiagItem(
        title = trNow("Автозапуск", "Autostart"),
        status = if (autostartOk) DiagStatus.OK else DiagStatus.WARN,
        detail = when {
            !autostartOn -> trNow("Автозапуск выключен: приложение запускается вручную.", "Autostart is off: the app is started manually.")
            autostartOk -> trNow("Точка входа при входе в систему создана.", "The login entry is in place.")
            else -> trNow("Автозапуск включён, но точки входа нет: переключите его в настройках.", "Autostart is on, but the login entry is missing: toggle it in settings.")
        }
    )

    listOf(engineItem, autopickItem, networkItem, tgwsItem, autostartItem)
}

/** Сборка текстового отчёта: пункты диагностики и системная информация. */
fun diagnosticsReport(state: DiagnosticsState): String = buildString {
    val marks = mapOf(DiagStatus.OK to "OK", DiagStatus.WARN to "WARN", DiagStatus.FAIL to "FAIL")
    state.items.forEach { item ->
        appendLine("${marks[item.status] ?: "?"} · ${item.title}: ${item.detail}")
    }
    appendLine()
    appendLine(Diagnostics.build())
}

/** Общее состояние проверок, используется экраном диагностики и знакомством. */
@Composable
fun rememberDiagnosticsState(refreshKey: Int = 0): DiagnosticsState {
    val context = LocalContext.current
    val state by produceState(
        initialValue = DiagnosticsState(),
        key1 = refreshKey
    ) {
        value = DiagnosticsState()
        val items = withContext(Dispatchers.IO) { buildDiagnostics(context) }
        val report = withContext(Dispatchers.IO) { diagnosticsReport(DiagnosticsState(items, false, "")) }
        value = DiagnosticsState(items, false, report)
    }
    return state
}

/** Полный экран диагностики с копированием и отправкой отчёта. */
@Composable
fun DiagnosticsScreen(onBack: () -> Unit, notify: (String) -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var runCount by remember { mutableStateOf(0) }
    val state = rememberDiagnosticsState(runCount)
    val report = state.report

    fun buzz() {
        if (AppState.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Backdrop {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = trNow("Назад", "Back"))
                }
                Text(
                    tr("Диагностика", "Diagnostics"),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { runCount++; buzz() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = trNow("Проверить снова", "Check again"))
                }
            }
            Text(
                trNow(
                    "Короткая проверка того, что нужно для стабильной работы. Зелёное — в порядке, жёлтое — предупреждение, красное — нужно исправить.",
                    "A short check of what is needed for stable work. Green is fine, yellow is a warning, red needs fixing."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.loading) {
                    item { DiagnosticLoadingCard(0) }
                    item { DiagnosticLoadingCard(1) }
                    item { DiagnosticLoadingCard(2) }
                } else {
                    items(state.items.size) { index ->
                        DiagCard(
                            item = state.items[index],
                            index = index,
                            onAction = { item ->
                                buzz()
                                item.action?.invoke(context)
                            }
                        )
                    }
                }
                item { Spacer(Modifier.height(6.dp)) }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        buzz()
                        copyToClipboard(context, report)
                        notify(trNow("Отчёт скопирован", "Report copied"))
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !state.loading,
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(trNow("Копировать", "Copy"), maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        buzz()
                        shareText(context, report, trNow("Диагностика LocalBypass", "LocalBypass diagnostics"))
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !state.loading,
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(trNow("Поделиться", "Share"), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Только список проверок: используется в знакомстве. */
@Composable
fun DiagnosticsList(modifier: Modifier = Modifier, refreshKey: Int = 0, compact: Boolean = false) {
    val context = LocalContext.current
    val state = rememberDiagnosticsState(refreshKey)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
        if (state.loading) {
            DiagnosticLoadingCard(0)
            DiagnosticLoadingCard(1)
            DiagnosticLoadingCard(2)
        } else {
            state.items.forEachIndexed { index, item ->
                if (compact) {
                    DiagCompactRow(item = item, index = index)
                } else {
                    DiagCard(item = item, index = index, onAction = { item.action?.invoke(context) })
                }
            }
        }
    }
}

/** Компактная строка диагностики для знакомства: без карточек и кнопок. */
@Composable
private fun DiagCompactRow(item: DiagItem, index: Int) {
    var shown by remember(item) { mutableStateOf(false) }
    LaunchedEffect(item) {
        delay(index * 60L)
        shown = true
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(260), label = "diagCompact")
    val shift by animateFloatAsState(if (shown) 0f else 10f, tween(260), label = "diagCompactShift")
    val color = when (item.status) {
        DiagStatus.OK -> Color(0xFF2E7D32)
        DiagStatus.WARN -> Color(0xFFF9A825)
        DiagStatus.FAIL -> MaterialTheme.colorScheme.error
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationY = shift
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when (item.status) {
                DiagStatus.OK -> Icons.Rounded.CheckCircle
                DiagStatus.WARN -> Icons.Rounded.Warning
                DiagStatus.FAIL -> Icons.Rounded.Cancel
            },
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (item.status != DiagStatus.OK) {
                Text(
                    item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiagCard(item: DiagItem, index: Int, onAction: (DiagItem) -> Unit) {
    var shown by remember(item) { mutableStateOf(false) }
    LaunchedEffect(item) {
        delay(index * 60L)
        shown = true
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(280), label = "diagAlpha")
    val shift by animateFloatAsState(if (shown) 0f else 14f, tween(280), label = "diagShift")
    val color = when (item.status) {
        DiagStatus.OK -> Color(0xFF2E7D32)
        DiagStatus.WARN -> Color(0xFFF9A825)
        DiagStatus.FAIL -> MaterialTheme.colorScheme.error
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationY = shift
            },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(color.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (item.status) {
                        DiagStatus.OK -> Icons.Rounded.CheckCircle
                        DiagStatus.WARN -> Icons.Rounded.Warning
                        DiagStatus.FAIL -> Icons.Rounded.Cancel
                    },
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val action = item.action
                val label = item.actionLabel
                if (item.status != DiagStatus.OK && action != null && label != null) {
                    TextButton(onClick = { onAction(item) }) {
                        Text(label, maxLines = 1, softWrap = false)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticLoadingCard(index: Int) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        shown = true
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(260), label = "diagLoad")
    Surface(
        modifier = Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SkeletonLine(width = 38.dp, height = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonLine(width = 160.dp, height = 14.dp)
                SkeletonLine(width = 240.dp, height = 12.dp)
            }
        }
    }
}
