package com.localbypass.app.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.localbypass.app.state.AppState

object AetherController {
    fun start(context: Context) {
        // Если по какой-то причине зонд автоподбора еще жив — убиваем его
        if (ProbeController.processRunning(context)) {
            ProbeController.stop(context)
        }

        if (ServiceSync.aetherProcessRunning(context) && ServiceSync.vpnTransportActive(context)) {
            ServiceSync.refresh(context)
            return
        }
        val intent = Intent(context, AetherVpnService::class.java)
            .putExtra(AetherVpnService.EXTRA_ARGS, AppState.activeConfig().args)
            .putExtra(AetherVpnService.EXTRA_DNS, AppState.dns.value)
            .putStringArrayListExtra(AetherVpnService.EXTRA_BYPASS, ArrayList(AppState.bypassApps.value))

        if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
    }

    fun stop(context: Context) {
        context.startService(Intent(context, AetherVpnService::class.java).setAction(AetherVpnService.ACTION_STOP))
    }

    fun isVpnPrepared(context: Context): Boolean = VpnService.prepare(context) == null
}