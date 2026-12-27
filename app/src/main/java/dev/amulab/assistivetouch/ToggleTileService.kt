package dev.amulab.assistivetouch

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class ToggleTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = Prefs(this)
        prefs.enabled = !prefs.enabled
        AssistiveTouchService.instance?.refreshOverlay()
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (Prefs(this).enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
