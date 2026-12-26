package app.silentglyph.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.silentglyph.SilentGlyphApp
import app.silentglyph.model.ShieldMode

class QuickShieldTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val controller = (application as SilentGlyphApp).audioController
        controller.cycleShieldMode()
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val mode = (application as SilentGlyphApp).audioController.state.value.shieldMode
        tile.label = "Leak: ${mode.label}"
        tile.state = if (mode == ShieldMode.OFF) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.updateTile()
    }
}
