package me.weishu.kernelsu.ui.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.data.perftop.PerfTopMonitor
import me.weishu.kernelsu.data.perftop.PerfTopProcess

data class PerfTopUiState(
    val processes: List<PerfTopProcess> = emptyList(),
    val loaded: Boolean = false,
    val unavailable: Boolean = false,
)

class PerfTopViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PerfTopUiState())
    val uiState = _uiState.asStateFlow()
    private val refreshes = Channel<Unit>(Channel.CONFLATED)
    private val session = Mutex()

    fun refresh() {
        refreshes.trySend(Unit)
    }

    // The caller owns cancellation. A blocking root job can finish after pause, but cannot
    // publish stale data or overlap the next session. Never average over a paused interval.
    suspend fun poll(intervalSeconds: Int) = withContext(Dispatchers.IO) {
        session.withLock {
            val monitor = PerfTopMonitor()
            while (isActive) {
                val started = SystemClock.elapsedRealtime()
                refreshes.tryReceive()
                val processes = monitor.read()
                currentCoroutineContext().ensureActive()
                _uiState.value = PerfTopUiState(processes.orEmpty(), loaded = true, unavailable = processes == null)
                val remaining = intervalSeconds * 1000L - (SystemClock.elapsedRealtime() - started)
                withTimeoutOrNull(remaining.coerceAtLeast(250L)) { refreshes.receive() }
            }
        }
    }
}
