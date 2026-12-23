package me.weishu.kernelsu.data.wakelocks

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit
import java.io.File

internal data class WakeBaseline(val snapshot: WakeSnapshot, val elapsedMs: Long, val boot: String) {
    fun encode() = buildString {
        append("$elapsedMs\t$boot\t${snapshot.source}\n")
        snapshot.entries.forEach { (name, value) ->
            append("${value.ns}\t${value.count ?: "-"}\t$name\n")
        }
    }

    companion object {
        fun decode(raw: String): WakeBaseline? {
            val header = raw.substringBefore('\n').split('\t')
            if (header.size != 3) return null
            val elapsed = header[0].toLongOrNull() ?: return null
            val entries = mutableMapOf<String, WakeCounter>()
            for (line in raw.lineSequence().drop(1)) {
                if (line.isEmpty()) continue
                val fields = line.split('\t', limit = 3)
                if (fields.size != 3) return null
                val ns = fields[0].toLongOrNull() ?: return null
                val count = if (fields[1] == "-") null else fields[1].toLongOrNull() ?: return null
                entries[fields[2]] = WakeCounter(ns, count)
            }
            return WakeBaseline(WakeSnapshot(header[2], entries), elapsed, header[1])
        }
    }
}

internal data class WakeMeasurement(
    val baseline: WakeBaseline,
    val rows: List<WakeLockRow>,
    val windowMs: Long,
    val started: Boolean,
    val reported: Boolean,
)

internal fun measure(
    current: WakeSnapshot,
    baseline: WakeBaseline?,
    previous: WakeSnapshot?,
    elapsedMs: Long,
    boot: String,
): WakeMeasurement {
    if (baseline == null || baseline.boot != boot || elapsedMs < baseline.elapsedMs ||
        current.source != baseline.snapshot.source
    ) {
        val rows = current.entries.filterValues { it.active == true }.map { (name, value) ->
            WakeLockRow(name, WakeCounter(0, value.count?.let { 0L }, true))
        }
        return WakeMeasurement(WakeBaseline(current, elapsedMs, boot), rows, 0, true, current.entries.isNotEmpty())
    }

    // A driver may unregister and restart while unrelated sources keep accumulating.
    // Keep missing names in the baseline: a transient omission must not turn into a lifetime delta.
    val restarted = mutableMapOf<String, WakeCounter>()
    val rows = buildList {
        for ((name, now) in current.entries) {
            val initial = baseline.snapshot.entries[name]
            val last = previous?.entries?.get(name) ?: initial
            val timeRestart = last != null && now.ns < last.ns
            val countRestart = now.count != null && now.count < (last?.count ?: 0)
            if (timeRestart || countRestart) {
                restarted[name] = WakeCounter(if (timeRestart) 0 else initial?.ns ?: 0, if (countRestart) 0 else initial?.count)
            }
            val start = restarted[name] ?: initial
            val time = now.ns - (start?.ns ?: 0)
            val count = when {
                now.count == null -> null
                start == null -> now.count
                else -> start.count?.let { now.count - it }
            }
            if (time > 0 || (count ?: 0) > 0 || now.active == true) {
                add(WakeLockRow(name, WakeCounter(time, count, now.active)))
            }
        }
    }
    val updated = if (restarted.isEmpty()) baseline else baseline.copy(
        snapshot = baseline.snapshot.copy(entries = baseline.snapshot.entries + restarted),
    )
    return WakeMeasurement(updated, rows, elapsedMs - baseline.elapsedMs, false, current.entries.isNotEmpty())
}

internal class WakeLockStatsStore(context: Context) {
    private val prefs = context.getSharedPreferences("wakelock_stats", Context.MODE_PRIVATE)
    val boot by lazy {
        runCatching { File("/proc/sys/kernel/random/boot_id").readText().trim() }.getOrNull()
            ?.takeIf { it.isNotEmpty() } ?: runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT).toString()
        }.getOrDefault("unknown")
    }
    private val baselines = mutableMapOf<WakeGroup, WakeBaseline>()
    private val previous = mutableMapOf<WakeGroup, WakeSnapshot>()

    val enabled get() = prefs.getBoolean("enabled", false)

    fun reset(enabled: Boolean) {
        baselines.clear()
        previous.clear()
        prefs.edit { clear().putBoolean("enabled", enabled) }
    }

    fun sample(group: WakeGroup, snapshot: WakeSnapshot, elapsedMs: Long, boot: String): WakeMeasurement {
        val initial = baselines[group] ?: prefs.getString(group.name, null)?.let { WakeBaseline.decode(it) }
        val result = measure(snapshot, initial, previous[group], elapsedMs, boot)
        baselines[group] = result.baseline
        previous[group] = snapshot
        if (result.baseline !== initial) prefs.edit { putString(group.name, result.baseline.encode()) }
        return result
    }
}
