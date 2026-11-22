package com.localbypass.app.vpn

import android.content.Context
import com.localbypass.app.core.Services
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status

/**
 * Desktop has no system VPN transport; the process state is the truth. The API
 * mirrors the Android version so the ported screens and autopick stay unchanged.
 */
object ServiceSync {

    fun aetherProcessRunning(context: Context): Boolean = Services.aetherBusy()

    fun vpnTransportActive(context: Context): Boolean = Services.aetherOn()

    fun otherVpnActive(context: Context): Boolean = false

    fun vantaRunning(context: Context): Boolean = Services.vantaBusy()

    fun refresh(context: Context) {
        Services.refresh()
        if (!Services.aetherOn() && AppState.aether.value == Status.ON) {
            AppState.onStatus(com.localbypass.app.state.StatusBus.KIND_AETHER, Status.OFF, null, 0L)
        }
    }
}
