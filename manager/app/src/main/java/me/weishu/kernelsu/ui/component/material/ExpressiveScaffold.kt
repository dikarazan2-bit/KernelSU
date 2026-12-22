package me.weishu.kernelsu.ui.component.material

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.theme.LocalMinimalWallpaperBitmap
import me.weishu.kernelsu.ui.theme.minimalScrimColor

@Composable
fun ExpressiveScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = if (LocalUiMode.current == UiMode.Minimal) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    },
    contentColor: Color = if (containerColor == Color.Transparent) {
        // contentColorFor() returns Color.Unspecified for a transparent container, and
        // Scaffold forwards that to LocalContentColor, leaving Text and Icon without an
        // explicit colour unpainted. Name the theme ink instead.
        MaterialTheme.colorScheme.onBackground
    } else {
        contentColorFor(containerColor)
    },
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {
    val minimal = LocalUiMode.current == UiMode.Minimal && containerColor == Color.Transparent
    Scaffold(
        modifier = modifier,
        topBar = {
            if (minimal) {
                // Keep the search field and its focus when the wallpaper finishes decoding.
                Box(minimalHeaderBackground()) { topBar() }
            } else {
                topBar()
            }
        },
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        floatingActionButton = floatingActionButton,
        floatingActionButtonPosition = floatingActionButtonPosition,
        containerColor = containerColor,
        contentColor = contentColor,
        contentWindowInsets = contentWindowInsets,
    ) { insets ->
        if (minimal) {
            MinimalViewport(insets, content)
        } else {
            content(insets)
        }
    }
}

@Composable
private fun minimalHeaderBackground(): Modifier {
    if (LocalMinimalWallpaperBitmap.current == null) return Modifier
    val tint = minimalScrimColor(stronger = false)
    return remember(tint) {
        Modifier.background(
            Brush.verticalGradient(
                0f to tint.copy(alpha = tint.alpha * 0.65f),
                0.55f to tint.copy(alpha = tint.alpha * 0.42f),
                1f to tint.copy(alpha = 0f),
            )
        )
    }
}

// Lazy list contentPadding scrolls away. Reserve the measured header outside the
// scrollable viewport instead, including the status bar and optional search row.
@Composable
private fun MinimalViewport(insets: PaddingValues, content: @Composable (PaddingValues) -> Unit) {
    // Defer the collapsing bar's changing height to layout, not recomposition.
    // Keep the content centered even with a cutout or navigation bar on just one side.
    val frame = remember(insets) {
        object : PaddingValues by PaddingValues(0.dp) {
            private fun side(direction: LayoutDirection) = maxOf(
                insets.calculateLeftPadding(direction), insets.calculateRightPadding(direction),
            )
            override fun calculateLeftPadding(layoutDirection: LayoutDirection) = side(layoutDirection)
            override fun calculateRightPadding(layoutDirection: LayoutDirection) = side(layoutDirection)
            override fun calculateTopPadding() = insets.calculateTopPadding()
        }
    }
    val remaining = remember(insets) {
        object : PaddingValues by PaddingValues(0.dp) {
            override fun calculateBottomPadding() = insets.calculateBottomPadding()
        }
    }
    Box(Modifier.padding(frame).consumeWindowInsets(frame).clipToBounds()) {
        content(remaining)
    }
}

/** Minimal keeps the page ground visible without a separate toolbar surface. */
@Composable
fun expressiveTopAppBarColors(
    containerColor: Color = if (LocalUiMode.current == UiMode.Minimal) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    },
    scrolledContainerColor: Color = containerColor,
): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = containerColor,
    scrolledContainerColor = scrolledContainerColor,
)

/**
 * Group label above a [me.weishu.kernelsu.ui.component.material.SegmentedColumn].
 *
 * Every settings-style page uses this one header so section titles, the accent
 * colour and the 16dp gutter match the list below them. The old code mixed
 * 24dp/16dp gutters and titleMedium/titleSmall, which is what put headings out
 * of line with their own content.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    val topGap = if (LocalUiMode.current == UiMode.Minimal) 8.dp else 20.dp
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = topGap, bottom = 8.dp),
    )
}
