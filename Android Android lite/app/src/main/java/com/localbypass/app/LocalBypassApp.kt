package com.localbypass.app

import com.localbypass.app.state.trNow
import android.app.ActivityManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.History
import com.localbypass.app.state.Status
import com.localbypass.app.state.StatusBus
import com.localbypass.app.tg.TgNative
import com.localbypass.app.util.Updater
import com.localbypass.app.vpn.AetherController
import com.localbypass.app.vpn.ServiceSync

class LocalBypassApp : Application() {

    private val handler = Handler(Looper.getMainLooper())
    private var retries = 0
    private var pendingRetry: Runnable? = null
    private var autoOff: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        // Процесс проверки (:probe) одноразовый: ему нужен только журнал, остальное состояние
        // приложения (и особенно нативная инициализация) здесь не требуется.
        if (isProbeProcess()) {
            installCrashLogger()
            return
        }
        History.init(this)
        AppState.init(this)
        installCrashLogger()
        TgNative.init(this)

        // Приёмник и восстановление состояния — только в основном процессе
        if (isMainProcess()) {
            if (AppState.lastSeenVersion().isEmpty()) AppState.setLastSeenVersion(BuildConfig.VERSION_NAME)
            ServiceSync.refresh(this)
            Updater.checkInBackground(this)
            ContextCompat.registerReceiver(
                this,
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        onStatusIntent(context, intent)
                    }
                },
                IntentFilter(StatusBus.ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    /** Необработанные ошибки пишутся в журнал (тег Crash), затем приложение падает как обычно. */
    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            AppLog.e("Crash", "${thread.name}: ${error.stackTraceToString()}".take(4000))
            previous?.uncaughtException(thread, error)
        }
    }

    private fun notifyError(context: Context, text: String?) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager ?: return
        if (android.os.Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("errors", trNow("Ошибки", "Errors"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, "errors")
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(trNow("Aether не запустился", "Aether failed to start"))
            .setContentText(text ?: trNow("Откройте приложение и посмотрите журнал", "Open the app and check the log"))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        nm.notify(3001, n)
    }

    private fun isMainProcess(): Boolean {
        val pid = Process.myPid()
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager ?: return true
        return am.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName == packageName
    }

    /** true в процессе :probe, который поднимает только проверочное ядро ByeDPI. */
    private fun isProbeProcess(): Boolean {
        val pid = Process.myPid()
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager ?: return false
        return am.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName == packageName + ":probe"
    }

    private fun onStatusIntent(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(StatusBus.EXTRA_KIND)
        val status = runCatching {
            Status.valueOf(intent.getStringExtra(StatusBus.EXTRA_STATUS) ?: "OFF")
        }.getOrDefault(Status.OFF)
        val error = intent.getStringExtra(StatusBus.EXTRA_ERROR)
        val since = intent.getLongExtra(StatusBus.EXTRA_SINCE, 0L)
        val retry = intent.getBooleanExtra(StatusBus.EXTRA_RETRY, false)

        AppState.onStatus(kind, status, error, since)
        if (kind == StatusBus.KIND_AETHER) handleAether(context, status, since, retry)
        if (kind == StatusBus.KIND_VANTA) handleVanta(status, since)
        if (kind == StatusBus.KIND_AETHER && status == Status.ERROR && !retry && AppState.notifyErrors.value) {
            notifyError(context, error)
        }
    }

    /** История, учёт трафика, переподключение, автоотключение. */
    private fun handleAether(context: Context, status: Status, since: Long, retry: Boolean) {
        when (status) {
            Status.ON -> {
                cancelRetry()
                retries = 0
                if (AppState.aetherSession() == null) {
                    // Новый сеанс: запоминаем старт и текущие счётчики трафика
                    val uid = Process.myUid()
                    val start = if (since > 0) since else System.currentTimeMillis()
                    AppState.saveAetherSession(
                        start,
                        TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L),
                        TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
                    )
                    AppState.bump("aether_starts")
                    AppState.bump("use_" + AppState.activeConfig().id)
                    if (AppState.counter("aether_starts") == 10) {
                        AppState.markEaster("ten", trNow("Десять запусков. Вы почти профи!", "Ten launches. You're almost a pro!"))
                    }
                }
                scheduleAutoOff(context)
            }
            Status.OFF -> {
                cancelRetry()
                cancelAutoOff()
                closeSession()
                if (AppState.pendingRestart) {
                    AppState.pendingRestart = false
                    // Даём процессу :aether завершиться, иначе новый запуск попадёт в умирающий процесс
                    handler.postDelayed({ AetherController.start(context) }, 1_500L)
                }
            }
            Status.STOPPING -> {
                cancelRetry()
                cancelAutoOff()
            }
            Status.ERROR -> {
                closeSession()
                AppState.bump("aether_fails")
                cancelAutoOff()
                if (AppState.autoReconnect.value && retry && retries < 3) {
                    retries++
                    AppLog.i("Reconnect", trNow("Попытка переподключения $retries из 3", "Reconnect attempt $retries of 3"))
                    val task = Runnable {
                        if (AetherController.isVpnPrepared(context)) AetherController.start(context)
                    }
                    pendingRetry = task
                    handler.postDelayed(task, 3_000L * retries)
                }
            }
            else -> Unit
        }
    }

    private fun closeSession() {
        val s = AppState.aetherSession() ?: return
        val uid = Process.myUid()
        val rx = (TrafficStats.getUidRxBytes(uid) - s[1]).coerceAtLeast(0L)
        val tx = (TrafficStats.getUidTxBytes(uid) - s[2]).coerceAtLeast(0L)
        History.append("aether", s[0], System.currentTimeMillis(), rx, tx)
        AppState.clearAetherSession()
    }

    /** Сеансы Vanta записываются в историю. Время старта сохраняется, чтобы пережить выгрузку процесса. */
    private fun handleVanta(status: Status, since: Long) {
        when (status) {
            Status.ON -> {
                if (AppState.vantaStartSaved() == 0L) {
                    AppState.saveVantaStart(if (since > 0) since else System.currentTimeMillis())
                }
            }
            Status.OFF, Status.ERROR -> {
                val start = AppState.vantaStartSaved()
                if (start > 0) History.append("vanta", start, System.currentTimeMillis(), 0L, 0L)
                AppState.clearVantaStart()
            }
            else -> Unit
        }
    }

    private fun scheduleAutoOff(context: Context) {
        cancelAutoOff()
        val minutes = AppState.autoOffMinutes.value
        if (minutes <= 0) return
        val delayMs = minutes * 60_000L
        AppState.autoOffAt.value = System.currentTimeMillis() + delayMs
        val task = Runnable {
            AppLog.i("AutoOff", trNow("Автоотключение через $minutes мин", "Auto-off in $minutes min"))
            AppState.autoOffAt.value = 0L
            AetherController.stop(context)
        }
        autoOff = task
        handler.postDelayed(task, delayMs)
    }

    private fun cancelAutoOff() {
        autoOff?.let { handler.removeCallbacks(it) }
        autoOff = null
        AppState.autoOffAt.value = 0L
    }

    private fun cancelRetry() {
        pendingRetry?.let { handler.removeCallbacks(it) }
        pendingRetry = null
    }
}
