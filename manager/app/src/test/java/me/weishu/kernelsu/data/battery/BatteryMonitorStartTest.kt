package me.weishu.kernelsu.data.battery

import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryMonitorStartTest {
    @Test
    fun acceptsSuccessfulPromotion() {
        assertTrue(tryMonitorStart({ throw it }) {})
    }

    @Test
    fun deniedLaunchOrPromotionIsReportedWithoutRetrying() {
        for (failure in listOf(IllegalStateException(), SecurityException())) {
            var reported: RuntimeException? = null
            val started = tryMonitorStart({ reported = it }) { throw failure }
            assertFalse(started)
            assertSame(failure, reported)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun unrelatedFailuresAreNotSilenced() {
        tryMonitorStart({}) { throw IllegalArgumentException() }
    }
}
