package me.weishu.kernelsu.ui.component.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

internal data class ChartPoint(val timeMs: Long, val value: Float?)

/** Points are oldest first. Nulls and missed intervals both break the fill and stroke. */
@Composable
internal fun TimeSeriesChart(
    points: List<ChartPoint>,
    durationMs: Long,
    maxGapMs: Long,
    ceiling: Float,
    accent: Color,
    grid: Color,
    label: Color,
    formatAge: (Long) -> String,
    formatValue: (Float?) -> String,
    modifier: Modifier = Modifier,
) {
    val end = points.lastOrNull()?.timeMs ?: 0L
    val start = end - durationMs
    var cursor by remember(durationMs) { mutableStateOf<Float?>(null) }
    val target = cursor?.let { start + (durationMs * it).toLong() }
    val selected = target?.let { time ->
        points.minByOrNull { abs(it.timeMs - time) }?.takeIf { abs(it.timeMs - time) <= maxGapMs / 2 }
    }
    val inspected = selected?.timeMs ?: target
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(144.dp).pointerInput(durationMs) {
                // Observe without consuming vertical drags from the parent list.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    try {
                        var change = down
                        while (change.pressed && !change.isConsumed) {
                            cursor = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        }
                    } finally {
                        cursor = null
                    }
                }
            },
        ) {
            val inset = 4.dp.toPx()
            val bottom = size.height - inset
            val height = bottom - inset
            fun x(time: Long) = (time - start).toFloat() / durationMs * size.width
            fun y(value: Float) = bottom - (value / ceiling).coerceIn(0f, 1f) * height
            for (i in 0..4) {
                val level = inset + height * i / 4
                drawLine(grid, Offset(0f, level), Offset(size.width, level))
            }
            val fill = Brush.verticalGradient(listOf(accent.copy(alpha = 0.36f), accent.copy(alpha = 0.03f)))
            val line = Path()
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            var index = 0
            while (index < points.size) {
                val first = points[index++]
                val value = first.value ?: continue
                var last = first
                line.reset()
                line.moveTo(x(first.timeMs), y(value))
                while (index < points.size) {
                    val next = points[index]
                    val nextValue = next.value ?: break
                    if (next.timeMs - last.timeMs > maxGapMs) break
                    line.lineTo(x(next.timeMs), y(nextValue))
                    last = next
                    index++
                }
                if (first === last) {
                    drawCircle(accent, 3.dp.toPx(), Offset(x(first.timeMs), y(value)))
                } else {
                    drawPath(line, accent, style = stroke)
                    line.lineTo(x(last.timeMs), bottom)
                    line.lineTo(x(first.timeMs), bottom)
                    line.close()
                    drawPath(line, fill)
                }
            }
            if (inspected != null) {
                val px = x(inspected)
                drawLine(label, Offset(px, inset), Offset(px, bottom), 1.dp.toPx())
                selected?.value?.let { drawCircle(accent, 4.dp.toPx(), Offset(px, y(it))) }
            }
        }
        // The canvas time axis runs left to right in every locale.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatAge(durationMs), color = label, fontSize = 12.sp)
                val center = if (inspected == null) formatAge(durationMs / 2) else {
                    "${formatAge(end - inspected)}  ${formatValue(selected?.value)}"
                }
                Text(center, color = if (inspected == null) label else accent, fontSize = 12.sp)
                Text(formatAge(0), color = label, fontSize = 12.sp)
            }
        }
    }
}
