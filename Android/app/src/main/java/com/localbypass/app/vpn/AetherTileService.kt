package com.localbypass.app.vpn

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.localbypass.app.MainActivity
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status

/** Плитка быстрых настроек: включает и выключает Aether без открытия приложения. */
class AetherTileService : TileService() {

    override fun onStartListening() {
        refresh()
    }

    override fun onClick() {
        val status = AppState.aether.value
        when {
            status == Status.ON || status == Status.STARTING -> AetherController.stop(this)
            status == Status.STOPPING -> Unit
            AetherController.isVpnPrepared(this) -> AetherController.start(this)
            else -> startActivityAndCollapse(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(MainActivity.EXTRA_REQUEST_VPN, true)
            )
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.label = "Aether"
        tile.state = if (AppState.aether.value == Status.ON) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
