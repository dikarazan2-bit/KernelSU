package me.weishu.kernelsu.data.perftop

import android.content.pm.ApplicationInfo
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import me.weishu.kernelsu.data.SysfsNodeCache
import me.weishu.kernelsu.ksuApp

enum class ProcessKind { Apps, System, Kernel }

data class PerfTopProcess(
    val pid: Int,
    val startTicks: Long,
    val name: String,
    val cpuPercent: Float?,
    val resKb: Long,
    val parentPid: Int,
    val state: Char,
    val threads: Int,
    val uid: Int?,
    val application: ApplicationInfo?,
    val kind: ProcessKind?,
)

/** Owned by one resumed polling session, confined to its IO coroutine. */
internal class PerfTopMonitor {
    private val pageKb = (Os.sysconf(OsConstants._SC_PAGESIZE) / 1024L).coerceAtLeast(1L)
    private var previous: ProcSnapshot? = null
    private val uids = mutableMapOf<ProcessKey, Int>()
    private val apps = mutableMapOf<Int, ApplicationInfo?>()

    suspend fun read(): List<PerfTopProcess>? {
        val raw = SysfsNodeCache.execRootCommandOrNull(
            "head -n 1 /proc/stat; cat /proc/[0-9]*/stat 2>/dev/null",
        )
        val before = previous
        val snapshot = raw?.let { ProcSnapshot.parse(it, pageKb) }
        previous = snapshot
        if (snapshot == null) return null
        currentCoroutineContext().ensureActive()

        // A zygote child can change credentials and comm without changing start time.
        uids.keys.removeAll { key ->
            val current = snapshot.processes[key]
            current == null || current.name != before?.processes?.get(key)?.name
        }
        val missing = snapshot.processes.keys.filter { it !in uids && !snapshot.processes.getValue(it).kernel }
        if (missing.isNotEmpty()) readUids(missing)
        apps.keys.retainAll(uids.values.toHashSet())

        return snapshot.processes.map { (key, stat) ->
            val uid = uids[key]
            val kind = when {
                stat.kernel -> ProcessKind.Kernel
                uid == null -> null
                uid % 100_000 >= 10_000 -> ProcessKind.Apps
                else -> ProcessKind.System
            }
            if (kind == ProcessKind.Apps && uid != null && uid !in apps) {
                currentCoroutineContext().ensureActive()
                apps[uid] = resolveApp(uid)
            }
            PerfTopProcess(
                pid = key.pid,
                startTicks = key.startTicks,
                name = stat.name,
                cpuPercent = snapshot.deviceCpu(key, before),
                resKb = stat.rssKb,
                parentPid = stat.parentPid,
                state = stat.state,
                threads = stat.threads,
                uid = uid,
                application = uid?.let { apps[it] },
                kind = kind,
            )
        }
    }

    private fun readUids(keys: List<ProcessKey>) {
        // Only numeric PIDs from stat enter the command. Batch cache misses, not a second table scan.
        val byPid = keys.associateBy { it.pid }
        val files = byPid.keys.joinToString(" ") { "/proc/$it/status" }
        val output = SysfsNodeCache.execRootCommandOrNull("grep -H '^Uid:' $files 2>/dev/null") ?: return
        for (line in output.lineSequence()) {
            val pid = line.removePrefix("/proc/").substringBefore('/').toIntOrNull() ?: continue
            val key = byPid[pid] ?: continue
            val uid = line.substringAfter("Uid:").trimStart().takeWhile { it.isDigit() }.toIntOrNull() ?: continue
            uids[key] = uid
        }
    }

    private fun resolveApp(uid: Int): ApplicationInfo? {
        val pm = ksuApp.packageManager
        return try {
            // Never attribute a shared UID to an arbitrary package or a different profile.
            val name = pm.getPackagesForUid(uid)?.singleOrNull() ?: return null
            pm.getApplicationInfo(name, 0).takeIf { it.uid == uid }
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
