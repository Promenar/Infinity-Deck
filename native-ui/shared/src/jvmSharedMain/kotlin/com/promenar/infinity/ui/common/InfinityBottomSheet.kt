package com.promenar.infinity.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.ui.common.motion.ProvideIsolatedOcclusionScope
import com.promenar.infinity.ui.common.motion.trackOpaqueOcclusion
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.LocalDeckSurfaces

/**
 * 全站上滑面板的高度策略：
 * - [Large]：大内容面板（模型选择、会话设置、工作区、技能与长表单），窄屏/外屏固定 93% 高度保留顶部暗幕层次，宽屏/内屏居中弹窗 88%；
 * - [Content]：单选列表、目标选择与短表单，按内容高度显示，超出最高 93%（宽屏 88%）时由内容自行滚动。
 */
enum class InfinitySheetHeight { Large, Content }

internal const val INFINITY_LARGE_SHEET_HEIGHT_FRACTION = 0.93f
internal const val INFINITY_CENTERED_SHEET_HEIGHT_FRACTION = 0.88f
internal val INFINITY_SHEET_DRAG_HANDLE_HEIGHT = 32.dp

/**
 * 计算窄屏/外屏底部面板在内容槽中应占用的高度：
 * 保持 `ModalBottomSheet` 外层接收真实全屏高度约束，避免 `draggableAnchors` 把 `Expanded` 锚点算成 0（顶对齐悬空），
 * 再由内容槽扣减静态顶部安全留空（至少不小于状态栏高度 [topInsetDp]）、底部系统栏与拖动条高度，
 * 使整个面板表面精准占窗口高度的 [INFINITY_LARGE_SHEET_HEIGHT_FRACTION] 且在矮屏/横屏下亦安全避开状态栏，
 * 从而彻底摆脱 `ModalBottomSheet` 依赖 `sheetState.offset` 动态增减顶部 inset 引发的锚点振荡死循环。
 */
internal fun infinityNarrowSheetContentHeight(
    windowHeightDp: Dp,
    bottomInsetDp: Dp,
    dragHandleHeightDp: Dp = INFINITY_SHEET_DRAG_HANDLE_HEIGHT,
    topInsetDp: Dp = 0.dp,
): Dp {
    val minTopClearance = maxOf(windowHeightDp * (1f - INFINITY_LARGE_SHEET_HEIGHT_FRACTION), topInsetDp)
    return (windowHeightDp - minTopClearance - bottomInsetDp - dragHandleHeightDp)
        .coerceAtLeast(160.dp)
}

/**
 * 全站统一的上滑面板外壳：同一形状、底色与拖动条，始终直接完全展开（不停在半屏）。
 * 只提供外壳，不加标题与内边距；需要标题与标准内边距时用 [InfinityBottomSheet]。
 *
 * 宽窗口（[rememberInfinityWideWindow]，折叠屏内屏、平板）不从底边升起上滑面板，改为居中的圆角对话框：
 * 最宽 640dp，[InfinitySheetHeight.Large] 占窗口高度的 88%，[InfinitySheetHeight.Content] 贴合内容；
 * 点外部与返回按 [properties] 关闭，没有拖动关闭。
 * 给出 [popover] 且已量到触发控件位置时，宽窗口改为贴着控件的弹出层（[InfinityPopover]），窄窗口不受影响。
 */
/** 弹出面板默认底色：会话页深色采用黑曜石 L1 熏黑实底，非会话页深色采用类 MD3 `surfaceContainer`，浅色采用冷白最低表面。 */
@Composable
internal fun infinitySheetContainerColor(): Color {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    return when {
        dark && obsidian -> LocalDeckSurfaces.current.solidContainer
        dark -> scheme.surfaceContainer
        else -> scheme.surfaceContainerLowest
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfinityModalSheet(
    onDismissRequest: () -> Unit,
    height: InfinitySheetHeight,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetGesturesEnabled: Boolean = true,
    /**
     * 为 false 时内容滚到边界后不接力拖动面板：内部列表、表单滚动与面板拖动不再在边界来回争抢位移（上下抖动），
     * 面板仍可从拖动条、标题等不滚动的区域下滑关闭。
     */
    contentDragsSheet: Boolean = true,
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    containerColor: Color = infinitySheetContainerColor(),
    popover: InfinityPopoverSpec? = null,
    /** 宽窗口居中弹窗的最大宽度，默认 640dp；紧凑单选列表可按需收窄。 */
    centeredMaxWidth: Dp = 640.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    InfinitySheetHost(
        onDismissRequest = onDismissRequest,
        height = height,
        modifier = modifier,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetGesturesEnabled,
        contentDragsSheet = contentDragsSheet,
        properties = properties,
        containerColor = containerColor,
        popover = popover,
        centeredMaxWidth = centeredMaxWidth,
        standardPanel = false,
        content = content,
    )
}

/** 标准面板和自绘内容的专用面板共享手势与窗口策略，只有标准面板使用统一标题与光影。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfinitySheetHost(
    onDismissRequest: () -> Unit,
    height: InfinitySheetHeight,
    modifier: Modifier,
    sheetState: SheetState,
    sheetGesturesEnabled: Boolean,
    contentDragsSheet: Boolean,
    properties: ModalBottomSheetProperties,
    containerColor: Color,
    popover: InfinityPopoverSpec?,
    centeredMaxWidth: Dp,
    standardPanel: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    when (infinitySheetPresentation(rememberInfinityWideWindow(), popover?.anchor?.bounds != null)) {
        InfinitySheetPresentation.Popover -> {
            val spec = requireNotNull(popover)
            InfinityPopover(
                show = true,
                anchor = spec.anchor,
                onDismissRequest = onDismissRequest,
                side = spec.side,
                align = spec.align,
                width = spec.width,
                dismissible = properties.shouldDismissOnBackPress || properties.shouldDismissOnClickOutside,
                modifier = modifier,
            ) {
                when (height) {
                    InfinitySheetHeight.Large -> Column(Modifier.fillMaxWidth().weight(1f, fill = false), content = content)
                    InfinitySheetHeight.Content -> content()
                }
            }
            return
        }
        InfinitySheetPresentation.CenteredDialog -> {
            InfinityCenteredSheet(
                onDismissRequest = onDismissRequest,
                height = height,
                modifier = modifier,
                properties = properties,
                containerColor = containerColor,
                centeredMaxWidth = centeredMaxWidth,
                standardPanel = standardPanel,
                content = content,
            )
            return
        }
        InfinitySheetPresentation.BottomSheet -> Unit
    }
    val density = LocalDensity.current
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val windowHeightDp = if (windowHeightPx > 0) {
        with(density) { windowHeightPx.toDp() }
    } else {
        800.dp
    }
    val sheetWindowInsets = BottomSheetDefaults.windowInsets
    val topInsetDp = with(density) { sheetWindowInsets.getTop(this).toDp() }
    val bottomInsetDp = with(density) { sheetWindowInsets.getBottom(this).toDp() }
    val narrowContentMaxHeight = infinityNarrowSheetContentHeight(
        windowHeightDp = windowHeightDp,
        bottomInsetDp = bottomInsetDp,
        topInsetDp = topInsetDp,
    )
    val sheetTopCorner = if (standardPanel) InfinityPanelCorner else if (obsidian) 24.dp else 28.dp
    val sheetShape = RoundedCornerShape(topStart = sheetTopCorner, topEnd = sheetTopCorner)
    val boundaryNestedScroll = remember { SheetBoundaryNestedScrollConnection() }
    val sheetOcclusionKey = remember { Any() }
    var dragHandlePressed by remember { mutableStateOf(false) }
    val sheetOpaqueActive by remember(sheetState, containerColor, boundaryNestedScroll) {
        derivedStateOf {
            containerColor.alpha >= 0.999f &&
                !dragHandlePressed &&
                !boundaryNestedScroll.isPullingSheet &&
                !sheetState.isAnimationRunning &&
                sheetState.currentValue == SheetValue.Expanded &&
                sheetState.targetValue == SheetValue.Expanded
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier
            .then(if (standardPanel) Modifier.border(infinityPanelBorder(), sheetShape) else Modifier)
            .infinityDismissOnEscape(enabled = properties.shouldDismissOnBackPress, onDismiss = onDismissRequest),
        sheetState = sheetState,
        sheetGesturesEnabled = sheetGesturesEnabled,
        shape = sheetShape,
        containerColor = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = InfinityPureBlack.copy(alpha = if (dark && obsidian) 0.60f else if (dark) 0.48f else 0.32f),
        // 仅保留静态底部系统栏留白：顶部状态栏留空已由 infinityNarrowSheetContentHeight 静态扣除，
        // 避免 ModalBottomSheet 的 consumeWindowInsets(top = sheetState.offset) 在快速上滑弹簧弹冲越过状态栏时
        // 动态改变 sheetSize.height → 重算 DraggableAnchors → restartable 反复重放原始上滑初速度导致无限上下抖动。
        contentWindowInsets = { BottomSheetDefaults.windowInsets.only(WindowInsetsSides.Bottom) },
        properties = properties,
        dragHandle = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(sheetGesturesEnabled) {
                        if (!sheetGesturesEnabled) {
                            dragHandlePressed = false
                            return@pointerInput
                        }
                        try {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    dragHandlePressed = event.changes.any { it.pressed }
                                }
                            }
                        } finally {
                            dragHandlePressed = false
                        }
                    }
                    .then(
                        if (standardPanel) {
                            Modifier.infinityPanelLight(MaterialTheme.colorScheme.primary, dark, handle = true)
                        } else if (dark && obsidian) {
                            Modifier.obsidianTopGlint(
                                color = InfinityPureWhite.copy(alpha = 0.14f),
                                cornerRadius = sheetTopCorner,
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                InfinitySheetDragHandle()
            }
        },
    ) {
        // 在 ModalBottomSheet 对话框窗口内部采集 LocalView.current 登记外层遮挡（避免跨窗口坐标偏移），
        // 再经 ProvideIsolatedOcclusionScope 隔离弹层内部子动效，防止自冻结。
        val sheetOcclusionModifier = Modifier.trackOpaqueOcclusion(
            key = sheetOcclusionKey,
            active = sheetOpaqueActive,
            cornerInsetPx = 0f,
        )
        // 弹层内容不得继承父级分组卡片的等高登记表，并经 ProvideIsolatedOcclusionScope 隔离外层遮挡避免自冻结。
        ProvideIsolatedOcclusionScope {
            CompositionLocalProvider(
                LocalRowHeightGroup provides null,
                LocalInfinityOverlayDismiss provides if (properties.shouldDismissOnBackPress) onDismissRequest else null,
            ) {
                InfinityWindowBackScope {
                    val handoff = if (contentDragsSheet) {
                        Modifier.nestedScroll(boundaryNestedScroll)
                    } else {
                        Modifier.nestedScroll(NoSheetHandoff)
                    }
                    when (height) {
                        InfinitySheetHeight.Large -> Column(
                            Modifier
                                .fillMaxWidth()
                                .height(narrowContentMaxHeight)
                                .then(sheetOcclusionModifier)
                                .then(handoff),
                            content = content,
                        )
                        InfinitySheetHeight.Content -> Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = narrowContentMaxHeight)
                                .then(sheetOcclusionModifier)
                                .then(handoff),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

/** 吞掉内容滚动剩下的纵向位移与惯性，使面板只响应从不滚动区域开始的拖动。 */
internal object NoSheetHandoff : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = Offset(0f, available.y)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity(0f, available.y)
}

/**
 * 在允许内容顶部下拉关闭（`contentDragsSheet = true`）时守卫 [ModalBottomSheet] 的边界交接：
 * 允许列表在顶部被用户主动下拉关闭面板，但拦截向上的残余上滑/惯性及未曾拉动面板时的触底/触顶残余惯性，
 * 防止已完全展开的面板被向上猛拽弹跳或向下误颠簸。
 */
internal class SheetBoundaryNestedScrollConnection : NestedScrollConnection {
    private var sheetPulledDown = false
    var isPullingSheet by mutableStateOf(false)
        private set

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (consumed.y < 0f && source == NestedScrollSource.UserInput) {
            // 内容列表已开始向上推进，说明外层面板必定已回到 Expanded 顶锚点。
            sheetPulledDown = false
            isPullingSheet = false
        }
        if (available.y < 0f) {
            return Offset(0f, available.y)
        }
        if (available.y > 0f && source == NestedScrollSource.UserInput) {
            sheetPulledDown = true
            isPullingSheet = true
            return Offset.Zero
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val wasPulledDown = sheetPulledDown
        sheetPulledDown = false
        isPullingSheet = false
        return if (!wasPulledDown || available.y < 0f) {
            Velocity(0f, available.y)
        } else {
            Velocity.Zero
        }
    }
}

/** 宽窗口判定与会话检视器一致：宽不小于 600dp 且高不小于 480dp。 */
@Composable
fun rememberInfinityWideWindow(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        infinityInspectorAvailable(size.width.toDp(), size.height.toDp())
    }
}

/** 居中的大尺寸对话框，宽窗口下承载原本的上滑面板内容。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfinityCenteredSheet(
    onDismissRequest: () -> Unit,
    height: InfinitySheetHeight,
    modifier: Modifier,
    properties: ModalBottomSheetProperties,
    containerColor: Color,
    centeredMaxWidth: Dp = 640.dp,
    standardPanel: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val windowHeightDp = if (windowHeightPx > 0) with(LocalDensity.current) { windowHeightPx.toDp() } else 800.dp
    val maxHeight = windowHeightDp * INFINITY_CENTERED_SHEET_HEIGHT_FRACTION
    val dismissOutside = properties.shouldDismissOnClickOutside
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = properties.shouldDismissOnBackPress,
            dismissOnClickOutside = dismissOutside,
            usePlatformDefaultWidth = false,
        ),
    ) {
        CompositionLocalProvider(
            LocalRowHeightGroup provides null,
            LocalInfinityOverlayDismiss provides if (properties.shouldDismissOnBackPress) onDismissRequest else null,
        ) {
            InfinityWindowBackScope {
                // 对话框窗口占满宽度；两侧留白点按同样视为点外部。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .infinityDismissOnEscape(enabled = properties.shouldDismissOnBackPress, onDismiss = onDismissRequest)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = dismissOutside,
                            onClick = onDismissRequest,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val scheme = MaterialTheme.colorScheme
                    val dark = scheme.surface.luminance() < 0.5f
                    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
                    val centeredCorner = if (standardPanel) InfinityPanelCorner else if (obsidian) 26.dp else 28.dp
                    val centeredCornerPx = with(LocalDensity.current) { centeredCorner.toPx() }
                    val centeredOcclusionKey = remember { Any() }
                    val centeredOpaqueActive = containerColor.alpha >= 0.999f
                    Surface(
                        shape = RoundedCornerShape(centeredCorner),
                        color = containerColor,
                        contentColor = scheme.onSurface,
                        border = if (!standardPanel && obsidian && dark) {
                            BorderStroke(1.dp, InfinityPureWhite.copy(alpha = 0.12f))
                        } else {
                            infinityPanelBorder()
                        },
                        shadowElevation = if (!standardPanel && obsidian) 12.dp else 4.dp,
                        modifier = modifier
                            .padding(horizontal = 32.dp)
                            .widthIn(max = centeredMaxWidth)
                            .fillMaxWidth()
                            .then(if (height == InfinitySheetHeight.Large) Modifier.height(maxHeight) else Modifier.heightIn(max = maxHeight))
                            .trackOpaqueOcclusion(
                                key = centeredOcclusionKey,
                                active = centeredOpaqueActive,
                                cornerInsetPx = centeredCornerPx,
                            )
                            .testTag(InfinitySheetTags.CENTERED),
                    ) {
                        ProvideIsolatedOcclusionScope {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (height == InfinitySheetHeight.Large) Modifier.fillMaxHeight() else Modifier)
                                    .then(
                                        if (standardPanel) {
                                            Modifier.infinityPanelLight(scheme.primary, dark)
                                        } else if (dark && obsidian) {
                                            Modifier.obsidianTopGlint(
                                                color = InfinityPureWhite.copy(alpha = 0.14f),
                                                cornerRadius = centeredCorner,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(top = 20.dp),
                                content = content,
                            )
                        }
                    }
                }
            }
        }
    }
}

object InfinitySheetTags {
    const val CENTERED = "infinity_centered_sheet"
}

@Composable
private fun InfinitySheetDragHandle() {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    Box(
        modifier = Modifier
            .padding(vertical = if (obsidian) 14.dp else 16.dp)
            .width(if (obsidian) 38.dp else 40.dp)
            .height(4.dp)
            .background(
                if (dark && obsidian) InfinityPureWhite.copy(alpha = 0.24f) else MaterialTheme.colorScheme.outlineVariant,
                CircleShape,
            )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfinityBottomSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    title: String? = null,
    titleTrailing: (@Composable () -> Unit)? = null,
    height: InfinitySheetHeight = INFINITY_BOTTOM_SHEET_DEFAULT_HEIGHT,
    modifier: Modifier = Modifier,
    dismissEnabled: Boolean = true,
    scrollContent: Boolean = false,
    /**
     * 内容滚动到边界后是否接力拖动面板。内部自带滚动的列表、表单面板应关闭：
     * 内容滚动与面板拖动在边界交接时会来回争抢位移，表现为上下抖动；关闭后仍可从拖动条与标题区下滑关闭。
     */
    dragGesturesEnabled: Boolean = true,
    /** 宽窗口下贴着触发控件弹出；窄窗口仍是底部上滑面板。 */
    popover: InfinityPopoverSpec? = null,
    /** 宽窗口居中弹窗的最大宽度，默认 640dp；单选列表等紧凑面板可按需传入更小宽度。 */
    centeredMaxWidth: Dp = 640.dp,
    content: @Composable () -> Unit
) {
    val wide = rememberInfinityWideWindow()
    if (infinitySheetPresentation(wide, popover?.anchor?.bounds != null) == InfinitySheetPresentation.Popover) {
        val spec = requireNotNull(popover)
        InfinityPopover(
            show = show,
            anchor = spec.anchor,
            onDismissRequest = { if (dismissEnabled) onDismiss() },
            side = spec.side,
            align = spec.align,
            width = spec.width,
            title = title,
            dismissible = dismissEnabled,
        ) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .then(if (scrollContent) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (title != null) {
                    InfinityPanelHeading(title, titleTrailing, Icons.Rounded.Tune, MaterialTheme.colorScheme.primary, singleLine = true)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                content()
            }
        }
        return
    }
    val currentDismissEnabled by rememberUpdatedState(dismissEnabled)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { currentDismissEnabled || it != SheetValue.Hidden },
    )
    // 调用方在选择完成等时机直接把 show 置为 false 时，先播放下滑退场再移除；
    // 拖动、返回与点外部关闭时面板已自行收起，这里的 hide 会立即返回。
    var composed by remember { mutableStateOf(show) }
    // 宽窗口是居中对话框，没有下滑退场，直接移除。
    LaunchedEffect(show) {
        if (show) {
            composed = true
        } else if (composed && wide) {
            composed = false
        } else if (composed) {
            try {
                sheetState.hide()
            } finally {
                composed = false
            }
        }
    }
    if (!show && !composed) return

    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val inset = when {
        isNarrowPanelWindow() -> 16.dp
        wide -> 24.dp
        else -> 20.dp
    }
    InfinitySheetHost(
        onDismissRequest = { if (currentDismissEnabled) onDismiss() },
        height = height,
        standardPanel = true,
        popover = null,
        containerColor = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest,
        modifier = Modifier,
        sheetState = sheetState,
        sheetGesturesEnabled = dismissEnabled,
        contentDragsSheet = dragGesturesEnabled,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = dismissEnabled,
            shouldDismissOnClickOutside = dismissEnabled,
        ),
        centeredMaxWidth = centeredMaxWidth,
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(if (height == InfinitySheetHeight.Large) Modifier.weight(1f) else Modifier)
                .then(if (!wide) Modifier.infinityPanelLight(scheme.primary, dark) else Modifier)
                .then(if (scrollContent) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = inset)
                .padding(bottom = if (wide) 16.dp else 24.dp)
        ) {
            if (title != null) {
                InfinityPanelHeading(title, titleTrailing, Icons.Rounded.Tune, scheme.primary, singleLine = true)
                Spacer(modifier = Modifier.height(16.dp))
            }

            content()
        }
    }
}

internal val INFINITY_BOTTOM_SHEET_DEFAULT_HEIGHT = InfinitySheetHeight.Content
