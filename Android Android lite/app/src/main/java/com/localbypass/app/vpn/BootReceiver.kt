package com.localbypass.app.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.tg.VantaController

/** Автозапуск после перезагрузки, если включён в настройках. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!AppState.autostart.value) return
        try {
            if (AetherController.isVpnPrepared(context)) AetherController.start(context)
        } catch (e: Exception) {
            AppLog.e("Boot", "Aether не запущен: ${e.message}")
        }
        try {
            VantaController.start(context)
        } catch (e: Exception) {
            // Android может запретить запуск службы сразу после загрузки. Это не критично.
            AppLog.e("Boot", "Vanta не запущен: ${e.message}")
        }
    }
}
