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
        controller.toggleEngine()
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val state = (application as SilentGlyphApp).audioController.state.value
        val mode = state.shieldMode
        tile.label = if (state.engineEnabled) "SILENT(0): ${mode.label}" else "SILENT(0): выключен"
        tile.state = if (!state.engineEnabled || mode == ShieldMode.OFF) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.updateTile()
    }
}
