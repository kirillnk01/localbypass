package com.localbypass.app.ui

import com.localbypass.app.ui.lite.liteButtonShape
import com.localbypass.app.state.trNow
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localbypass.app.ui.theme.LocalCorner
import com.localbypass.app.util.Links
import com.localbypass.app.util.QrCode
import com.localbypass.app.util.openUrl
import com.localbypass.app.util.shareText

/** Плашка: LocalBypass есть и на Windows. Ссылка всегда ведёт на самую новую версию. */
@Composable
fun WindowsBanner() {
    val context = LocalContext.current
    var showQr by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LocalCorner.current),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                tr("LocalBypass есть и на Windows", "LocalBypass is also on Windows"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                tr("Та же программа для компьютера. Ссылка всегда открывает самую новую версию.", "The same app for computers. The link always opens the newest version."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                Button(shape = liteButtonShape(), onClick = { openUrl(context, Links.WINDOWS) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 10.dp)) { Text(text = tr("Скачать для Windows", "Download for Windows"), maxLines = 1, softWrap = false) }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(shape = liteButtonShape(), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 10.dp), onClick = {
                    shareText(context, trNow("LocalBypass для Windows: ${Links.WINDOWS}", "LocalBypass for Windows: ${Links.WINDOWS}"), trNow("Отправить ссылку", "Send link"))
                }) { Text(text = tr("Отправить", "Send"), maxLines = 1, softWrap = false) }
            }
            TextButton(onClick = { showQr = true }) { Text(text = tr("QR-код для скачивания", "QR code for download"), maxLines = 1, softWrap = false) }
        }
    }
    if (showQr) {
        AlertDialog(
            onDismissRequest = { showQr = false },
            title = { Text(tr("Скачать на Windows", "Download for Windows")) },
            text = {
                Column {
                    Image(
                        bitmap = QrCode.bitmap(Links.WINDOWS, 512).asImageBitmap(),
                        contentDescription = trNow("QR-код ссылки на Windows-версию", "QR code of the Windows version link"),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(Links.WINDOWS, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showQr = false }) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) } }
        )
    }
}
