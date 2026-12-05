package com.localbypass.app.ui

import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.window.Dialog
import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.ui.lite.LiteButton
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbypass.app.net.Probe
import com.localbypass.app.state.AppState
import com.localbypass.app.ui.theme.LocalCompact
import com.localbypass.app.state.Status
import com.localbypass.app.util.QrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VantaScreen(
    status: Status,
    error: String?,
    since: Long,
    port: Int,
    dcIp: String,
    link: String,
    onPort: (Int) -> Unit,
    onRegenerate: () -> Unit,
    onToggle: () -> Unit,
    onOpenTelegram: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showQr by rememberSaveable { mutableStateOf(false) }
    var testText by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ready = status == Status.ON
    val showUptime by AppState.showUptime.collectAsState()

    val compact = LocalCompact.current
    val configuration = LocalConfiguration.current
    // По реальному окну: на планшете контент ограничен шириной колонки.
    val wideScreen = configuration.screenWidthDp > configuration.screenHeightDp &&
        configuration.screenWidthDp >= 600

    val header: @Composable () -> Unit = {
        ScreenHeader(
            title = "Vanta",
            subtitle = trNow("Прокси для Telegram без VPN · порт ${AppState.vantaPort.value}", "Telegram proxy without VPN · port ${AppState.vantaPort.value}"),
            onTitleTap = { AppState.headerTapped("vanta") },
        )
    }

    // Левая половина в горизонтали: статус, большая кнопка и аптайм — как на ПК.
    val powerPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Column(
            modifier = paneModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            StatusText(status, trNow("Прокси работает", "Proxy is running"), trNow("Нажмите, чтобы запустить", "Tap to start"))
            Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
            PowerButton(
                status = status,
                accent = MaterialTheme.colorScheme.tertiary,
                size = when {
                    wideScreen -> if (compact) 250.dp else 300.dp
                    compact -> 176.dp
                    else -> 208.dp
                },
                onClick = onToggle
            )
            if (ready && since > 0 && showUptime) {
                Spacer(Modifier.height(8.dp))
                UptimeText(since)
            }
            if (error != null && status == Status.ERROR) {
                Spacer(Modifier.height(12.dp))
                ErrorCard(error)
            }
        }
    }

    // Правая половина в горизонтали: заголовок и действия с прокси.
    val actionsPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Column(paneModifier, horizontalAlignment = Alignment.CenterHorizontally) {
            testText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
            }

            if (BuildConfig.LITE) {
                LiteButton(
                    text = tr("Применить в Telegram", "Apply in Telegram"),
                    onClick = onOpenTelegram,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                )
            } else {
                Button(
                    onClick = onOpenTelegram,
                    enabled = ready,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Text(tr("Применить в Telegram", "Apply in Telegram"))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCopyLink, enabled = ready) { Text(text = tr("Скопировать ссылку", "Copy link"), maxLines = 1, softWrap = false) }
                TextButton(onClick = { showQr = true }, enabled = ready) { Text(text = tr("QR-код", "QR code"), maxLines = 1, softWrap = false) }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                trNow("Адрес: 127.0.0.1:$port", "Address: 127.0.0.1:$port"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { showSettings = true }) { Text(text = tr("Настройки Vanta", "Vanta settings"), maxLines = 1, softWrap = false) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (wideScreen) {
                // Горизонталь: прокси-кнопка слева, действия справа — как на экране Aether.
                Row(
                    Modifier.fillMaxSize().padding(
                        start = if (compact) 16.dp else 24.dp,
                        end = if (compact) 16.dp else 24.dp,
                        top = if (compact) 8.dp else 14.dp,
                        bottom = if (compact) 8.dp else 14.dp
                    )
                ) {
                    powerPane(Modifier.weight(1f).fillMaxHeight())
                    Spacer(Modifier.width(if (compact) 16.dp else 32.dp))
                    Column(
                        Modifier
                            .weight(1f)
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
                // На низких экранах (горизонталь телефона, маленькие планшеты) контент прокручивается,
                // иначе свободное место делится пружинами и кнопка остаётся по центру.
                val scrollable = maxHeight < 620.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(
                            horizontal = if (compact) 16.dp else 24.dp,
                            vertical = if (compact) 8.dp else 16.dp,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    header()
                    if (scrollable) {
                        Spacer(Modifier.height(20.dp))
                        powerPane(Modifier.fillMaxWidth())
                        Spacer(Modifier.height(20.dp))
                    } else {
                        powerPane(Modifier.weight(1f).fillMaxWidth())
                    }
                    actionsPane(Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (showQr) {
        val qr = remember(link) { QrCode.bitmap(link) }
        AlertDialog(
            onDismissRequest = { showQr = false },
            confirmButton = { TextButton(onClick = { showQr = false }) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) } },
            title = { Text(tr("Прокси для Telegram", "Telegram proxy")) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = qr.asImageBitmap(),
                        contentDescription = trNow("QR-код прокси", "Proxy QR code"),
                        modifier = Modifier.size(240.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("Отсканируйте код или откройте ссылку на этом телефоне. Прокси работает только здесь.", "Scan the code or open the link on this phone. The proxy works only here."),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
        )
    }

    if (showSettings) {
        VantaSheet(onDismissRequest = { showSettings = false }) {
            var text by remember(port) { mutableStateOf(port.toString()) }
            val valid = text.toIntOrNull()?.let { it in 1024..65535 } == true
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(tr("Настройки Vanta", "Vanta settings"), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    enabled = status == Status.OFF,
                    value = text,
                    onValueChange = { v ->
                        val digits = v.filter(Char::isDigit).take(5)
                        text = digits
                        digits.toIntOrNull()?.takeIf { it in 1024..65535 }?.let(onPort)
                    },
                    label = { Text(tr("Порт (1024–65535)", "Port (1024–65535)")) },
                    singleLine = true,
                    isError = !valid,
                    supportingText = { if (!valid) Text(tr("Введите число от 1024 до 65535", "Enter a number from 1024 to 65535")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    tr("Порт меняется только при выключенном прокси. Иначе ссылка Telegram не совпадёт с работающим прокси.", "The port changes only when the proxy is off. Otherwise the Telegram link will not match the running proxy."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VantaAdvancedSettings(enabled = status == Status.OFF)
                OutlinedButton(shape = liteButtonShape(), 
                    onClick = onRegenerate,
                    enabled = status == Status.OFF,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(tr("Создать новый ключ", "Create new key"))
                }
                Text(
                    tr("Старая ссылка перестанет работать. Доступно, когда прокси выключен.", "The old link will stop working. Available when the proxy is off."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(shape = liteButtonShape(), onClick = { showSettings = false; onOpenSettings() }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Открыть все настройки", "Open all settings"))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Окно настроек Vanta: в lite — обычный диалог (на Android 5–6 нижнее окно не показывалось), иначе нижнее окно. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VantaSheet(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (BuildConfig.LITE) {
        Dialog(onDismissRequest = onDismissRequest) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RectangleShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(16.dp), content = content)
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            content = content
        )
    }
}
