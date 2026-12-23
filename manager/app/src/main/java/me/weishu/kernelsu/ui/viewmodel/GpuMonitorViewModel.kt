package me.weishu.kernelsu.ui.viewmodel

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.weishu.kernelsu.data.gpu.GpuLiveState
import me.weishu.kernelsu.data.gpu.GpuMonitor
import me.weishu.kernelsu.data.gpu.GpuSample
import me.weishu.kernelsu.data.gpu.GpuWindow
import me.weishu.kernelsu.data.gpu.record

@Immutable
data class GpuMonitorUiState(
    val live: GpuLiveState = GpuLiveState(),
    val liveLoaded: Boolean = false,
    val history: List<GpuSample> = emptyList(),
    val window: GpuWindow = GpuWindow.ONE,
    /** True while a min/max frequency write is in flight. */
    val limitsBusy: Boolean = false,
)

/**
 * GPU tab state. The screen calls [refresh] only while it is resumed, so the
 * usage graph reflects the time the tab was actually being watched and the
 * app costs nothing in the background.
 */
class GpuMonitorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GpuMonitorUiState())
    val uiState: StateFlow<GpuMonitorUiState> = _uiState.asStateFlow()

    suspend fun refresh() {
        val live = GpuMonitor.readLive()
        val sample = GpuSample(SystemClock.elapsedRealtime(), live.busyPercent, live.curFreqKhz)
        _uiState.update { it.copy(live = live, liveLoaded = true, history = it.history.record(sample)) }
    }

    fun selectWindow(window: GpuWindow) {
        _uiState.update { it.copy(window = window) }
    }

    fun clearHistory() {
        _uiState.update { it.copy(history = emptyList()) }
    }

    fun lowerMinFreq() = stepLimit(min = true, direction = -1)

    fun raiseMinFreq() = stepLimit(min = true, direction = 1)

    fun lowerMaxFreq() = stepLimit(min = false, direction = -1)

    fun raiseMaxFreq() = stepLimit(min = false, direction = 1)

    /**
     * Moves one slot along the GPU's advertised frequency ladder. The other
     * limit follows when the step would cross it, so the pair always stays
     * valid and the kernel never rejects the write.
     */
    private fun stepLimit(min: Boolean, direction: Int) {
        val state = _uiState.value
        if (state.limitsBusy) return
        val live = state.live
        val currentMin = live.minFreqKhz ?: return
        val currentMax = live.maxFreqKhz ?: return
        val ladder = live.frequenciesKhz.ifEmpty { listOf(currentMin, currentMax) }
            .distinct()
            .sorted()
        val current = if (min) currentMin else currentMax
        val target = nextStep(ladder, current, direction) ?: return

        var nextMin = currentMin
        var nextMax = currentMax
        if (min) {
            nextMin = target
            if (nextMin > nextMax) nextMax = nextMin
        } else {
            nextMax = target
            if (nextMax < nextMin) nextMin = nextMax
        }
        applyLimits(nextMin, nextMax)
    }

    private fun nextStep(ladder: List<Long>, current: Long, direction: Int): Long? {
        if (ladder.isEmpty()) return null
        val exact = ladder.indexOf(current)
        val index = if (exact >= 0) {
            exact
        } else {
            val upper = ladder.indexOfFirst { it >= current }
            if (upper < 0) ladder.lastIndex else upper
        }
        val next = (index + direction).coerceIn(0, ladder.lastIndex)
        if (next == index) return null
        return ladder[next]
    }

    private fun applyLimits(minKhz: Long, maxKhz: Long) {
        if (_uiState.value.limitsBusy) return
        _uiState.update { it.copy(limitsBusy = true) }
        viewModelScope.launch {
            try {
                val actual = GpuMonitor.setFrequencyLimits(minKhz, maxKhz) ?: return@launch
                _uiState.update {
                    it.copy(live = it.live.copy(minFreqKhz = actual.minKhz, maxFreqKhz = actual.maxKhz))
                }
            } finally {
                _uiState.update { it.copy(limitsBusy = false) }
            }
        }
    }
}
