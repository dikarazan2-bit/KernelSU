package me.weishu.kernelsu.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.screen.tuning.CgroupState
import me.weishu.kernelsu.ui.screen.tuning.MemoryState
import me.weishu.kernelsu.ui.screen.tuning.NetworkState
import me.weishu.kernelsu.ui.screen.tuning.SchedulerState
import me.weishu.kernelsu.ui.screen.tuning.ThermalAppMapping
import me.weishu.kernelsu.ui.screen.tuning.ZramState
import me.weishu.kernelsu.ui.util.TuningSignal
import me.weishu.kernelsu.ui.util.execKsudCommand
import me.weishu.kernelsu.ui.util.getRootShell

data class ThermalProfile(val index: Int, val name: String)

data class TuningUiState(
    val isLoading: Boolean = true,
    val isApplying: Boolean = false,
    val thermalSupported: Boolean = false,
    val thermalCurrent: Int = -1,
    val thermalIndex: Int = -1,
    val chargeCurrentSupported: Boolean = false,
    val chargeWritable: Boolean = false,
    val chargeCurrent: Long = 0L,
    val chargeLimitSupported: Boolean = false,
    val chargeLimitEnabled: Boolean = false,
    val chargeLimitPercent: Int = 80,
    val batteryCapacity: Int = -1,
    val bypassSupported: Boolean = false,
    val bypassCurrent: Boolean = false,
    val bypassEnabled: Boolean = false,
    val profiles: List<ThermalProfile> = emptyList(),
    val thermalApps: List<ThermalAppMapping> = emptyList(),
    val scheduler: SchedulerState = SchedulerState(),
    val cgroups: List<CgroupState> = emptyList(),
    val persist: Boolean = true,
    val network: NetworkState = NetworkState(),
    val memory: MemoryState = MemoryState(),
    val physicalDensity: Int = 0,
    val densityOverride: Int? = null,
    val errorMessage: String? = null,
    val zram: ZramState = ZramState(),
)

// Both tuning screens and the QS tile update the same ksud configuration.
internal val tuningMutex = Mutex()

internal suspend fun tuningCommand(args: String): String {
    val result = execKsudCommand("tuning $args")
    check(result.isSuccess) {
        val reason = result.err.ifBlank { result.out }.trim().ifBlank { "exit ${result.code}" }
        "tuning $args: $reason"
    }
    return result.out
}

private fun parseEntries(output: String): Map<String, String> = output.lineSequence()
    .filter { it.indexOf('=') > 0 }
    .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }

internal suspend fun tuningStatus(): Map<String, String> = parseEntries(tuningCommand("status")).also {
    check(it["persist"] in listOf("0", "1")) { "Invalid tuning status" }
}

internal fun Map<String, String>.bypassIntent(): Boolean? =
    listOf("bypass_enabled", "bypass_saved", "bypass_current").firstNotNullOfOrNull { key ->
        when (get(key)) {
            "1" -> true
            "0" -> false
            else -> null
        }
    }

private fun Map<String, String>.toTuningState(): TuningUiState {
    fun flag(key: String, default: Boolean = false) = get(key)?.let { it == "1" } ?: default
    fun int(key: String, default: Int = 0) = get(key)?.toIntOrNull() ?: default
    fun options(key: String) = get(key).orEmpty().split(Regex("[,\\s]+"))
        .filter { it.isNotEmpty() }.distinct()

    val current = int("thermal_current", -1)
    val cgroups = listOf("background", "top-app", "foreground").mapNotNull { name ->
        val prefix = "cgroup_${name}_"
        val supported = flag("${prefix}supported")
        val min = flag("${prefix}uclamp_min_supported", supported)
        val max = flag("${prefix}uclamp_max_supported", supported)
        val shares = flag("${prefix}shares_supported", supported)
        if (!min && !max && !shares) return@mapNotNull null
        CgroupState(
            name = name,
            uclampMinSupported = min,
            uclampMin = get("${prefix}uclamp_min")?.toFloatOrNull()?.toInt()?.coerceIn(0, 100) ?: 0,
            uclampMaxSupported = max,
            uclampMax = get("${prefix}uclamp_max")?.toFloatOrNull()?.toInt()?.coerceIn(0, 100) ?: 100,
            sharesSupported = shares,
            shares = int("${prefix}shares", 1024),
        )
    }
    val mglruRaw = get("mem_mglru_raw").orEmpty()
    val mglru = flag("mem_mglru_supported", mglruRaw.isNotBlank())
    val diskSize = get("zram_disksize")?.toLongOrNull() ?: 0L
    return TuningUiState(
        isLoading = false,
        persist = flag("persist"),
        thermalSupported = flag("thermal_supported"),
        thermalCurrent = current,
        thermalIndex = int("thermal_saved", -1).takeIf { it >= 0 } ?: current,
        chargeCurrentSupported = flag("charge_current_supported"),
        chargeCurrent = get("charge_current")?.toLongOrNull() ?: 0L,
        chargeWritable = flag("charge_writable"),
        chargeLimitSupported = flag("charge_limit_supported"),
        chargeLimitEnabled = flag("charge_limit_enabled"),
        chargeLimitPercent = int("charge_limit_percent", 80).coerceIn(70, 100),
        batteryCapacity = int("battery_capacity", -1),
        bypassSupported = flag("bypass_supported"),
        bypassCurrent = flag("bypass_current"),
        bypassEnabled = bypassIntent() ?: false,
        scheduler = SchedulerState(
            skipHeadroomSupported = flag("sched_supported"),
            skipHeadroom = int("sched_skip_headroom", 1),
            peltMultiplierSupported = flag("sched_pelt_multiplier_supported"),
            peltMultiplier = int("sched_pelt_multiplier"),
            hrScalingSupported = flag("sched_hr_scaling_supported"),
            hrScaling = int("sched_hr_scaling"),
            boostHrLpSupported = flag("sched_boost_hr_lp_supported"),
            boostHrLp = int("sched_boost_hr_lp"),
            boostHrBigSupported = flag("sched_boost_hr_big_supported"),
            boostHrBig = int("sched_boost_hr_big"),
            boostHrPrimeSupported = flag("sched_boost_hr_prime_supported"),
            boostHrPrime = int("sched_boost_hr_prime"),
        ),
        cgroups = cgroups,
        network = NetworkState(
            tcpAvailable = options("tcp_available"),
            tcpCurrent = get("tcp_current").orEmpty(),
            qdiscCurrent = get("qdisc_current").orEmpty(),
        ),
        memory = MemoryState(
            swappinessSupported = flag("mem_swappiness_supported", containsKey("mem_swappiness")),
            swappinessRo = flag("mem_swappiness_ro", true),
            swappiness = int("mem_swappiness", 60),
            vfsSupported = flag("mem_vfs_cache_supported"),
            vfsCache = int("mem_vfs_cache", 100),
            kcompressdSupported = flag("mem_kcompressd_supported"),
            kcompressd = int("mem_kcompressd", 24),
            mglruSupported = mglru,
            mglruRaw = mglruRaw.ifBlank { "0x0000" },
            mglruEnabled = flag("mem_mglru_enabled"),
            mglruTtlSupported = flag("mem_mglru_ttl_supported", mglru),
            mglruTtl = int("mem_mglru_ttl", 1000),
        ),
        zram = ZramState(
            supported = flag("zram_supported"),
            disksize = diskSize,
            sizeGb = get("zram_size_gb")?.toLongOrNull() ?: (diskSize shr 30),
            compCurrent = get("zram_comp_current").orEmpty(),
            compAvailable = options("zram_comp_available"),
            swapActive = flag("zram_swap_active"),
        ),
    )
}

private suspend fun densityCommand(command: String): String = withContext(Dispatchers.IO) {
    val result = getRootShell(true).newJob().add(command).to(ArrayList<String>(), ArrayList<String>()).exec()
    check(result.isSuccess) { "$command: ${result.err.joinToString(" ").ifBlank { "exit ${result.code}" }}" }
    result.out.joinToString("\n")
}

class TuningViewModel : ViewModel() {
    private var confirmed = TuningUiState()
    private val _uiState = MutableStateFlow(confirmed)
    val uiState: StateFlow<TuningUiState> = _uiState.asStateFlow()
    private var pendingWrites = 0
    private var writeError: String? = null

    // Per-control settling jobs. Rapid toggles of the same control cancel the
    // pending write and reschedule 1s out, so we never push a new value into
    // a sysfs node while the previous transition is still settling — that
    // was the old behaviour removed by the reconcile rewrite, and its
    // absence reads as toggles "bouncing back".
    private val applyJobs = mutableMapOf<String, Job>()

    // Bumped whenever a refresh is requested while writes are in flight; the
    // batch-end readback consumes it, and a refresh arriving afterwards
    // (e.g. from the QS tile) re-runs instead of being silently dropped.
    private var refreshGeneration = 0L

    // Settled by whichever completion path runs first (normal completion
    // under the mutex, or cancellation of a still-delayed job) so
    // pendingWrites decrements exactly once per tap.
    private class WriteSlot { var settled = false }

    init {
        viewModelScope.launch {
            TuningSignal.changes.collect { refresh() }
        }
    }

    private suspend fun <T> attempt(writing: Boolean = false, block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val message = e.message ?: e.toString()
        if (writing) writeError = message
        _uiState.value = _uiState.value.copy(errorMessage = writeError ?: message)
        null
    }

    fun refresh() {
        refreshGeneration++
        viewModelScope.launch {
            tuningMutex.withLock {
                if (pendingWrites == 0) {
                    _uiState.value = _uiState.value.copy(errorMessage = writeError)
                    refreshInternal()
                }
                // else: dropped here, but the batch-end readback in apply()
                // re-checks the generation and refreshes again if needed.
            }
        }
    }

    private suspend fun refreshInternal() {
        val status = attempt { tuningStatus().toTuningState() }
        val profiles = confirmed.profiles.ifEmpty {
            attempt {
                parseEntries(tuningCommand("list")).mapNotNull { (key, name) ->
                    val index = key.toIntOrNull() ?: return@mapNotNull null
                    if (index < 0 || name.isBlank()) null else ThermalProfile(index, name)
                }.also { check(it.isNotEmpty()) { "No tuning profiles available" } }
            }.orEmpty()
        }
        val apps = attempt {
            parseEntries(tuningCommand("app-thermal-list")).mapNotNull { (key, value) ->
                val uid = key.toIntOrNull() ?: return@mapNotNull null
                val index = value.toIntOrNull() ?: return@mapNotNull null
                ThermalAppMapping(uid, index)
            }.sortedBy { it.uid }
        }
        val density = attempt { densityCommand("wm density") }
        fun dpi(label: String) = Regex("$label density:\\s*(\\d+)")
            .find(density.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
        confirmed = (status ?: confirmed).copy(
            isLoading = false,
            profiles = profiles,
            thermalApps = apps ?: confirmed.thermalApps,
            physicalDensity = dpi("Physical") ?: confirmed.physicalDensity,
            densityOverride = if (density == null) confirmed.densityOverride else dpi("Override"),
        )
        // A tap while reads were suspended belongs to the next batch, not this snapshot.
        if (pendingWrites == 0) _uiState.value = confirmed.copy(errorMessage = _uiState.value.errorMessage)
    }

    // Preview immediately on Main, but settle writes per control: rapid
    // toggles of the same control coalesce into one execution 1s after the
    // last tap. A job cancelled before it acquires the mutex hands its
    // pendingWrites slot to the replacing tap instead of stranding it.
    private fun apply(args: String, preview: (TuningUiState) -> TuningUiState = { it }) {
        if (pendingWrites == 0) writeError = null
        _uiState.value = preview(_uiState.value).copy(isApplying = true, errorMessage = writeError)
        pendingWrites++
        val key = args.substringBefore(' ')
        val slot = WriteSlot()
        val job = viewModelScope.launch {
            try {
                delay(1000L)
                tuningMutex.withLock {
                    attempt(writing = true) {
                        if (args.startsWith("wm density ")) {
                            densityCommand(args)
                        } else {
                            tuningCommand(args)
                            if (args.startsWith("app-thermal")) TuningSignal.notifyChanged()
                        }
                    }
                    synchronized(slot) { slot.settled = true }
                    pendingWrites--
                    if (pendingWrites == 0) {
                        val generation = refreshGeneration
                        refreshInternal()
                        // A refresh requested mid-batch was dropped by
                        // refresh(); if a newer one arrived during the
                        // readback, run it now instead of losing it.
                        if (refreshGeneration != generation) refreshInternal()
                    }
                }
            } catch (e: CancellationException) {
                // Cancelled while still settling (before the mutex): settle
                // the slot here unless the write path already did.
                val settle = synchronized(slot) {
                    if (slot.settled) false else { slot.settled = true; true }
                }
                if (settle) pendingWrites--
                throw e
            }
        }
        val previous = applyJobs[key]
        if (previous != null && previous.isActive) previous.cancel()
        applyJobs[key] = job
    }

    fun selectThermal(index: Int) {
        if (index >= 0) apply("thermal $index") { it.copy(thermalIndex = index) }
    }

    fun setAppThermal(uid: Int, index: Int) = apply("app-thermal $uid $index")
    fun removeAppThermal(uid: Int) = apply("app-thermal-remove $uid")

    private fun Boolean.bit() = if (this) 1 else 0

    fun setChargeWritable(enabled: Boolean) = apply("charge-writable ${enabled.bit()}") {
        it.copy(chargeWritable = enabled)
    }

    fun setChargeCurrent(valueUa: Long) {
        val value = valueUa.coerceIn(1_000_000L, 15_000_000L)
        apply("charge-current $value") { it.copy(chargeCurrent = value) }
    }

    fun setChargeLimitEnabled(enabled: Boolean) = apply("charge-limit-toggle ${enabled.bit()}") {
        it.copy(chargeLimitEnabled = enabled)
    }

    fun setChargeLimitPercent(value: Int) {
        val percent = value.coerceIn(70, 100)
        apply("charge-limit $percent") { it.copy(chargeLimitPercent = percent) }
    }

    fun setBypass(enabled: Boolean) = apply("bypass ${enabled.bit()}") { it.copy(bypassEnabled = enabled) }
    fun setPersist(enabled: Boolean) = apply("persist ${enabled.bit()}") { it.copy(persist = enabled) }

    fun setDensity(value: Int) {
        val density = value.coerceIn(240, 1200)
        apply("wm density $density") { it.copy(densityOverride = density) }
    }

    fun resetDensity() = apply("wm density reset") { it.copy(densityOverride = null) }

    fun setSkipHeadroom(enabled: Boolean) = apply("sched-skip-headroom ${(!enabled).bit()}") {
        it.copy(scheduler = it.scheduler.copy(skipHeadroom = (!enabled).bit()))
    }

    fun setPeltMultiplier(enabled: Boolean) = apply("sched-pelt-multiplier ${enabled.bit()}") {
        it.copy(scheduler = it.scheduler.copy(peltMultiplier = enabled.bit()))
    }

    fun setHrScaling(enabled: Boolean) = apply("sched-hr-scaling ${enabled.bit()}") {
        it.copy(scheduler = it.scheduler.copy(hrScaling = enabled.bit()))
    }

    fun setBoostHrLp(value: Int) {
        val v = value.coerceIn(-50, 100)
        apply("sched-boost-hr-lp $v") { it.copy(scheduler = it.scheduler.copy(boostHrLp = v)) }
    }

    fun setBoostHrBig(value: Int) {
        val v = value.coerceIn(-50, 100)
        apply("sched-boost-hr-big $v") { it.copy(scheduler = it.scheduler.copy(boostHrBig = v)) }
    }

    fun setBoostHrPrime(value: Int) {
        val v = value.coerceIn(-50, 30)
        apply("sched-boost-hr-prime $v") { it.copy(scheduler = it.scheduler.copy(boostHrPrime = v)) }
    }

    private fun setCgroup(group: CgroupState, key: String, value: Int) {
        apply("cgroup ${group.name} $key $value") { state ->
            state.copy(cgroups = state.cgroups.map { if (it.name == group.name) group else it })
        }
    }

    fun setCgroupUclampMin(name: String, value: Int) {
        val cg = uiState.value.cgroups.find { it.name == name && it.uclampMinSupported } ?: return
        val v = value.coerceIn(cg.minRange)
        setCgroup(cg.copy(uclampMin = v), "uclamp_min", v)
    }

    fun setCgroupUclampMax(name: String, value: Int) {
        val cg = uiState.value.cgroups.find { it.name == name && it.uclampMaxSupported } ?: return
        val v = value.coerceIn(cg.maxRange)
        setCgroup(cg.copy(uclampMax = v), "uclamp_max", v)
    }

    fun setCgroupShares(name: String, value: Int) {
        val cg = uiState.value.cgroups.find { it.name == name && it.sharesSupported } ?: return
        val v = value.coerceIn(1024, 20480)
        setCgroup(cg.copy(shares = v), "shares", v)
    }

    private val optionName = Regex("[a-zA-Z0-9_.-]+")

    fun setTcpCongestion(value: String) {
        if (!optionName.matches(value) || value !in uiState.value.network.tcpAvailable) return
        apply("tcp-congestion $value") { it.copy(network = it.network.copy(tcpCurrent = value)) }
    }

    fun setQdisc(value: String) {
        if (!optionName.matches(value) || value !in uiState.value.network.qdiscs) return
        apply("qdisc $value") { it.copy(network = it.network.copy(qdiscCurrent = value)) }
    }

    fun setSwappiness(value: Int) {
        val v = value.coerceIn(0, 100)
        apply("swappiness $v") { it.copy(memory = it.memory.copy(swappiness = v)) }
    }

    fun setVfsCache(value: Int) {
        val v = value.coerceIn(0, 1000)
        apply("vfs-cache $v") { it.copy(memory = it.memory.copy(vfsCache = v)) }
    }

    fun setKcompressd(value: Int) {
        val v = value.coerceIn(0, 256)
        apply("kcompressd $v") { it.copy(memory = it.memory.copy(kcompressd = v)) }
    }

    fun setMglru(enabled: Boolean) = apply("mglru ${enabled.bit()}") {
        it.copy(memory = it.memory.copy(mglruEnabled = enabled))
    }

    fun setMglruTtl(value: Int) {
        val v = value.coerceIn(0, 10000)
        apply("mglru-ttl $v") { it.copy(memory = it.memory.copy(mglruTtl = v)) }
    }

    fun setZramSize(sizeGb: Long) = apply("zram-size $sizeGb") { it.copy(zram = it.zram.copy(sizeGb = sizeGb)) }

    fun setZramAlgorithm(algo: String) {
        if (!optionName.matches(algo) || algo !in uiState.value.zram.compAvailable) return
        apply("zram-algorithm $algo") { it.copy(zram = it.zram.copy(compCurrent = algo)) }
    }
}
