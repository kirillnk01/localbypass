package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import com.localbypass.app.util.ZipStore

/** Резервная копия одним ZIP-файлом: настройки, конфигурации, обои и фото. Тот же архив открывается на ПК. */
@Composable
fun BackupRows() {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) {
            message = try {
                val bytes = ZipStore.build(
                    "backup.json",
                    AppState.exportText(context.filesDir).toByteArray(Charsets.UTF_8),
                )
                val out = context.contentResolver.openOutputStream(uri)
                if (out == null) {
                    trNow("Не удалось сохранить файл.", "Could not save the file.")
                } else {
                    out.use { it.write(bytes) }
                    trNow("Копия сохранена.", "Backup saved.")
                }
            } catch (e: Exception) {
                trNow("Не удалось сохранить копию: ${e.message}", "Could not save the backup: ${e.message}")
            }
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            message = try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes == null) {
                    trNow("Не удалось прочитать файл.", "Could not read the file.")
                } else {
                    val n = AppState.importText(readBackupText(bytes), context.filesDir)
                    if (n > 0) trNow("Применено: $n", "Applied: $n")
                    else trNow("Файл не похож на резервную копию LocalBypass.", "The file is not a LocalBypass backup.")
                }
            } catch (e: Exception) {
                trNow("Не удалось открыть копию: ${e.message}", "Could not open the backup: ${e.message}")
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Кнопки на всю ширину: длинные подписи не обрезаются и не липнут друг к другу.
        OutlinedButton(
            shape = liteButtonShape(),
            onClick = { save.launch("localbypass-backup.zip") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = trNow("Сохранить копию", "Save backup"), maxLines = 1, softWrap = false)
        }
        OutlinedButton(
            shape = liteButtonShape(),
            onClick = { pick.launch("*/*") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = trNow("Загрузить копию", "Load backup"), maxLines = 1, softWrap = false)
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Копия может быть ZIP (с backup.json внутри) или прежним JSON. */
fun readBackupText(bytes: ByteArray): String {
    val isZip = bytes.size > 1 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte()
    return if (isZip) {
        val json = ZipStore.read(bytes, "backup.json") ?: throw IllegalArgumentException("В архиве нет backup.json")
        String(json, Charsets.UTF_8)
    } else {
        String(bytes, Charsets.UTF_8)
    }
}
