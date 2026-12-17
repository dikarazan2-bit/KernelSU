package me.weishu.kernelsu.ui.screen.tuning

import androidx.compose.runtime.Immutable

@Immutable
data class SchedulerState(
    val skipHeadroomSupported: Boolean = false,
    val skipHeadroom: Int = 1,
    val peltMultiplierSupported: Boolean = false,
    val peltMultiplier: Int = 0,
    val hrScalingSupported: Boolean = false,
    val hrScaling: Int = 0,
    val boostHrLpSupported: Boolean = false,
    val boostHrLp: Int = 0,
    val boostHrBigSupported: Boolean = false,
    val boostHrBig: Int = 0,
    val boostHrPrimeSupported: Boolean = false,
    val boostHrPrime: Int = 0,
) {
    val supported get() = skipHeadroomSupported || peltMultiplierSupported || hrScalingSupported ||
        boostHrLpSupported || boostHrBigSupported || boostHrPrimeSupported
}

@Immutable
data class CgroupState(
    val name: String,
    val uclampMinSupported: Boolean = false,
    val uclampMin: Int = 0,
    val uclampMaxSupported: Boolean = false,
    val uclampMax: Int = 100,
    val sharesSupported: Boolean = false,
    val shares: Int = 1024,
) {
    val minRange get() = 0..(if (uclampMaxSupported) uclampMax else 100)
    val maxRange get() = (if (uclampMinSupported) uclampMin else 0)..100
}

@Immutable
data class NetworkState(
    val tcpAvailable: List<String> = emptyList(),
    val tcpCurrent: String = "",
    val qdiscCurrent: String = "",
) {
    val tcpSupported get() = tcpCurrent.isNotBlank() && tcpAvailable.isNotEmpty()
    val qdiscSupported get() = qdiscCurrent.isNotBlank()
    val supported get() = tcpSupported || qdiscSupported
    val qdiscs get() = listOf("fq_codel", "cake", qdiscCurrent).filter { it.isNotBlank() }.distinct()
}

@Immutable
data class MemoryState(
    val swappinessSupported: Boolean = false,
    val swappinessRo: Boolean = false,
    val swappiness: Int = 60,
    // VFS
    val vfsSupported: Boolean = false,
    val vfsCache: Int = 100,
    // kcompressd
    val kcompressdSupported: Boolean = false,
    val kcompressd: Int = 24,
    // MGLRU
    val mglruSupported: Boolean = false,
    val mglruRaw: String = "0x0000",
    val mglruEnabled: Boolean = false,
    val mglruTtlSupported: Boolean = false,
    val mglruTtl: Int = 1000,
) {
    val supported get() = swappinessSupported || vfsSupported || kcompressdSupported || mglruSupported || mglruTtlSupported
}

@Immutable
data class ZramState(
    val supported: Boolean = false,
    val disksize: Long = 0L,
    val sizeGb: Long = 0L,
    val compCurrent: String = "",
    val compAvailable: List<String> = emptyList(),
    val swapActive: Boolean = false,
) {
    val status get() = if (swapActive) "Active (${disksize shr 20} MiB)" else "Inactive"
    val sizes get() = if (swapActive) listOf(0L, 2L, 3L, 4L, 6L, 8L) else listOf(0L, sizeGb).distinct()
    val sizeLabels get() = sizes.map { if (it == 0L) "Auto (init default)" else "$it GB" }
}

@Immutable
data class ThermalAppMapping(
    val uid: Int,
    val profileIndex: Int,
)

@Immutable
data class TuningActions(
    val onBack: () -> Unit,
    val onOpenMemoryMonitor: () -> Unit,
    val onOpenCpuMonitor: () -> Unit,
    val onOpenGpuMonitor: () -> Unit,
    val onOpenWakelocks: () -> Unit,
    val onOpenPerfTop: () -> Unit,
    val onOpenBattery: () -> Unit,
    val onOpenThermalMonitor: () -> Unit,
    val onOpenThermalApps: () -> Unit,
    val onOpenColorCalibration: () -> Unit,
    val onSetDensity: (Int) -> Unit,
    val onResetDensity: () -> Unit,
    val onSelectThermal: (Int) -> Unit,
    val onSetChargeWritable: (Boolean) -> Unit,
    val onSetChargeCurrent: (Long) -> Unit,
    val onSetChargeLimitEnabled: (Boolean) -> Unit,
    val onSetChargeLimitPercent: (Int) -> Unit,
    val onSetBypass: (Boolean) -> Unit,
    // Persistence
    val onSetPersist: (Boolean) -> Unit,
    val onOpenTuningDocs: () -> Unit,
    // Scheduler — FakeDreamers
    val onSetSkipHeadroom: (Boolean) -> Unit,
    val onSetPeltMultiplier: (Boolean) -> Unit,
    val onSetHrScaling: (Boolean) -> Unit,
    val onSetBoostHrLp: (Int) -> Unit,
    val onSetBoostHrBig: (Int) -> Unit,
    val onSetBoostHrPrime: (Int) -> Unit,
    // Scheduler — CGroup
    val onSetCgroupUclampMin: (String, Int) -> Unit,
    val onSetCgroupUclampMax: (String, Int) -> Unit,
    val onSetCgroupShares: (String, Int) -> Unit,
    // Networking
    val onSetTcpCongestion: (String) -> Unit,
    val onSetQdisc: (String) -> Unit,
    // Memory
    val onSetSwappiness: (Int) -> Unit,
    val onSetVfsCache: (Int) -> Unit,
    val onSetKcompressd: (Int) -> Unit,
    val onSetMglru: (Boolean) -> Unit,
    val onSetMglruTtl: (Int) -> Unit,
    // zRAM
    val onSetZramSize: (Long) -> Unit,
    val onSetZramAlgorithm: (String) -> Unit,
)