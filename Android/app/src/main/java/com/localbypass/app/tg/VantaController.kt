package com.localbypass.app.tg

import android.content.Context
import android.content.Intent
import com.localbypass.app.state.AppState

object VantaController {
    fun start(context: Context) {
        context.startForegroundService(
            Intent(context, VantaProxyService::class.java)
                .putExtra(VantaProxyService.EXTRA_DC, AppState.dcIp.value)
        )
    }

    fun stop(context: Context) {
        context.startService(Intent(context, VantaProxyService::class.java).setAction(VantaProxyService.ACTION_STOP))
    }
}
