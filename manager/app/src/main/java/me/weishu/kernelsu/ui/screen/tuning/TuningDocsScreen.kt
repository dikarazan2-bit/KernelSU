package me.weishu.kernelsu.ui.screen.tuning

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.TonalCard
import me.weishu.kernelsu.ui.component.material.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun TuningDocsScreen() {
    when (LocalUiMode.current) {
        UiMode.Miuix -> TuningDocsScreenMiuix()
        UiMode.Material, UiMode.Minimal -> TuningDocsScreenMaterial()
    }
}

// ---------------------------------------------------------------------------
// Content
// ---------------------------------------------------------------------------

private data class DocItem(
    val name: String,
    val what: String,
    val values: String,
    val recommended: String,
)

private data class DocSection(
    val title: String,
    val items: List<DocItem>,
)

@Composable
private fun tuningIntro() = listOf(
    stringResource(R.string.tuning_guide_intro_1),
    stringResource(R.string.tuning_guide_intro_2),
    stringResource(R.string.tuning_guide_intro_3),
)

@Composable
private fun tuningSections() = listOf(
    DocSection(
        title = stringResource(R.string.tuning_guide_section_1),
        items = listOf(
            DocItem(
                name = stringResource(R.string.tuning_guide_item_01_name),
                what = stringResource(R.string.tuning_guide_item_01_what),
                values = stringResource(R.string.tuning_guide_item_01_values),
                recommended = stringResource(R.string.tuning_guide_item_01_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_02_name),
                what = stringResource(R.string.tuning_guide_item_02_what),
                values = stringResource(R.string.tuning_guide_item_02_values),
                recommended = stringResource(R.string.tuning_guide_item_02_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_03_name),
                what = stringResource(R.string.tuning_guide_item_03_what),
                values = stringResource(R.string.tuning_guide_item_03_values),
                recommended = stringResource(R.string.tuning_guide_item_03_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_04_name),
                what = stringResource(R.string.tuning_guide_item_04_what),
                values = stringResource(R.string.tuning_guide_item_04_values),
                recommended = stringResource(R.string.tuning_guide_item_04_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_05_name),
                what = stringResource(R.string.tuning_guide_item_05_what),
                values = stringResource(R.string.tuning_guide_item_05_values),
                recommended = stringResource(R.string.tuning_guide_item_05_recommended),
            ),
        ),
    ),
    DocSection(
        title = stringResource(R.string.tuning_guide_section_2),
        items = listOf(
            DocItem(
                name = stringResource(R.string.tuning_guide_item_06_name),
                what = stringResource(R.string.tuning_guide_item_06_what),
                values = stringResource(R.string.tuning_guide_item_06_values),
                recommended = stringResource(R.string.tuning_guide_item_06_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_07_name),
                what = stringResource(R.string.tuning_guide_item_07_what),
                values = stringResource(R.string.tuning_guide_item_07_values),
                recommended = stringResource(R.string.tuning_guide_item_07_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_08_name),
                what = stringResource(R.string.tuning_guide_item_08_what),
                values = stringResource(R.string.tuning_guide_item_08_values),
                recommended = stringResource(R.string.tuning_guide_item_08_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_09_name),
                what = stringResource(R.string.tuning_guide_item_09_what),
                values = stringResource(R.string.tuning_guide_item_09_values),
                recommended = stringResource(R.string.tuning_guide_item_09_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_10_name),
                what = stringResource(R.string.tuning_guide_item_10_what),
                values = stringResource(R.string.tuning_guide_item_10_values),
                recommended = stringResource(R.string.tuning_guide_item_10_recommended),
            ),
        ),
    ),
    DocSection(
        title = stringResource(R.string.tuning_guide_section_3),
        items = listOf(
            DocItem(
                name = stringResource(R.string.tuning_guide_item_11_name),
                what = stringResource(R.string.tuning_guide_item_11_what),
                values = stringResource(R.string.tuning_guide_item_11_values),
                recommended = stringResource(R.string.tuning_guide_item_11_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_12_name),
                what = stringResource(R.string.tuning_guide_item_12_what),
                values = stringResource(R.string.tuning_guide_item_12_values),
                recommended = stringResource(R.string.tuning_guide_item_12_recommended),
            ),
        ),
    ),
    DocSection(
        title = stringResource(R.string.tuning_guide_section_4),
        items = listOf(
            DocItem(
                name = stringResource(R.string.tuning_guide_item_13_name),
                what = stringResource(R.string.tuning_guide_item_13_what),
                values = stringResource(R.string.tuning_guide_item_13_values),
                recommended = stringResource(R.string.tuning_guide_item_13_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_14_name),
                what = stringResource(R.string.tuning_guide_item_14_what),
                values = stringResource(R.string.tuning_guide_item_14_values),
                recommended = stringResource(R.string.tuning_guide_item_14_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_15_name),
                what = stringResource(R.string.tuning_guide_item_15_what),
                values = stringResource(R.string.tuning_guide_item_15_values),
                recommended = stringResource(R.string.tuning_guide_item_15_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_16_name),
                what = stringResource(R.string.tuning_guide_item_16_what),
                values = stringResource(R.string.tuning_guide_item_16_values),
                recommended = stringResource(R.string.tuning_guide_item_16_recommended),
            ),
        ),
    ),
    DocSection(
        title = stringResource(R.string.tuning_guide_section_5),
        items = listOf(
            DocItem(
                name = stringResource(R.string.tuning_guide_item_17_name),
                what = stringResource(R.string.tuning_guide_item_17_what),
                values = stringResource(R.string.tuning_guide_item_17_values),
                recommended = stringResource(R.string.tuning_guide_item_17_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_18_name),
                what = stringResource(R.string.tuning_guide_item_18_what),
                values = stringResource(R.string.tuning_guide_item_18_values),
                recommended = stringResource(R.string.tuning_guide_item_18_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_19_name),
                what = stringResource(R.string.tuning_guide_item_19_what),
                values = stringResource(R.string.tuning_guide_item_19_values),
                recommended = stringResource(R.string.tuning_guide_item_19_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_20_name),
                what = stringResource(R.string.tuning_guide_item_20_what),
                values = stringResource(R.string.tuning_guide_item_20_values),
                recommended = stringResource(R.string.tuning_guide_item_20_recommended),
            ),
        ),
    ),
    DocSection(
        title = stringResource(R.string.tuning_guide_section_6),
        items = listOf(
            DocItem(
                name = stringResource(R.string.tuning_guide_item_21_name),
                what = stringResource(R.string.tuning_guide_item_21_what),
                values = stringResource(R.string.tuning_guide_item_21_values),
                recommended = stringResource(R.string.tuning_guide_item_21_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_22_name),
                what = stringResource(R.string.tuning_guide_item_22_what),
                values = stringResource(R.string.tuning_guide_item_22_values),
                recommended = stringResource(R.string.tuning_guide_item_22_recommended),
            ),
        ),
    ),
    DocSection(
        title = stringResource(R.string.tuning_guide_section_7),
        items = listOf(
            DocItem(
                name = stringResource(R.string.tuning_guide_item_23_name),
                what = stringResource(R.string.tuning_guide_item_23_what),
                values = stringResource(R.string.tuning_guide_item_23_values),
                recommended = stringResource(R.string.tuning_guide_item_23_recommended),
            ),
            DocItem(
                name = stringResource(R.string.tuning_guide_item_24_name),
                what = stringResource(R.string.tuning_guide_item_24_what),
                values = stringResource(R.string.tuning_guide_item_24_values),
                recommended = stringResource(R.string.tuning_guide_item_24_recommended),
            ),
        ),
    ),
)

@Composable
private fun DocItemContent(
    item: DocItem,
    titleColor: Color,
    bodyColor: Color,
    accentColor: Color,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            text = item.name,
            color = titleColor,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.what,
            color = bodyColor,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.tuning_guide_values, item.values),
            color = bodyColor,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.tuning_guide_recommended, item.recommended),
            color = accentColor,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}

// ---------------------------------------------------------------------------
// Material
// ---------------------------------------------------------------------------

@Composable
private fun TuningDocsScreenMaterial() {
    val navigator = LocalNavigator.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val layoutDirection = LocalLayoutDirection.current
    val isMinimal = LocalUiMode.current == UiMode.Minimal

    ExpressiveScaffold(
        containerColor = if (isMinimal) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.tuning_docs_title),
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
        val sections = tuningSections()
        LazyColumn(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                start = innerPadding.calculateStartPadding(layoutDirection),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
            ),
        ) {
            item {
                TonalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 13.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.tuning_guide_howto),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        tuningIntro().forEach { line ->
                            Text(
                                text = "- $line",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }
            }

            sections.forEach { section ->
                item { DocsSectionHeaderMaterial(section.title) }
                item {
                    TonalCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column {
                            section.items.forEachIndexed { index, docItem ->
                                DocItemContent(
                                    item = docItem,
                                    titleColor = MaterialTheme.colorScheme.onSurface,
                                    bodyColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                )
                                if (index != section.items.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "kcompressd, the PELT multiplier tweak and DVFS headroom are custom features of this kernel. Everything can be reverted by choosing the recommended value or by turning off \"Persist on boot\" and rebooting.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun DocsSectionHeaderMaterial(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 4.dp),
    )
}

// ---------------------------------------------------------------------------
// Miuix
// ---------------------------------------------------------------------------

@Composable
private fun TuningDocsScreenMiuix() {
    val navigator = LocalNavigator.current
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else colorScheme.surface
    val scrollBehavior = MiuixScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    MiuixScaffold(
        topBar = {
                MiuixTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.tuning_docs_title),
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
        val sections = tuningSections()
        androidx.compose.foundation.layout.Box(
            modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier,
        ) {
            LazyColumn(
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
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                ),
                overscrollEffect = null,
            ) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.tuning_guide_howto),
                                color = colorScheme.onBackground,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(6.dp))
                            tuningIntro().forEach { line ->
                                Text(
                                    text = "- $line",
                                    color = colorScheme.onSurfaceVariantSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }
                    }
                }

                sections.forEach { section ->
                    item {
                        Text(
                            text = section.title,
                            color = colorScheme.onBackground,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                section.items.forEachIndexed { index, docItem ->
                                    DocItemContent(
                                        item = docItem,
                                        titleColor = colorScheme.onBackground,
                                        bodyColor = colorScheme.onSurfaceVariantSummary,
                                        accentColor = colorScheme.primary,
                                    )
                                    if (index != section.items.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = colorScheme.outline.copy(alpha = 0.4f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "kcompressd, the PELT multiplier tweak and DVFS headroom are custom features of this kernel. Everything can be reverted by choosing the recommended value or by turning off \"Persist on boot\" and rebooting.",
                        color = colorScheme.onSurfaceVariantSummary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
