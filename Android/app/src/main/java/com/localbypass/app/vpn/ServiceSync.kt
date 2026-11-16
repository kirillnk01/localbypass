package com.localbypass.app.vpn

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import com.localbypass.app.state.AppState
import com.localbypass.app.state.History
import com.localbypass.app.state.Status
import com.localbypass.app.state.StatusBus
import com.localbypass.app.tg.VantaProxyService

/**
 * Восстанавливает статус, когда основной процесс выгружен, а сервисы продолжают работать.
 * Время старта и счётчики трафика берутся из сохранённого сеанса, поэтому таймер не сбрасывается.
 */
object ServiceSync {

    fun aetherProcessRunning(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager ?: return false
        return am.runningAppProcesses?.any { it.processName == context.packageName + ":aether" } == true
    }

    // activeNetwork есть с Android 6 (API 23); на Android 5 берём тип активной сети (TYPE_VPN, API 21)
    @Suppress("DEPRECATION")
    fun vpnTransportActive(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager ?: return false
        if (android.os.Build.VERSION.SDK_INT < 23) {
            return cm.activeNetworkInfo?.type == ConnectivityManager.TYPE_VPN
        }
        val net = cm.activeNetwork ?: return false
        return cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    }

    /** Активно VPN, запущенное не нами. Android заменит его при включении Aether. */
    fun otherVpnActive(context: Context): Boolean =
        vpnTransportActive(context) && !aetherProcessRunning(context)

    fun vantaRunning(context: Context): Boolean = VantaProxyService.running

    fun refresh(context: Context) {
        val now = System.currentTimeMillis()
        val procRunning = aetherProcessRunning(context)
        // Транспорт VPN может не определяться сразу, поэтому признак сеанса тоже считаем
        val aetherOn = procRunning && (vpnTransportActive(context) || AppState.aetherSession() != null)
        val current = AppState.aether.value

        if (!procRunning) {
            // Процесс погиб, не успев записать конец сеанса: записываем его сейчас
            AppState.aetherSession()?.let { s ->
                val uid = Process.myUid()
                val rx = (TrafficStats.getUidRxBytes(uid) - s[1]).coerceAtLeast(0L)
                val tx = (TrafficStats.getUidTxBytes(uid) - s[2]).coerceAtLeast(0L)
                History.append("aether", s[0], now, rx, tx)
                AppState.clearAetherSession()
            }
        }

        if (aetherOn && current != Status.ON && current != Status.STOPPING) {
            val since = AppState.aetherSession()?.get(0) ?: now
            AppState.onStatus(StatusBus.KIND_AETHER, Status.ON, null, since)
        } else if (!procRunning && current == Status.ON) {
            AppState.onStatus(StatusBus.KIND_AETHER, Status.OFF, null, 0L)
        }

        val vantaOn = vantaRunning(context)
        if (vantaOn && AppState.vanta.value != Status.ON) {
            val since = AppState.vantaStartSaved().takeIf { it > 0 } ?: now
            AppState.onStatus(StatusBus.KIND_VANTA, Status.ON, null, since)
        } else if (!vantaOn && AppState.vanta.value == Status.ON) {
            AppState.onStatus(StatusBus.KIND_VANTA, Status.OFF, null, 0L)
        }
    }
}
