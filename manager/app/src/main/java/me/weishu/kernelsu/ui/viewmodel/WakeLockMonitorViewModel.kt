package me.weishu.kernelsu.ui.viewmodel

import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.data.wakelocks.WakeGroup
import me.weishu.kernelsu.data.wakelocks.WakeLockMonitor
import me.weishu.kernelsu.data.wakelocks.WakeLockStatsStore
import me.weishu.kernelsu.data.wakelocks.WakeMeasurement
import me.weishu.kernelsu.data.wakelocks.WakeSnapshot
import me.weishu.kernelsu.ksuApp

internal data class WakeLockMonitorUiState(
    val enabled: Boolean,
    val busy: Boolean = false,
    // No key: not sampled yet. Null value: source did not return usable counters.
    val samples: Map<WakeGroup, WakeMeasurement?> = emptyMap(),
    val kernelTotals: WakeSnapshot? = null,
    val appNames: Map<Int, String> = emptyMap(),
)

internal class WakeLockMonitorViewModel : ViewModel() {
    private val store = WakeLockStatsStore(ksuApp)
    private val state = MutableStateFlow(WakeLockMonitorUiState(store.enabled))
    val uiState = state.asStateFlow()
    private val generation = MutableStateFlow(0L)
    private val refreshes = Channel<Unit>(Channel.CONFLATED)
    private val reads = Mutex()

    fun setEnabled(enabled: Boolean) {
        store.reset(enabled)
        state.value = WakeLockMonitorUiState(enabled)
        generation.value++
    }

    fun reset() {
        if (state.value.enabled) setEnabled(true)
    }

    fun refresh() {
        if (state.value.enabled && !state.value.busy) refreshes.trySend(Unit)
    }

    // Called directly in repeatOnLifecycle, never launched in the longer-lived viewModelScope.
    suspend fun monitor(): Unit = generation.collectLatest { token ->
        if (!state.value.enabled) return@collectLatest
        reads.withLock {
            val boot = withContext(Dispatchers.IO) { store.boot }
            var nextBattery = 0L
            refreshes.tryReceive()
            try {
                while (currentCoroutineContext().isActive && token == generation.value) {
                    state.value = state.value.copy(busy = true)
                    val start = SystemClock.elapsedRealtime()
                    val kernel = withContext(Dispatchers.IO) { WakeLockMonitor.kernel() }
                    if (token != generation.value) break
                    publish(WakeGroup.Kernel, kernel, boot)
                    if (start >= nextBattery) {
                        val battery = withContext(Dispatchers.IO) { WakeLockMonitor.battery() }
                        if (token != generation.value) break
                        publish(WakeGroup.Apps, battery[WakeGroup.Apps], boot)
                        publish(WakeGroup.Reasons, battery[WakeGroup.Reasons], boot)
                        nextBattery = start + 30_000L
                    }
                    state.value = state.value.copy(busy = false)
                    val wait = (start + 5_000L - SystemClock.elapsedRealtime()).coerceAtLeast(1L)
                    if (withTimeoutOrNull(wait) { refreshes.receive() } != null) nextBattery = 0L
                }
            } finally {
                state.value = state.value.copy(busy = false)
            }
        }
    }

    private suspend fun publish(group: WakeGroup, snapshot: WakeSnapshot?, boot: String) {
        currentCoroutineContext().ensureActive()
        val sample = snapshot?.let { store.sample(group, it, SystemClock.elapsedRealtime(), boot) }
        val previous = state.value
        val names = if (group == WakeGroup.Apps && sample != null) {
            withContext(Dispatchers.IO) {
                val pm = ksuApp.packageManager
                val uids = sample.rows.mapNotNull { it.uid }.distinct()
                buildMap {
                    for (uid in uids) {
                        ensureActive()
                        val name = previous.appNames[uid] ?: resolveApp(pm, uid)
                        if (name != null) put(uid, name)
                    }
                }
            }
        } else previous.appNames
        currentCoroutineContext().ensureActive()
        if (state.value !== previous) return
        state.value = previous.copy(
            samples = previous.samples + (group to sample),
            kernelTotals = if (group == WakeGroup.Kernel) snapshot else previous.kernelTotals,
            appNames = names,
        )
    }

    private fun resolveApp(pm: PackageManager, uid: Int): String? = try {
        pm.getPackagesForUid(uid)?.singleOrNull()?.let { pkg ->
            val app = pm.getApplicationInfo(pkg, 0)
            if (app.uid == uid) "${app.loadLabel(pm)} · $pkg" else null
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
