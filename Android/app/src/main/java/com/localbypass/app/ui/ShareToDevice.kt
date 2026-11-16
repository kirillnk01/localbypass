package com.localbypass.app.ui

import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.pm.PackageManager
import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

/** Кнопки в настройках: установка на другое устройство и приём настроек с другого устройства. */
@Composable
fun ShareToDeviceCard() {
    var sending by remember { mutableStateOf(false) }
    var receiving by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { sending = true }, modifier = Modifier.fillMaxWidth(), shape = liteButtonShape()) {
        Text(trNow("Установить на другое устройство", "Install on another device"), maxLines = 1, softWrap = false)
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = { receiving = true }, modifier = Modifier.fillMaxWidth(), shape = liteButtonShape()) {
        Text(trNow("Принять настройки с другого устройства", "Receive settings from another device"), maxLines = 1, softWrap = false)
    }
    if (sending) ShareFlowDialog { sending = false }
    if (receiving) ReceiveDialog(onDismiss = { receiving = false })
}

private enum class ShareStep { INTRO, SERVING, DOWNLOADING, INSTALL, ASK_BACKUP, BACKUP, ERROR }

/** Сценарий отправки: раздача APK → скачивание начато → инструкция → настройки. */
@Composable
private fun ShareFlowDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(ShareStep.INTRO) }
    var base by remember { mutableStateOf("") }
    var apkQr by remember { mutableStateOf<Bitmap?>(null) }
    var backupUrl by remember { mutableStateOf("") }
    var backupQr by remember { mutableStateOf<Bitmap?>(null) }
    val started by LocalShare.downloads.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            LocalShare.stop()
            LocalShare.backup = null
        }
    }
    // Раздача сама понимает, что файл начал скачиваться
    LaunchedEffect(started) {
        if (step == ShareStep.SERVING && started > 0) step = ShareStep.DOWNLOADING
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
                        Heading(trNow("Давайте установим LocalBypass на другое устройство", "Let's install LocalBypass on another device"))
                        Body(trNow(
                            "Сейчас появится QR-код и адрес. Оба телефона должны быть в одной Wi-Fi сети.",
                            "A QR code and an address will appear. Both phones must be on the same Wi-Fi network."
                        ))
                        Button(onClick = {
                            val b = LocalShare.start(context.applicationInfo.sourceDir)
                            if (b == null) {
                                step = ShareStep.ERROR
                            } else {
                                base = b
                                apkQr = LocalShare.qrBitmap("$b/LocalBypass.apk", 480)
                                step = ShareStep.SERVING
                            }
                        }, shape = liteButtonShape()) {
                            Text(trNow("Показать QR-код", "Show QR code"))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = close, shape = liteButtonShape()) { Text(trNow("Отмена", "Cancel")) }
                    }
                    ShareStep.SERVING -> {
                        Heading(trNow("Сканируйте код на другом телефоне", "Scan the code on the other phone"))
                        Body(trNow(
                            "Отсканируйте QR или откройте адрес в браузере второго телефона.",
                            "Scan the QR code or open the address in the other phone's browser."
                        ))
                        apkQr?.let { QrImage(it) }
                        Body("$base/LocalBypass.apk")
                        PulseIcon(Icons.Rounded.Download)
                        Body(trNow("Ждём начала скачивания…", "Waiting for the download to start…"))
                        OutlinedButton(onClick = close, shape = liteButtonShape()) { Text(trNow("Отмена", "Cancel")) }
                    }
                    ShareStep.DOWNLOADING -> {
                        Heading(trNow("Файл скачивается на другое устройство", "The file is downloading to the other device"))
                        PulseIcon(Icons.Rounded.Download)
                        Body(trNow(
                            "Дождитесь окончания скачивания. Затем появится инструкция по установке.",
                            "Wait for the download to finish. The installation guide will appear next."
                        ))
                        Button(onClick = { step = ShareStep.INSTALL }, shape = liteButtonShape()) {
                            Text(trNow("Далее: инструкция", "Next: guide"))
                        }
                    }
                    ShareStep.INSTALL -> {
                        Heading(trNow("Установка на втором телефоне", "Install on the second phone"))
                        StepRow(1, trNow(
                            "Откройте скачанный файл LocalBypass.apk (из уведомлений или из папки Загрузки).",
                            "Open the downloaded LocalBypass.apk (from notifications or the Downloads folder)."
                        ))
                        StepRow(2, trNow(
                            "Включите «Установка неизвестных приложений» для браузера, когда система попросит.",
                            "Turn on “Install unknown apps” for the browser when the system asks."
                        ))
                        SwitchDemo()
                        StepRow(3, trNow(
                            "Нажмите «Установить» и дождитесь сообщения «Приложение установлено».",
                            "Tap “Install” and wait for the “App installed” message."
                        ))
                        PulseIcon(Icons.Rounded.Check)
                        Button(onClick = { step = ShareStep.ASK_BACKUP }, shape = liteButtonShape()) {
                            Text(trNow("Установлено", "Installed"))
                        }
                    }
                    ShareStep.ASK_BACKUP -> {
                        Heading(trNow("Перенести ваши настройки?", "Transfer your settings?"))
                        Body(trNow(
                            "Создадим резервную копию: настройки, конфигурации, обои и стикеры. Второй телефон сможет её принять.",
                            "We will create a backup: settings, configurations, wallpaper and stickers. The second phone can receive it."
                        ))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val text = AppState.exportText(context.filesDir)
                                val dir = File(context.cacheDir, "backup").apply { mkdirs() }
                                val file = File(dir, "localbypass-backup.zip")
                                file.writeBytes(ZipStore.build("backup.json", text.toByteArray(Charsets.UTF_8)))
                                LocalShare.backup = file.absolutePath
                                backupUrl = "$base/backup.zip"
                                backupQr = LocalShare.qrBitmap(backupUrl, 480)
                                step = ShareStep.BACKUP
                            }, shape = liteButtonShape()) { Text(trNow("Да", "Yes")) }
                            OutlinedButton(onClick = close, shape = liteButtonShape()) { Text(trNow("Нет", "No")) }
                        }
                    }
                    ShareStep.BACKUP -> {
                        Heading(trNow("Копия готова", "Backup is ready"))
                        backupQr?.let { QrImage(it) }
                        Body(backupUrl)
                        Body(trNow(
                            "На втором телефоне после установки ответьте «Да» на вопрос о настройках и введите этот адрес.",
                            "On the second phone, after installing, answer “Yes” to the settings question and enter this address."
                        ))
                        Button(onClick = close, shape = liteButtonShape()) { Text(trNow("Готово", "Done")) }
                    }
                    ShareStep.ERROR -> {
                        Heading(trNow("Не удалось начать раздачу", "Could not start sharing"))
                        Body(trNow(
                            "Подключите телефон к Wi-Fi и попробуйте снова. Порт 8765 должен быть свободен.",
                            "Connect the phone to Wi-Fi and try again. Port 8765 must be free."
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
                trNow("Не удалось получить настройки. Проверьте адрес и Wi-Fi.", "Could not get the settings. Check the address and Wi-Fi.")
            } else {
                trNow("Настройки перенесены: $count", "Settings transferred: $count")
            }
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scanning = true
        } else {
            message = trNow("Нужен доступ к камере, чтобы сканировать QR-код.", "Camera access is needed to scan the QR code.")
        }
    }
    val startScan: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            scanning = true
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }
    LaunchedEffect(autoScan) {
        if (autoScan) startScan()
    }

    Dialog(onDismissRequest = { if (!busy && !scanning) onDismiss() }) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (scanning) {
                    Heading(trNow("Наведите камеру на QR-код", "Point the camera at the QR code"))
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
                        "Отсканируйте QR-код с другого телефона или введите адрес вручную, например http://192.168.1.20:8765/backup.zip",
                        "Scan the QR code from the other phone or enter the address manually, for example http://192.168.1.20:8765/backup.zip"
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
                        OutlinedButton(onClick = startScan, enabled = !busy, shape = liteButtonShape()) {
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

/** Вопрос на первом запуске после установки с другого телефона. */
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
                    Heading(trNow("Принять настройки с другого устройства?", "Receive settings from another device?"))
                    Body(trNow(
                        "Если LocalBypass установлен с другого телефона, можно перенести настройки, конфигурации, обои и стикеры.",
                        "If LocalBypass was installed from another phone, you can transfer settings, configurations, wallpaper and stickers."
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
    val transition = rememberInfiniteTransition(label = "pulse")
    val scale by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
        label = "scale"
    )
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(64.dp).graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    )
    Spacer(Modifier.height(10.dp))
}

/** Один шаг инструкции с номером. */
@Composable
private fun StepRow(number: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text("$number", color = Color.White, style = MaterialTheme.typography.titleSmall)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth())
    }
}

/** Анимация: переключатель «Установка неизвестных приложений» включается и выключается. */
@Composable
private fun SwitchDemo() {
    val transition = rememberInfiniteTransition(label = "switch")
    val k by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(1200), repeatMode = RepeatMode.Reverse),
        label = "knob"
    )
    Box(
        modifier = Modifier
            .padding(vertical = 8.dp)
            .width(56.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f + 0.7f * k))
    ) {
        Box(
            modifier = Modifier
                .padding(3.dp)
                .offset(x = (26f * k).dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
    Spacer(Modifier.height(4.dp))
}
