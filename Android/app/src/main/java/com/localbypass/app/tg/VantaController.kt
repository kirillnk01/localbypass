package com.localbypass.app.tg

import android.content.Context
import android.content.Intent
import com.localbypass.app.state.AppState

object VantaController {
    fun start(context: Context) {
        val intent = Intent(context, VantaProxyService::class.java)
            .putExtra(VantaProxyService.EXTRA_DC, AppState.dcIp.value)
        // startForegroundService есть с Android 8 (API 26); на Android 5–7 обычный запуск сервиса
        if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
    }

    fun stop(context: Context) {
        context.startService(Intent(context, VantaProxyService::class.java).setAction(VantaProxyService.ACTION_STOP))
    }
}
