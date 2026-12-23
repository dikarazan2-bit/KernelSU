package me.weishu.kernelsu.data.gpu

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.SysfsNodeCache

@Immutable
data class GpuLiveState(
    val model: String = "",
    val vendor: String = "",
    val busyPercent: Int? = null,
    val curFreqKhz: Long? = null,
    val maxFreqKhz: Long? = null,
    val minFreqKhz: Long? = null,
    val governor: String = "",
    /** Frequencies the GPU can be limited to, ascending, in kHz. */
    val frequenciesKhz: List<Long> = emptyList(),
    /** True when a devfreq `min_freq` node was found, so writes are possible. */
    val limitsWritable: Boolean = false,
) {
    val available: Boolean
        get() = model.isNotBlank() || busyPercent != null || curFreqKhz != null

    /** True when this kernel exposes both devfreq limits. */
    val canLimit: Boolean
        get() = limitsWritable && minFreqKhz != null && maxFreqKhz != null
}

object GpuMonitor {
    private val mutex = Mutex()
    private var hardware: Hardware? = null

    private data class Hardware(val base: GpuLiveState, val command: String, val limits: String?)

    private const val KGSL = "/sys/class/kgsl/kgsl-3d0"
    private const val VENDOR = "/sys/kernel/gpu"
    private const val DEVFREQ = "(?:$KGSL/devfreq|/sys/class/devfreq/[a-zA-Z0-9_:@+-][a-zA-Z0-9_.:@+-]*)"
    private val writablePath = Regex(DEVFREQ)
    private val readablePath = Regex("(?:$KGSL|$VENDOR|$DEVFREQ)/(?:device/)?[a-z0-9_]+")
    private val nodeKey = Regex("[A-Z][1-3]?")

    // Emit only readable nodes. Keep all utilization sources: a zero-total
    // gpubusy interval has no ratio, but a vendor gauge may still be valid.
    private const val DISCOVER =
        "( node() { [ -r \"\$2\" ] && echo \"\$1|\$2\"; }; " +
            "dev() { node C1 \"\$1/cur_freq\"; node G \"\$1/governor\"; " +
            "node U \"\$1/device/utilization\"; node U \"\$1/utilization\"; " +
            "node N \"\$1/min_freq\"; node X \"\$1/max_freq\"; " +
            "node F \"\$1/available_frequencies\"; " +
            "[ -w \"\$1/min_freq\" ] && [ -w \"\$1/max_freq\" ] && echo \"W|\$1\"; }; " +
            "node M $KGSL/gpu_model; node M $VENDOR/gpu_model; " +
            "node B $KGSL/gpubusy; node U $KGSL/gpu_busy_percentage; " +
            "node U $KGSL/gpu_busy; node U $VENDOR/gpu_busy; " +
            "node C2 $KGSL/gpuclk; node C3 $VENDOR/gpu_clock; " +
            "dev $KGSL/devfreq; node X $KGSL/max_gpuclk; node F $KGSL/gpu_available_frequencies; " +
            "for d in /sys/class/devfreq/*; do " +
            "[ \"\$d\" -ef $KGSL/devfreq ] && continue; " +
            "n=\$(cat \"\$d/name\" 2>/dev/null); case \"\$n\" in " +
            "*gpu*|*mali*|*kgsl*|*3d*) dev \"\$d\";; esac; done; echo ready )"

    private fun discover(): Hardware? {
        val result = SysfsNodeCache.execRootCommandOrNull(DISCOVER) ?: return null
        if (!result.endsWith("ready")) return null
        val nodes = result.lines().mapNotNull { line ->
            val key = line.substringBefore('|')
            val path = line.substringAfter('|', "")
            val allowed = if (key == "W") writablePath else readablePath
            if (!nodeKey.matches(key) || !allowed.matches(path)) return@mapNotNull null
            key to path
        }
        val limits = nodes.firstOrNull { it.first == "W" }?.second
        val (static, live) = nodes.filterNot { it.first == "W" }.partition { it.first == "M" || it.first == "F" }
        val metadata = if (static.isEmpty()) null else SysfsNodeCache.execRootCommandOrNull(readCommand(static)) ?: return null
        val base = parseLive(metadata).copy(limitsWritable = limits != null)
        val ordered = live.sortedBy { (key, path) ->
            if (key in listOf("N", "X") && path.substringBeforeLast('/') == limits) 0 else 1
        }
        return Hardware(base, readCommand(ordered), limits)
    }

    // Shell builtins avoid spawning one cat process per node per second.
    private fun readCommand(nodes: List<Pair<String, String>>) = nodes.joinToString(" ") { (key, path) ->
        "v=; read -r v 2>/dev/null < '$path'; echo \"$key|\$v\";"
    }

    suspend fun readLive(): GpuLiveState = withContext(Dispatchers.IO) {
        mutex.withLock {
            val hw = hardware ?: discover()?.also { hardware = it } ?: return@withLock GpuLiveState()
            val raw = hw.command.takeIf { it.isNotEmpty() }?.let(SysfsNodeCache::execRootCommandOrNull)
            parseLive(raw, hw.base)
        }
    }

    data class Limits(val minKhz: Long, val maxKhz: Long)

    suspend fun setFrequencyLimits(minKhz: Long, maxKhz: Long): Limits? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val dir = hardware?.limits ?: return@withLock null
            if (minKhz <= 0 || minKhz > maxKhz || maxKhz > Long.MAX_VALUE / 1000) return@withLock null
            val minHz = minKhz * 1000
            val maxHz = maxKhz * 1000
            val low = "echo $minHz > '$dir/min_freq'"
            val high = "echo $maxHz > '$dir/max_freq'"
            // Raise the ceiling first when raising the floor, and vice versa.
            // Read only limits here: reading gpubusy resets its measurement interval.
            val command = "read -r old < '$dir/min_freq' && " +
                "if [ $minHz -gt \"\$old\" ]; then $high && $low; else $low && $high; fi; " +
                readCommand(listOf("N" to "$dir/min_freq", "X" to "$dir/max_freq"))
            val actual = parseLive(SysfsNodeCache.execRootCommandOrNull(command))
            Limits(actual.minFreqKhz ?: return@withLock null, actual.maxFreqKhz ?: return@withLock null)
        }
    }

    fun parseLive(raw: String?, base: GpuLiveState = GpuLiveState()): GpuLiveState {
        val values = raw.orEmpty().lineSequence().filter { '|' in it }
            .groupBy({ it.substringBefore('|').trim() }, { it.substringAfter('|').trim() })
        fun first(key: String) = values[key]?.firstOrNull { it.isNotBlank() }
        val available = first("F")?.split(WHITESPACE)?.mapNotNull { normalizeFreq(it) }
            ?.distinct()?.sorted() ?: base.frequenciesKhz
        val model = first("M") ?: base.model
        // A gated clock can report zero while devfreq retains the last active clock.
        val current = listOf("C1", "C2", "C3").mapNotNull { parseFreq(first(it), allowZero = true) }.minOrNull()
        return base.copy(
            model = model,
            vendor = vendorOf(model),
            busyPercent = parseBusy(first("B")) ?: values["U"]?.firstNotNullOfOrNull(::parsePercent),
            curFreqKhz = current,
            maxFreqKhz = parseFreq(first("X")) ?: available.lastOrNull(),
            minFreqKhz = parseFreq(first("N")) ?: available.firstOrNull(),
            governor = first("G").orEmpty(),
            frequenciesKhz = available,
            limitsWritable = first("W")?.let { it == "1" } ?: base.limitsWritable,
        )
    }

    private fun parseBusy(raw: String?): Int? {
        val fields = raw?.split(WHITESPACE) ?: return null
        if (fields.size != 2) return null
        val busy = fields[0].toLongOrNull() ?: return null
        val total = fields[1].toLongOrNull() ?: return null
        if (total <= 0 || busy !in 0..total) return null
        return (100.0 * busy / total).roundToInt()
    }

    private fun parsePercent(raw: String): Int? {
        val token = NUMBER.find(raw)?.value ?: return null
        val value = token.toDoubleOrNull() ?: return null
        val fraction = value in 0.0..1.0 && '.' in token && '%' !in raw
        return (if (fraction) value * 100 else value).roundToInt().coerceIn(0, 100)
    }

    private val WHITESPACE = Regex("\\s+")
    private val NUMBER = Regex("-?[0-9]+(?:\\.[0-9]+)?")

    /** Adreno, Mali and friends print their vendor in the model name. */
    private fun vendorOf(model: String): String = when {
        model.contains("adreno", true) -> "Qualcomm"
        model.contains("mali", true) -> "ARM"
        model.contains("powervr", true) -> "Imagination"
        model.contains("xclipse", true) -> "Samsung"
        else -> ""
    }

    private fun parseFreq(raw: String?, allowZero: Boolean = false): Long? {
        if (raw.isNullOrBlank()) return null
        return normalizeFreq(raw, allowZero)
    }

    /** Normalises Hz, kHz and MHz to kHz. */
    private fun normalizeFreq(raw: String, allowZero: Boolean = false): Long? {
        val token = NUMBER.find(raw)?.value ?: return null
        val value = token.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < 0.0) return null
        if (value == 0.0) return if (allowZero) 0L else null
        return when {
            value >= 1_000_000.0 -> (value / 1000.0).toLong()
            value >= 10_000.0 -> value.toLong()
            else -> (value * 1000.0).toLong()
        }
    }
}
