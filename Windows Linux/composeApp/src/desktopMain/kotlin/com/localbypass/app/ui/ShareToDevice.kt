package com.localbypass.app.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.util.LocalShare
import com.localbypass.app.util.ZipStore
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Кнопки в настройках: перенос настроек на другой компьютер и приём с другого компьютера. */
@Composable
fun ShareToDeviceCard() {
    var sending by remember { mutableStateOf(false) }
    var receiving by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { sending = true }, modifier = Modifier.fillMaxWidth(), shape = liteButtonShape()) {
        Text(trNow("Отправить настройки на другой компьютер", "Send settings to another computer"), maxLines = 1, softWrap = false)
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = { receiving = true }, modifier = Modifier.fillMaxWidth(), shape = liteButtonShape()) {
        Text(trNow("Принять настройки с другого компьютера", "Receive settings from another computer"), maxLines = 1, softWrap = false)
    }
    if (sending) ShareFlowDialog { sending = false }
    if (receiving) ReceiveDialog(onDismiss = { receiving = false })
}

private enum class ShareStep { INTRO, SERVING, ERROR }

/** Сценарий отправки: готовая копия настроек раздаётся по локальной сети. */
@Composable
private fun ShareFlowDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(ShareStep.INTRO) }
    var base by remember { mutableStateOf("") }
    var backupQr by remember { mutableStateOf<Bitmap?>(null) }
    val downloads by LocalShare.downloads.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            LocalShare.stop()
            LocalShare.backup = null
        }
    }

    val close: () -> Unit = {
        LocalShare.stop()
        LocalShare.backup = null
        onDismiss()
    }

    Dialog(onDismissRequest = close) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (step) {
                    ShareStep.INTRO -> {
                        Heading(trNow("Перенесём настройки на другой компьютер", "Let's move the settings to another computer"))
                        Body(trNow(
                            "Появится QR-код и адрес копии. Оба компьютера должны быть в одной сети.",
                            "A QR code and an address will appear. Both computers must be on the same network."
                        ))
                        Button(onClick = {
                            val text = AppState.exportText(context.filesDir)
                            val dir = File(context.cacheDir, "backup").apply { mkdirs() }
                            val file = File(dir, "localbypass-backup.zip")
                            file.writeBytes(ZipStore.build("backup.json", text.toByteArray(Charsets.UTF_8)))
                            LocalShare.backup = file.absolutePath
                            val b = LocalShare.start(null)
                            if (b == null) {
                                step = ShareStep.ERROR
                            } else {
                                base = b
                                backupQr = LocalShare.qrBitmap("$b/backup.zip", 480)
                                step = ShareStep.SERVING
                            }
                        }, shape = liteButtonShape()) {
                            Text(trNow("Показать QR-код", "Show QR code"))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = close, shape = liteButtonShape()) { Text(trNow("Отмена", "Cancel")) }
                    }
                    ShareStep.SERVING -> {
                        Heading(trNow("Копия готова", "The backup is ready"))
                        Body(trNow(
                            "На другом компьютере откройте «Настройки» → «Принять настройки с другого компьютера» и введите адрес ниже.",
                            "On the other computer open Settings → “Receive settings from another computer” and enter the address below."
                        ))
                        backupQr?.let { QrImage(it) }
                        Body("$base/backup.zip")
                        if (downloads > 0) {
                            PulseIcon(Icons.Rounded.Check)
                            Body(trNow("Копия скачана. Настройки применятся на другом компьютере.", "The backup has been downloaded. The settings will be applied on the other computer."))
                        } else {
                            PulseIcon(Icons.Rounded.Download)
                            Body(trNow("Ждём начала скачивания…", "Waiting for the download to start…"))
                        }
                        OutlinedButton(onClick = close, shape = liteButtonShape()) { Text(trNow("Готово", "Done")) }
                    }
                    ShareStep.ERROR -> {
                        Heading(trNow("Не удалось начать раздачу", "Could not start sharing"))
                        Body(trNow(
                            "Проверьте подключение к сети и повторите попытку. Порт 8765 должен быть свободен.",
                            "Check the network connection and try again. Port 8765 must be free."
                        ))
                        Button(onClick = close, shape = liteButtonShape()) { Text(trNow("Закрыть", "Close")) }
                    }
                }
            }
        }
    }
}

/** Приём настроек: адрес (вручную или по QR) → скачивание копии → перенос. */
@Composable
private fun ReceiveDialog(onDismiss: () -> Unit, autoScan: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }

    fun receive(addr: String) {
        busy = true
        message = null
        scope.launch {
            val count = withContext(Dispatchers.IO) {
                try {
                    AppState.importText(fetchBackupText(addr.trim()), context.filesDir)
                } catch (_: Exception) {
                    -1
                }
            }
            busy = false
            message = if (count < 0) {
                trNow("Не удалось получить настройки. Проверьте адрес и сеть.", "Could not get the settings. Check the address and network.")
            } else {
                trNow("Настройки перенесены: $count", "Settings transferred: $count")
            }
        }
    }

    Dialog(onDismissRequest = { if (!busy && !scanning) onDismiss() }) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (scanning) {
                    Heading(trNow("Выберите картинку с QR-кодом", "Choose an image with the QR code"))
                    QrScannerView(onResult = { text ->
                        scanning = false
                        address = text
                        receive(text)
                    })
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { scanning = false }, shape = liteButtonShape()) {
                        Text(trNow("Отмена", "Cancel"))
                    }
                } else {
                    Heading(trNow("Принять настройки", "Receive settings"))
                    Body(trNow(
                        "Отсканируйте QR-код с другого компьютера или введите адрес вручную, например http://192.168.1.20:8765/backup.zip",
                        "Scan the QR code from the other computer or enter the address manually, for example http://192.168.1.20:8765/backup.zip"
                    ))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("http://") }
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { receive(address) },
                            enabled = address.isNotBlank() && !busy,
                            shape = liteButtonShape()
                        ) { Text(trNow("Принять", "Receive")) }
                        OutlinedButton(onClick = { scanning = true }, enabled = !busy, shape = liteButtonShape()) {
                            Text(trNow("Сканировать QR", "Scan QR"))
                        }
                    }
                    message?.let {
                        Spacer(Modifier.height(10.dp))
                        Body(it)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onDismiss, enabled = !busy, shape = liteButtonShape()) {
                        Text(trNow("Не нужно", "Not now"))
                    }
                }
            }
        }
    }
}

/** Вопрос на первом запуске после переноса с другого компьютера. */
@Composable
fun ReceiveOfferIfFresh() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("lb_share", Context.MODE_PRIVATE)
    val fresh = remember { isFreshInstall(context) }
    var show by remember { mutableStateOf(fresh && !prefs.getBoolean("offered", false)) }
    if (show) {
        prefs.edit().putBoolean("offered", true).apply()
        ReceiveOfferDialog { show = false }
    }
}

@Composable
private fun ReceiveOfferDialog(onDone: () -> Unit) {
    var askAddress by remember { mutableStateOf(false) }
    if (askAddress) {
        ReceiveDialog(onDismiss = onDone, autoScan = true)
    } else {
        Dialog(onDismissRequest = onDone) {
            Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Heading(trNow("Принять настройки с другого компьютера?", "Receive settings from another computer?"))
                    Body(trNow(
                        "Если настройки уже были на другом компьютере, их можно перенести сюда: настройки, конфигурации, обои и стикеры.",
                        "If the settings already exist on another computer, they can be transferred here: settings, configurations, wallpaper and stickers."
                    ))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { askAddress = true }, shape = liteButtonShape()) { Text(trNow("Да", "Yes")) }
                        OutlinedButton(onClick = onDone, shape = liteButtonShape()) { Text(trNow("Нет", "No")) }
                    }
                }
            }
        }
    }
}

/** Скачивает копию настроек по адресу и возвращает текст JSON. Вызывать в фоне. */
private fun fetchBackupText(address: String): String {
    val conn = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 20000
    }
    try {
        val bytes = conn.inputStream.use { it.readBytes() }
        return readBackupText(bytes)
    } finally {
        conn.disconnect()
    }
}

/** Установлено ли приложение впервые (не обновление). */
private fun isFreshInstall(context: Context): Boolean = try {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    info.firstInstallTime == info.lastUpdateTime
} catch (_: Exception) {
    false
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Body(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun QrImage(bmp: Bitmap) {
    Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.size(220.dp)
    )
    Spacer(Modifier.height(10.dp))
}

/** Пульсирующая иконка — показывает, что процесс идёт. */
@Composable
private fun PulseIcon(icon: ImageVector) {
    val reduce = effectiveReduceMotion()
    val scale: State<Float>? = if (!reduce) {
        val transition = rememberInfiniteTransition(label = "pulse")
        transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.1f,
            animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
            label = "scale"
        )
    } else {
        null
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(64.dp).graphicsLayer {
            val s = scale?.value ?: 1f
            scaleX = s
            scaleY = s
        }
    )
    Spacer(Modifier.height(10.dp))
}
