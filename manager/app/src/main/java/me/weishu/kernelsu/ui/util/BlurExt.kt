package me.weishu.kernelsu.ui.util

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.component.liquid.lens
import me.weishu.kernelsu.ui.component.liquid.vibrancy
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

val LocalPageBackdrop = compositionLocalOf<LayerBackdrop?> { null }

@Composable
fun rememberBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || !isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
}

/** Same as above, but captures over a given background color (e.g. a Material surface). */
@Composable
fun rememberBlurBackdrop(enableBlur: Boolean, backgroundColor: Color): LayerBackdrop? {
    if (!enableBlur || !isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = backgroundColor)
}

/**
 * Capture with an extra underlay sampled behind the content (e.g. the Minimal
 * wallpaper ground), so consumers sampling this backdrop blur the ground too
 * without clearing the captured layer with an opaque color.
 */
@Composable
fun rememberBlurBackdrop(
    enableBlur: Boolean,
    backgroundColor: Color,
    onDrawUnderlay: DrawScope.() -> Unit,
): LayerBackdrop? {
    if (!enableBlur || !isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = backgroundColor, onDrawUnderlay = onDrawUnderlay)
}

/**
 * Frosted-glass backdrop ground: the same recipe as the Miuix glass dock —
 * vibrancy + blur + lens refraction over [backdrop], under a translucent
 * [color] surface. The lens pass bends the backdrop at rounded edges, which
 * is what gives the reference pill/top-bar its gradient glass look; on plain
 * rectangles it is a no-op and only the frosted blur remains.
 */
fun Modifier.frostedBackdrop(
    backdrop: LayerBackdrop?,
    shape: Shape,
    color: Color,
    blurRadius: androidx.compose.ui.unit.Dp = 4.dp,
): Modifier {
    if (backdrop == null) return this
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            padding = maxOf(padding, 40.dp.toPx())
            vibrancy()
            blur(blurRadius.toPx(), blurRadius.toPx())
            lens(
                refractionHeight = 24.dp.toPx(),
                refractionAmount = 24.dp.toPx(),
            )
        },
        onDrawSurface = { drawRect(color) },
    )
}

/**
 * Top/bottom bar ground that frosts whatever was captured into [backdrop]
 * (the page content behind the bar) under a translucent theme tint.
 */
@Composable
fun BlurredBar(
    backdrop: LayerBackdrop?,
    blendColor: Color = MiuixTheme.colorScheme.surface.copy(alpha = 0.87f),
    shape: Shape = RectangleShape,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.frostedBackdrop(backdrop, shape, blendColor)) {
        content()
    }
}
