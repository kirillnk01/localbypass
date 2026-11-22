package com.localbypass.app.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.localbypass.app.MainActivity
import com.localbypass.app.R
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Автоподбор в фоне: foreground-сервис с WakeLock, чтобы подбор не прерывался
 * при свёрнутом приложении и погашенном экране.
 */
class AutopickService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile private var stopRequested = false
    private var lastNotify = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRequested = true
            job?.cancel()
            AppState.autopickRunning.value = false
            AppState.autopickProgress.value = ""
            AppState.autopickPercent.value = 0
            finish()
            return START_NOT_STICKY
        }
        if (intent == null) return START_NOT_STICKY
        // Повторный запуск: сервис уже в foreground, просто обновляем уведомление.
        if (job?.isActive == true) {
            startInForeground(AppState.autopickPercent.value)
            return START_NOT_STICKY
        }

        val groups = intent.getStringExtra(EXTRA_GROUPS)
            ?.split(',')
            ?.mapNotNull { name -> runCatching { Autopick.Group.valueOf(name) }.getOrNull() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: Autopick.Group.entries.toSet()
        val threshold = intent.getIntExtra(EXTRA_THRESHOLD, AppState.autopickThreshold.value).coerceIn(40, 100)
        val fullScan = intent.getBooleanExtra(EXTRA_FULL, false)

        stopRequested = false
        startInForeground(0)
        acquireWakeLock()
        AppState.autopickRunning.value = true
        AppState.autopickPercent.value = 0
        AppState.autopickProgress.value = trNow("Готовлю проверку…", "Preparing the check…")
        updateNotification(0, AppState.autopickProgress.value)

        job = scope.launch {
            AppLog.i(TAG, trNow("Автоподбор запущен", "Autopick started"))
            val result = runCatching {
                Autopick.run(
                    context = this@AutopickService,
                    groups = groups,
                    fullScan = fullScan,
                    minOkPercent = threshold,
                    isCancelled = { stopRequested },
                    onProgress = { progress ->
                        val percent = if (progress.total > 0) {
                            (progress.index * 100 / progress.total).coerceIn(0, 100)
                        } else 0
                        val text = trNow(
                            "${progress.index} из ${progress.total}: ${progress.name}",
                            "${progress.index} of ${progress.total}: ${progress.name}"
                        )
                        AppState.autopickPercent.value = percent
                        AppState.autopickProgress.value = text
                        updateNotification(percent, text)
                    }
                )
            }.getOrElse { error ->
                AppLog.e(TAG, "Autopick: ${error.message}")
                Autopick.Result(null, emptyList(), error.message)
            }

            AppState.autopickRunning.value = false
            AppState.autopickProgress.value = ""
            AppState.autopickPercent.value = 0
            if (result.cancelled) {
                AppState.postMessage(trNow("Подбор остановлен", "Picking stopped"))
            } else if (result.best == null && result.error != null) {
                AppState.postMessage(result.error)
            }
            finish()
        }
        return START_NOT_STICKY
    }

    private fun updateNotification(percent: Int, text: String) {
        val now = System.currentTimeMillis()
        if (percent in 1..99 && now - lastNotify < 500) return
        lastNotify = now
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(percent, text))
    }

    private fun buildNotification(percent: Int, text: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle(trNow("Автоподбор конфигурации", "Picking a configuration"))
        .setContentText(text)
        .setSmallIcon(R.drawable.ic_tile)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
        )
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setProgress(100, percent, percent <= 0)
        .addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            trNow("Остановить", "Stop"),
            PendingIntent.getService(
                this, 1,
                Intent(this, AutopickService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun startInForeground(percent: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, trNow("Автоподбор", "Autopick"), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = buildNotification(percent, trNow("Готовлю проверку…", "Preparing the check…"))
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock != null) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LocalBypass:autopick").apply {
            setReferenceCounted(false)
            acquire(70 * 60_000L)
        }
    }

    private fun finish() {
        stopRequested = true
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        stopRequested = true
        job?.cancel()
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        AppState.autopickRunning.value = false
        AppState.autopickProgress.value = ""
        AppState.autopickPercent.value = 0
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.localbypass.app.AUTOPICK_STOP"
        const val EXTRA_GROUPS = "groups"
        const val EXTRA_THRESHOLD = "threshold"
        const val EXTRA_FULL = "full"
        private const val CHANNEL_ID = "autopick"
        private const val NOTIF_ID = 1002
        private const val TAG = "Autopick"

        /** Запускает подбор в фоне. Группы передаются именами enum. */
        fun start(
            context: Context,
            groups: Set<Autopick.Group>,
            threshold: Int,
            fullScan: Boolean,
        ) {
            val intent = Intent(context, AutopickService::class.java)
                .putExtra(EXTRA_GROUPS, groups.joinToString(",") { it.name })
                .putExtra(EXTRA_THRESHOLD, threshold)
                .putExtra(EXTRA_FULL, fullScan)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AutopickService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
                .onFailure { context.stopService(Intent(context, AutopickService::class.java)) }
        }
    }
}
