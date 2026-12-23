package me.weishu.kernelsu.data.gpu

import org.junit.Assert.assertEquals
import org.junit.Test

class GpuHistoryTest {
    @Test
    fun windowsUseElapsedTimeAndKeepIndependentMissingValues() {
        val samples = listOf(
            GpuSample(0, 10, 300000),
            GpuSample(240000, null, 0),
            GpuSample(241000, 0, null),
            GpuSample(300000, null, null),
        )
        assertEquals(samples.takeLast(2), samples.inWindow(GpuWindow.ONE))
        assertEquals(samples.takeLast(3), samples.inWindow(GpuWindow.FIVE))
        assertEquals(samples, samples.inWindow(GpuWindow.FIFTEEN))
    }

    @Test
    fun longPauseExpiresHistoryEvenWhenBufferIsNotFull() {
        val old = GpuSample(1000, 50, null)
        val resumed = GpuSample(901000, null, 400000)
        assertEquals(listOf(resumed), listOf(old).record(resumed))
    }

    @Test
    fun rapidRefreshesCannotExceedCapacity() {
        val history = List(900) { GpuSample(it.toLong(), 0, 0) }
        val latest = GpuSample(900, 1, 300000)
        val result = history.record(latest)
        assertEquals(900, result.size)
        assertEquals(history[1], result.first())
        assertEquals(latest, result.last())
    }
}
