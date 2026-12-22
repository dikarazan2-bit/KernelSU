package me.weishu.kernelsu.ui.screen.dmesg

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.component.ListPopupDefaults
import me.weishu.kernelsu.ui.component.ScrollToTopOnChange
import me.weishu.kernelsu.ui.component.SearchStatus
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import me.weishu.kernelsu.ui.component.miuix.GlassSearchButton
import me.weishu.kernelsu.ui.component.bottombar.KernelTool
import me.weishu.kernelsu.ui.component.bottombar.KernelToolNavigationIconMaterial
import me.weishu.kernelsu.ui.component.bottombar.KernelToolTitleDropdownMaterial
import me.weishu.kernelsu.ui.component.bottombar.RegisterTabReselect
import me.weishu.kernelsu.ui.component.bottombar.KernelToolTopAppBarMiuix
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.SearchAppBar
import me.weishu.kernelsu.ui.component.material.TopBarBackButton
import me.weishu.kernelsu.ui.component.miuix.SearchPager
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.theme.LocalMinimalWallpaperBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.util.DmesgEntry
import me.weishu.kernelsu.ui.util.exportDmesgToFile
import me.weishu.kernelsu.ui.util.saveDmesgToDownloads
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.viewmodel.DmesgOrder
import me.weishu.kernelsu.ui.viewmodel.DmesgUiState
import me.weishu.kernelsu.ui.viewmodel.DmesgViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun DmesgScreen(isRootTab: Boolean = false, bottomInnerPadding: Dp = 0.dp) {
    val viewModel = viewModel<DmesgViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigator = LocalNavigator.current

    when (LocalUiMode.current) {
        UiMode.Miuix -> DmesgScreenMiuix(
            uiState = uiState,
            onSearch = viewModel::setSearchQuery,
            onRefresh = viewModel::loadDmesg,
            onToggleLive = viewModel::toggleLiveMode,
            onSetOrder = viewModel::setOrder,
            onToggleFailureOnly = viewModel::setFailureOnly,
            onToggleProfessionalDisplay = viewModel::setProfessionalDisplay,
            context = context,
            navigator = navigator,
            isRootTab = isRootTab,
        )
        UiMode.Material, UiMode.Minimal -> DmesgScreenMaterial(
            uiState = uiState,
            onSearch = viewModel::setSearchQuery,
            onRefresh = viewModel::loadDmesg,
            onToggleLive = viewModel::toggleLiveMode,
            onSetOrder = viewModel::setOrder,
            onToggleFailureOnly = viewModel::setFailureOnly,
            onToggleProfessionalDisplay = viewModel::setProfessionalDisplay,
            context = context,
            navigator = navigator,
            isRootTab = isRootTab,
            bottomInnerPadding = bottomInnerPadding,
        )
    }
}

@Composable
fun DmesgScreenMiuix(
    uiState: DmesgUiState,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onToggleLive: () -> Unit,
    onSetOrder: (DmesgOrder) -> Unit,
    onToggleFailureOnly: (Boolean) -> Unit,
    onToggleProfessionalDisplay: (Boolean) -> Unit,
    context: Context,
    navigator: Navigator,
    isRootTab: Boolean = false,
) {
    val enableBlur = LocalEnableBlur.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop(enableBlur)
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else colorScheme.surface
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    var searchStatus by remember { mutableStateOf(SearchStatus(context.getString(R.string.dmesg_search))) }
    if (isRootTab) {
        RegisterTabReselect(2) {
            val target = if (searchStatus.isExpanded()) searchListState else listState
            target.animateScrollToItem(0)
        }
    }

    LaunchedEffect(uiState.searchQuery) {
        searchStatus = searchStatus.copy(
            searchText = uiState.searchQuery,
            resultStatus = if (uiState.searchQuery.isBlank()) SearchStatus.ResultStatus.DEFAULT else SearchStatus.ResultStatus.SHOW,
        )
    }

    fun onSearchStatusChange(nextStatus: SearchStatus) {
        searchStatus = nextStatus.copy(
            resultStatus = if (nextStatus.searchText.isBlank()) SearchStatus.ResultStatus.DEFAULT else SearchStatus.ResultStatus.SHOW,
        )
        onSearch(nextStatus.searchText)
    }

    val savedMessage = stringResource(R.string.dmesg_saved)
    val saveFailedMessage = stringResource(R.string.dmesg_save_failed)
    val noFailuresMessage = stringResource(R.string.dmesg_no_failures)
    fun saveDmesgInternal() {
        val snapshot = if (uiState.failureOnly) uiState.lines.filter { it.isFailure } else uiState.lines
        if (uiState.failureOnly && snapshot.isEmpty()) {
            Toast.makeText(context, noFailuresMessage, Toast.LENGTH_SHORT).show()
            return
        }
        coroutineScope.launch {
            val saved = withContext(Dispatchers.IO) {
                saveDmesgToDownloads(context, snapshot, uiState.failureOnly)
            }
            Toast.makeText(
                context,
                if (saved != null) savedMessage else saveFailedMessage,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val latestLines = rememberUpdatedState(uiState.filteredLines)
    ScrollToTopOnChange(listState, uiState.order, uiState.searchQuery) { latestLines.value }
    ScrollToTopOnChange(searchListState, uiState.order, uiState.searchQuery) { latestLines.value }

    MiuixScaffold(
        topBar = {
            KernelToolTopAppBarMiuix(
                currentTool = KernelTool.Dmesg,
                isRootTab = isRootTab,
                titleRes = R.string.dmesg_title,
                navigator = navigator,
                color = barColor,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                actions = {
                    GlassSearchButton(searchStatus.label) {
                        onSearchStatusChange(searchStatus.copy(current = SearchStatus.Status.EXPANDED))
                    }
                    MiuixIconButton(onClick = { onToggleFailureOnly(!uiState.failureOnly) }) {
                        MiuixIcon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = stringResource(R.string.dmesg_failure_only),
                            tint = if (uiState.failureOnly) colorScheme.error else colorScheme.onSurface,
                        )
                    }
                    MiuixIconButton(onClick = { onToggleProfessionalDisplay(!uiState.professionalDisplay) }) {
                        MiuixIcon(
                            imageVector = Icons.Outlined.FormatListNumbered,
                            contentDescription = stringResource(R.string.dmesg_professional),
                            tint = if (uiState.professionalDisplay) colorScheme.primary else colorScheme.onSurface,
                        )
                    }
                    MiuixIconButton(onClick = { saveDmesgInternal() }) {
                        MiuixIcon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = stringResource(R.string.dmesg_save_internal)
                        )
                    }
                            Box {
                                val showSortPopup = remember { mutableStateOf(false) }
                                OverlayListPopup(
                                    show = showSortPopup.value,
                                    popupPositionProvider = ListPopupDefaults.MenuPositionProvider,
                                    alignment = PopupPositionProvider.Align.TopEnd,
                                    onDismissRequest = { showSortPopup.value = false },
                                    content = {
                                        ListPopupColumn {
                                            val sortOptions = listOf(
                                                DmesgOrder.ASCENDING to R.string.dmesg_sort_asc,
                                                DmesgOrder.DESCENDING to R.string.dmesg_sort_desc,
                                            )
                                            sortOptions.forEachIndexed { index, (order, resId) ->
                                                DropdownImpl(
                                                    text = stringResource(resId),
                                                    optionSize = sortOptions.size,
                                                    isSelected = uiState.order == order,
                                                    onSelectedIndexChange = {
                                                        onSetOrder(order)
                                                        showSortPopup.value = false
                                                    },
                                                    index = index,
                                                )
                                            }
                                        }
                                    }
                                )
                                MiuixIconButton(
                                    onClick = { showSortPopup.value = true },
                                    holdDownState = showSortPopup.value
                                ) {
                                    MiuixIcon(
                                        imageVector = MiuixIcons.Symbol.Sort1.toImageVector(),
                                        contentDescription = stringResource(R.string.menu_sort)
                                    )
                                }
                            }
                            MiuixIconButton(onClick = onToggleLive) {
                                MiuixIcon(
                                    imageVector = if (uiState.isLiveMode) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (uiState.isLiveMode) "Pause" else "Play"
                                )
                            }
                            MiuixIconButton(onClick = {
                                shareDmesgLines(context, coroutineScope, uiState.filteredLines)
                            }) {
                                MiuixIcon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.share)
                                )
                            }
                        }
            )
        },
        popupHost = {},
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
                DmesgLinesListMiuix(
                    lines = uiState.filteredLines,
                    context = context,
                    listState = listState,
                    scrollBehavior = scrollBehavior,
                    innerPadding = innerPadding,
                    professional = uiState.professionalDisplay,
                )
            }
        val searchListContent: @Composable (LazyListState, PaddingValues) -> Unit = { s, padding ->
            DmesgLinesListMiuix(
                lines = uiState.filteredLines,
                context = context,
                listState = s,
                innerPadding = padding,
                professional = uiState.professionalDisplay,
            )
        }
        searchStatus.SearchPager(
            onSearchStatusChange = ::onSearchStatusChange,
            defaultResult = searchListContent,
            result = searchListContent,
        )
    }
}

@Composable
private fun DmesgLinesListMiuix(
    lines: List<DmesgEntry>,
    context: Context,
    listState: LazyListState,
    scrollBehavior: ScrollBehavior? = null,
    innerPadding: PaddingValues = PaddingValues(),
    bottomPadding: Dp = 0.dp,
    professional: Boolean = false,
) {
    val layoutDirection = LocalLayoutDirection.current
    val wallpaperBitmap = LocalMinimalWallpaperBitmap.current
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic()
            .overScrollVertical()
            .then(if (scrollBehavior != null) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier)
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding() + 6.dp,
            start = innerPadding.calculateStartPadding(layoutDirection),
            end = innerPadding.calculateEndPadding(layoutDirection),
            bottom = innerPadding.calculateBottomPadding() + bottomPadding + 12.dp,
        ),
    ) {
        item {
            MiuixText(
                text = "${lines.size} lines",
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        itemsIndexed(lines) { _, entry ->
            val copyLine = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("dmesg", entry.text))
                Toast.makeText(context, context.getString(R.string.copy_success), Toast.LENGTH_SHORT).show()
            }
            if (professional) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (wallpaperBitmap != null) {
                                Modifier.background(colorScheme.surfaceContainer, RoundedCornerShape(8.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clickable { copyLine() }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.background(colorScheme.primaryContainer, RoundedCornerShape(4.dp))
                    ) {
                        MiuixText(
                            text = entry.seq.toString(),
                            color = colorScheme.onPrimaryContainer,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    MiuixText(
                        text = entry.text,
                        color = if (entry.isFailure) colorScheme.error else colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    onClick = copyLine,
                ) {
                    MiuixText(
                        text = entry.text,
                        color = if (entry.isFailure) colorScheme.error else colorScheme.onSurface,
                        modifier = Modifier.padding(8.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun DmesgScreenMaterial(
    uiState: DmesgUiState,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onToggleLive: () -> Unit,
    onSetOrder: (DmesgOrder) -> Unit,
    onToggleFailureOnly: (Boolean) -> Unit,
    onToggleProfessionalDisplay: (Boolean) -> Unit,
    context: Context,
    navigator: Navigator,
    isRootTab: Boolean = false,
    bottomInnerPadding: Dp = 0.dp,
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val snackbarHostState = remember { SnackbarHostState() }
    var localSearchText by remember { mutableStateOf(uiState.searchQuery) }
    val isMinimal = LocalUiMode.current == UiMode.Minimal
    if (isRootTab) {
        RegisterTabReselect(2) {
            val target = if (localSearchText.isNotEmpty()) searchListState else listState
            target.animateScrollToItem(0)
        }
    }

    LaunchedEffect(uiState.searchQuery) {
        localSearchText = uiState.searchQuery
    }

    val latestLines = rememberUpdatedState(uiState.filteredLines)
    ScrollToTopOnChange(listState, uiState.order, uiState.searchQuery) { latestLines.value }
    ScrollToTopOnChange(searchListState, uiState.order, localSearchText) { latestLines.value }

    ExpressiveScaffold(
        containerColor = if (isMinimal) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            SearchAppBar(
                snackbarHostState = snackbarHostState,
                title = {
                    if (isRootTab) {
                        KernelToolTitleDropdownMaterial(KernelTool.Dmesg, navigator)
                    } else {
                        Text(stringResource(R.string.dmesg_title))
                    }
                },
                searchText = localSearchText,
                onSearchTextChange = {
                    localSearchText = it
                    onSearch(it)
                },
                onClearClick = {
                    localSearchText = ""
                    onSearch("")
                },
                navigationIcon = {
                    if (isRootTab) {
                        KernelToolNavigationIconMaterial(KernelTool.Dmesg)
                    } else {
                        TopBarBackButton(onClick = { navigator.pop() })
                    }
                },
                actions = {
                    var showSortMenu by remember { mutableStateOf(false) }

                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = stringResource(R.string.menu_sort)
                        )

                        DropdownMenuPopup(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            val sortOptions = listOf(
                                DmesgOrder.ASCENDING to R.string.dmesg_sort_asc,
                                DmesgOrder.DESCENDING to R.string.dmesg_sort_desc,
                            )
                            DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                                sortOptions.forEachIndexed { index, (order, resId) ->
                                    SelectableDropdownMenuItem(
                                        text = { Text(stringResource(resId)) },
                                        selected = uiState.order == order,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                            onSetOrder(order)
                                            showSortMenu = false
                                        },
                                        shapes = MenuDefaults.itemShape(
                                            index = index,
                                            count = sortOptions.size
                                        ),
                                        selectedLeadingIcon = {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    IconButton(onClick = onToggleLive) {
                        Icon(
                            if (uiState.isLiveMode) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            if (uiState.isLiveMode) "Pause" else "Play"
                        )
                    }
                    IconButton(onClick = { onToggleFailureOnly(!uiState.failureOnly) }) {
                        Icon(
                            Icons.Outlined.ErrorOutline,
                            stringResource(R.string.dmesg_failure_only),
                            tint = if (uiState.failureOnly) MaterialTheme.colorScheme.error else LocalContentColor.current,
                        )
                    }
                    IconButton(onClick = { onToggleProfessionalDisplay(!uiState.professionalDisplay) }) {
                        Icon(
                            Icons.Outlined.FormatListNumbered,
                            stringResource(R.string.dmesg_professional),
                            tint = if (uiState.professionalDisplay) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    }
                    IconButton(onClick = { saveDmesgInternalMaterial(context, coroutineScope, uiState) }) {
                        Icon(Icons.Filled.Save, stringResource(R.string.dmesg_save_internal))
                    }
                    IconButton(onClick = {
                        shareDmesgLines(context, coroutineScope, uiState.filteredLines)
                    }) {
                        Icon(Icons.Outlined.Share, stringResource(R.string.share))
                    }
                },
                scrollBehavior = scrollBehavior,
                searchContent = { bottomPadding, _ ->
                    DmesgLinesListMaterial(
                        lines = uiState.filteredLines,
                        context = context,
                        listState = searchListState,
                        scrollBehavior = scrollBehavior,
                        bottomPadding = bottomPadding,
                        professional = uiState.professionalDisplay,
                    )
                },
                defaultContent = { bottomPadding, _ ->
                    DmesgLinesListMaterial(
                        lines = uiState.filteredLines,
                        context = context,
                        listState = searchListState,
                        scrollBehavior = scrollBehavior,
                        bottomPadding = bottomPadding,
                        professional = uiState.professionalDisplay,
                    )
                },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        DmesgLinesListMaterial(
            lines = uiState.filteredLines,
            context = context,
            listState = listState,
            scrollBehavior = scrollBehavior,
            innerPadding = innerPadding,
            bottomPadding = if (isMinimal) {
                maxOf(bottomInnerPadding, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
            } else 0.dp,
            professional = uiState.professionalDisplay,
        )
    }
}

@Composable
private fun DmesgLinesListMaterial(
    lines: List<DmesgEntry>,
    context: Context,
    listState: LazyListState,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    innerPadding: PaddingValues = PaddingValues(),
    bottomPadding: Dp = 0.dp,
    professional: Boolean = false,
) {
    val wallpaperBitmap = LocalMinimalWallpaperBitmap.current
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .then(if (scrollBehavior != null) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding() + bottomPadding + 16.dp,
        ),
    ) {
        item {
            Text(
                text = "${lines.size} lines",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        itemsIndexed(lines) { _, entry ->
            val copyLine = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("dmesg", entry.text))
                Toast.makeText(context, context.getString(R.string.copy_success), Toast.LENGTH_SHORT).show()
            }
            if (professional) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (wallpaperBitmap != null) {
                                Modifier.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clickable { copyLine() }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = entry.seq.toString(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = entry.text,
                        color = if (entry.isFailure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    onClick = copyLine,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceBright
                    )
                ) {
                    Text(
                        text = entry.text,
                        color = if (entry.isFailure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(8.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

private fun saveDmesgInternalMaterial(context: Context, scope: CoroutineScope, uiState: DmesgUiState) {
    val snapshot = if (uiState.failureOnly) uiState.lines.filter { it.isFailure } else uiState.lines
    if (uiState.failureOnly && snapshot.isEmpty()) {
        Toast.makeText(context, context.getString(R.string.dmesg_no_failures), Toast.LENGTH_SHORT).show()
        return
    }
    scope.launch {
        val saved = withContext(Dispatchers.IO) {
            saveDmesgToDownloads(context, snapshot, uiState.failureOnly)
        }
        Toast.makeText(
            context,
            context.getString(if (saved != null) R.string.dmesg_saved else R.string.dmesg_save_failed),
            Toast.LENGTH_SHORT,
        ).show()
    }
}

private fun shareDmesgLines(context: Context, scope: CoroutineScope, lines: List<DmesgEntry>) {
    scope.launch {
        val uri = exportDmesgToFile(context, lines.map { it.text }) ?: return@launch
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_STREAM, uri)
            setDataAndType(uri, "text/plain")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, null))
    }
}
