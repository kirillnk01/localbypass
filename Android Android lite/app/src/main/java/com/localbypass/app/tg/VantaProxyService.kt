package com.localbypass.app.tg

import android.content.Context

import com.localbypass.app.state.trNow
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.localbypass.app.MainActivity
import com.localbypass.app.R
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.state.StatusBus

/** Локальный MTProto-прокси для Telegram (libtgwsproxy.so). Работает в основном процессе. */
class VantaProxyService : Service() {

    @Volatile private var active = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Thread({ stopProxy() }, "vanta-stop").start()
            return START_NOT_STICKY
        }
        if (active) return START_NOT_STICKY
        active = true
        running = true

        val port = AppState.vantaPort.value
        val secret = AppState.vantaSecret.value
        val config = AppState.vantaConfig()

        startInForeground()
        StatusBus.send(this, StatusBus.KIND_VANTA, Status.STARTING)
        AppLog.i(TAG, "Запуск прокси на порту $port")
        // Итоговые параметры ядра — в журнал, без секрета.
        AppLog.i(TAG, "Параметры: ${VantaArgs.describe(port, secret, config)}")

        Thread({
            val code = TgNative.start(filesDir.absolutePath, port, secret, config)
            if (code == 0) {
                if (active) {
                    AppLog.i(TAG, trNow("Прокси работает", "Proxy is running"))
                    StatusBus.send(this, StatusBus.KIND_VANTA, Status.ON, since = System.currentTimeMillis())
                }
            } else {
                active = false
                running = false
                val msg = describe(code)
                AppLog.e(TAG, msg)
                StatusBus.send(this, StatusBus.KIND_VANTA, Status.ERROR, error = msg)
                removeNotificationAndStop()
            }
        }, "vanta-start").start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (active) {
            active = false
            running = false
            TgNative.stop()
        }
        super.onDestroy()
    }

    private fun stopProxy() {
        StatusBus.send(this, StatusBus.KIND_VANTA, Status.STOPPING)
        active = false
        running = false
        TgNative.stop()
        AppLog.i(TAG, trNow("Прокси остановлен", "Proxy stopped"))
        StatusBus.send(this, StatusBus.KIND_VANTA, Status.OFF)
        removeNotificationAndStop()
    }

    private fun removeNotificationAndStop() {
        mainHandler.post {
            if (android.os.Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
            stopSelf()
        }
    }

    private fun describe(code: Int): String = when (code) {
        TgNative.RESULT_BIND_FAILED -> trNow("Порт занят. Выберите другой порт в настройках Vanta.", "Port is busy. Choose another port in Vanta settings.")
        TgNative.RESULT_ALREADY_RUNNING -> trNow("Прокси уже запущен.", "Proxy is already running.")
        TgNative.RESULT_NO_LIBRARY -> trNow("Не загрузилась libtgwsproxy.so. Подробности: ${TgNative.lastError}", "libtgwsproxy.so failed to load. Details: ${TgNative.lastError}")
        else -> trNow("Прокси не запустился (код $code). Подробности в журнале.", "Proxy failed to start (code $code). See the log for details.")
    }

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Vanta", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, VantaProxyService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Vanta")
            .setContentText(trNow("Прокси для Telegram запущен", "Telegram proxy started"))
            .setSmallIcon(R.drawable.ic_tile)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, trNow("Выключить", "Turn off"), stopIntent)
            .addAction(
                android.R.drawable.ic_menu_send,
                trNow("Telegram", "Telegram"),
                PendingIntent.getActivity(
                    this, 3,
                    Intent(
                        Intent.ACTION_VIEW,
                        android.net.Uri.parse("tg://proxy?server=127.0.0.1&port=${AppState.vantaPort.value}&secret=dd${AppState.vantaSecret.value}")
                    ),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    companion object {
        /** Работает ли Vanta в этом процессе. Нужен ServiceSync вместо устаревшего вызова. */
        @Volatile var running = false

        const val ACTION_STOP = "com.localbypass.app.VANTA_STOP"
        private const val TAG = "Vanta"
        private const val CHANNEL_ID = "vanta"
        private const val NOTIF_ID = 1002
    }
}
