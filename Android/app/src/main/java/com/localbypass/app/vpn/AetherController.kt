package com.localbypass.app.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.localbypass.app.state.AppState

/** Единая точка запуска и остановки Aether. */
object AetherController {

    fun start(context: Context) {
        // Сервис уже работает (например, после открытия приложения): не запускаем второй раз, только синхронизируем статус
        if (ServiceSync.aetherProcessRunning(context) && ServiceSync.vpnTransportActive(context)) {
            ServiceSync.refresh(context)
            return
        }
        val intent = Intent(context, AetherVpnService::class.java)
            .putExtra(AetherVpnService.EXTRA_ARGS, AppState.activeConfig().args)
            .putExtra(AetherVpnService.EXTRA_DNS, AppState.dns.value)
            .putStringArrayListExtra(AetherVpnService.EXTRA_BYPASS, ArrayList(AppState.bypassApps.value))
        // startForegroundService есть с Android 8 (API 26); на Android 5–7 — обычный запуск сервиса
        if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
    }

    fun stop(context: Context) {
        context.startService(Intent(context, AetherVpnService::class.java).setAction(AetherVpnService.ACTION_STOP))
    }

    /** true, если пользователь уже подтвердил VPN-разрешение Android. */
    fun isVpnPrepared(context: Context): Boolean = VpnService.prepare(context) == null
}
