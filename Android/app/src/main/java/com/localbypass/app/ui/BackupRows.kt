package com.localbypass.app.ui

import com.localbypass.app.state.trNow
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.localbypass.app.state.AppState
import java.io.File

/** Резервная копия в одном файле: настройки, конфигурации, обои и фото. Тот же файл открывается на ПК. */
@Composable
fun BackupRows() {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val text = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (_: Exception) {
                null
            }
            message = if (text == null) {
                trNow("Не удалось прочитать файл.", "Could not read the file.")
            } else {
                val n = AppState.importText(text, context.filesDir)
                if (n > 0) trNow("Применено: $n", "Applied: $n") else trNow("Файл не похож на резервную копию LocalBypass.", "The file is not a LocalBypass backup.")
            }
        }
    }
    Column {
        Row {
            OutlinedButton(onClick = { shareBackupFile(context) }) {
                Text(trNow("Сохранить копию", "Save backup"), maxLines = 1, softWrap = false)
            }
            OutlinedButton(onClick = { pick.launch("*/*") }) {
                Text(trNow("Загрузить копию", "Load backup"), maxLines = 1, softWrap = false)
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Пишет одну копию со всеми данными в кэш и отправляет файлом через «Поделиться». */
fun shareBackupFile(context: Context) {
    val dir = File(context.cacheDir, "backup").apply { mkdirs() }
    val file = File(dir, "localbypass-settings.json")
    file.writeText(AppState.exportText(context.filesDir))
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/json")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, trNow("Сохранить резервную копию", "Save backup")))
}
