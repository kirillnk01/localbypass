package com.localbypass.app.ui

import com.localbypass.app.state.trNow
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.PowerManager
import android.provider.Settings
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
import androidx.core.app.NotificationManagerCompat
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/** Один пункт проверки. action — что сделать кнопкой, если пункт не в порядке. */
data class HealthItem(
    val title: String,
    val ok: Boolean,
    val hint: String,
    val actionLabel: String? = null,
    val action: ((Context) -> Unit)? = null,
)

/** Занят ли порт: подключение к 127.0.0.1 удалось. */
fun isPortBusy(port: Int): Boolean = try {
    Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300); true }
} catch (_: Exception) {
    false
}

fun healthChecks(context: Context, portBusy: Boolean, aetherOn: Boolean): List<HealthItem> {
    val items = mutableListOf<HealthItem>()

    val vpnOk = VpnService.prepare(context) == null
    items += HealthItem(
        trNow("Разрешение VPN", "VPN permission"), vpnOk,
        if (vpnOk) trNow("Выдано.", "Granted.") else trNow("Android ещё не разрешил VPN. Включите Aether, и система спросит разрешение.", "Android has not allowed the VPN yet. Turn on Aether and the system will ask for permission."),
    )

    val notifOk = NotificationManagerCompat.from(context).areNotificationsEnabled()
    items += HealthItem(
        trNow("Уведомления", "Notifications"), notifOk,
        if (notifOk) trNow("Разрешены.", "Allowed.") else trNow("Без уведомлений не видно статус Aether и Vanta в шторке.", "Without notifications you cannot see the Aether and Vanta status in the shade."),
        trNow("Открыть настройки", "Open settings"),
    ) { ctx ->
        ctx.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    // isIgnoringBatteryOptimizations есть с Android 6 (API 23)
    val batteryOk = if (android.os.Build.VERSION.SDK_INT >= 23) pm?.isIgnoringBatteryOptimizations(context.packageName) == true else true
    items += HealthItem(
        trNow("Работа в фоне", "Background work"), batteryOk,
        if (batteryOk) trNow("Оптимизация батареи не мешает.", "Battery optimization does not interfere.") else trNow("Оптимизация батареи может остановить сервисы в фоне.", "Battery optimization may stop services in the background."),
        trNow("Настройки батареи", "Battery settings"),
    ) { ctx ->
        ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    val libDir = File(context.applicationInfo.nativeLibraryDir)
    val libsOk = listOf("libbyedpi.so", "libhev-socks5-tunnel.so", "libtgwsproxy.so").all { File(libDir, it).exists() }
    items += HealthItem(
        trNow("Компоненты обхода", "Bypass components"), libsOk,
        if (libsOk) trNow("На месте.", "In place.") else trNow("Не найдены нативные библиотеки. Переустановите приложение.", "Native libraries not found. Reinstall the app."),
    )

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    // activeNetwork есть с Android 6 (API 23); на Android 5 — activeNetworkInfo
    @Suppress("DEPRECATION")
    val caps = if (android.os.Build.VERSION.SDK_INT >= 23) cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) } else null
    @Suppress("DEPRECATION")
    val netOk = if (android.os.Build.VERSION.SDK_INT >= 23) caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        else cm?.activeNetworkInfo?.isConnected == true
    items += HealthItem(trNow("Интернет", "Internet"), netOk, if (netOk) trNow("Есть подключение.", "Connected.") else trNow("Нет подключения к сети.", "No network connection."))

    val portOk = aetherOn || !portBusy
    items += HealthItem(
        trNow("Порт 1080", "Port 1080"), portOk,
        if (portOk) trNow("Свободен, или его занимает сам Aether.", "Free, or occupied by Aether itself.") else trNow("Порт занят другой программой. Закройте её или смените порт Aether.", "The port is used by another program. Close it or change the Aether port."),
    )

    val otherVpn = com.localbypass.app.vpn.ServiceSync.otherVpnActive(context)
    items += HealthItem(
        trNow("Сторонний VPN", "Third-party VPN"), !otherVpn,
        trNow("Включён другой VPN. Выключите его: вместе с Aether он мешает работе и подбору.", "Another VPN is on. Turn it off: together with Aether it interferes with work and picking."),
    )
    val proxy = cm?.defaultProxy
    val proxyOk = proxy == null || proxy.host.isNullOrEmpty()
    items += HealthItem(
        trNow("Системный прокси", "System proxy"), proxyOk,
        trNow("Включён прокси сети. Выключите его в настройках Wi-Fi или сети, иначе обход работает неверно.", "A network proxy is on. Turn it off in Wi-Fi or network settings, otherwise bypass works incorrectly."),
    )
    val dnsMode = android.provider.Settings.Global.getString(context.contentResolver, "private_dns_mode")
    val dnsOk = dnsMode != "hostname"
    items += HealthItem(
        trNow("Частный DNS", "Private DNS"), dnsOk,
        trNow("Включён Private DNS с именем сервера. Выключите его: Настройки → Сеть → Частный DNS.", "Private DNS with a server name is on. Turn it off: Settings → Network → Private DNS."),
    )
    return items
}

/** Окно «Проверка работы»: что в порядке, что нет, и кнопки исправления там, где они возможны. */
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
