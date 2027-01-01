package com.promenar.infinity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.isPureBlack
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.ui.theme.LocalInfinityPressCorner
import com.promenar.infinity.ui.theme.indicationCornerRadius
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** 菜单可用的竖向范围（窗口坐标，像素）、横向边距与和锚点的间隔。 */
internal data class InfinityMenuLimits(
    val marginPx: Int,
    val topLimitPx: Int,
    val bottomLimitPx: Int,
    val gapPx: Int,
) {
    val maxHeightPx: Int get() = (bottomLimitPx - topLimitPx).coerceAtLeast(0)
}

/** 菜单左上角位置与缩放起点（0 为左/上，1 为右/下）。 */
internal data class InfinityMenuPlacement(val offset: IntOffset, val originX: Float, val originY: Float)

/**
 * 菜单位置：给出 [touch]（长按点，窗口坐标）时从按住的位置长出，默认向右下，放不下时向左或向上；
 * 否则贴着 [anchor] 放在下方、放不下时翻到上方，横向按锚点所在半边对齐，总朝屏幕中部展开。
 * 两侧都放不下时贴着空间较大的一侧，始终留在安全区内。
 */
internal fun infinityMenuPlacement(
    anchor: IntRect,
    touch: IntOffset?,
    menu: IntSize,
    window: IntSize,
    limits: InfinityMenuLimits,
    ltr: Boolean,
    alignToAnchorEnd: Boolean = false,
): InfinityMenuPlacement {
    val minX = limits.marginPx
    val maxX = (window.width - menu.width - limits.marginPx).coerceAtLeast(minX)
    val growRight: Boolean
    val preferredX: Int
    if (touch != null) {
        val fitsRight = touch.x + menu.width <= window.width - limits.marginPx
        val fitsLeft = touch.x - menu.width >= limits.marginPx
        growRight = if (ltr) fitsRight || !fitsLeft else !fitsLeft && fitsRight
        preferredX = if (growRight) touch.x else touch.x - menu.width
    } else {
        growRight = if (alignToAnchorEnd) !ltr else anchor.center.x * 2 < window.width
        preferredX = if (growRight) anchor.left else anchor.right - menu.width
    }
    val x = preferredX.coerceIn(minX, maxX)

    val top = touch?.y ?: (anchor.top - limits.gapPx)
    val bottom = touch?.y ?: (anchor.bottom + limits.gapPx)
    val spaceBelow = limits.bottomLimitPx - bottom
    val spaceAbove = top - limits.topLimitPx
    val below = when {
        menu.height <= spaceBelow -> true
        menu.height <= spaceAbove -> false
        else -> spaceBelow >= spaceAbove
    }
    val rawY = if (below) bottom else top - menu.height
    val maxY = (limits.bottomLimitPx - menu.height).coerceAtLeast(limits.topLimitPx)
    val y = rawY.coerceIn(limits.topLimitPx, maxY)
    return InfinityMenuPlacement(IntOffset(x, y), originX = if (growRight) 0f else 1f, originY = if (below) 0f else 1f)
}

/**
 * 菜单这一轮打开时的按住点：只在从关到开的那一刻取，开着时再按别处不跟着走；
 * 关闭后沿用，退场动画在原位播完。若关闭时丢掉按住点，位置会退回贴锚点的算法，
 * 整行宽的列表行会让菜单右对齐到行尾，退场那一瞬闪到列表右侧。
 */
internal class InfinityMenuOpenPoint {
    private var open = false
    private var point: IntOffset? = null

    fun resolve(expanded: Boolean, current: IntOffset?): IntOffset? {
        if (expanded && !open) point = current
        open = expanded
        return point
    }
}

fun Modifier.infinityMenuTouch(touch: InfinityMenuTouch): Modifier = this
    .onGloballyPositioned { touch.coordinates = it }
    .pointerInput(touch) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val window = touch.coordinates?.takeIf { it.isAttached }?.localToWindow(down.position) ?: return@awaitEachGesture
            touch.windowPoint = IntOffset(window.x.roundToInt(), window.y.roundToInt())
        }
    }

/**
 * 菜单打开期间触发它的行铺一层浅色高亮，看得出菜单属于哪一行；不缩放，避免在分组卡片里顶出边界。
 * 圆角与按压反馈一致（[LocalInfinityPressCorner]），长按松手后高亮不会从圆角跳成直角。
 */
@Composable
fun Modifier.infinityMenuHost(active: Boolean): Modifier {
    val tint by androidx.compose.animation.animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "menu_host_tint",
    )
    val maxCorner = LocalInfinityPressCorner.current
    val shape = remember(maxCorner) {
        object : Shape {
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
                Outline.Rounded(RoundRect(size.toRect(), CornerRadius(indicationCornerRadius(size, with(density) { maxCorner.toPx() }))))
        }
    }
    return this.background(tint, shape)
}

/**
 * Infinity Deck 全站统一悬浮菜单：
 * - 同心圆角：外圆角 10dp = 内衬 5dp + 菜单项 5dp；
 * - 浅色用最亮的容器色，常规深色用 surfaceContainerHigh，纯黑用黑底，保留顶部高光、描边和两层阴影。
 * - 菜单项用 [InfinityMenuItem]，分组用 [InfinityMenuDivider]，可选分组小标题 [InfinityMenuHeader]；默认宽度 212–316dp；
 * - 放在触发控件所在的 Box 内，贴着控件弹出；长按触发时传 [touch]，从按住的位置长出；
 * - 入场：弹出窗口画出 [InfinityMotion.MenuEnterWaitFrames] 帧后开始，透明度 90ms 先到位，缩放 0.92→1 交给弹簧，
 *   菜单项每项错峰 18ms 淡入上移；退场 100ms 淡出并缩到 0.96，播完再移除。
 * [offset] 在算好的位置上再平移（与 Material 下拉菜单的偏移含义一致）。
 * [alignToAnchorEnd] 用于固定在栏尾的按钮，菜单尾缘对齐锚点，并受窗口安全区约束。
 */
@Composable
fun InfinityDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    minWidth: Dp = 212.dp,
    maxWidth: Dp = MenuMaxWidth,
    properties: PopupProperties = PopupProperties(focusable = true),
    touch: InfinityMenuTouch? = null,
    alignToAnchorEnd: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 弹出窗口挂载、取得焦点与菜单首次组合都在打开后的头几帧里，直接起动画会在这几帧掉帧。
    // 所以先以透明状态挂上并量好菜单，等弹出窗口画出若干帧后再开始入场；关闭时播完退场再移除。
    val isDesktop = com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop
    val enterScaleStart = if (isDesktop) 0.96f else InfinityMotion.MenuEnterScale
    val exitMillis = InfinityMotion.effectiveMenuExitMillis
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(enterScaleStart) }
    // 入场时钟（毫秒）：菜单项按各自序号从这条时钟上取进度，读在绘制层，不触发重组。
    // 每次打开或关闭换一个实例：序号从 0 重新领取；关闭时新实例的时钟停在终点，菜单项保持完整可见。
    val stagger = remember(expanded) { InfinityMenuStagger() }
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            mounted = true
        } else if (mounted) {
            coroutineScope {
                launch { alpha.animateTo(0f, tween(exitMillis, easing = FastOutLinearInEasing)) }
                launch {
                    scale.animateTo(
                        InfinityMotion.MenuExitScale,
                        tween(exitMillis, easing = FastOutLinearInEasing),
                    )
                }
            }
            mounted = false
        }
    }
    if (!expanded && !mounted) return

    val density = LocalDensity.current
    val haloPx = remember(density) { InfinityPopupHaloPx.from(density) }
    val bounds = rememberInfinityPopoverBounds()
    val limits = InfinityMenuLimits(
        marginPx = bounds.marginPx,
        topLimitPx = bounds.topLimitPx,
        bottomLimitPx = bounds.bottomLimitPx,
        gapPx = with(density) { InfinitySpacing.XSmall.roundToPx() },
    )
    val shift = with(density) { IntOffset(offset.x.roundToPx(), offset.y.roundToPx()) }
    var anchorRight by remember { mutableStateOf(false) }
    var anchorBottom by remember { mutableStateOf(false) }
    val openPoint = remember { InfinityMenuOpenPoint() }
    val touchPoint = openPoint.resolve(expanded, touch?.windowPoint)
    val provider = remember(limits, shift, touchPoint, stagger, alignToAnchorEnd, haloPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val cardSize = IntSize(
                    width = (popupContentSize.width - haloPx.horizontal).coerceAtLeast(0),
                    height = (popupContentSize.height - haloPx.vertical).coerceAtLeast(0),
                )
                val placement = infinityMenuPlacement(
                    anchor = anchorBounds,
                    touch = touchPoint,
                    menu = cardSize,
                    window = windowSize,
                    limits = limits,
                    ltr = layoutDirection == LayoutDirection.Ltr,
                    alignToAnchorEnd = alignToAnchorEnd,
                )
                anchorRight = placement.originX == 1f
                anchorBottom = placement.originY == 1f
                // 菜单朝上展开时，菜单项错峰从靠近锚点的底部开始。
                stagger.reversed = placement.originY == 1f
                // 反向补偿呼吸区偏移，保证可见菜单卡片位置与原先丝毫不差。
                val leftHaloPx = if (layoutDirection == LayoutDirection.Ltr) haloPx.start else haloPx.end
                val baseOffset = placement.offset + if (touchPoint == null) shift else IntOffset.Zero
                return IntOffset(baseOffset.x - leftHaloPx, baseOffset.y - haloPx.top)
            }
        }
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = {
            touch?.clear()
            onDismissRequest()
        },
        properties = properties,
    ) {
        if (expanded) {
            LaunchedEffect(stagger) {
                val fresh = alpha.value == 0f
                if (fresh) {
                    scale.snapTo(enterScaleStart)
                    if (isDesktop) {
                        // 桌面键鼠场景取消逐项错峰与首帧等待，80ms 整体瞬出。
                        stagger.clock.snapTo(MenuStaggerEndMillis)
                    } else {
                        stagger.clock.snapTo(0f)
                        repeat(InfinityMotion.effectiveMenuWaitFrames) { withFrameNanos {} }
                    }
                } else {
                    // 退场途中再次打开：菜单项已完整可见，不重播错峰。
                    stagger.clock.snapTo(MenuStaggerEndMillis)
                }
                coroutineScope {
                    launch {
                        alpha.animateTo(1f, tween(InfinityMotion.effectiveMenuEnterFadeMillis, easing = LinearOutSlowInEasing))
                    }
                    launch {
                        if (isDesktop) {
                            scale.animateTo(1f, tween(80, easing = InfinityMotion.EmphasizedDecelerate))
                        } else {
                            scale.animateTo(1f, MenuEnterSpring)
                        }
                    }
                    if (fresh && !isDesktop) {
                        launch {
                            stagger.clock.animateTo(
                                MenuStaggerEndMillis,
                                tween(MenuStaggerEndMillis.roundToInt(), easing = LinearEasing),
                            )
                        }
                    }
                }
            }
        }
        CompositionLocalProvider(LocalInfinityMenuStagger provides stagger, LocalRowHeightGroup provides null) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        this.alpha = alpha.value
                        scaleX = scale.value
                        scaleY = scale.value
                        transformOrigin = resolvePopupHaloTransformOrigin(
                            size = size,
                            density = density,
                            anchorRight = anchorRight,
                            anchorBottom = anchorBottom,
                        )
                    }
                    .padding(InfinityPopupHaloPadding),
            ) {
                InfinityActionMenuSurface(
                    modifier = Modifier.heightIn(max = with(density) { limits.maxHeightPx.toDp() })
                        .then(modifier)
                        .infinityDismissOnEscape {
                            touch?.clear()
                            onDismissRequest()
                        }
                        .testTag(InfinityMenuTags.MENU),
                    minWidth = minWidth,
                    maxWidth = maxWidth,
                    content = content,
                )
            }
        }
    }
}

/** 下拉菜单、桌面右键菜单共用经纬外壳，业务保留各自的定位、焦点与键盘行为。 */
@Composable
internal fun InfinityActionMenuSurface(
    modifier: Modifier,
    minWidth: Dp = 212.dp,
    maxWidth: Dp = MenuMaxWidth,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    val highlight = infinityMenuColors().highlight
    val scroll = rememberScrollState()
    Surface(
        shape = MenuShape,
        color = if (dark && !scheme.isPureBlack) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(if (obsidian) 0.75.dp else 0.5.dp, scheme.onSurface.copy(alpha = 0.18f)),
        modifier = modifier.infinityPopupDropShadow(shape = MenuShape, dark = dark, obsidian = obsidian),
    ) {
        Column(
            modifier = Modifier
                .drawWithContent {
                    drawContent()
                    val inset = MenuCornerRadius.toPx()
                    if (highlight.alpha > 0f) {
                        val stroke = 0.5.dp.toPx()
                        drawLine(highlight, Offset(inset, stroke / 2f), Offset(size.width - inset, stroke / 2f), stroke)
                    }
                    val range = scroll.maxValue
                    val track = size.height - 2f * inset
                    if (range in 1 until Int.MAX_VALUE && track > 0f) {
                        val thumb = (track * size.height / (size.height + range)).coerceIn(minOf(track, 10.dp.toPx()), track)
                        val y = inset + (track - thumb) * scroll.value / range
                        val x = if (layoutDirection == LayoutDirection.Ltr) size.width - 3.dp.toPx() else 3.dp.toPx()
                        drawLine(scheme.onSurface.copy(alpha = 0.28f), Offset(x, y), Offset(x, y + thumb), 1.5.dp.toPx(), StrokeCap.Round)
                    }
                }
                .widthIn(min = minWidth, max = maxWidth.coerceAtLeast(minWidth))
                .width(IntrinsicSize.Max)
                .verticalScroll(scroll)
                .padding(MenuInnerPadding),
            content = content,
        )
    }
}

/** 菜单底色、描边、高光、选中芯片与阴影色；深色收敛至黑曜石 L3（菜单层），浅色保持冷白容器。 */
@Immutable
internal data class InfinityMenuColors(
    val container: Color,
    val edge: Color,
    val highlight: Color,
    val shadow: Color,
    val selectedContainer: Color = Color.Transparent,
)

@Composable
internal fun infinityMenuColors(): InfinityMenuColors {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    return when {
        dark && (obsidian || scheme.isPureBlack) -> InfinityMenuColors(
            container = LocalDeckSurfaces.current.menuContainer,
            edge = InfinityPureWhite.copy(alpha = 0.14f),
            highlight = InfinityPureWhite.copy(alpha = 0.16f),
            shadow = scheme.scrim,
            selectedContainer = LocalDeckSurfaces.current.menuSelected,
        )
        dark -> InfinityMenuColors(
            container = scheme.surfaceContainerHighest,
            edge = scheme.onSurface.copy(alpha = 0.08f),
            highlight = scheme.onSurface.copy(alpha = 0.07f),
            shadow = scheme.scrim,
            selectedContainer = scheme.primaryContainer.copy(alpha = 0.30f),
        )
        else -> InfinityMenuColors(
            container = scheme.surfaceContainerLowest,
            edge = scheme.onSurface.copy(alpha = 0.10f),
            highlight = Color.Transparent,
            shadow = scheme.scrim.copy(alpha = 0.55f),
            selectedContainer = scheme.primaryContainer.copy(alpha = 0.45f),
        )
    }
}

/** 菜单项入场错峰：入场时钟与各项按组合顺序领取的序号。 */
@Stable
internal class InfinityMenuStagger {
    val clock = Animatable(MenuStaggerEndMillis)
    var reversed by mutableStateOf(false)
    private var count = 0
    fun nextIndex(): Int = count++
    val itemCount: Int get() = count
}

internal val LocalInfinityMenuStagger = staticCompositionLocalOf<InfinityMenuStagger?> { null }

/** 时钟走到这里时所有菜单项都已到位。 */
private val MenuStaggerEndMillis: Float = (
    InfinityMotion.MenuItemStaggerMillis * (InfinityMotion.MenuItemStaggerMaxItems - 1) +
        InfinityMotion.MenuItemEnterMillis
    ).toFloat()

/**
 * 第 [index] 个菜单项在入场时钟 [elapsedMillis] 时的进度（0 不可见，1 到位）。
 * 每项晚 [InfinityMotion.MenuItemStaggerMillis]，序号超过上限的项与最后一档同时出现。
 */
internal fun infinityMenuItemEnterProgress(elapsedMillis: Float, index: Int): Float {
    val slot = index.coerceIn(0, InfinityMotion.MenuItemStaggerMaxItems - 1)
    val start = slot * InfinityMotion.MenuItemStaggerMillis
    return ((elapsedMillis - start) / InfinityMotion.MenuItemEnterMillis).coerceIn(0f, 1f)
}

/** 菜单项、分组线与小标题共用的错峰入场：淡入并上移 4dp（朝上展开时下移）。 */
@Composable
private fun Modifier.infinityMenuStaggerEnter(): Modifier {
    val stagger = LocalInfinityMenuStagger.current ?: return this
    val index = remember(stagger) { stagger.nextIndex() }
    return graphicsLayer {
        val order = if (stagger.reversed) (stagger.itemCount - 1 - index).coerceAtLeast(0) else index
        val p = infinityMenuItemEnterProgress(stagger.clock.value, order)
        alpha = LinearOutSlowInEasing.transform(p)
        val shift = InfinityMotion.MenuItemEnterOffsetDp * (1f - InfinityMotion.EmphasizedDecelerate.transform(p))
        translationY = shift.dp.toPx() * if (stagger.reversed) -1f else 1f
    }
}

/**
 * 菜单项：同心圆角按压高亮，图标列与文字间绘制细轴，触屏 15sp、桌面 13.5sp；[destructive] 时文字、图标与按压高亮用错误色。
 * [selected] 不为 null 时在右侧预留选中勾位，为 true 时显示主色勾（与 [trailingIcon] 同时给出时以勾为准）。
 * 参数与 Material 的 DropdownMenuItem 对齐，便于各处直接替换。
 * 点按时按 [haptic] 振动，默认轻 tick；复制等确认动作传确认档，不需要时传 null。
 */
@Composable
fun InfinityMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shortcut: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    selected: Boolean? = null,
    contentPadding: PaddingValues = MenuItemPadding,
    haptic: InfinityHapticEvent? = InfinityHapticEvent.SELECTION,
) {
    InfinityActionMenuRow(
        text = text,
        onClick = onClick,
        modifier = modifier,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shortcut = shortcut,
        enabled = enabled,
        destructive = destructive,
        selected = selected,
        contentPadding = contentPadding,
        haptic = haptic,
    )
}

/** 桌面右键菜单通过 [highlighted] 统一控制鼠标与键盘游标，避免同时点亮两行。 */
@Composable
internal fun InfinityActionMenuRow(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shortcut: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    selected: Boolean? = null,
    contentPadding: PaddingValues = MenuItemPadding,
    haptic: InfinityHapticEvent? = null,
    highlighted: Boolean? = null,
    accentIcon: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val isDesktop = com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop
    val interactionSource = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    val active = when {
        !enabled -> false
        highlighted != null -> highlighted
        else -> {
            val hovered by interactionSource.collectIsHoveredAsState()
            val focused by interactionSource.collectIsFocusedAsState()
            hovered || focused
        }
    }
    val accent = if (destructive) scheme.error else scheme.primary
    val textColor = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.38f)
        destructive || selected == true -> accent
        else -> scheme.onSurface
    }
    val iconColor = when {
        !enabled -> textColor
        destructive || selected == true || active || accentIcon -> accent
        else -> scheme.onSurfaceVariant
    }
    val activate = {
        haptic?.let(haptics::perform)
        onClick()
    }
    CompositionLocalProvider(LocalContentColor provides textColor) {
        Row(
            modifier = modifier
                .infinityMenuStaggerEnter()
                .fillMaxWidth()
                .sizeIn(minWidth = 112.dp, minHeight = if (isDesktop) DesktopMenuItemMinHeight else MenuItemMinHeight)
                .clip(MenuItemShape)
                .drawWithContent {
                    if (active) drawRect(accent.copy(alpha = 0.105f))
                    if (leadingIcon != null) {
                        val start = contentPadding.calculateLeftPadding(layoutDirection).toPx()
                        val end = contentPadding.calculateRightPadding(layoutDirection).toPx()
                        val axis = if (layoutDirection == LayoutDirection.Ltr) start + MenuAxisOffset.toPx()
                            else size.width - end - MenuAxisOffset.toPx()
                        drawLine(
                            color = if (active) accent else scheme.onSurface.copy(alpha = 0.11f),
                            start = Offset(axis, 0f),
                            end = Offset(axis, size.height),
                            strokeWidth = if (active) 1.5.dp.toPx() else 0.65.dp.toPx(),
                        )
                    }
                    drawContent()
                }
                .infinityPointerHand(enabled)
                .then(
                    if (selected != null) {
                        Modifier.selectable(
                            selected = selected, enabled = enabled, role = Role.Button,
                            interactionSource = interactionSource, indication = indication, onClick = activate,
                        )
                    } else {
                        Modifier.clickable(
                            enabled = enabled, role = Role.Button, interactionSource = interactionSource,
                            indication = indication, onClick = activate,
                        )
                    },
                )
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    Box(Modifier.padding(end = 21.dp).size(MenuIconSize), contentAlignment = Alignment.Center) { leadingIcon() }
                }
            }
            Box(Modifier.weight(1f)) {
                ProvideTextStyle(if (isDesktop) DesktopMenuItemTextStyle else MenuItemTextStyle, text)
            }
            if (selected != null || trailingIcon != null || !shortcut.isNullOrBlank()) {
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    Box(Modifier.padding(start = 10.dp), contentAlignment = Alignment.Center) {
                        when {
                            selected != null -> Box(Modifier.size(MenuIconSize)) {
                                if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(MenuIconSize), tint = iconColor)
                            }
                            trailingIcon != null -> trailingIcon()
                            !shortcut.isNullOrBlank() -> Text(
                                text = shortcut, modifier = Modifier.widthIn(max = 68.dp),
                                style = InfinityTypography.labelSmall.copy(fontSize = 11.5.sp),
                                fontFamily = InfinityMonospace, color = iconColor.copy(alpha = iconColor.alpha * 0.76f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfinityMenuDivider() {
    Box(
        Modifier
            .infinityMenuStaggerEnter()
            .fillMaxWidth()
            .padding(start = 40.dp, end = 13.dp, top = 5.dp, bottom = 5.dp)
            .height(0.75.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)),
    )
}

/** 菜单内可选的分组小标题，读屏视为标题。 */
@Composable
fun InfinityMenuHeader(text: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .infinityMenuStaggerEnter()
            .fillMaxWidth()
            .padding(start = 10.dp, end = 12.dp, top = 7.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text, Modifier.weight(1f).semantics { heading() },
            style = InfinityTypography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.padding(start = 10.dp).width(35.dp).height(0.65.dp).background(color.copy(alpha = 0.24f)))
    }
}

object InfinityMenuTags {
    const val MENU = "infinity_menu"
}

private val MenuCornerRadius = 10.dp
private val MenuInnerPadding = 5.dp
private val MenuShape = RoundedCornerShape(MenuCornerRadius)
private val MenuItemShape = RoundedCornerShape(MenuCornerRadius - MenuInnerPadding)
private val MenuMaxWidth = 316.dp
private val MenuItemMinHeight = 48.dp
private val DesktopMenuItemMinHeight = 35.dp
private val MenuItemStart = 10.dp
private val MenuAxis = 37.dp
private val MenuAxisOffset = MenuAxis - MenuItemStart
private val MenuItemPadding = PaddingValues(start = MenuItemStart, end = 12.dp, top = 6.dp, bottom = 6.dp)
private val DesktopMenuItemTextStyle = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp)
private val MenuIconSize = 17.dp
private val MenuItemTextStyle = InfinityTypography.bodyLarge.copy(
    fontSize = 15.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.Normal,
    letterSpacing = 0.sp,
)
private val MenuEnterSpring = spring<Float>(
    dampingRatio = InfinityMotion.MenuEnterSpringDampingRatio,
    stiffness = InfinityMotion.MenuEnterSpringStiffness,
)
