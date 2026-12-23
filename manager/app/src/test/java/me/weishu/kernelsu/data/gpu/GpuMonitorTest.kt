package me.weishu.kernelsu.data.gpu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpuMonitorTest {
    @Test
    fun gpubusyUsesBothCountersAndRoundsWithoutIntegerOverflow() {
        assertEquals(33, GpuMonitor.parseLive("B|  1000\t3000\nU|70%").busyPercent)
        assertEquals(0, GpuMonitor.parseLive("B|0 123").busyPercent)
        assertEquals(100, GpuMonitor.parseLive("B|99 99").busyPercent)
        assertEquals(50, GpuMonitor.parseLive("B|4000000000000000000 8000000000000000000").busyPercent)
    }

    @Test
    fun invalidIntervalsFallBackWithoutInventingIdleSamples() {
        for (pair in listOf("0 0", "20", "-1 60", "1 -2", "4 3", "bad 10", "1 2 3")) {
            assertNull(GpuMonitor.parseLive("B|$pair").busyPercent)
            assertEquals(42, GpuMonitor.parseLive("B|$pair\nU|n/a\nU|0.42").busyPercent)
        }
        assertEquals(1, GpuMonitor.parseLive("U|1.0%").busyPercent)
        assertEquals(73, GpuMonitor.parseLive("U|73 %").busyPercent)
    }

    @Test
    fun cachedMetadataSurvivesMissingTelemetryButReadingsDoNot() {
        val hardware = GpuMonitor.parseLive("M|Adreno 650\nF|600000000 300000 600\nW|1")
        val live = GpuMonitor.parseLive("C1|600000000\nC2|0\nG|performance\nX|450000000", hardware)
        assertEquals("Qualcomm", live.vendor)
        assertEquals(listOf(300000L, 600000L), live.frequenciesKhz)
        assertEquals(0L, live.curFreqKhz)
        assertEquals(450000L, live.maxFreqKhz)
        assertEquals(300000L, live.minFreqKhz)
        assertTrue(live.canLimit)
        val missing = GpuMonitor.parseLive(null, hardware)
        assertEquals(hardware.model, missing.model)
        assertNull(missing.curFreqKhz)
        assertNull(missing.busyPercent)
    }

    @Test
    fun lowestValidVendorClockWins() {
        val state = GpuMonitor.parseLive("M|Mali\nC1|bad\nC2|600000000\nC3|450")
        assertEquals("ARM", state.vendor)
        assertEquals(450000L, state.curFreqKhz)
    }
}
