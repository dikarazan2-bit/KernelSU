package me.weishu.kernelsu.data.perftop

internal data class ProcessKey(val pid: Int, val startTicks: Long)

internal data class ProcStat(
    val name: String,
    val state: Char,
    val parentPid: Int,
    val kernel: Boolean,
    val ticks: Long,
    val threads: Int,
    val rssKb: Long,
)

internal data class ProcSnapshot(val totalTicks: Long, val processes: Map<ProcessKey, ProcStat>) {
    companion object {
        private const val PF_KTHREAD = 0x00200000L
        private val whitespace = Regex("\\s+")

        fun parse(raw: String, pageKb: Long): ProcSnapshot? {
            val lines = raw.lineSequence().iterator()
            if (pageKb <= 0 || !lines.hasNext()) return null
            val cpu = lines.next().trim().split(whitespace)
            if (cpu.size < 9 || cpu.first() != "cpu") return null
            var total = 0L
            // Guest and guest_nice are already included in user and nice.
            for (index in 1..8) {
                val ticks = cpu[index].toLongOrNull() ?: return null
                if (ticks < 0 || ticks > Long.MAX_VALUE - total) return null
                total += ticks
            }
            val processes = HashMap<ProcessKey, ProcStat>()
            for (line in lines) {
                val open = line.indexOf(" (")
                val close = line.lastIndexOf(") ")
                if (open < 1 || close <= open + 1) continue
                val pid = line.substring(0, open).toIntOrNull() ?: continue
                // Fields 3..24, ignoring the long tail after RSS. comm can contain spaces and ')'.
                val fields = line.substring(close + 2).split(' ', limit = 23)
                if (pid <= 0 || fields.size < 22) continue
                val user = fields[11].toLongOrNull() ?: continue
                val system = fields[12].toLongOrNull() ?: continue
                val start = fields[19].toLongOrNull() ?: continue
                val rss = fields[21].toLongOrNull() ?: continue
                if (user < 0 || system < 0 || start < 0 || rss < 0) continue
                if (user > Long.MAX_VALUE - system || rss > Long.MAX_VALUE / pageKb) continue
                processes[ProcessKey(pid, start)] = ProcStat(
                    name = line.substring(open + 2, close),
                    state = fields[0].singleOrNull() ?: continue,
                    parentPid = fields[1].toIntOrNull() ?: continue,
                    kernel = (fields[6].toLongOrNull() ?: continue) and PF_KTHREAD != 0L,
                    ticks = user + system,
                    threads = fields[17].toIntOrNull() ?: continue,
                    rssKb = rss * pageKb,
                )
            }
            return if (processes.isEmpty()) null else ProcSnapshot(total, processes)
        }
    }

    /** Null means there is no valid interval; a measured idle process is exactly zero. */
    fun deviceCpu(key: ProcessKey, previous: ProcSnapshot?): Float? {
        val before = previous?.processes?.get(key) ?: return null
        val now = processes[key] ?: return null
        val elapsed = totalTicks - previous.totalTicks
        val used = now.ticks - before.ticks
        if (elapsed <= 0 || used < 0) return null
        return (used * 100f / elapsed).coerceAtMost(100f)
    }
}
