package me.weishu.kernelsu.ui.screen.perftop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.util.Locale
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.perftop.PerfTopProcess
import me.weishu.kernelsu.data.perftop.ProcessKind
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.material.TonalCard
import me.weishu.kernelsu.ui.viewmodel.PerfTopUiState
import me.weishu.kernelsu.ui.viewmodel.PerfTopViewModel
import top.yukonga.miuix.kmp.basic.Card

private enum class Sort(val label: Int, val order: Comparator<PerfTopProcess>) {
    CPU(R.string.perftop_column_cpu, compareByDescending<PerfTopProcess> { it.cpuPercent }.thenByDescending { it.resKb }),
    RAM(R.string.perftop_column_ram, compareByDescending { it.resKb }),
    PID(R.string.perftop_column_pid, compareBy { it.pid }),
    NAME(R.string.perftop_column_name, compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
}

private fun ProcessKind?.label() = when (this) {
    null -> R.string.perf_top_all
    ProcessKind.Apps -> R.string.perf_top_apps
    ProcessKind.System -> R.string.perf_top_system
    ProcessKind.Kernel -> R.string.perf_top_kernel
}

@Composable
internal fun PerfTopContent(
    state: PerfTopUiState,
    viewModel: PerfTopViewModel,
    isMiuix: Boolean,
    colors: PerfTopColors,
    modifier: Modifier,
    contentPadding: PaddingValues,
) {
    var paused by rememberSaveable { mutableStateOf(false) }
    var interval by rememberSaveable { mutableStateOf(3) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<ProcessKind?>(null) }
    var sort by rememberSaveable { mutableStateOf(Sort.CPU) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel, paused, interval) {
        if (!paused) lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.poll(interval)
        }
    }

    val rows = remember(state.processes, filter, query, sort) {
        val term = query.trim()
        state.processes.filter { process ->
            (filter == null || process.kind == filter) && (
                term.isEmpty() || process.name.contains(term, ignoreCase = true) ||
                    process.application?.packageName?.contains(term, ignoreCase = true) == true ||
                    process.pid.toString().contains(term) || process.uid?.toString()?.contains(term) == true
                )
        }.sortedWith(sort.order.thenBy { it.pid })
    }
    val inset = if (isMiuix) 0.dp else 16.dp
    LazyColumn(modifier = modifier, contentPadding = contentPadding) {
        item(key = "controls") {
            val cardModifier = Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 8.dp)
            val controls: @Composable () -> Unit = {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.perftop_processes_title) + " (${rows.size})",
                            Modifier.weight(1f), color = colors.value, fontWeight = FontWeight.SemiBold,
                        )
                        Action(stringResource(R.string.perf_top_interval, interval), colors) {
                            interval = when (interval) {
                                1 -> 3
                                3 -> 5
                                5 -> 10
                                else -> 1
                            }
                        }
                        Action(stringResource(if (paused) R.string.perf_top_resume else R.string.perf_top_pause), colors) {
                            paused = !paused
                        }
                        IconButton(onClick = viewModel::refresh, enabled = !paused) {
                            Icon(
                                Icons.Rounded.Refresh, stringResource(R.string.perftop_refresh),
                                tint = if (paused) colors.label else colors.accent,
                            )
                        }
                    }
                    Text(stringResource(R.string.perf_top_scale), color = colors.label, fontSize = 12.sp)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).background(colors.divider, RoundedCornerShape(12.dp)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f).padding(12.dp),
                            textStyle = TextStyle(color = colors.value, fontSize = 14.sp),
                            cursorBrush = SolidColor(colors.accent),
                            singleLine = true,
                            decorationBox = { input ->
                                Box {
                                    if (query.isEmpty()) Text(
                                        stringResource(R.string.perf_top_search), color = colors.label, fontSize = 13.sp,
                                    )
                                    input()
                                }
                            },
                        )
                        if (query.isNotEmpty()) Action(stringResource(R.string.perf_top_clear), colors) { query = "" }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        for (kind in listOf<ProcessKind?>(null) + ProcessKind.entries) {
                            Action(stringResource(kind.label()), colors, selected = kind == filter) { filter = kind }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        for (column in Sort.entries) {
                            val label = stringResource(column.label)
                            val direction = if (column == Sort.CPU || column == Sort.RAM) {
                                R.string.perf_top_sort_desc
                            } else {
                                R.string.perf_top_sort_asc
                            }
                            Text(
                                if (sort == column) stringResource(direction, label) else label,
                                modifier = (if (column == Sort.NAME) Modifier.weight(1f) else Modifier.width(68.dp))
                                    .clickable { sort = column }.padding(vertical = 10.dp),
                                color = if (sort == column) colors.accent else colors.label,
                                fontWeight = FontWeight.Medium, fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            if (isMiuix) {
                Card(modifier = cardModifier) { controls() }
            } else {
                TonalCard(modifier = cardModifier, shape = RoundedCornerShape(16.dp)) { controls() }
            }
        }
        if (rows.isEmpty()) {
            item(key = "status") {
                val message = when {
                    state.unavailable -> R.string.perftop_unavailable
                    !state.loaded -> R.string.perftop_reading
                    else -> R.string.perf_top_no_matches
                }
                Text(stringResource(message), Modifier.padding(inset + 12.dp), color = colors.label)
            }
        }
        items(rows, key = { "${it.pid}:${it.startTicks}" }, contentType = { "process" }) { process ->
            ProcessRow(process, colors, Modifier.padding(horizontal = inset))
        }
    }
}

@Composable
private fun Action(text: String, colors: PerfTopColors, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.background(if (selected) colors.divider else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = colors.accent, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun ProcessRow(process: PerfTopProcess, colors: PerfTopColors, modifier: Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val cpu = remember(process.cpuPercent) { process.cpuPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—" }
    val ram = remember(process.resKb) {
        if (process.resKb < 1024L) "${process.resKb} KiB" else "${process.resKb / 1024L} MiB"
    }
    Column(modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(cpu, Modifier.width(68.dp), color = colors.value, fontSize = 13.sp)
            Text(ram, Modifier.width(68.dp), color = colors.value, fontSize = 13.sp)
            Text(process.pid.toString(), Modifier.width(68.dp), color = colors.value, fontSize = 13.sp)
            Column(Modifier.weight(1f)) {
                Text(process.name, color = colors.value, fontSize = 13.sp, maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
                process.application?.let {
                    Text(it.packageName, color = colors.label, fontSize = 11.sp, maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (expanded) {
            Row(
                Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                process.application?.let { AppIconImage(Modifier.size(36.dp), it, it.packageName) }
                Column {
                    process.kind?.let { Text(stringResource(it.label()), color = colors.accent, fontSize = 12.sp) }
                    Text(
                        stringResource(
                            R.string.perf_top_details, process.pid, process.parentPid, process.uid?.toString() ?: "—",
                            process.state.toString(), process.threads, process.resKb,
                        ),
                        color = colors.label, fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
