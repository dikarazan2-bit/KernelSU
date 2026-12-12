package me.weishu.kernelsu.ui.screen.tuning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SliderDefaults
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.bottombar.KernelTool
import me.weishu.kernelsu.ui.component.bottombar.KernelToolTopAppBarMiuix
import me.weishu.kernelsu.ui.component.bottombar.RegisterTabReselect
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.viewmodel.TuningUiState
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle

@Composable
fun TuningScreenMiuix(
    state: TuningUiState,
    actions: TuningActions,
    isRootTab: Boolean = false,
    bottomInnerPadding: Dp = 0.dp,
) {
    val navigator = LocalNavigator.current
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else colorScheme.surface
    val scrollBehavior = MiuixScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val listState = rememberLazyListState()

    if (isRootTab) {
        RegisterTabReselect(2) { listState.animateScrollToItem(0) }
    }

    Scaffold(
        topBar = {
                KernelToolTopAppBarMiuix(
                    currentTool = KernelTool.Tuning,
                    isRootTab = isRootTab,
                    titleRes = R.string.tuning_title,
                    navigator = navigator,
                    color = barColor,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                )
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars
            .add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding() +
                        maxOf(
                            bottomInnerPadding,
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                        ) + 24.dp,
                ),
                overscrollEffect = null,
            ) {
                state.errorMessage?.let { msg ->
                    item {
                        Text(
                            text = msg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = colorScheme.error,
                            fontSize = 14.sp,
                        )
                    }
                }

                // ---- PERSISTENCE ----
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SwitchPreference(
                            title = stringResource(R.string.tuning_persist_title),
                            summary = stringResource(
                                if (state.persist) R.string.tuning_persist_summary_on
                                else R.string.tuning_persist_summary_off
                            ),
                            enabled = true,
                            checked = state.persist,
                            onCheckedChange = actions.onSetPersist,
                        )
                    }
                }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        TuningDocsEntryMiuix(onClick = actions.onOpenTuningDocs)
                    }
                }

                // ---- THERMALS ----
                item { SectionHeaderMiuix(stringResource(R.string.tuning_section_thermals)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        val thermalName = state.profiles.firstOrNull { it.index == state.thermalIndex }?.name
                        val summary = when {
                            !state.thermalSupported -> stringResource(R.string.tuning_unsupported)
                            state.profiles.isEmpty() -> stringResource(R.string.tuning_profiles_unavailable)
                            thermalName == null -> stringResource(R.string.tuning_profiles_unavailable)
                            else -> stringResource(
                                R.string.tuning_thermal_current,
                                "${state.thermalIndex} ($thermalName)",
                            )
                        }
                        if (state.profiles.isNotEmpty()) {
                            OverlayDropdownPreference(
                                title = stringResource(R.string.tuning_thermal_profile),
                                summary = summary,
                                items = state.profiles.map { it.name },
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Thermostat,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = stringResource(R.string.tuning_thermal_profile),
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                enabled = state.thermalSupported,
                                selectedIndex = state.profiles
                                    .indexOfFirst { it.index == state.thermalIndex }
                                    .coerceAtLeast(0),
                                onSelectedIndexChange = { pos ->
                                    state.profiles.getOrNull(pos)?.let { actions.onSelectThermal(it.index) }
                                },
                            )
                        } else {
                            Text(
                                text = summary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                                color = colorScheme.onSurfaceVariantSummary,
                                fontSize = 14.sp,
                            )
                        }
                        PerAppThermalEntryMiuix(
                            count = state.thermalApps.size,
                            onClick = actions.onOpenThermalApps,
                        )
                        if (state.chargeCurrentSupported) {
                            val tenths = (state.chargeCurrent / 100_000L).toInt()
                            val currentLabel = "${tenths / 10}.${tenths % 10} A"
                            SwitchPreference(
                                title = stringResource(R.string.tuning_charge_current_title),
                                summary = stringResource(R.string.tuning_thermal_current, currentLabel),
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Bolt,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "Charge current",
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                enabled = true,
                                checked = state.chargeWritable,
                                onCheckedChange = actions.onSetChargeWritable,
                            )
                            if (state.chargeWritable) {
                                val minTenths = 10
                                val maxTenths = 100
                                val currentTenths = (state.chargeCurrent / 100_000L).toInt()
                                    .coerceIn(minTenths, maxTenths)

                                IntSliderMiuix(
                                    title = "Max Charging Current",
                                    value = currentTenths,
                                    range = minTenths..maxTenths,
                                    step = 5,
                                    formatter = { v -> "${v / 10}.${v % 10} A" },
                                    onValueChange = { v ->
                                        actions.onSetChargeCurrent(v * 100_000L)
                                    },
                                )
                            }
                        }
                        if (state.chargeLimitSupported) {
                            val chargeLimitSummary = when {
                                !state.chargeLimitEnabled ->
                                    stringResource(R.string.tuning_charge_limit_off_summary)
                                state.batteryCapacity >= 0 -> stringResource(
                                    R.string.tuning_charge_limit_summary_now,
                                    state.chargeLimitPercent,
                                    state.batteryCapacity,
                                )
                                else -> stringResource(
                                    R.string.tuning_charge_limit_summary,
                                    state.chargeLimitPercent,
                                )
                            }
                            SwitchPreference(
                                title = stringResource(R.string.tuning_charge_limit),
                                summary = chargeLimitSummary,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.BatteryFull,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = stringResource(R.string.tuning_charge_limit),
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                enabled = true,
                                checked = state.chargeLimitEnabled,
                                onCheckedChange = actions.onSetChargeLimitEnabled,
                            )
                            if (state.chargeLimitEnabled) {
                                IntSliderMiuix(
                                    title = stringResource(R.string.tuning_charge_limit_slider),
                                    value = state.chargeLimitPercent,
                                    range = 70..100,
                                    step = 5,
                                    formatter = { v -> "$v%" },
                                    onValueChange = actions.onSetChargeLimitPercent,
                                )
                            }
                        }
                        val bypassSummary = when {
                            !state.bypassSupported -> stringResource(R.string.tuning_unsupported)
                            state.bypassEnabled -> stringResource(R.string.tuning_bypass_on)
                            else -> stringResource(R.string.tuning_bypass_off)
                        }
                        SwitchPreference(
                            title = stringResource(R.string.tuning_bypass_charging),
                            summary = bypassSummary,
                            startAction = {
                                Icon(
                                    Icons.Rounded.BatteryChargingFull,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = stringResource(R.string.tuning_bypass_charging),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            enabled = state.bypassSupported,
                            checked = state.bypassEnabled,
                            onCheckedChange = actions.onSetBypass,
                        )
                        BatteryEntryMiuix(onClick = actions.onOpenBattery)
                        ThermalEntryMiuix(onClick = actions.onOpenThermalMonitor)
                    }
                }

                // ---- MEMORY ----
                if (state.memory.supported) {
                    item { SectionHeaderMiuix("Memory Management") }
                    item {
                        Card(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            Column {
                                // Swappiness — always exists, just might be RO
                                IntInputMiuix(
                                    title = "Swappiness",
                                    value = state.memory.swappiness,
                                    range = 0..100,
                                    enabled = !state.memory.swappinessRo,
                                    icon = Icons.Rounded.Memory,
                                    onValueChange = actions.onSetSwappiness,
                                )
                                if (state.memory.swappinessRo) {
                                    Text(
                                        "Read-only in this kernel.",
                                        color = colorScheme.error,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    )
                                }

                                // VFS Cache Pressure
                                if (state.memory.vfsSupported) {
                                    IntInputMiuix(
                                        title = "VFS Cache Pressure",
                                        value = state.memory.vfsCache,
                                        range = 0..1000,
                                        icon = Icons.Rounded.Storage,
                                        onValueChange = actions.onSetVfsCache,
                                    )
                                } else {
                                    Text(
                                        "VFS Cache Pressure is not supported in this kernel.",
                                        color = colorScheme.error,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    )
                                }

                                // kcompressd
                                if (state.memory.kcompressdSupported) {
                                    IntInputMiuix(
                                        title = "kcompressd",
                                        value = state.memory.kcompressd,
                                        range = 0..256,
                                        icon = Icons.Rounded.Compress,
                                        onValueChange = actions.onSetKcompressd,
                                    )
                                } else {
                                    Text(
                                        "kcompressd is not supported in this kernel.",
                                        color = colorScheme.error,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    )
                                }

                                // MGLRU
                                if (state.memory.mglruSupported) {
                                    SwitchPreference(
                                        title = "MGLRU",
                                        summary = stringResource(R.string.tuning_thermal_current, state.memory.mglruRaw),
                                        checked = state.memory.mglruEnabled,
                                        onCheckedChange = actions.onSetMglru,
                                    )
                                    if (state.memory.mglruEnabled) {
                                        IntInputMiuix(
                                            title = "MGLRU min_ttl_ms",
                                            value = state.memory.mglruTtl,
                                            range = 0..10000,
                                            icon = Icons.Rounded.Memory,
                                            onValueChange = actions.onSetMglruTtl,
                                        )
                                    }
                                } else {
                                    Text(
                                        "MGLRU is not supported in this kernel.",
                                        color = colorScheme.error,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    )
                                }

                                MemoryMonitorEntryMiuix(onClick = actions.onOpenMemoryMonitor)
                            }
                        }
                    }
                }

                // ---- ZRAM ----
                if (state.zram.supported) {
                    item { SectionHeaderMiuix("zRAM") }
                    item {
                        Card(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            // State row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Storage,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = "zRAM state",
                                    tint = colorScheme.onBackground,
                                )
                                Text(
                                    "State",
                                    fontSize = 16.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    if (state.zram.swapActive) "Active" else "Inactive",
                                    fontSize = 16.sp,
                                    color = if (state.zram.swapActive) colorScheme.primary
                                            else colorScheme.error,
                                )
                            }

                            // Size dropdown
                            val currentGb = (state.zram.disksize / (1024L * 1024L * 1024L)).coerceAtLeast(0L)

                            // Added 0L for Auto
                            val sizes = listOf(0L, 2L, 3L, 4L, 6L, 8L)
                            val labels = listOf("Auto (init default)", "2 GB", "3 GB", "4 GB", "6 GB", "8 GB")

                            // If the current size isn't in the list, default to index 0 (Auto)
                            val selectedIdx = sizes.indexOf(currentGb).takeIf { it >= 0 } ?: 0

                            OverlayDropdownPreference(
                                title = "Size",
                                summary = if (currentGb == 0L) stringResource(R.string.tuning_current_auto) else stringResource(R.string.tuning_thermal_current, "${currentGb} GB"),
                                items = labels,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Memory,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "zRAM size",
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                enabled = true,
                                selectedIndex = selectedIdx,
                                onSelectedIndexChange = { pos ->
                                    sizes.getOrNull(pos)?.let { actions.onSetZramSize(it) }
                                },
                            )

                            // Algorithm dropdown
                            val algos = state.zram.compAvailable
                            OverlayDropdownPreference(
                                title = "Compression Algorithm",
                                summary = stringResource(R.string.tuning_thermal_current, state.zram.compCurrent.ifEmpty { "—" }),
                                items = algos,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Compress,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "zRAM algorithm",
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                enabled = algos.isNotEmpty(),
                                selectedIndex = algos.indexOf(state.zram.compCurrent).coerceAtLeast(0),
                                onSelectedIndexChange = { pos ->
                                    algos.getOrNull(pos)?.let { actions.onSetZramAlgorithm(it) }
                                },
                            )
                        }
                    }
                }

                // ---- SCHEDULERS ----
                if (state.scheduler.skipHeadroomSupported || state.scheduler.peltMultiplierSupported || state.cgroups.isNotEmpty()) {
                    item { SectionHeaderMiuix(stringResource(R.string.tuning_section_schedulers)) }

                    // FakeDreamers
                    item { SubHeaderMiuix(stringResource(R.string.tuning_section_fakedreamers)) }
                    item {
                        Card(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            if (state.scheduler.peltMultiplierSupported) {
                                PeltMultiplierSwitchMiuix(
                                    checked = state.scheduler.peltMultiplier != 0,
                                    onCheckedChange = actions.onSetPeltMultiplier,
                                )
                            } else if (state.scheduler.skipHeadroomSupported) {
                                Text(
                                    stringResource(R.string.tuning_sched_pelt_unsupported),
                                    color = colorScheme.error,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                            if (state.scheduler.skipHeadroomSupported) {
                                SwitchPreference(
                                    title = stringResource(R.string.tuning_sched_skip_headroom),
                                    summary = stringResource(
                                        if (state.scheduler.skipHeadroom == 0) R.string.tuning_sched_skip_headroom_on
                                        else R.string.tuning_sched_skip_headroom_off
                                    ),
                                    enabled = true,
                                    checked = state.scheduler.skipHeadroom == 0,
                                    onCheckedChange = actions.onSetSkipHeadroom,
                                )
                                if (state.scheduler.skipHeadroom == 0) {
                                    if (state.scheduler.hrScalingSupported) {
                                        SwitchPreference(
                                            title = stringResource(R.string.tuning_sched_hr_scaling),
                                            summary = if (state.scheduler.hrScaling != 0) "On" else "Off",
                                            enabled = true,
                                            checked = state.scheduler.hrScaling != 0,
                                            onCheckedChange = actions.onSetHrScaling,
                                        )
                                        if (state.scheduler.hrScaling != 0) {
                                            if (state.scheduler.boostHrLpSupported) {
                                                IntSliderMiuix(
                                                    title = stringResource(R.string.tuning_sched_boost_lp),
                                                    value = state.scheduler.boostHrLp,
                                                    range = -50..100,
                                                    onValueChange = actions.onSetBoostHrLp,
                                                )
                                            }
                                            if (state.scheduler.boostHrBigSupported) {
                                                IntSliderMiuix(
                                                    title = stringResource(R.string.tuning_sched_boost_big),
                                                    value = state.scheduler.boostHrBig,
                                                    range = -50..100,
                                                    onValueChange = actions.onSetBoostHrBig,
                                                )
                                            }
                                            if (state.scheduler.boostHrPrimeSupported) {
                                                IntSliderMiuix(
                                                    title = stringResource(R.string.tuning_sched_boost_prime),
                                                    value = state.scheduler.boostHrPrime,
                                                    range = -50..30,
                                                    onValueChange = actions.onSetBoostHrPrime,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (!state.scheduler.peltMultiplierSupported) {
                                Text(
                                    "Not Supported, this is not a FakeDreamer Kernel.",
                                    color = colorScheme.error,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }

                    // CGroup
                    if (state.cgroups.isNotEmpty()) {
                        item { SubHeaderMiuix(stringResource(R.string.tuning_section_cgroup)) }
                        state.cgroups.forEach { cg ->
                            item {
                                Card(
                                    modifier = Modifier
                                        .padding(top = 12.dp)
                                        .fillMaxWidth()
                                ) {
                                    Text(
                                        text = cgroupLabelMiuix(cg.name),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        fontSize = 16.sp,
                                    )
                                    
                                    // UClamp Min & Max
                                    if (cg.uclampMinSupported && cg.uclampMaxSupported) {
                                        IntInputMiuix(
                                            title = stringResource(R.string.tuning_sched_uclamp_min),
                                            value = cg.uclampMin,
                                            range = 0..100,
                                            icon = Icons.Rounded.Speed,
                                            onValueChange = { actions.onSetCgroupUclampMin(cg.name, it) },
                                        )
                                        IntInputMiuix(
                                            title = stringResource(R.string.tuning_sched_uclamp_max),
                                            value = cg.uclampMax,
                                            range = 0..100,
                                            icon = Icons.Rounded.Speed,
                                            onValueChange = { actions.onSetCgroupUclampMax(cg.name, it) },
                                        )
                                    } else {
                                        Text(
                                            "UClamp is not supported in this kernel.",
                                            color = colorScheme.error,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        )
                                    }

                                    // CPU Shares
                                    if (cg.sharesSupported) {
                                        IntSliderMiuix(
                                            title = stringResource(R.string.tuning_sched_shares),
                                            value = (cg.shares * 100 / 20480).coerceIn(5, 100),
                                            range = 5..100,
                                            step = 5,
                                            icon = Icons.Rounded.Speed,
                                            onValueChange = { pct -> actions.onSetCgroupShares(cg.name, pct * 20480 / 100) },
                                        )
                                    } else {
                                        Text(
                                            "Fair group CPU scheduling is disabled in this kernel.",
                                            color = colorScheme.error,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- NETWORKING ----
                if (state.network.supported) {
                    item { SectionHeaderMiuix("Networking") }
                    item {
                        Card(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            OverlayDropdownPreference(
                                title = "TCP Cong. Alg.",
                                summary = stringResource(R.string.tuning_thermal_current, state.network.tcpCurrent),
                                items = state.network.tcpAvailable,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.NetworkCheck,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "TCP Congestion",
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                enabled = state.network.tcpAvailable.isNotEmpty(),
                                selectedIndex = state.network.tcpAvailable.indexOf(state.network.tcpCurrent).coerceAtLeast(0),
                                onSelectedIndexChange = { pos ->
                                    state.network.tcpAvailable.getOrNull(pos)?.let { actions.onSetTcpCongestion(it) }
                                },
                            )
                            
                            val qdiscs = listOf("fq_codel", "cake")
                            OverlayDropdownPreference(
                                title = "Queueing Discipline",
                                summary = stringResource(R.string.tuning_thermal_current, state.network.qdiscCurrent),
                                items = qdiscs,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Router,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = "QDisc",
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                enabled = true,
                                selectedIndex = qdiscs.indexOf(state.network.qdiscCurrent).coerceAtLeast(0),
                                onSelectedIndexChange = { pos ->
                                    qdiscs.getOrNull(pos)?.let { actions.onSetQdisc(it) }
                                },
                            )
                        }
                    }
                }

                // ---- MISCELLANEOUS ----
                item { SectionHeaderMiuix(stringResource(R.string.tuning_section_misc)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        ColorCalibrationEntryMiuix(onClick = actions.onOpenColorCalibration)
                    }
                }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                    ) {
                        CpuMonitorEntryMiuix(onClick = actions.onOpenCpuMonitor)
                    }
                }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                    ) {
                        GpuMonitorEntryMiuix(onClick = actions.onOpenGpuMonitor)
                    }
                }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                    ) {
                        WakeLockMonitorEntryMiuix(onClick = actions.onOpenWakelocks)
                    }
                }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                    ) {
                        PerfTopEntryMiuix(onClick = actions.onOpenPerfTop)
                    }
                }
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                    ) {
                        Column {
                            IntInputMiuix(
                                title = stringResource(R.string.tuning_pixel_density),
                                value = state.densityOverride ?: state.physicalDensity,
                                range = 240..1200,
                                enabled = state.physicalDensity > 0,
                                icon = Icons.Rounded.Palette,
                                onValueChange = actions.onSetDensity,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = state.densityOverride?.let { override ->
                                        stringResource(
                                            R.string.tuning_pixel_density_override,
                                            override,
                                            state.physicalDensity,
                                        )
                                    } ?: stringResource(
                                        R.string.tuning_pixel_density_physical,
                                        state.physicalDensity,
                                    ),
                                    fontSize = 12.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = actions.onResetDensity,
                                    enabled = state.densityOverride != null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                ) {
                                    Text(stringResource(R.string.tuning_reset), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderMiuix(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp),
        fontSize = 16.sp,
    )
}

@Composable
private fun SubHeaderMiuix(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
        color = colorScheme.onSurfaceVariantSummary,
        fontSize = 14.sp,
    )
}

@Composable
private fun PeltMultiplierSwitchMiuix(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    var locked by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(locked) {
        if (locked) {
            delay(2000)
            locked = false
            pending = null
        }
    }

    val displayChecked = pending ?: checked
    val summary = when {
        locked && displayChecked -> stringResource(R.string.tuning_sched_pelt_enabling)
        locked -> stringResource(R.string.tuning_sched_pelt_disabling)
        displayChecked -> "On"
        else -> "Off"
    }

    SwitchPreference(
        title = stringResource(R.string.tuning_sched_pelt_multiplier),
        summary = summary,
        enabled = !locked,
        checked = displayChecked,
        onCheckedChange = { value ->
            pending = value
            locked = true
            onCheckedChange(value)
        },
    )
}

@Composable
private fun IntSliderMiuix(
    title: String,
    value: Int,
    range: IntRange,
    step: Int = 1,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    formatter: (Int) -> String = { it.toString() },
    onValueChange: (Int) -> Unit,
) {
    var dragValue by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    modifier = Modifier.padding(end = 6.dp),
                    contentDescription = null,
                    tint = colorScheme.onBackground,
                )
            }
            Text(title, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(formatter(dragValue.roundToInt()), fontSize = 16.sp, color = colorScheme.onSurfaceVariantSummary)
        }
        Spacer(Modifier.height(4.dp))
        Slider(
            value = dragValue,
            onValueChange = { dragValue = it },
            onValueChangeFinished = { onValueChange(dragValue.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step).coerceAtLeast(0) - 1,
            enabled = enabled,
            // FORCE MIUIX COLORS
            colors = SliderDefaults.colors(
                thumbColor = colorScheme.primary,
                activeTrackColor = colorScheme.primary,
                activeTickColor = colorScheme.onPrimary,
            ),
            modifier = Modifier.height(32.dp) // Make slider slightly more compact
        )
    }
}

@Composable
private fun IntInputMiuix(
    title: String,
    value: Int,
    range: IntRange,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onValueChange: (Int) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }

    fun commit() {
        if (!enabled) return
        val parsed = text.toIntOrNull() ?: value
        val clamped = parsed.coerceIn(range.first, range.last)
        text = clamped.toString()
        if (clamped != value) onValueChange(clamped)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                modifier = Modifier.padding(end = 6.dp),
                contentDescription = null,
                tint = colorScheme.onBackground,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 16.sp,
                color = if (enabled) colorScheme.onBackground else colorScheme.onBackground.copy(alpha = 0.5f)
            )
            Text(
                stringResource(R.string.tuning_current_range, value, range.first, range.last),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(8.dp))

        BasicTextField(
            value = text,
            onValueChange = { new ->
                if (enabled && new.length <= 4 && new.all { it.isDigit() }) text = new
            },
            singleLine = true,
            enabled = enabled,
            textStyle = TextStyle(
                color = if (enabled) colorScheme.onBackground else colorScheme.onBackground.copy(alpha = 0.5f),
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            modifier = Modifier
                .width(64.dp)
                .height(36.dp)
                .border(
                    width = 1.dp,
                    color = if (enabled) colorScheme.primary else colorScheme.primary.copy(alpha = 0.3f),
                    shape = RoundedCornerShape(8.dp)
                ),
            decorationBox = { innerTextField ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    innerTextField()
                }
            }
        )
        
        Spacer(Modifier.width(8.dp))

        Button(
            onClick = { commit() },
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary
            ),
            modifier = Modifier
                .width(48.dp)
                .height(36.dp),
            contentPadding = PaddingValues(0.dp)
        ) {
            Text("Set", fontSize = 13.sp)
        }
    }
}

@Composable
private fun MemoryMonitorEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Memory,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.memory_monitor_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.memory_monitor_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun BatteryEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.BatteryChargingFull,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.battery_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.battery_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun CpuMonitorEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.DeveloperBoard,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.cpu_monitor_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.cpu_monitor_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun GpuMonitorEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Speed,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.gpu_monitor_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.gpu_monitor_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun WakeLockMonitorEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.wakelocks_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.wakelocks_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun PerfTopEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.QueryStats,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.perftop_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.perftop_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun ColorCalibrationEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tuning_color_calibration),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.tuning_color_calibration_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun PerAppThermalEntryMiuix(
    count: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Thermostat,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tuning_thermal_apps_title),
                fontSize = 15.sp,
            )
            Text(
                text = if (count == 0) {
                    stringResource(R.string.tuning_thermal_apps_summary_none)
                } else {
                    stringResource(R.string.tuning_thermal_apps_summary_count, count)
                },
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun ThermalEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Thermostat,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.thermal_monitor_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.thermal_monitor_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun TuningDocsEntryMiuix(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.MenuBook,
            contentDescription = null,
            tint = colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tuning_docs_entry_title),
                fontSize = 15.sp,
            )
            Text(
                text = stringResource(R.string.tuning_docs_entry_summary),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun cgroupLabelMiuix(name: String): String = when (name) {
    "background" -> stringResource(R.string.tuning_sched_cgroup_background)
    "top-app" -> stringResource(R.string.tuning_sched_cgroup_top_app)
    "foreground" -> stringResource(R.string.tuning_sched_cgroup_foreground)
    else -> name
}