package com.localbypass.app.vpn

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import com.localbypass.app.state.AppLog
import com.localbypass.app.util.ByeArgs

class VpnProbeService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    @Volatile private var started = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdown("stop-request")
            return START_NOT_STICKY
        }
        if (started) {
            shutdown("already-started")
            return START_NOT_STICKY
        }

        val raw = intent?.getStringExtra(EXTRA_ARGS).orEmpty()
        val tail = ByeArgs.parse(raw)

        if (tail.isNullOrEmpty()) {
            AppLog.e(TAG, "Некорректные аргументы: $raw")
            shutdown("bad-args")
            return START_NOT_STICKY
        }

        started = true
        AppLog.i(TAG, "Запуск VPN-зонда с аргументами: $raw")

        val builder = Builder()
            .setSession("AetherProbe")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("8.8.8.8")
            .setBlocking(true)

        try {
            builder.addAllowedApplication(packageName)
        } catch (t: Throwable) {
            AppLog.e(TAG, "addAllowedApplication: ${t.message}")
        }

        tun = try {
            builder.establish()
        } catch (t: Throwable) {
            AppLog.e(TAG, "establish(): ${t.message}")
            shutdown("establish-failed")
            return START_NOT_STICKY
        }

        if (tun == null) {
            AppLog.e(TAG, "establish() вернул null (VPN-слот занят?)")
            shutdown("tun-null")
            return START_NOT_STICKY
        }

        Thread({
            try {
                NativeCore.startTunnel(raw, tun!!.fd)
            } catch (t: Throwable) {
                AppLog.e(TAG, "startTunnel: ${t.message}")
                Handler(Looper.getMainLooper()).post { shutdown("jni-crash") }
            }
        }, "byedpi-vpn-probe").start()

        Handler(Looper.getMainLooper()).postDelayed({ shutdown("max-lifetime") }, MAX_LIFETIME_MS)
        return START_NOT_STICKY
    }

    private fun shutdown(reason: String) {
        AppLog.i(TAG, "Остановка VPN-зонда: $reason")

        // ВАЖНО: Сначала закрываем TUN и убиваем процесс.
        // NativeCore.stopTunnel() может зависнуть намертво, поэтому мы его НЕ ВЫЗЫВАЕМ здесь.
        // При убийстве процесса ОС сама закроет все нативные сокеты и освободит VPN-слот.
        try { tun?.close() } catch (_: Throwable) {}
        tun = null

        try { stopSelf() } catch (_: Throwable) {}

        // Жестко убиваем процесс через 50 мс
        Handler(Looper.getMainLooper()).postDelayed({
            Process.killProcess(Process.myPid())
        }, 50)
    }

    override fun onDestroy() {
        super.onDestroy()
        try { tun?.close() } catch (_: Throwable) {}
    }

    companion object {
        const val ACTION_STOP = "com.localbypass.app.VPN_PROBE_STOP"
        const val EXTRA_ARGS = "args"
        private const val MAX_LIFETIME_MS = 20_000L // Уменьшили до 20 сек
        private const val TAG = "AetherProbe"
    }
}

object VpnProbeController {
    fun start(context: Context, args: String): Boolean = try {
        context.startService(
            Intent(context, VpnProbeService::class.java)
                .putExtra(VpnProbeService.EXTRA_ARGS, args)
        ) != null
    } catch (t: Throwable) {
        AppLog.e("AetherProbe", "start(): ${t.message}")
        false
    }

    fun stop(context: Context) {
        try {
            context.startService(Intent(context, VpnProbeService::class.java).setAction(VpnProbeService.ACTION_STOP))
        } catch (_: Throwable) {}
        try {
            context.stopService(Intent(context, VpnProbeService::class.java))
        } catch (_: Throwable) {}
    }

    fun processRunning(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.runningAppProcesses?.any { it.processName == context.packageName + ":probe" } == true
    }
}