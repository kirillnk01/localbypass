package com.localbypass.app.ui

import androidx.compose.material3.AlertDialogDefaults
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.trNow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.util.Updater
import java.io.File

/** Экран обновления: статус, полоса прогресса скачивания, кнопки «Скачать» и «Установить». */
@Composable
fun UpdateDialog() {
    val open by AppState.updateDialogOpen.collectAsState()
    if (!open) return
    val status by AppState.updateStatus.collectAsState()
    val pct by AppState.dlPercent.collectAsState()
    val info by AppState.updateInfo.collectAsState()
    val context = LocalContext.current
    val close: () -> Unit = { AppState.updateDialogOpen.value = false }
    AlertDialog(
        containerColor = if (BuildConfig.LITE) MaterialTheme.colorScheme.surface else AlertDialogDefaults.containerColor,
        onDismissRequest = close,
        title = { Text(tr("Обновление", "Update")) },
        text = {
            Column {
                Text(status.ifBlank { trNow("Нажмите «Проверить».", "Tap “Check”.") }, style = MaterialTheme.typography.bodyMedium)
                if (pct in 0..99) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                    Text("$pct%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                }
                info?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                    Text(
                        notes.lines().take(6).joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            val r = info
            when {
                r != null && r.localPath != null -> TextButton(onClick = {
                    val file = File(r.localPath)
                    if (Updater.canInstall(context)) Updater.install(context, file) else Updater.openInstallPermission(context)
                }) { Text(text = trNow("Установить ${r.version}", "Install ${r.version}"), maxLines = 1, softWrap = false) }
                r != null -> TextButton(onClick = {
                    Updater.downloadAndInstall(context, r) { AppState.updateStatus.value = it }
                }) { Text(text = trNow("Скачать ${r.version}", "Download ${r.version}"), maxLines = 1, softWrap = false) }
                else -> TextButton(onClick = close) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) }
            }
        },
        dismissButton = { TextButton(onClick = close) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) } },
    )
}
