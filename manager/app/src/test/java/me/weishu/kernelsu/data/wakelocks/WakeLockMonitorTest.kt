package me.weishu.kernelsu.data.wakelocks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeLockMonitorTest {
    @Test
    fun kernelUsesHeaderAndAggregatesDuplicateNames() {
        val snapshot = WakeLockMonitor.parseTable(
            """
            name active_count event_count active_since total_time max_time
            modem link 3 25 0 17 10
            modem link 1 12 2 9 9
            idle 0 0 0 0 0
            corrupt 1 1 0 ??? 0
            """.trimIndent(),
        )!!
        assertEquals(2, snapshot.entries.size)
        assertEquals(WakeCounter(26_000_000, 4, true), snapshot.entries["modem link"])
        assertEquals(WakeCounter(0, 0, false), snapshot.entries["idle"])
        assertNull(WakeLockMonitor.parseTable("name active_count total_time\n"))
    }

    @Test
    fun legacyTimeIsNanosecondsAndExplicitUnitsOverrideDefault() {
        val legacy = WakeLockMonitor.parseTable(
            "name count expire_count wake_count active_since total_time sleep_time max_time last_change\n" +
                "\"radio task\" 7 0 3 0 1234567 999 0 0", legacy = true,
        )!!
        assertEquals(WakeCounter(1234567, 7, false), legacy.entries["radio task"])
        assertEquals(31000L, WakeLockMonitor.parseTable("name total_time_us\nx 31")!!.entries.getValue("x").ns)
        assertEquals(0L, WakeLockMonitor.parseClass("a b\t0\t-\t-")!!.entries.getValue("a b").ns)
    }

    @Test
    fun partialTimersAreScopedByUidAndNeverMixedWithReasonsOrOtherWindows() {
        val samples = WakeLockMonitor.parseBattery(
            """
            9,0,l,bt,1,2,3,4,5,12345,0
            9,0,l,kwl,"ignored",400,8
            9,10001,l,wl,"task, one",12,f,1,0,0,0,23,p,2,7,10,30,13,bp,1,0,0,0
            9,10002,l,wl,"task, one",0,p,3,0,0,0
            9,10001,u,wl,"task, one",999,p,99,0,0,0
            9,0,l,wr,"42 alarm, rtc",12,4
            """.trimIndent(),
        )
        val apps = samples.getValue(WakeGroup.Apps)
        assertEquals("l:12345", apps.source)
        assertEquals(2, apps.entries.size)
        assertEquals(WakeCounter(23_000_000, 2, true), apps.entries["UID 10001: task, one"])
        assertEquals(WakeCounter(0, 3, false), apps.entries["UID 10002: task, one"])
        assertEquals(WakeCounter(12_000_000, 4), samples.getValue(WakeGroup.Reasons).entries["42 alarm, rtc"])
        assertTrue(WakeLockMonitor.parseBattery("9,0,l,kwl,driver,50,2").isEmpty())
    }

    @Test
    fun firstReasonAfterEmptyPeriodIsCountedButMalformedDumpIsNotABaseline() {
        val header = "9,0,l,bt,1,2,3,4,5,12345,0\n"
        val initial = WakeLockMonitor.parseBattery(header).getValue(WakeGroup.Reasons)
        val now = WakeLockMonitor.parseBattery(header + "9,0,l,wr,rtc,0,1").getValue(WakeGroup.Reasons)
        val result = measure(now, WakeBaseline(initial, 10, "a"), initial, 20, "a")
        assertEquals(WakeCounter(0, 1), result.rows.single().counter)
        assertNull(WakeLockMonitor.parseBattery(header + "9,0,l,wr,broken")[WakeGroup.Reasons])
    }

    @Test
    fun countOnlyAndLiveRowsSurviveWithoutTimeGrowth() {
        val base = WakeSnapshot("table", mapOf("x" to WakeCounter(10, 4)))
        val now = WakeSnapshot("table", mapOf("x" to WakeCounter(10, 5), "active" to WakeCounter(0, null, true)))
        val result = measure(now, WakeBaseline(base, 100, "a"), base, 150, "a")
        assertEquals(50L, result.windowMs)
        assertEquals(WakeCounter(0, 1), result.rows.first { it.name == "x" }.counter)
        assertEquals(2, result.rows.size)
    }

    @Test
    fun restartedCounterDoesNotRebasePeersOrBounceBackToOldBaseline() {
        fun sample(x: Long, y: Long) = WakeSnapshot("class", mapOf("x" to WakeCounter(x, null), "y" to WakeCounter(y, null)))
        val base = WakeBaseline(sample(10, 20), 100, "a")
        val first = measure(sample(12, 40), base, sample(50, 30), 200, "a")
        assertEquals(listOf(12L, 20L), first.rows.map { it.counter.ns })
        val saved = WakeBaseline.decode(first.baseline.encode())!!
        val next = measure(sample(15, 44), saved, null, 300, "a")
        assertEquals(listOf(15L, 24L), next.rows.map { it.counter.ns })
        assertEquals(200L, next.windowMs)
    }

    @Test
    fun rebootEvenWithHigherUptimeAndBatteryEpochChangeStartNewWindows() {
        val snapshot = WakeSnapshot("l:100", mapOf("job" to WakeCounter(10, 2)))
        val base = WakeBaseline(snapshot, 100, "a")
        assertTrue(measure(snapshot, base, null, 200, "b").started)
        assertTrue(measure(snapshot, base, null, 90, "a").started)
        assertTrue(measure(snapshot.copy(source = "l:200"), base, null, 300, "a").started)
        assertTrue(measure(snapshot, null, null, 300, "a").started)
    }
}
