package com.localbypass.app.ui

import com.localbypass.app.state.trNow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.localbypass.app.BuildConfig
import com.localbypass.app.state.AppState

/** Показывает «что нового» один раз, когда запущена версия, для которой текст сохранён. */
@Composable
fun WhatsNewDialog() {
    val text by AppState.whatsNew.collectAsState()
    val version by AppState.whatsNewVersion.collectAsState()
    var closed by remember { mutableStateOf(false) }
    val show = !closed && text.isNotBlank() && version == BuildConfig.VERSION_NAME && !AppState.whatsNewSeen()
    if (!show) return
    AlertDialog(
        onDismissRequest = { closed = true; AppState.markWhatsNewSeen() },
        title = { Text(trNow("Что нового в ${BuildConfig.VERSION_NAME}", "What's new in ${BuildConfig.VERSION_NAME}")) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton(onClick = { closed = true; AppState.markWhatsNewSeen() }) { Text(text = tr("Понятно", "Got it"), maxLines = 1, softWrap = false) } },
    )
}
