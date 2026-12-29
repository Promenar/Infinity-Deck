package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles

/** 宽屏设置右列的根层页面为 true：页面仍有标题，但不画返回按钮，离开它靠左列或主导航。 */
val LocalInfinitySettingsPaneRoot = compositionLocalOf { false }

/**
 * 设置页嵌入另一页面（例如会话“远程”面板的分段）时给出外层留白：骨架不画顶栏、不贴系统栏，
 * 只把这里的上下留白加在内容边距上。只作用于最外层骨架，页内再打开的设置页照常显示。
 */
val LocalInfinitySettingsEmbedded = compositionLocalOf<PaddingValues?> { null }

/**
 * 宿主替换顶栏最左侧按钮（例如资料页右列的展开 / 还原按钮）：给出时代替返回按钮，搜索态仍显示退出搜索。
 * 宿主只在被嵌入的那一页外层提供它。
 */
val LocalInfinitySettingsLeading = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** 宽屏桌面双栏设置左目录为 true：目录使用平面紧凑侧栏行（保留顶部品牌动画与头像），移动端与平板触控保持原貌。 */
internal val LocalSettingsMasterSidebarCompact = compositionLocalOf { false }

/**
 * 计算非桌面根页与专用宽度页面的对称额外外边距：
 * - 窄屏或 [maxContentWidth] 为 [Dp.Unspecified] 时返回 `0.dp`，移动端像素级零变化；
 * - 宽屏下使正文分组卡片宽度稳定收敛至 [maxContentWidth]（默认 `780.dp`），
 *   无论子页使用默认 `16.dp` 还是 `0.dp` 外边距均严格落于同一中轴线。
 */
internal fun settingsCenteredExtraHorizontalPadding(
    availableWidth: Dp,
    maxContentWidth: Dp,
    standardEdgePadding: Dp = InfinitySpacing.ScreenHorizontal,
): Dp {
    if (maxContentWidth == Dp.Unspecified || availableWidth <= maxContentWidth + standardEdgePadding * 2) {
        return 0.dp
    }
    return ((availableWidth - maxContentWidth) / 2 - standardEdgePadding).coerceAtLeast(0.dp)
}

/**
 * 设置层级页共用骨架。
 *
 * 内容边距由 [PaddingValues] 统一下发，调用方可直接传给 LazyColumn 的
 * `contentPadding`，也可应用到自定义滚动容器；骨架不强制内容的滚动实现。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfinitySettingsPageLayout(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    horizontalContentPadding: Dp = InfinitySpacing.ScreenHorizontal,
    showTopBar: Boolean = true,
    titleLeading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    // 主标签页用自定义页头（如 [InfinityTabHeader]）替换标准顶栏；页头自行处理状态栏内边距。
    header: (@Composable () -> Unit)? = null,
    // 自定义页头是否也用毛玻璃底：二级页自带的普通顶栏传 true，并把顶栏底色设为透明。
    headerFrosted: Boolean = false,
    // 二级页顶栏搜索：给出时顶栏右侧出现放大镜，点开后标题位换成搜索框。
    search: InfinityPageSearch? = null,
    // 顶栏分割线与首项内容之间的默认留白：带标准/毛玻璃顶栏时对齐 InfinityPageLayout 与左右边距（16dp），自定义无底线主标签页头默认 0dp。
    topContentPadding: Dp = if ((header != null && !headerFrosted) || !showTopBar) 0.dp else InfinitySpacing.Large,
    // 宽屏右栏默认最大阅读宽度；全画布页（如知识图谱、壁纸工坊）传 [Dp.Unspecified] 关闭居中收束。
    maxContentWidth: Dp = InfinitySpacing.SettingsMaxWidth,
    content: @Composable (PaddingValues) -> Unit,
) {
    val embedded = LocalInfinitySettingsEmbedded.current
    if (embedded != null) {
        val inFloatingChrome = LocalFrostedChromeMaterial.current != null
        Box(
            modifier
                .fillMaxSize()
                .then(if (inFloatingChrome) Modifier else Modifier.background(MaterialTheme.colorScheme.background)),
        ) {
            CompositionLocalProvider(LocalInfinitySettingsEmbedded provides null) {
                content(
                    PaddingValues(
                        start = horizontalContentPadding,
                        top = embedded.calculateTopPadding(),
                        end = horizontalContentPadding,
                        bottom = embedded.calculateBottomPadding() + InfinitySpacing.XLarge,
                    ),
                )
            }
        }
        return
    }
    // 标准顶栏在毛玻璃材质下录进背景来源，从顶栏下滚过时透出熏黑模糊内容；环境光档关闭录制并切至熏黑实底。主标签页自定义页头不参与。
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    val pageInsets = if (inInspector) WindowInsets(0) else WindowInsets.systemBars
    val topBarInsets = if (inInspector) WindowInsets(0) else TopAppBarDefaults.windowInsets
    val frosted = (if (header != null) headerFrosted else showTopBar) &&
        LocalInfinityMotionStyles.current.surface == ComposerSurfaceStyle.FROSTED
    val backdrop = rememberBackdropSource(enabled = frosted)
    val effectiveMaxWidth = if (header != null || inInspector) Dp.Unspecified else maxContentWidth
    val desktopRoot = LocalPlatformCapabilities.current.isDesktop && LocalInfinitySettingsPaneRoot.current
    val anchor = if (desktopRoot && effectiveMaxWidth == InfinitySpacing.SettingsMaxWidth) {
        remember { SettingsSectionAnchor() }
    } else null
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val insets = settingsDetailInsets(
            availableWidth = maxWidth,
            maxContentWidth = effectiveMaxWidth,
            desktopRoot = desktopRoot,
        )
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = if (LocalFrostedChromeMaterial.current != null) Color.Transparent else MaterialTheme.colorScheme.background,
            contentWindowInsets = pageInsets,
            topBar = {
                if (header != null) {
                    if (headerFrosted) FrostedTopBar(backdrop, bottomEdgeAlpha = 1f) { header() } else header()
                } else if (showTopBar) FrostedTopBar(backdrop, bottomEdgeAlpha = 1f) {
                    val topBarModifier = if (insets.start > 0.dp || insets.end > 0.dp) {
                        Modifier.fillMaxWidth().padding(start = insets.start, end = insets.end)
                    } else {
                        Modifier
                    }
                    if (search != null) InfinitySearchTopBar(
                        title = title,
                        search = search,
                        modifier = topBarModifier,
                        onBack = onBack,
                        actions = actions,
                        containerColor = Color.Transparent,
                        windowInsets = topBarInsets,
                    ) else TopAppBar(
                        modifier = topBarModifier,
                        title = {
                            if (titleLeading != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    titleLeading()
                                    InfinityHeaderTitle(
                                        text = title,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                }
                            } else {
                                InfinityHeaderTitle(
                                    text = title,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        },
                        navigationIcon = {
                            val leading = LocalInfinitySettingsLeading.current
                            when {
                                leading != null -> leading()
                                onBack != null && !LocalInfinitySettingsPaneRoot.current -> InfinityBackButton(onClick = onBack)
                            }
                        },
                        actions = actions,
                        windowInsets = topBarInsets,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                } else if (!inInspector) {
                    // 无顶栏时用页面背景色垫住状态栏，滚动内容不会从状态栏图标下方穿过。
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .background(MaterialTheme.colorScheme.background),
                    )
                }
            },
        ) { scaffoldPadding ->
            val body = Modifier.fillMaxSize().backdropSource(backdrop)
            val positioned = if (anchor == null) body else {
                val topPx = with(LocalDensity.current) { scaffoldPadding.calculateTopPadding().toPx() }
                body.onGloballyPositioned { anchor.topPx.floatValue = it.positionInRoot().y + topPx }
            }
            Box(positioned) {
                CompositionLocalProvider(LocalSettingsSectionAnchor provides anchor) {
                    content(
                        PaddingValues(
                            start = horizontalContentPadding + insets.start,
                            top = scaffoldPadding.calculateTopPadding() + topContentPadding,
                            end = horizontalContentPadding + insets.end,
                            bottom = scaffoldPadding.calculateBottomPadding() + InfinitySpacing.XLarge,
                        ),
                    )
                }
            }
        }
    }
}
