package me.weishu.kernelsu.data.gpu

const val GPU_INTERVAL_MS = 1_000L

enum class GpuWindow(val minutes: Int) {
    ONE(1), FIVE(5), FIFTEEN(15);

    val durationMs = minutes * 60_000L
}

data class GpuSample(val elapsedMs: Long, val busyPercent: Int?, val freqKhz: Long?)

/** Use elapsed time, not the number of reads: a suspended screen leaves a gap. */
fun List<GpuSample>.inWindow(window: GpuWindow): List<GpuSample> {
    val cutoff = (lastOrNull()?.elapsedMs ?: return emptyList()) - window.durationMs
    return dropWhile { it.elapsedMs <= cutoff }
}

fun List<GpuSample>.record(sample: GpuSample): List<GpuSample> {
    val longest = GpuWindow.FIFTEEN
    val capacity = (longest.durationMs / GPU_INTERVAL_MS).toInt()
    return (this + sample).takeLast(capacity).inWindow(longest)
}
