package com.localbypass.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.state.trNow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.Socket
import java.net.URI

data class HealthItem(
    val title: String,
    val ok: Boolean,
    val hint: String,
    val actionLabel: String? = null,
    val action: ((Context) -> Unit)? = null,
)

fun isPortBusy(port: Int): Boolean = try {
    Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300); true }
} catch (_: Exception) {
    false
}

fun healthChecks(context: Context, portBusy: Boolean, aetherOn: Boolean): List<HealthItem> {
    val items = mutableListOf<HealthItem>()

    val netOk = try {
        Socket().use { it.connect(InetSocketAddress("1.1.1.1", 53), 1000); true }
    } catch (_: Exception) {
        false
    }
    items += HealthItem(
        trNow("Интернет", "Internet"),
        netOk,
        if (netOk) trNow("Есть подключение.", "Connected.") else trNow("Нет подключения к сети.", "No network connection.")
    )

    val portOk = aetherOn || !portBusy
    items += HealthItem(
        trNow("Порт 1080", "Port 1080"),
        portOk,
        if (portOk) trNow("Свободен, или его занимает сам Aether.", "Free, or occupied by Aether itself.")
        else trNow("Порт занят другой программой. Закройте её или смените порт Aether.", "The port is used by another program. Close it or change the Aether port.")
    )

    val proxyOk = try {
        val proxies = ProxySelector.getDefault()?.select(URI("https://google.com")).orEmpty()
        proxies.all { it.type() == java.net.Proxy.Type.DIRECT }
    } catch (_: Exception) {
        true
    }
    items += HealthItem(
        trNow("Системный прокси", "System proxy"),
        proxyOk,
        trNow("Включён системный прокси. Выключите его в параметрах сети, иначе обход может работать неверно.", "A system proxy is enabled. Turn it off in network settings, otherwise bypass may work incorrectly.")
    )

    return items
}

@Composable
fun HealthCheckDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<HealthItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var runCount by remember { mutableStateOf(0) }

    LaunchedEffect(runCount) {
        loading = true
        val busy = withContext(Dispatchers.IO) { isPortBusy(1080) }
        items = healthChecks(context, busy, AppState.aether.value == Status.ON)
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Проверка работы", "Health check")) },
        text = {
            Column {
                if (loading) Text(tr("Проверяю…", "Checking…"), style = MaterialTheme.typography.bodyMedium)
                items.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            if (item.ok) "✓" else "!",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (item.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            if (!item.ok) Text(item.hint, style = MaterialTheme.typography.bodySmall)
                        }
                        val act = item.action
                        val label = item.actionLabel
                        if (!item.ok && act != null && label != null) {
                            TextButton(onClick = { act(context) }) { Text(label) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { runCount++ }) { Text(text = tr("Проверить снова", "Check again"), maxLines = 1, softWrap = false) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = tr("Закрыть", "Close"), maxLines = 1, softWrap = false) } },
    )
}
