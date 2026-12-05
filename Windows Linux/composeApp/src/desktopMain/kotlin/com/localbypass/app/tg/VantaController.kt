package com.localbypass.app.tg

import android.content.Context
import com.localbypass.app.core.Services

/** Vanta is the bundled TGWSproxy Python process on desktop. */
object VantaController {

    fun start(context: Context) {
        Services.startVanta()
    }

    fun stop(context: Context) {
        Services.stopVanta()
    }
}
