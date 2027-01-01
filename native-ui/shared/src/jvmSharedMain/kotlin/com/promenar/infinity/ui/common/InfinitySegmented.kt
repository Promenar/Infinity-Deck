package com.promenar.infinity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.isPureBlack
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.promenar.infinity.ui.theme.InfinityShapeTokens

/**
 * 分段滑块中的一段；[count] 以弱化数字跟在名称后，[leading] 是名称前的小图标或状态点。
 * [clickable] 为 false 的段只用于展示状态（例如选中的“自定义”档位）：照常显示选中滑块，但不可点按。
 */
class InfinitySegment<T>(
    val value: T,
    val label: String,
    val tag: String? = null,
    val count: Int? = null,
    val leading: (@Composable () -> Unit)? = null,
    val clickable: Boolean = true,
)

/**
 * Infinity Deck 统一的单选分段胶囊滑块（全圆角微光胶囊）：
 * - 触控高度 48dp（[compact] 为 40dp），可见全圆角胶囊轨道纤薄收束至 36dp（[compact] 32dp），保留完整无障碍热区；
 * - 滑块四周与轨道严格保持 3dp 等距同心（[CircleShape]），深色采用柔和主色光学微光染底，浅色采用纯白轻浮雕阴影与主色细描边；
 * - 段数多时整条轨道横向滚动，[fillWidth] 时各段等分整行宽度；
 * - 每段是可选中的单选项（读屏读出选中状态），点按时按“是否已选中”给振动反馈；
 * - 配合 `HorizontalPager` 使用时传入 [pagerState]：滑块在布局阶段按拖动进度实时跟手插值，不引发重组。
 */
@Composable
fun <T> InfinitySegmentedControl(
    segments: List<InfinitySegment<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    compact: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    scrollState: ScrollState = rememberScrollState(),
    pagerState: PagerState? = null,
) {
    val haptics = LocalInfinityHaptics.current
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val height = if (compact) 40.dp else 48.dp
    val trackInset = if (compact) 4.dp else InfinitySegmentTrackInset
    // 轨道横向不内缩，滑块四边均严格距轨道边界 SegmentThumbGap（3dp），确保上下左右完全等距同心。
    val horizontalGap = SegmentThumbGap
    val horizontalGapPx = with(density) { horizontalGap.toPx() }
    val trackBg = when {
        scheme.isPureBlack -> scheme.surface
        dark -> InfinityPureWhite.copy(alpha = 0.055f)
        else -> scheme.onSurface.copy(alpha = 0.068f)
    }
    val trackBorder = if (dark) InfinityPureWhite.copy(alpha = 0.085f) else scheme.onSurface.copy(alpha = 0.075f)
    // 各段在行内的位置与宽度（像素），用来摆放滑块。
    val bounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val selectedIndex = segments.indexOfFirst { it.value == selected }
    val activeIndex = pagerState?.currentPage?.takeIf { it in segments.indices } ?: selectedIndex
    val thumbX = remember { Animatable(0f) }
    val thumbWidth = remember { Animatable(0f) }
    val target = bounds[selectedIndex]
    LaunchedEffect(pagerState, target) {
        if (pagerState != null) return@LaunchedEffect
        val (x, width) = target ?: return@LaunchedEffect
        if (thumbWidth.value == 0f) {
            thumbX.snapTo(x); thumbWidth.snapTo(width)
            return@LaunchedEffect
        }
        val motion = spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
        coroutineScope {
            launch { thumbX.animateTo(x, motion) }
            launch { thumbWidth.animateTo(width, motion) }
        }
    }
    val outer = if (fillWidth) modifier.fillMaxWidth().padding(contentPadding)
        else modifier
            .padding(contentPadding)
            .horizontalFadingEdges(scrollState)
            .infinityHorizontalWheelScroll(scrollState)
            .horizontalScroll(scrollState)
    Box(outer.height(height).alpha(if (enabled) 1f else 0.38f)) {
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = trackInset)
                .clip(SegmentTrackShape)
                .background(trackBg)
                .border(0.5.dp, trackBorder, SegmentTrackShape),
        )
        val thumbPlaced = if (pagerState != null) bounds[activeIndex] != null else thumbWidth.value > 0f
        if (pagerState != null && activeIndex >= 0 && thumbPlaced) {
            PagerTrackedSegmentThumb(
                pagerState = pagerState,
                bounds = bounds,
                segmentCount = segments.size,
                rowPaddingPx = horizontalGapPx,
                verticalPadding = trackInset + SegmentThumbGap,
            )
        } else if (selectedIndex >= 0 && thumbPlaced) {
            SegmentThumb(
                Modifier
                    .offset { IntOffset((horizontalGap.toPx() + thumbX.value).roundToInt(), 0) }
                    .width(with(density) { thumbWidth.value.toDp() })
                    .fillMaxHeight()
                    .padding(vertical = trackInset + SegmentThumbGap),
            )
        }
        Row(
            modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .fillMaxHeight()
                .padding(horizontal = horizontalGap)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            segments.forEachIndexed { index, segment ->
                val isSelected = index == activeIndex
                // 点击区占满控件高度，按压反馈画在与滑块同形的内缩区域，不溢出轨道。
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = (if (fillWidth) Modifier.weight(1f) else Modifier)
                        .fillMaxHeight()
                        .infinityPointerHand(enabled && segment.clickable)
                        .onGloballyPositioned { coordinates ->
                            bounds[index] = coordinates.positionInParent().x to coordinates.size.width.toFloat()
                        }
                        .selectable(
                            selected = isSelected,
                            interactionSource = interaction,
                            indication = null,
                            enabled = enabled && segment.clickable,
                            role = Role.RadioButton,
                            onClick = { haptics.select(isSelected); onSelect(segment.value) },
                        )
                        .then(segment.tag?.let { Modifier.testTag(it) } ?: Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    // 滑块要等首帧量出各段位置才能摆放，之前先在选中段原地画一块，避免首帧闪空。
                    if (isSelected && !thumbPlaced) {
                        SegmentThumb(Modifier.matchParentSize().padding(vertical = trackInset + SegmentThumbGap))
                    }
                    Box(Modifier.matchParentSize().padding(vertical = trackInset + SegmentThumbGap).pressFeedback(interaction, SegmentThumbShape))
                    SegmentLabel(
                        label = segment.label,
                        count = segment.count,
                        leading = segment.leading,
                        selected = isSelected,
                        compact = compact,
                        modifier = Modifier.padding(horizontal = if (compact) 8.dp else 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentThumb(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val thumbBg = if (dark) scheme.primary.copy(alpha = 0.20f) else InfinityPureWhite
    val thumbBorder = if (dark) scheme.primary.copy(alpha = 0.42f) else scheme.primary.copy(alpha = 0.28f)
    Box(
        modifier
            .then(
                if (dark) Modifier else Modifier.shadow(
                    elevation = 2.dp,
                    shape = SegmentThumbShape,
                    ambientColor = scheme.primary.copy(alpha = 0.14f),
                    spotColor = scheme.primary.copy(alpha = 0.16f),
                ),
            )
            .clip(SegmentThumbShape)
            .background(thumbBg)
            .border(BorderStroke(0.75.dp, thumbBorder), SegmentThumbShape),
    )
}

@Composable
private fun PagerTrackedSegmentThumb(
    pagerState: PagerState,
    bounds: Map<Int, Pair<Float, Float>>,
    segmentCount: Int,
    rowPaddingPx: Float,
    verticalPadding: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val thumbBg = if (dark) scheme.primary.copy(alpha = 0.20f) else InfinityPureWhite
    val thumbBorder = if (dark) scheme.primary.copy(alpha = 0.42f) else scheme.primary.copy(alpha = 0.28f)
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .padding(vertical = verticalPadding)
            .layout { measurable, constraints ->
                val maxIndex = (segmentCount - 1).coerceAtLeast(0)
                val page = pagerState.currentPage.coerceIn(0, maxIndex)
                val fraction = pagerState.currentPageOffsetFraction
                val from = bounds[page]
                if (from == null || from.second <= 0f) {
                    layout(0, constraints.maxHeight) {}
                } else {
                    val targetIndex = when {
                        fraction > 0f -> (page + 1).coerceAtMost(maxIndex)
                        fraction < 0f -> (page - 1).coerceAtLeast(0)
                        else -> page
                    }
                    val to = bounds[targetIndex] ?: from
                    val t = abs(fraction).coerceIn(0f, 1f)
                    val x = from.first + (to.first - from.first) * t
                    val w = (from.second + (to.second - from.second) * t).roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                    layout(w, placeable.height) {
                        placeable.placeRelative((rowPaddingPx + x).roundToInt(), 0)
                    }
                }
            }
            .then(
                if (dark) Modifier else Modifier.shadow(
                    elevation = 2.dp,
                    shape = SegmentThumbShape,
                    ambientColor = scheme.primary.copy(alpha = 0.14f),
                    spotColor = scheme.primary.copy(alpha = 0.16f),
                ),
            )
            .clip(SegmentThumbShape)
            .background(thumbBg)
            .border(BorderStroke(0.75.dp, thumbBorder), SegmentThumbShape),
    )
}

@Composable
private fun SegmentLabel(
    label: String,
    count: Int?,
    leading: (@Composable () -> Unit)?,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val contentColor = if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.88f)
    val baseStyle = if (compact) InfinityTypography.labelMedium else InfinityTypography.labelLarge
    val labelStyle = baseStyle.copy(
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both,
        ),
    )
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
        ) {
            leading?.invoke()
            Text(
                text = label,
                style = labelStyle,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            count?.let {
                Text(
                    text = it.toString(),
                    style = InfinityTypography.labelMedium.copy(
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                    ),
                    color = if (selected) scheme.primary.copy(alpha = 0.78f) else scheme.outline,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * 与分段滑块同一视觉语言的独立标签，用于多选筛选、开关和一次性动作：
 * 未选中是轨道色底，选中换成滑块的亮色底、细描边并加深文字；选中且没有自带图标时显示勾。
 * [selected] 为 null 表示动作标签（无选中态）；[haptic] 为 false 时由调用方自行给振动反馈。
 */
@Composable
fun InfinityChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    haptic: Boolean = true,
) {
    val haptics = LocalInfinityHaptics.current
    val on = selected == true
    val shape = InfinityShapeTokens.Chip
    val spec = resolveInfinityChipSpec(selected = on, enabled = enabled)
    val clickModifier = if (selected == null) {
        Modifier.infinityPointerHand(enabled).clickable(enabled = enabled, role = Role.Button, onClick = {
            val beforeSeq = haptics.dispatchSeq
            onClick()
            if (haptic && haptics.dispatchSeq == beforeSeq) {
                haptics.perform(InfinityHapticEvent.TAP)
            }
        })
    } else {
        Modifier.infinityPointerHand(enabled).selectable(selected = on, enabled = enabled, role = Role.Checkbox, onClick = {
            if (haptic) haptics.select(false)
            onClick()
        })
    }
    CompositionLocalProvider(LocalContentColor provides spec.content) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = ChipHeight)
                .clip(shape)
                .background(spec.fill)
                .then(
                    if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                        Modifier.border(spec.borderWidth, spec.borderColor, shape)
                    } else {
                        Modifier
                    },
                )
                .then(clickModifier)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    leading != null -> leading()
                    on -> Icon(Icons.Rounded.Check, contentDescription = null, tint = spec.content, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = label,
                    style = InfinityTypography.labelLarge.copy(fontWeight = if (on) FontWeight.Medium else FontWeight.Normal),
                    color = spec.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                trailing?.invoke()
            }
        }
    }
}

private val SegmentTrackShape = CircleShape

/** 标准分段控件的轨道在控件高度内上下各内缩这么多，可见轨道高度 36dp（紧凑 32dp），完整保留 48dp/40dp 触控区。 */
val InfinitySegmentTrackInset = 6.dp
private val SegmentThumbShape = CircleShape
private val SegmentThumbGap = 3.dp
private val ChipHeight: Dp = 36.dp
