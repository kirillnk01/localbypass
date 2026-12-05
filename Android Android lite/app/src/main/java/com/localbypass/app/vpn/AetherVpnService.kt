package com.localbypass.app.vpn

import android.content.Context

import com.localbypass.app.state.trNow
import com.localbypass.app.state.AppState

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.core.app.NotificationCompat
import com.localbypass.app.MainActivity
import com.localbypass.app.R
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.Status
import com.localbypass.app.state.StatusBus
import com.localbypass.app.util.ByeArgs
import com.localbypass.app.vpn.AetherPresets
import com.localbypass.app.util.Validate
import java.net.InetSocketAddress
import java.net.Socket

/**
 * VPN-обход: ByeDPI (SOCKS5 на 127.0.0.1:1080) → TUN через VpnService → hev-socks5-tunnel → SOCKS5.
 * Работает в процессе :aether, см. AndroidManifest.xml.
 */
class AetherVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var proxyThread: Thread? = null
    private var tunnelThread: Thread? = null
    @Volatile private var active = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Thread({ stopEverything(null, false) }, "aether-stop").start()
            return START_NOT_STICKY
        }
        if (active) return START_NOT_STICKY
        active = true

        val argsText = intent?.getStringExtra(EXTRA_ARGS) ?: ""
        val dns = intent?.getStringExtra(EXTRA_DNS) ?: "1.1.1.1"
        val bypass: List<String> = intent?.getStringArrayListExtra(EXTRA_BYPASS)?.toList() ?: emptyList()

        startInForeground()
        StatusBus.send(this, StatusBus.KIND_AETHER, Status.STARTING)
        AppLog.i(TAG, "Запуск: DNS $dns, исключено приложений: ${bypass.size}")
        Thread({ startEngine(argsText, dns, bypass) }, "aether-start").start()
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        // Android отобрал VPN, например когда включили другой VPN. Повторять автоматически не будем.
        Thread({ stopEverything(trNow("VPN отключён системой: возможно, включён другой VPN", "VPN disabled by the system: another VPN may be on"), false) }, "aether-revoke").start()
    }

    private fun startEngine(argsText: String, dns: String, bypass: List<String>) {
        val parsed = ByeArgs.parse(argsText)
        val tail = if (!parsed.isNullOrEmpty()) parsed else ByeArgs.parse(AetherPresets.builtin.first().args) ?: emptyList()
        AppLog.i(TAG, "Аргументы ByeDPI: ${tail.joinToString(" ")}")
        val args = (listOf("ciadpi", "--ip", "127.0.0.1", "--port", PROXY_PORT.toString()) + tail).toTypedArray()

        proxyThread = Thread({
            try {
                NativeCore.jniStartProxy(args)
            } catch (t: Throwable) {
                AppLog.e(TAG, "Не загрузилась libbyedpi.so: ${t.message}")
            }
        }, "byedpi").also { it.start() }

        if (!waitForPort(PROXY_PORT, 5_000)) {
            fail(trNow("ByeDPI не запустился. Проверьте журнал: возможно, неверные параметры или занят порт $PROXY_PORT.", "ByeDPI did not start. Check the log: the parameters may be wrong or port $PROXY_PORT is busy."))
            return
        }

        val pfd = establishTun(dns, bypass)
        if (pfd == null) {
            fail(trNow("Система не разрешила VPN-интерфейс. Откройте Aether и подтвердите VPN.", "The system did not allow the VPN interface. Open Aether and confirm the VPN."))
            return
        }
        tun = pfd

        tunnelThread = Thread({
            try {
                NativeCore.startTunnel(TUNNEL_CONFIG, pfd.fd)
            } catch (t: Throwable) {
                AppLog.e(TAG, "Не загрузилась libhev-socks5-tunnel.so: ${t.message}")
            }
        }, "hev-tunnel").also { it.start() }

        Thread.sleep(150)
        if (tunnelThread?.isAlive != true) {
            fail(trNow("Не удалось запустить туннель. Подробности в журнале.", "Could not start the tunnel. See the log for details."))
            return
        }

        val since = System.currentTimeMillis()
        AppLog.i(TAG, trNow("Aether работает", "Aether is running"))
        StatusBus.send(this, StatusBus.KIND_AETHER, Status.ON, since = since)
    }

    private fun fail(message: String) {
        AppLog.e(TAG, message)
        stopEverything(message, true)
    }

    /**
     * Останавливает компоненты. error == null — обычная остановка пользователем.
     * retryable — можно ли переподключиться автоматически.
     */
    private fun stopEverything(error: String?, retryable: Boolean) {
        if (error == null) StatusBus.send(this, StatusBus.KIND_AETHER, Status.STOPPING)
        active = false

        if (tunnelThread != null) {
            try {
                NativeCore.stopTunnel()
            } catch (_: Throwable) {
            }
        }
        if (proxyThread != null) {
            try {
                NativeCore.jniStopProxy()
            } catch (_: Throwable) {
            }
        }
        tunnelThread?.join(2_000)
        proxyThread?.join(2_000)
        tunnelThread = null
        proxyThread = null
        try {
            tun?.close()
        } catch (_: Exception) {
        }
        tun = null

        AppLog.i(TAG, if (error == null) trNow("Aether остановлен", "Aether stopped") else trNow("Aether остановлен с ошибкой", "Aether stopped with an error"))
        StatusBus.send(
            this,
            StatusBus.KIND_AETHER,
            if (error == null) Status.OFF else Status.ERROR,
            error = error,
            retryable = retryable
        )

        // Нативный ByeDPI нельзя запустить повторно в том же процессе, поэтому процесс завершаем.
        Handler(Looper.getMainLooper()).postDelayed({
            stopSelf()
            Process.killProcess(Process.myPid())
        }, 800)
    }

    private fun establishTun(dns: String, bypass: List<String>): ParcelFileDescriptor? = try {
        val builder = Builder()
            .setSession("LocalBypass")
            .setMtu(1500)
            .addAddress("10.10.10.10", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer(if (Validate.isIpv4(dns)) dns else "1.1.1.1")
        // Сам LocalBypass должен работать мимо VPN, иначе будет петля
        builder.addDisallowedApplication(packageName)
        for (pkg in bypass) {
            try {
                builder.addDisallowedApplication(pkg)
            } catch (_: Exception) {
                AppLog.e(TAG, "Приложение $pkg не найдено, пропускаю")
            }
        }
        builder.establish()
    } catch (e: Exception) {
        AppLog.e(TAG, "establish: ${e.message}")
        null
    }

    private fun waitForPort(port: Int, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            try {
                Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 100) }
                return true
            } catch (_: Exception) {
                Thread.sleep(50)
            }
        }
        return false
    }

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Aether", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, AetherVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Aether")
            .setContentText(trNow("Обход блокировок включён", "Bypass is on"))
            .setSmallIcon(R.drawable.ic_tile)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, trNow("Выключить", "Turn off"), stopIntent)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    companion object {
        const val ACTION_STOP = "com.localbypass.app.AETHER_STOP"
        const val EXTRA_STRATEGY = "strategy"
        const val EXTRA_DNS = "dns"
        const val EXTRA_ARGS = "args"
        const val EXTRA_BYPASS = "bypass"
        const val PROXY_PORT = 1080
        private const val TAG = "Aether"
        private const val CHANNEL_ID = "aether"
        private const val NOTIF_ID = 1001

        private val TUNNEL_CONFIG = """
            tunnel:
              mtu: 1500
            misc:
              task-stack-size: 81920
            socks5:
              address: 127.0.0.1
              port: $PROXY_PORT
              udp: udp
        """.trimIndent()

    }
}
