package me.weishu.kernelsu.data.wakelocks

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import me.weishu.kernelsu.data.SysfsNodeCache

internal enum class WakeGroup { Kernel, Apps, Reasons }

internal data class WakeCounter(val ns: Long, val count: Long?, val active: Boolean? = null)
internal data class WakeSnapshot(val source: String, val entries: Map<String, WakeCounter>)
internal data class WakeLockRow(val name: String, val counter: WakeCounter) {
    val uid: Int? = if (name.startsWith("UID ")) name.substringBefore(':').drop(4).toIntOrNull() else null
}

internal object WakeLockMonitor {
    private val whitespace = Regex("\\s+")
    private val tables = listOf(
        "/sys/kernel/debug/wakeup_sources", "/d/wakeup_sources",
        "/sys/kernel/wakeup_sources", "/proc/wakeup_sources",
    )

    // A single shell job on the common path. Only try another readable table if parsing failed.
    private fun tableCommand(paths: List<String>) =
        "for f in ${paths.joinToString(" ")}; do [ -r \"\$f\" ] || continue; " +
            "echo \"\$f\"; cat \"\$f\" 2>/dev/null && echo END; break; done"

    // Use shell builtins rather than launching several processes for every class device.
    private const val CLASS_COMMAND =
        "for d in /sys/class/wakeup/wakeup*; do " +
            "IFS= read -r n < \"\$d/name\" || continue; " +
            "read -r t < \"\$d/total_time_ms\" || continue; " +
            "read -r c < \"\$d/active_count\" || c=-; " +
            "read -r a < \"\$d/active_time_ms\" || a=-; " +
            "printf '%s\\t%s\\t%s\\t%s\\n' \"\$n\" \"\$t\" \"\$c\" \"\$a\"; done 2>/dev/null"

    // -c formats live stats without consuming the saved --checkin report. Filter history in shell.
    private const val BATTERY_COMMAND =
        "(set -o pipefail; dumpsys -t 8 batterystats -c --charged 2>/dev/null | " +
            "grep -E '^[0-9]+,[0-9]+,[lcu],(bt|wl|wr),' && echo END)"

    private suspend fun read(command: String): String? {
        currentCoroutineContext().ensureActive()
        val output = SysfsNodeCache.execRootCommandOrNull(command)
        currentCoroutineContext().ensureActive()
        return output
    }

    suspend fun kernel(): WakeSnapshot? {
        var remaining = tables
        while (remaining.isNotEmpty()) {
            val raw = read(tableCommand(remaining)) ?: break
            val index = remaining.indexOf(raw.substringBefore('\n'))
            if (index < 0) break
            if (raw.endsWith("\nEND")) parseTable(raw)?.let { return it }
            remaining = remaining.drop(index + 1)
        }
        parseClass(read(CLASS_COMMAND).orEmpty())?.let { return it }
        val legacy = read("cat /proc/wakelocks 2>/dev/null && echo END") ?: return null
        return if (legacy.endsWith("\nEND")) parseTable(legacy, legacy = true) else null
    }

    suspend fun battery(): Map<WakeGroup, WakeSnapshot> {
        val raw = read(BATTERY_COMMAND) ?: return emptyMap()
        return if (raw.endsWith("\nEND")) parseBattery(raw) else emptyMap()
    }

    private fun String.number() = toLongOrNull()?.takeIf { it >= 0 }
    private fun String.toNs(scale: Long) = number()?.takeIf { it <= Long.MAX_VALUE / scale }?.times(scale)

    private fun MutableMap<String, WakeCounter>.add(name: String, value: WakeCounter) {
        if (name.isBlank()) return
        val old = this[name]
        this[name] = if (old == null) value else WakeCounter(
            ns = old.ns + value.ns,
            count = if (old.count != null && value.count != null) old.count + value.count else null,
            active = when {
                old.active == true || value.active == true -> true
                old.active == null || value.active == null -> null
                else -> false
            },
        )
    }

    fun parseClass(raw: String): WakeSnapshot? {
        val entries = linkedMapOf<String, WakeCounter>()
        for (line in raw.lineSequence()) {
            val fields = line.split('\t')
            if (fields.size != 4) continue
            val ns = fields[1].toNs(1_000_000) ?: continue
            entries.add(fields[0], WakeCounter(ns, fields[2].number(), fields[3].number()?.let { it > 0 }))
        }
        return entries.takeIf { it.isNotEmpty() }?.let { WakeSnapshot("class", it) }
    }

    fun parseTable(raw: String, legacy: Boolean = false): WakeSnapshot? {
        val lines = raw.lineSequence().map { it.trim() }.iterator()
        val header = lines.asSequence().firstOrNull { it.substringBefore('\t').substringBefore(' ') == "name" }
            ?.split(whitespace) ?: return null
        val total = header.indexOfFirst { it in listOf("total_time", "total_time_ms", "total_time_ns", "total_time_us") }
        if (total < 1) return null
        val scale = when (header[total]) {
            "total_time_ns" -> 1L
            "total_time_us" -> 1_000L
            "total_time_ms" -> 1_000_000L
            else -> if (legacy) 1L else 1_000_000L
        }
        val count = header.indexOfFirst { it == "active_count" || it == "count" }
        val active = header.indexOfFirst { it == "active_since" || it.startsWith("active_time") }
        val entries = linkedMapOf<String, WakeCounter>()
        for (line in lines) {
            val fields = line.split(whitespace)
            val offset = fields.size - header.size
            if (offset < 0) continue
            val ns = fields[offset + total].toNs(scale) ?: continue
            val nameEnd = if (offset == 0) fields[0].length else whitespace.findAll(line).elementAt(offset).range.first
            val name = line.take(nameEnd).removeSurrounding("\"")
            fun column(index: Int) = if (index > 0) fields[offset + index].number() else null
            entries.add(name, WakeCounter(ns, column(count), column(active)?.let { it > 0 }))
        }
        return entries.takeIf { it.isNotEmpty() }?.let { WakeSnapshot(if (legacy) "proc" else "table", it) }
    }

    fun parseBattery(raw: String): Map<WakeGroup, WakeSnapshot> {
        val result = mutableMapOf<WakeGroup, WakeSnapshot>()
        val categories = raw.lineSequence().map { it.split(',', limit = 5) }
            .filter { it.size == 5 && it[0].number() != null && it[1].number() != null }.groupBy { it[2] }
        for (category in listOf("l", "c", "u")) {
            val lines = categories[category] ?: continue
            val apps = linkedMapOf<String, WakeCounter>()
            val reasons = linkedMapOf<String, WakeCounter>()
            var epoch: Long? = null
            var sawApp = false
            var sawReason = false
            for (line in lines) {
                val body = line[4]
                when (line[3]) {
                    "bt" -> epoch = body.split(',').getOrNull(5)?.number()
                    "wr" -> {
                        sawReason = true
                        val count = body.substringAfterLast(',').number() ?: continue
                        val rest = body.substringBeforeLast(',')
                        val ns = rest.substringAfterLast(',').toNs(1_000_000) ?: continue
                        val name = rest.substringBeforeLast(',', "").removeSurrounding("\"")
                        reasons.add(name, WakeCounter(ns, count))
                    }
                    "wl" -> {
                        sawApp = true
                        val end = if (body.startsWith('"')) body.indexOf("\",") + 1 else body.indexOf(',')
                        if (end <= 0) continue
                        val tag = body.take(end).removeSurrounding("\"")
                        if (tag.isBlank()) continue
                        val fields = body.substring(end + 1).split(',')
                        // Older releases have shorter timer groups; bp is not another partial lock.
                        val p = fields.indexOf("p")
                        if (p < 1) continue
                        val ns = fields[p - 1].toNs(1_000_000) ?: continue
                        val count = fields.getOrNull(p + 1)?.number() ?: continue
                        val active = fields.getOrNull(p + 2)?.number()?.let { it > 0 }
                        apps.add("UID ${line[1]}: $tag", WakeCounter(ns, count, active))
                    }
                }
            }
            for ((group, entries) in listOf(WakeGroup.Apps to apps, WakeGroup.Reasons to reasons)) {
                // A valid battery period with no records is a zero baseline, not a failed dump.
                val sawRecord = if (group == WakeGroup.Apps) sawApp else sawReason
                if (group !in result && (entries.isNotEmpty() || (!sawRecord && epoch != null))) {
                    result[group] = WakeSnapshot("$category:${epoch ?: 0}", entries)
                }
            }
        }
        return result
    }
}
