package me.weishu.kernelsu.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ui.util.DMESG_LINE_LIMIT
import me.weishu.kernelsu.ui.util.DmesgEntry
import me.weishu.kernelsu.ui.util.filterDmesgEntries
import me.weishu.kernelsu.ui.util.parseDmesgEntry
import me.weishu.kernelsu.ui.util.parseDmesgTimestamp
import me.weishu.kernelsu.ui.util.readDmesgLog
import me.weishu.kernelsu.ui.util.readKmsgFlow

private const val LIVE_FLUSH_INTERVAL_MS = 250L

enum class DmesgOrder {
    ASCENDING,
    DESCENDING,
}

data class DmesgUiState(
    val isLoading: Boolean = true,
    val lines: List<DmesgEntry> = emptyList(),
    val filteredLines: List<DmesgEntry> = emptyList(),
    val searchQuery: String = "",
    val order: DmesgOrder = DmesgOrder.ASCENDING,
    val isLiveMode: Boolean = false,
    val failureOnly: Boolean = false,
    val professionalDisplay: Boolean = false,
    val errorMessage: String? = null,
)

class DmesgViewModel(
    private val settingsRepo: SettingsRepository = SettingsRepositoryImpl()
) : ViewModel() {
    private val initialOrder = DmesgOrder.entries.getOrElse(settingsRepo.dmesgSortOrder) { DmesgOrder.ASCENDING }
    private val _uiState = MutableStateFlow(
        DmesgUiState(
            order = initialOrder,
            failureOnly = settingsRepo.dmesgFailureOnly,
            professionalDisplay = settingsRepo.dmesgProfessionalDisplay,
        )
    )
    val uiState: StateFlow<DmesgUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var liveJob: Job? = null

    init {
        loadDmesg()
    }

    fun loadDmesg() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val lines = readDmesgLog().mapIndexed { index, raw -> parseDmesgEntry(raw, index.toLong() + 1) }
                val currentState = _uiState.value
                val filteredLines = filterDmesgEntries(lines, currentState.searchQuery, currentState.order, currentState.failureOnly)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        lines = lines,
                        filteredLines = filteredLines
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message
                    )
                }
            }
        }
    }

    fun setOrder(order: DmesgOrder) {
        settingsRepo.dmesgSortOrder = order.ordinal
        _uiState.update { currentState ->
            val filteredLines = filterDmesgEntries(currentState.lines, currentState.searchQuery, order, currentState.failureOnly)
            currentState.copy(
                order = order,
                filteredLines = filteredLines
            )
        }
    }

    fun setFailureOnly(failureOnly: Boolean) {
        settingsRepo.dmesgFailureOnly = failureOnly
        _uiState.update { currentState ->
            currentState.copy(
                failureOnly = failureOnly,
                filteredLines = filterDmesgEntries(currentState.lines, currentState.searchQuery, currentState.order, failureOnly),
            )
        }
    }

    fun setProfessionalDisplay(professional: Boolean) {
        settingsRepo.dmesgProfessionalDisplay = professional
        _uiState.update { it.copy(professionalDisplay = professional) }
    }

    fun toggleLiveMode() {
        val current = _uiState.value
        if (current.isLiveMode) {
            stopLiveMode()
        } else {
            startLiveMode()
        }
    }

    private fun startLiveMode() {
        liveJob?.cancel()
        _uiState.update { it.copy(isLiveMode = true) }
        liveJob = viewModelScope.launch(Dispatchers.IO) {
            // dmesg -w replays the whole ring buffer first; skip what is already loaded.
            val lastLoaded = _uiState.value.lines.asReversed().firstNotNullOfOrNull { parseDmesgTimestamp(it.text) }
            var skipping = lastLoaded != null
            val pending = ArrayList<String>()
            val flusher = launch {
                while (isActive) {
                    delay(LIVE_FLUSH_INTERVAL_MS)
                    appendLiveLines(synchronized(pending) { pending.toList().also { pending.clear() } })
                }
            }
            try {
                readKmsgFlow().collect { line ->
                    if (skipping) {
                        val ts = parseDmesgTimestamp(line)
                        if (ts == null || ts <= lastLoaded!!) return@collect
                        skipping = false
                    }
                    synchronized(pending) { pending.add(line) }
                }
            } finally {
                flusher.cancel()
            }
            flusher.join()
            appendLiveLines(synchronized(pending) { pending.toList() })
        }
    }

    private fun appendLiveLines(batch: List<String>) {
        if (batch.isEmpty()) return
        _uiState.update { current ->
            var nextSeq = (current.lines.lastOrNull()?.seq ?: 0L) + 1
            val entries = batch.map { parseDmesgEntry(it, nextSeq++) }
            val merged = current.lines + entries
            val newLines = if (merged.size > DMESG_LINE_LIMIT) merged.takeLast(DMESG_LINE_LIMIT) else merged
            current.copy(
                lines = newLines,
                filteredLines = filterDmesgEntries(newLines, current.searchQuery, current.order, current.failureOnly)
            )
        }
    }

    private fun stopLiveMode() {
        liveJob?.cancel()
        _uiState.update { it.copy(isLiveMode = false) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { currentState ->
            val filteredLines = filterDmesgEntries(currentState.lines, query, currentState.order, currentState.failureOnly)
            currentState.copy(
                searchQuery = query,
                filteredLines = filteredLines
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveJob?.cancel()
    }
}
