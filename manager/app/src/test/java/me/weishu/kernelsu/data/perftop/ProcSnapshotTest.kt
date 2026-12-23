package me.weishu.kernelsu.data.perftop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcSnapshotTest {
    private val key = ProcessKey(42, 12345)
    private val cpu = "cpu  100 20 30 400 5 6 7 8 90 15"
    private val row = "42 (worker ) task) S 1 2 3 4 5 2097152 0 0 0 0 20 3 0 0 10 0 7 0 12345 8192 2 0 0"

    private fun sample(header: String = cpu, rows: String = row) =
        requireNotNull(ProcSnapshot.parse("$header\n$rows", pageKb = 16))

    @Test
    fun parsesCommWithParenthesisAndUsesActualPageSize() {
        val stat = sample().processes.getValue(key)
        assertEquals("worker ) task", stat.name)
        assertEquals('S', stat.state)
        assertEquals(1, stat.parentPid)
        assertTrue(stat.kernel)
        assertEquals(7, stat.threads)
        assertEquals(23L, stat.ticks)
        assertEquals(32L, stat.rssKb)
    }

    @Test
    fun dividesByDeviceTicksWithoutCountingGuestTwice() {
        val before = sample()
        assertEquals(576L, before.totalTicks)
        val after = sample("cpu 180 20 50 400 5 6 7 8 140 18", row.replace("20 3", "25 8"))
        assertEquals(10f, requireNotNull(after.deviceCpu(key, before)), 0.001f)
    }

    @Test
    fun keepsIdleAndNewProcessesButDoesNotInheritReusedPidTicks() {
        val before = sample()
        val nextCpu = "cpu 100 20 30 500 5 6 7 8 90 15"
        val after = sample(nextCpu, "$row\n${row.replace("42 (", "43 (").replace("2097152", "0")}")
        assertEquals(0f, requireNotNull(after.deviceCpu(key, before)), 0f)
        val newKey = ProcessKey(43, 12345)
        assertFalse(after.processes.getValue(newKey).kernel)
        assertNull(after.deviceCpu(newKey, before))
        val reused = sample(nextCpu, row.replace("12345", "12346").replace("20 3", "80 3"))
        assertNull(reused.deviceCpu(ProcessKey(42, 12346), before))
        assertNull(reused.deviceCpu(key, before))
    }

    @Test
    fun missingBaselineOrCounterResetIsNotIdle() {
        val before = sample()
        assertNull(before.deviceCpu(key, null))
        assertNull(before.deviceCpu(key, before))
        assertNull(sample(cpu.replace("400", "300")).deviceCpu(key, before))
        assertNull(sample(cpu.replace("400", "500"), row.replace("20 3", "1 3")).deviceCpu(key, before))
    }

    @Test
    fun skipsTruncatedRowsAndRejectsUnreadableSnapshots() {
        assertNull(ProcSnapshot.parse("cpu 1 2\n$row", 4))
        assertNull(ProcSnapshot.parse("cpu 1 2 bad 4 5 6 7 8\n$row", 4))
        assertNull(ProcSnapshot.parse("$cpu\n42 (gone) S 1", 4))
        val valid = sample(rows = "not a process\n42 (gone) S 1\n$row")
        assertEquals(setOf(key), valid.processes.keys)
    }
}
