package com.localbypass.app.vpn

import android.app.ActivityManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import com.localbypass.app.state.AppLog
import com.localbypass.app.util.ByeArgs

class AetherProbeService : Service() {

    @Volatile private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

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
            AppLog.e(TAG, "Некорректные аргументы проверки: $raw")
            shutdown("bad-args")
            return START_NOT_STICKY
        }
        started = true

        val args = (listOf("ciadpi", "--ip", "127.0.0.1", "--port", PROXY_PORT.toString()) + tail).toTypedArray()
        AppLog.i(TAG, "Проверка: ${tail.joinToString(" ")} (порт $PROXY_PORT)")

        Thread({
            try {
                NativeCore.jniStartProxy(args)
            } catch (t: Throwable) {
                AppLog.e(TAG, "Не загрузилась libbyedpi.so: ${t.message}")
                Handler(Looper.getMainLooper()).post { shutdown("jni-crash") }
            }
        }, "byedpi-probe").start()

        Handler(Looper.getMainLooper()).postDelayed({ shutdown("max-lifetime") }, MAX_LIFETIME_MS)
        return START_NOT_STICKY
    }

    private fun shutdown(reason: String) {
        AppLog.i(TAG, "Остановка зонда: $reason")
        try { stopSelf() } catch (_: Throwable) {}
        Handler(Looper.getMainLooper()).post { Process.killProcess(Process.myPid()) }
    }

    override fun onDestroy() {
        super.onDestroy()
        Handler(Looper.getMainLooper()).post { Process.killProcess(Process.myPid()) }
    }

    companion object {
        const val ACTION_STOP = "com.localbypass.app.PROBE_STOP"
        const val EXTRA_ARGS = "args"
        const val PROXY_PORT = 18080 // Не 1080, чтобы не пересекаться с другими прокси
        private const val MAX_LIFETIME_MS = 30_000L
        private const val TAG = "AetherProbe"
    }
}

object ProbeController {
    val port: Int get() = AetherProbeService.PROXY_PORT

    fun start(context: Context, args: String): Boolean = try {
        context.startService(
            Intent(context, AetherProbeService::class.java)
                .putExtra(AetherProbeService.EXTRA_ARGS, args)
        ) != null
    } catch (t: Throwable) {
        AppLog.e("AetherProbe", "Не удалось запустить проверку: ${t.message}")
        false
    }

    fun stop(context: Context) {
        try { context.stopService(Intent(context, AetherProbeService::class.java)) } catch (_: Throwable) {}
    }

    fun processRunning(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.runningAppProcesses?.any { it.processName == context.packageName + ":probe" } == true
    }
}