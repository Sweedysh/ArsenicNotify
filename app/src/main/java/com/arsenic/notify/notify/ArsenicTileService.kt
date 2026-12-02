package com.arsenic.notify.notify

import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.arsenic.notify.R
import com.arsenic.notify.graph
import kotlinx.coroutines.launch

/**
 * Tuile des réglages rapides : met Arsenic en pause ou le réactive d'un geste.
 * En pause, plus aucune notification n'est recopiée ni masquée (les originaux restent intacts).
 */
class ArsenicTileService : TileService() {

    private val graph by lazy { applicationContext.graph }
    private val main = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        render(graph.profiles.paused.value)
        graph.appScope.launch {
            graph.profiles.awaitLoaded()
            val paused = graph.profiles.paused.value
            main.post { render(paused) }
        }
    }

    override fun onClick() {
        super.onClick()
        val paused = !graph.profiles.paused.value
        render(paused)
        graph.appScope.launch { graph.profiles.setPaused(paused) }
    }

    private fun render(paused: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = getString(R.string.tile_label)
        tile.subtitle = getString(if (paused) R.string.tile_paused else R.string.tile_active)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_arsenic)
        tile.updateTile()
    }
}
