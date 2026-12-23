package me.weishu.kernelsu.ui.screen.wakelockmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.wakelocks.WakeGroup
import me.weishu.kernelsu.data.wakelocks.WakeLockRow
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.TonalCard
import me.weishu.kernelsu.ui.component.material.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.viewmodel.WakeLockMonitorUiState
import me.weishu.kernelsu.ui.viewmodel.WakeLockMonitorViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun WakeLockMonitorScreen() {
    val viewModel = viewModel<WakeLockMonitorViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.monitor() }
    }

    val callbacks = WakeLockCallbacks(
        onToggle = viewModel::setEnabled,
        onReset = viewModel::reset,
        onRefresh = viewModel::refresh,
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> WakeLockMonitorMiuix(state, callbacks)
        UiMode.Material, UiMode.Minimal -> WakeLockMonitorMaterial(state, callbacks)
    }
}

private data class WakeLockCallbacks(
    val onToggle: (Boolean) -> Unit,
    val onReset: () -> Unit,
    val onRefresh: () -> Unit,
)

// ---------------------------------------------------------------------------
// Material / Minimal
// ---------------------------------------------------------------------------

@Composable
private fun WakeLockMonitorMaterial(state: WakeLockMonitorUiState, callbacks: WakeLockCallbacks) {
    val navigator = LocalNavigator.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val layoutDirection = LocalLayoutDirection.current
    val isMinimal = LocalUiMode.current == UiMode.Minimal
    val colors = WakeLockColors(
        label = MaterialTheme.colorScheme.onSurfaceVariant,
        value = MaterialTheme.colorScheme.onSurface,
        accent = MaterialTheme.colorScheme.primary,
        divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )

    ExpressiveScaffold(
        containerColor = if (isMinimal) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.wakelocks_title),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        WakeLockContent(
            state = state,
            callbacks = callbacks,
            isMiuix = false,
            colors = colors,
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                start = innerPadding.calculateStartPadding(layoutDirection),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
            ),
        )
    }
}

// ---------------------------------------------------------------------------
// Miuix
// ---------------------------------------------------------------------------

@Composable
private fun WakeLockMonitorMiuix(state: WakeLockMonitorUiState, callbacks: WakeLockCallbacks) {
    val navigator = LocalNavigator.current
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val barColor = if (backdrop != null) Color.Transparent else colorScheme.surface
    val scrollBehavior = MiuixScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val colors = WakeLockColors(
        label = colorScheme.onSurfaceVariantSummary,
        value = colorScheme.onBackground,
        accent = colorScheme.primary,
        divider = colorScheme.outline.copy(alpha = 0.4f),
    )

    MiuixScaffold(
        topBar = {
                MiuixTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.wakelocks_title),
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        MiuixIconButton(onClick = { navigator.pop() }) {
                            MiuixIcon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                tint = colorScheme.onSurface,
                            )
                        }
                    },
                )
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars
            .add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            WakeLockContent(
                state = state,
                callbacks = callbacks,
                isMiuix = true,
                colors = colors,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    start = innerPadding.calculateStartPadding(layoutDirection) + 12.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection) + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() +
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                ),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Shared content
// ---------------------------------------------------------------------------

private data class WakeLockColors(
    val label: Color,
    val value: Color,
    val accent: Color,
    val divider: Color,
)

@Composable
private fun WakeLockContent(
    state: WakeLockMonitorUiState,
    callbacks: WakeLockCallbacks,
    isMiuix: Boolean,
    colors: WakeLockColors,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
) {
    var group by rememberSaveable { mutableStateOf(WakeGroup.Kernel) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(WakeSort.Time) }
    var sinceBoot by rememberSaveable { mutableStateOf(false) }
    val totals = sinceBoot && group == WakeGroup.Kernel
    val sample = state.samples[group]
    val appNames = if (group == WakeGroup.Apps) state.appNames else emptyMap()
    val allRows = if (totals) remember(state.kernelTotals) {
        state.kernelTotals?.entries.orEmpty().map { (key, value) -> WakeLockRow(key, value) }
    } else sample?.rows.orEmpty()
    val rows = remember(allRows, query, sort, appNames) {
        val order = when (sort) {
            WakeSort.Time -> compareByDescending<WakeLockRow> { it.counter.ns }
            WakeSort.Count -> compareByDescending<WakeLockRow> { it.counter.count }
            WakeSort.Name -> compareBy<WakeLockRow> { it.name.lowercase() }
        }
        val term = query.trim()
        allRows.filter { row ->
            row.name.contains(term, ignoreCase = true) ||
                row.uid?.let { appNames[it]?.contains(term, ignoreCase = true) } == true
        }
            .sortedWith(order.thenByDescending { it.counter.count }.thenBy { it.name })
    }
    LazyColumn(modifier = modifier, contentPadding = contentPadding) {
        item {
            ToggleCard(
                enabled = state.enabled,
                onToggle = callbacks.onToggle,
                isMiuix = isMiuix,
                colors = colors,
            )
        }
        if (state.enabled) {
            item {
                WakeLockCard(isMiuix, top = 4) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choices(WakeGroup.entries, group, colors, { it.title }) {
                            group = it
                            query = ""
                        }
                        val info = when (group) {
                            WakeGroup.Apps -> R.string.wm_partial
                            WakeGroup.Reasons -> R.string.wm_reasons_info
                            WakeGroup.Kernel -> when (sample?.baseline?.snapshot?.source) {
                                "class" -> R.string.wm_class
                                "proc" -> R.string.wm_proc
                                else -> R.string.wm_table
                            }
                        }
                        Text(stringResource(info), color = colors.label, fontSize = 13.sp)
                        if (group == WakeGroup.Kernel) {
                            Choices(listOf(false, true), sinceBoot, colors, {
                                if (it) R.string.wm_since_boot else R.string.wm_since_reset
                            }) { sinceBoot = it }
                        }
                        if (sample != null) {
                            val period = if (totals) stringResource(R.string.wm_lifetime)
                            else stringResource(R.string.wm_window, formatDuration(sample.windowMs))
                            Text(period, color = colors.value)
                            if (allRows.any { it.counter.active != null }) {
                                Text(
                                    stringResource(R.string.wm_sources, allRows.size, allRows.count { it.counter.active == true }),
                                    color = colors.label,
                                )
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            Text(
                                stringResource(R.string.wakelocks_refresh),
                                Modifier.clickable(!state.busy, role = Role.Button, onClick = callbacks.onRefresh).padding(12.dp),
                                color = if (state.busy) colors.label else colors.accent,
                            )
                            Text(
                                stringResource(R.string.wm_reset),
                                Modifier.clickable(role = Role.Button) {
                                                                    sinceBoot = false
                                                                    callbacks.onReset()
                                                                }.padding(12.dp),
                                color = colors.accent,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().background(colors.divider, RoundedCornerShape(12.dp)).padding(12.dp),
                            textStyle = TextStyle(color = colors.value, fontSize = 15.sp),
                            cursorBrush = SolidColor(colors.accent),
                            decorationBox = { input ->
                                Box {
                                    if (query.isEmpty()) Text(stringResource(R.string.wm_search), color = colors.label)
                                    input()
                                }
                            },
                        )
                        Choices(WakeSort.entries, sort, colors, { it.title }) { sort = it }
                        val status = when {
                            group !in state.samples -> R.string.wakelocks_reading
                            sample == null && group == WakeGroup.Kernel -> R.string.wm_kernel_missing
                            sample == null || !sample.reported -> R.string.wm_battery_missing
                            allRows.isNotEmpty() && rows.isEmpty() -> R.string.wm_no_matches
                            !totals && sample.started && rows.isEmpty() -> R.string.wm_started
                            rows.isEmpty() -> R.string.wm_quiet
                            else -> null
                        }
                        if (status != null) Text(stringResource(status), color = colors.label)
                    }
                }
            }
            items(rows, key = { it.name }) { row ->
                WakeLockCard(isMiuix, top = 4) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        row.uid?.let { appNames[it] }?.let { Text(it, color = colors.label) }
                        Text(row.name, color = colors.value, fontWeight = FontWeight.Medium)
                        Text(formatCounter(row.counter.ns), color = colors.accent)
                        row.counter.count?.let { Text(stringResource(R.string.wm_events, it), color = colors.label) }
                        if (row.counter.active == true) Text(stringResource(R.string.wm_active), color = colors.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun WakeLockCard(
    isMiuix: Boolean,
    top: Int = 12,
    bottom: Int = 4,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isMiuix) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = top.dp, bottom = bottom.dp),
        ) {
            Column(content = content)
        }
    } else {
        TonalCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = top.dp, bottom = bottom.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun ToggleCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    isMiuix: Boolean,
    colors: WakeLockColors,
) {
    WakeLockCard(isMiuix = isMiuix, top = 12, bottom = 4) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(R.string.wakelocks_toggle_title),
                    color = colors.value,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = stringResource(R.string.wm_toggle),
                    color = colors.label,
                    fontSize = 12.sp,
                )
            }
            if (isMiuix) {
                MiuixSwitch(checked = enabled, onCheckedChange = onToggle)
            } else {
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
        }
    }
}

/** Compact form, like the reference: `8 m 22 s` rather than `0 h 8 m 22 s`. */
@Composable
private fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    val parts = buildList {
        if (days > 0L) add(stringResource(R.string.wakelocks_unit_days, days))
        if (days > 0L || hours > 0L) add(stringResource(R.string.wakelocks_unit_hours, hours))
        if (days > 0L || hours > 0L || minutes > 0L) {
            add(stringResource(R.string.wakelocks_unit_minutes, minutes))
        }
        add(stringResource(R.string.wakelocks_unit_seconds, seconds))
    }
    return parts.joinToString(" ")
}

private val WakeGroup.title: Int
    get() = when (this) {
        WakeGroup.Kernel -> R.string.wm_kernel
        WakeGroup.Apps -> R.string.wm_apps
        WakeGroup.Reasons -> R.string.wm_reasons
    }

private enum class WakeSort(val title: Int) {
    Time(R.string.wm_time), Count(R.string.wm_count), Name(R.string.wm_name),
}

@Composable
private fun <T> Choices(options: List<T>, selected: T, colors: WakeLockColors, title: (T) -> Int, select: (T) -> Unit) {
    Row(Modifier.selectableGroup().horizontalScroll(rememberScrollState())) {
        options.forEach { option ->
            val checked = option == selected
            Text(
                stringResource(title(option)),
                modifier = Modifier
                    .background(if (checked) colors.accent.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(12.dp))
                    .selectable(checked, role = Role.Tab) { select(option) }
                    .padding(12.dp),
                color = if (checked) colors.accent else colors.label,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun formatCounter(ns: Long): String {
    val ms = ns / 1_000_000
    val remainder = ns % 1_000_000
    val parts = mutableListOf<String>()
    if (ms >= 1000) parts.add(formatDuration(ms))
    if (ms % 1000 != 0L || ns == 0L) parts.add(stringResource(R.string.wm_ms, ms % 1000))
    if (remainder != 0L) parts.add(stringResource(R.string.wm_ns, remainder))
    return parts.joinToString(" ")
}
