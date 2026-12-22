package me.weishu.kernelsu.ui.component.bottombar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ui.LocalKernelTool
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.theme.LocalEnableFloatingBottomBar
import me.weishu.kernelsu.ui.util.BlurredBar
import me.weishu.kernelsu.ui.util.LocalPageBackdrop

@Composable
fun BottomBarMaterial(
    navigationBadge: NavigationBadgeState,
    modifier: Modifier = Modifier,
) {
    val fullFeatured = Natives.isFullFeatured()
    if (!fullFeatured) return

    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val minimal = LocalUiMode.current == UiMode.Minimal
    val bottomBlurBackdrop = if (minimal) LocalPageBackdrop.current else null
    val dockColor = when {
        bottomBlurBackdrop != null -> Color.Transparent
        minimal && LocalEnableBlur.current -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val mainPagerState = LocalMainPagerState.current
    val currentKernelTool = LocalKernelTool.current
    val haptic = LocalHapticFeedback.current
    var showToolSelectDialog by remember { mutableStateOf(false) }
    val longPressTimeout = LocalViewConfiguration.current.longPressTimeoutMillis

    val settingsRepo = remember { SettingsRepositoryImpl() }
    var showTips by remember { mutableStateOf(!settingsRepo.bottomBarToolTipsShown) }

    val items = remember(currentKernelTool) {
        listOf(
            Triple(R.string.home, Icons.Filled.Home, Icons.Outlined.Home),
            Triple(R.string.superuser, Icons.Filled.Shield, Icons.Outlined.Shield),
            Triple(currentKernelTool.label, currentKernelTool.filledIcon, currentKernelTool.outlinedIcon),
            Triple(R.string.module, Icons.Filled.Extension, Icons.Outlined.Extension),
            Triple(R.string.settings, Icons.Filled.Settings, Icons.Outlined.Settings)
        )
    }

    if (enableFloatingBottomBar) {
        FloatingBottomBarMaterial(
            items = items,
            dockColor = dockColor,
            selectedPage = mainPagerState.selectedPage,
            onSelectPage = { mainPagerState.animateToPage(it) },
            navigationBadge = navigationBadge,
            showTips = showTips,
            onDismissTips = {
                showTips = false
                settingsRepo.bottomBarToolTipsShown = true
            },
            onKernelToolLongPress = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                settingsRepo.bottomBarToolTipsShown = true
                showTips = false
                showToolSelectDialog = true
            },
            modifier = modifier,
        )
    } else {
        BlurredBar(bottomBlurBackdrop, blendColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.82f)) {
        ShortNavigationBar(
            modifier = modifier,
            containerColor = dockColor,
            windowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
            )
        ) {
            items.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                val selected = mainPagerState.selectedPage == index
                ShortNavigationBarItem(
                    modifier = if (index == 2) {
                        // Use Initial pass to intercept before the item's internal selectable,
                        // consume the down event so the built-in click handler never fires.
                        Modifier.pointerInput(longPressTimeout) {
                            awaitEachGesture {
                                val down = awaitFirstDown(pass = PointerEventPass.Initial)
                                down.consume()
                                val up = withTimeoutOrNull(longPressTimeout) {
                                    waitForUpOrCancellation(pass = PointerEventPass.Initial)
                                }
                                if (up == null) {
                                    // Long press
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    settingsRepo.bottomBarToolTipsShown = true
                                    showTips = false
                                    showToolSelectDialog = true
                                } else {
                                    up.consume()
                                    // Tap
                                    mainPagerState.animateToPage(index)
                                }
                            }
                        }
                    } else Modifier,
                    selected = selected,
                    onClick = {
                        mainPagerState.animateToPage(index)
                    },
                    icon = {
                        Box(contentAlignment = Alignment.Center) {
                            NavigationIconWithBadge(
                                icon = if (selected) selectedIcon else unselectedIcon,
                                contentDescription = stringResource(label),
                                badge = badgeFor(index, navigationBadge),
                            )
                            if (index == 2 && showTips) {
                                KernelToolTipsMaterial(
                                    onDismiss = {
                                        showTips = false
                                        settingsRepo.bottomBarToolTipsShown = true
                                    }
                                )
                            }
                        }
                    },
                    label = {
                        Text(
                            stringResource(label),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
        }
    }

    KernelToolSelectDialog(
        show = showToolSelectDialog,
        currentTool = currentKernelTool,
        onSelected = { tool ->
            settingsRepo.bottomBarKernelTool = tool.id
            settingsRepo.bottomBarToolTipsShown = true
            showTips = false
        },
        onDismissRequest = {
            showToolSelectDialog = false
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingBottomBarMaterial(
    items: List<Triple<Int, ImageVector, ImageVector>>,
    dockColor: Color,
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    navigationBadge: NavigationBadgeState,
    showTips: Boolean,
    onDismissTips: () -> Unit,
    onKernelToolLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (navBarBottomPadding != 0.dp) 12.dp + navBarBottomPadding else 20.dp

    // Minimal-only: hold and slide along the floating dock to preview a tab, and only
    // commit the page change once the finger is released (same feel as the Miuix dock).
    val dragToSwitch = LocalUiMode.current == UiMode.Minimal
    val minimalBackdrop = if (dragToSwitch) LocalPageBackdrop.current else null
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var isDragging by remember { mutableStateOf(false) }
    var dragPreviewIndex by remember { mutableIntStateOf(selectedPage) }
    val latestSelectedPage by rememberUpdatedState(selectedPage)
    val latestOnSelectPage by rememberUpdatedState(onSelectPage)
    val activeIndex = if (isDragging) dragPreviewIndex else selectedPage

    // Equal slots keep the draw and pointer coordinates independent of label width.
    var pillProgress by remember { mutableFloatStateOf(selectedPage.toFloat()) }
    LaunchedEffect(activeIndex, isDragging) {
        // While dragging, the pointer handler writes pillProgress directly; animating here
        // would fight it and reintroduce the lag that made the pill trail the finger.
        if (!dragToSwitch || isDragging || pillProgress == activeIndex.toFloat()) return@LaunchedEffect
        animate(
            initialValue = pillProgress,
            targetValue = activeIndex.toFloat(),
            animationSpec = tween(durationMillis = 200, easing = LinearOutSlowInEasing),
        ) { value, _ -> pillProgress = value }
    }
    val pillColor = MaterialTheme.colorScheme.primaryContainer

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 12.dp, bottom = bottomPadding),
        contentAlignment = Alignment.Center
    ) {
        BlurredBar(
            backdrop = minimalBackdrop,
            blendColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f),
            shape = CircleShape,
        ) {
        Surface(
            shape = CircleShape,
            color = dockColor,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .wrapContentWidth()
                .pointerInput(Unit) {
                    detectTapGestures { }
                }
        ) {
            Row(
                modifier = Modifier
                    .height(64.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .selectableGroup()
                    .then(
                        if (dragToSwitch) {
                            Modifier
                                .widthIn(max = 280.dp)
                                .fillMaxWidth()
                                .drawBehind {
                                    val slot = size.width / items.size
                                    val index = if (rtl) items.lastIndex - pillProgress else pillProgress
                                    val inset = 2.dp.toPx().coerceAtMost(slot / 2f)
                                    drawRoundRect(
                                        color = pillColor,
                                        topLeft = Offset(index * slot + inset, 0f),
                                        size = Size(slot - 2 * inset, size.height),
                                        cornerRadius = CornerRadius(size.height / 2f),
                                    )
                                }
                                .pointerInput(rtl, items.size) {
                                    fun preview(x: Float) {
                                        val fraction = x / size.width.coerceAtLeast(1)
                                        val position = (if (rtl) 1f - fraction else fraction) * items.size - 0.5f
                                        pillProgress = position.coerceIn(0f, items.lastIndex.toFloat())
                                        dragPreviewIndex = pillProgress.roundToInt()
                                    }
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            isDragging = true
                                            preview(offset.x)
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            preview(change.position.x)
                                            change.consume()
                                        },
                                        onDragEnd = {
                                            // Commit the page change before clearing the drag
                                            // flag: animateToPage updates selectedPage
                                            // synchronously, so the pill's next target is already
                                            // the new tab and it never snaps back.
                                            val target = dragPreviewIndex
                                            if (target != latestSelectedPage) {
                                                latestOnSelectPage(target)
                                            }
                                            isDragging = false
                                        },
                                        onDragCancel = {
                                            isDragging = false
                                        },
                                    )
                                }
                        } else {
                            Modifier
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (dragToSwitch) 0.dp else 3.dp)
            ) {
                items.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                    val selected = selectedPage == index
                    val highlighted = activeIndex == index
                    val animationSpec = tween<Color>(durationMillis = if (dragToSwitch) 160 else 250, easing = FastOutSlowInEasing)

                    val bgColor by animateColorAsState(
                        targetValue = if (!dragToSwitch && highlighted) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = animationSpec,
                        label = "floatingBarBgColor"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = animationSpec,
                        label = "floatingBarContentColor"
                    )
                    val hPadding = if (dragToSwitch) 0.dp else animateDpAsState(
                        targetValue = if (selected) 14.dp else 10.dp,
                        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                        label = "floatingBarHPadding"
                    ).value
                    val iconScale = if (dragToSwitch) animateFloatAsState(
                        targetValue = if (highlighted) 1.08f else 1f,
                        animationSpec = tween(160, easing = LinearOutSlowInEasing),
                        label = "minimalDockIconScale",
                    ) else null

                    val itemInteractionSource = remember(index) { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .then(
                                if (dragToSwitch) Modifier.weight(1f)
                                else Modifier.defaultMinSize(minWidth = if (selected) 56.dp else 46.dp)
                            )
                            .then(
                                if (index == 2) {
                                    Modifier.combinedClickable(
                                        interactionSource = itemInteractionSource,
                                        indication = null,
                                        onClick = {
                                            onSelectPage(index)
                                        },
                                        onLongClick = onKernelToolLongPress
                                    )
                                } else {
                                    Modifier.clickable(
                                        interactionSource = itemInteractionSource,
                                        indication = null,
                                        onClick = {
                                            onSelectPage(index)
                                        }
                                    )
                                }
                            )
                            .semantics {
                                role = Role.Tab
                                this.selected = selected
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Background pill and ripple indication (clipped so ripple conforms to pill shape)
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(CircleShape)
                                .background(bgColor)
                                .indication(
                                    interactionSource = itemInteractionSource,
                                    indication = ripple(bounded = true)
                                )
                        )

                        // Foreground content: unclipped so badges are never cut off
                        CompositionLocalProvider(LocalContentColor provides contentColor) {
                            Row(
                                modifier = Modifier.padding(horizontal = hPadding),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = if (iconScale == null) Modifier else Modifier.graphicsLayer {
                                        scaleX = iconScale.value
                                        scaleY = iconScale.value
                                    },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    NavigationIconWithBadge(
                                        icon = if (highlighted) selectedIcon else unselectedIcon,
                                        contentDescription = if (selected && !dragToSwitch) null else stringResource(label),
                                        badge = badgeFor(index, navigationBadge),
                                    )
                                    if (index == 2 && showTips) {
                                        KernelToolTipsMaterial(
                                            onDismiss = onDismissTips
                                        )
                                    }
                                }

                                if (!dragToSwitch) AnimatedVisibility(
                                    visible = selected,
                                    enter = expandHorizontally(
                                        animationSpec = tween(250, easing = FastOutSlowInEasing),
                                        expandFrom = Alignment.Start
                                    ) + fadeIn(animationSpec = tween(200)),
                                    exit = shrinkHorizontally(
                                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                                        shrinkTowards = Alignment.Start
                                    ) + fadeOut(animationSpec = tween(150))
                                ) {
                                    Text(
                                        text = stringResource(label),
                                        color = contentColor,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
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
internal fun NavigationIconWithBadge(
    icon: ImageVector,
    contentDescription: String?,
    badge: NavBadge?,
) {
    if (badge != null) {
        BadgedBox(
            badge = {
                when (badge.tone) {
                    BadgeTone.Alert -> Badge {
                        Text(badge.count.toString())
                    }

                    BadgeTone.Accent -> Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(badge.count.toString())
                    }
                }
            }
        ) {
            Icon(icon, contentDescription)
        }
    } else {
        Icon(icon, contentDescription)
    }
}
