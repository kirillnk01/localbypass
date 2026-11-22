package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import com.localbypass.app.util.ZipStore
import java.io.File

/** Резервная копия одним ZIP-файлом: настройки, конфигурации, обои и фото. Тот же архив открывается на ПК. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupRows() {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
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
    Column {
        // Две «таблетки» рядом: раньше они соприкасались и выглядели как одна слипшаяся кнопка.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(shape = liteButtonShape(), onClick = { shareBackupFile(context) }) {
                Text(text = trNow("Сохранить копию", "Save backup"), maxLines = 1, softWrap = false)
            }
            OutlinedButton(shape = liteButtonShape(), onClick = { pick.launch("*/*") }) {
                Text(text = trNow("Загрузить копию", "Load backup"), maxLines = 1, softWrap = false)
            }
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

/** Пишет копию в ZIP в кэш и отправляет через системное меню «Поделиться». */
fun shareBackupFile(context: Context) {
    val dir = File(context.cacheDir, "backup").apply { mkdirs() }
    val file = File(dir, "localbypass-backup.zip")
    val json = AppState.exportText(context.filesDir).toByteArray(Charsets.UTF_8)
    file.writeBytes(ZipStore.build("backup.json", json))
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/zip")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, trNow("Сохранить резервную копию", "Save backup")))
}
