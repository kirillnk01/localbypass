package com.localbypass.app.vpn

import android.content.Context
import com.localbypass.app.core.Services

/** Aether is a managed `dop/ciadpi` process on desktop. */
object AetherController {

    fun start(context: Context) {
        ProbeController.stop(context)
        Services.startAether()
    }

    fun stop(context: Context) {
        Services.stopAether()
    }
}
