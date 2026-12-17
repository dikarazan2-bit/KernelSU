package me.weishu.kernelsu

import android.content.ComponentName
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import me.weishu.kernelsu.ui.util.TuningSignal
import me.weishu.kernelsu.ui.viewmodel.bypassIntent
import me.weishu.kernelsu.ui.viewmodel.tuningCommand
import me.weishu.kernelsu.ui.viewmodel.tuningMutex
import me.weishu.kernelsu.ui.viewmodel.tuningStatus

class BypassChargingTileService : TileService() {
    private val scope = MainScope()

    override fun onTileAdded() {
        super.onTileAdded()
        requestListeningState(this, ComponentName(this, BypassChargingTileService::class.java))
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileState(toggle = false)
    }

    override fun onClick() {
        super.onClick()
        updateTileState(toggle = true)
    }

    private suspend fun readState(): Int {
        val status = tuningStatus()
        if (status["bypass_supported"] != "1") return Tile.STATE_UNAVAILABLE
        return when (status.bypassIntent()) {
            true -> Tile.STATE_ACTIVE
            false -> Tile.STATE_INACTIVE
            null -> Tile.STATE_UNAVAILABLE
        }
    }

    private fun updateTileState(toggle: Boolean) {
        scope.launch {
            tuningMutex.withLock {
                var state = Tile.STATE_UNAVAILABLE
                try {
                    state = readState()
                    if (toggle && state != Tile.STATE_UNAVAILABLE) {
                        val value = if (state == Tile.STATE_ACTIVE) 0 else 1
                        tuningCommand("bypass $value")
                        TuningSignal.notifyChanged()
                        state = Tile.STATE_UNAVAILABLE
                        state = readState()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (toggle) Toast.makeText(this@BypassChargingTileService, e.message, Toast.LENGTH_LONG).show()
                }
                qsTile?.let {
                    it.state = state
                    it.updateTile()
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
