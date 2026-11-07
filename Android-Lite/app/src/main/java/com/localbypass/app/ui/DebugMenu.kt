package com.localbypass.app.ui

import com.localbypass.app.state.trNow
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState

/** Отладочное меню: версии, состояние, настройки и журнал. Для разработки и поддержки. */
@Composable
fun DebugDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lines by produceState<List<String>>(initialValue = emptyList()) {
        value = withContext(Dispatchers.IO) { AppLog.readLines(120) }
    }
    val info = buildString {
        appendLine("Версия: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Aether: ${AppState.aether.value}, Vanta: ${AppState.vanta.value}")
        appendLine("Палитра: ${AppState.palette.value}, тема: ${AppState.theme.value}, сезон: ${AppState.seasonMode.value}")
        appendLine("Обои: ${if (AppState.wallpaperPath.value.isNotEmpty()) trNow("есть", "yes") else "нет"}, стикер: ${if (AppState.stickerPath.value.isNotEmpty()) trNow("есть", "yes") else "нет"}")
        appendLine("Интервал обновлений: ${AppState.updateIntervalHours.value} ч, автообновление: ${AppState.autoUpdate.value}")
        appendLine("Что нового для версии: ${AppState.whatsNewVersion.value.ifEmpty { "нет" }}")
        appendLine("Файлы приложения: ${context.filesDir.absolutePath}")
        appendLine("Кэш: ${context.cacheDir.absolutePath}")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Отладка", "Debug")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(info, style = MaterialTheme.typography.bodySmall)
                Text(tr("Журнал (последние строки):", "Log (latest lines):"), style = MaterialTheme.typography.titleSmall, modifier = Modifier)
                Text(lines.joinToString("\n").ifEmpty { trNow("Журнал пуст", "Log is empty") }, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) } },
        dismissButton = { TextButton(onClick = { AppLog.clear() }) { Text(text = tr("Очистить журнал", "Clear log"), maxLines = 1, softWrap = false) } },
    )
}
