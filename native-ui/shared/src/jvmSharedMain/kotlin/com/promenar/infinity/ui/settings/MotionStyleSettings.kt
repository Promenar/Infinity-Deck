package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.motion_composer_aurora
import com.promenar.infinity.resources.motion_composer_bottom_strip
import com.promenar.infinity.resources.motion_composer_breathe
import com.promenar.infinity.resources.motion_composer_material_only
import com.promenar.infinity.resources.motion_composer_material_only_desc
import com.promenar.infinity.resources.motion_composer_mesh
import com.promenar.infinity.resources.motion_composer_sweep_grid
import com.promenar.infinity.resources.motion_composer_title
import com.promenar.infinity.resources.motion_empty_chat_title
import com.promenar.infinity.resources.motion_empty_flow
import com.promenar.infinity.resources.motion_empty_led_globe
import com.promenar.infinity.resources.motion_empty_led_globe_desc
import com.promenar.infinity.resources.motion_empty_led_morph
import com.promenar.infinity.resources.motion_empty_led_morph_desc
import com.promenar.infinity.resources.motion_empty_led_wordmark
import com.promenar.infinity.resources.motion_empty_led_wordmark_desc
import com.promenar.infinity.resources.motion_empty_mobius
import com.promenar.infinity.resources.motion_empty_mobius_desc
import com.promenar.infinity.resources.motion_empty_mobius_led
import com.promenar.infinity.resources.motion_empty_mobius_led_desc
import com.promenar.infinity.resources.motion_empty_morph
import com.promenar.infinity.resources.motion_empty_morph_desc
import com.promenar.infinity.resources.motion_glass_infiltration
import com.promenar.infinity.resources.motion_glass_infiltration_desc
import com.promenar.infinity.resources.motion_glass_infiltration_frosted_only
import com.promenar.infinity.resources.motion_indicator_bays
import com.promenar.infinity.resources.motion_indicator_infinity_led
import com.promenar.infinity.resources.motion_indicator_infinity_line
import com.promenar.infinity.resources.motion_indicator_matrix
import com.promenar.infinity.resources.motion_indicator_ports
import com.promenar.infinity.resources.motion_indicator_stacked
import com.promenar.infinity.resources.motion_indicator_title
import com.promenar.infinity.resources.motion_indicator_wave
import com.promenar.infinity.resources.motion_phase_approval
import com.promenar.infinity.resources.motion_phase_retry
import com.promenar.infinity.resources.motion_phase_stream
import com.promenar.infinity.resources.motion_phase_thinking
import com.promenar.infinity.resources.motion_phase_tool
import com.promenar.infinity.resources.motion_phase_wait
import com.promenar.infinity.resources.motion_preview_phase
import com.promenar.infinity.resources.motion_run_dock_scope
import com.promenar.infinity.resources.motion_run_dock_scope_desc
import com.promenar.infinity.resources.motion_scope_agent
import com.promenar.infinity.resources.motion_scope_digits
import com.promenar.infinity.resources.motion_scope_digits_desc
import com.promenar.infinity.resources.motion_scope_theater
import com.promenar.infinity.resources.motion_surface_ambient
import com.promenar.infinity.resources.motion_surface_frosted
import com.promenar.infinity.resources.motion_surface_title
import com.promenar.infinity.resources.motion_theater_composer_title
import com.promenar.infinity.resources.motion_theater_follow_agent
import com.promenar.infinity.resources.motion_theater_follow_agent_desc
import com.promenar.infinity.resources.motion_theater_indicator_title
import com.promenar.infinity.ui.chat.LedEmptyChat
import com.promenar.infinity.ui.chat.ParticleWordmark
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityPopoverSpec
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.MOTION_PREVIEW_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.common.motion.rememberDemoGenerationMotion
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.EmptyChatStyle
import com.promenar.infinity.ui.theme.GenerationIndicatorStyle
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 一个可选样式的名称，以及可选的一句交互提示。 */
internal data class MotionStyleLabel(val name: StringResource, val description: StringResource? = null)

internal fun ComposerGlowStyle.label(): MotionStyleLabel = when (this) {
    ComposerGlowStyle.AURORA -> MotionStyleLabel(Res.string.motion_composer_aurora)
    ComposerGlowStyle.BREATHE -> MotionStyleLabel(Res.string.motion_composer_breathe)
    ComposerGlowStyle.MESH -> MotionStyleLabel(Res.string.motion_composer_mesh)
    ComposerGlowStyle.BOTTOM_STRIP -> MotionStyleLabel(Res.string.motion_composer_bottom_strip)
    ComposerGlowStyle.MATERIAL_ONLY -> MotionStyleLabel(Res.string.motion_composer_material_only, Res.string.motion_composer_material_only_desc)
    ComposerGlowStyle.SWEEP_GRID -> MotionStyleLabel(Res.string.motion_composer_sweep_grid)
}

internal fun GenerationIndicatorStyle.label(): MotionStyleLabel = when (this) {
    GenerationIndicatorStyle.WAVE -> MotionStyleLabel(Res.string.motion_indicator_wave)
    GenerationIndicatorStyle.PORTS -> MotionStyleLabel(Res.string.motion_indicator_ports)
    GenerationIndicatorStyle.MATRIX -> MotionStyleLabel(Res.string.motion_indicator_matrix)
    GenerationIndicatorStyle.STACKED -> MotionStyleLabel(Res.string.motion_indicator_stacked)
    GenerationIndicatorStyle.BAYS -> MotionStyleLabel(Res.string.motion_indicator_bays)
    GenerationIndicatorStyle.INFINITY_LINE -> MotionStyleLabel(Res.string.motion_indicator_infinity_line)
    GenerationIndicatorStyle.INFINITY_LED -> MotionStyleLabel(Res.string.motion_indicator_infinity_led)
}

internal fun EmptyChatStyle.label(): MotionStyleLabel = when (this) {
    EmptyChatStyle.FLOW -> MotionStyleLabel(Res.string.motion_empty_flow)
    EmptyChatStyle.LED_WORDMARK -> MotionStyleLabel(Res.string.motion_empty_led_wordmark, Res.string.motion_empty_led_wordmark_desc)
    EmptyChatStyle.MOBIUS -> MotionStyleLabel(Res.string.motion_empty_mobius, Res.string.motion_empty_mobius_desc)
    EmptyChatStyle.MOBIUS_LED -> MotionStyleLabel(Res.string.motion_empty_mobius_led, Res.string.motion_empty_mobius_led_desc)
    EmptyChatStyle.MORPH -> MotionStyleLabel(Res.string.motion_empty_morph, Res.string.motion_empty_morph_desc)
    EmptyChatStyle.LED_GLOBE -> MotionStyleLabel(Res.string.motion_empty_led_globe, Res.string.motion_empty_led_globe_desc)
    EmptyChatStyle.LED_MORPH -> MotionStyleLabel(Res.string.motion_empty_led_morph, Res.string.motion_empty_led_morph_desc)
}

private val DefaultMotion = InfinityMotionStyles()

/** 设置页列表把默认样式排在第一个，其余保持枚举里的相对顺序；偏好按名称存储，不受排列影响。 */
internal fun <T> List<T>.defaultFirst(default: T): List<T> = listOf(default) + filter { it != default }

private enum class MotionStyleScope { AGENT, THEATER }

/**
 * 外观页“界面特效”分组：顶部提供「智能体会话 / 剧场会话」双标签切换；
 * - 智能体会话保留全部既有浮岛流光、材质、浸润、运行坞点阵屏、状态指示器与空会话动画；
 * - 剧场会话提供独立的浮岛流光与状态指示器覆盖（首项均为“跟随智能体会话”），材质与浸润由两类会话共享。
 */
@Composable
internal fun MotionStyleRows(
    motion: InfinityMotionStyles,
    onComposerSelect: (ComposerGlowStyle) -> Unit,
    onIndicatorSelect: (GenerationIndicatorStyle) -> Unit,
    onEmptyChatSelect: (EmptyChatStyle) -> Unit,
    onRunDockScopeChange: (Boolean) -> Unit = {},
    onScopeDigitsChange: (Boolean) -> Unit = {},
    onSurfaceSelect: (ComposerSurfaceStyle) -> Unit = {},
    onGlassInfiltrationChange: (Boolean) -> Unit = {},
    onTheaterComposerSelect: (ComposerGlowStyle?) -> Unit = {},
    onTheaterIndicatorSelect: (GenerationIndicatorStyle?) -> Unit = {},
) {
    var scope by remember { mutableStateOf(MotionStyleScope.AGENT) }
    val animationsEnabled = rememberAnimationsEnabled()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(MotionStyleScope.AGENT, stringResource(Res.string.motion_scope_agent)),
                InfinitySegment(MotionStyleScope.THEATER, stringResource(Res.string.motion_scope_theater)),
            ),
            selected = scope,
            onSelect = { scope = it },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_motion_scope_tabs"),
            fillWidth = true,
        )
    }
    AnimatedContent(
        targetState = scope,
        transitionSpec = {
            if (animationsEnabled) InfinityMotion.fadeThrough()
            else ContentTransform(EnterTransition.None, ExitTransition.None)
        },
        label = "motion_style_scope",
    ) { activeScope ->
        Column(modifier = Modifier.fillMaxWidth()) {
            when (activeScope) {
                MotionStyleScope.AGENT -> {
                    MotionStylePicker(
                        title = stringResource(Res.string.motion_composer_title),
                        options = ComposerGlowStyle.entries.defaultFirst(DefaultMotion.composer),
                        selected = motion.composer,
                        label = { it.label() },
                        tag = "theme_motion_composer",
                        onSelect = onComposerSelect,
                        phaseDemo = true,
                    ) { MotionComposerPreview(it) }
                    ComposerSurfaceOptions(motion, onSurfaceSelect)
                    GlassInfiltrationOption(motion, onGlassInfiltrationChange)
                    RunDockScopeOptions(motion, onRunDockScopeChange, onScopeDigitsChange)
                    MotionStylePicker(
                        title = stringResource(Res.string.motion_indicator_title),
                        options = GenerationIndicatorStyle.entries.defaultFirst(DefaultMotion.indicator),
                        selected = motion.indicator,
                        label = { it.label() },
                        tag = "theme_motion_indicator",
                        onSelect = onIndicatorSelect,
                        phaseDemo = true,
                    ) { IndicatorPreview(it) }
                    MotionStylePicker(
                        title = stringResource(Res.string.motion_empty_chat_title),
                        options = EmptyChatStyle.entries.defaultFirst(DefaultMotion.emptyChat),
                        selected = motion.emptyChat,
                        label = { it.label() },
                        tag = "theme_motion_empty_chat",
                        onSelect = onEmptyChatSelect,
                    ) { EmptyChatPreview(it) }
                }

                MotionStyleScope.THEATER -> {
                    OptionalMotionStylePicker(
                        rowTitle = stringResource(Res.string.motion_composer_title),
                        sheetTitle = stringResource(Res.string.motion_theater_composer_title),
                        options = ComposerGlowStyle.entries.defaultFirst(DefaultMotion.composer),
                        selected = motion.theaterComposer,
                        inherited = motion.composer,
                        label = { it.label() },
                        tag = "theme_motion_theater_composer",
                        onSelect = onTheaterComposerSelect,
                        phaseDemo = true,
                    ) { MotionComposerPreview(it, showRunDockScope = false) }
                    OptionalMotionStylePicker(
                        rowTitle = stringResource(Res.string.motion_indicator_title),
                        sheetTitle = stringResource(Res.string.motion_theater_indicator_title),
                        options = GenerationIndicatorStyle.entries.defaultFirst(DefaultMotion.indicator),
                        selected = motion.theaterIndicator,
                        inherited = motion.indicator,
                        label = { it.label() },
                        tag = "theme_motion_theater_indicator",
                        onSelect = onTheaterIndicatorSelect,
                        phaseDemo = true,
                    ) { IndicatorPreview(it) }
                }
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> OptionalMotionStylePicker(
    rowTitle: String,
    sheetTitle: String,
    options: List<T>,
    selected: T?,
    inherited: T,
    label: (T) -> MotionStyleLabel,
    tag: String,
    onSelect: (T?) -> Unit,
    phaseDemo: Boolean = false,
    preview: @Composable (T) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    val anchor = rememberInfinityPopoverAnchor()
    val haptics = LocalInfinityHaptics.current
    val valueText = if (selected != null) {
        stringResource(label(selected).name)
    } else {
        stringResource(Res.string.motion_theater_follow_agent)
    }
    InfinityValueRow(
        title = rowTitle,
        value = valueText,
        modifier = Modifier.infinityPopoverAnchor(anchor).testTag(tag),
        onClick = { if (!anchor.consumeRecentDismiss()) show = true },
    )
    if (show) {
        InfinityBottomSheet(show = true, title = sheetTitle, onDismiss = { show = false }, scrollContent = true, popover = InfinityPopoverSpec(anchor)) {
            val demo = if (phaseDemo) {
                rememberDemoGenerationMotion(minFrameIntervalNanos = MOTION_PREVIEW_FRAME_INTERVAL_NANOS)
            } else {
                LocalGenerationMotion.current
            }
            CompositionLocalProvider(LocalGenerationMotion provides demo) {
                Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (phaseDemo) {
                        val phaseName = if (demo.demoThinking) Res.string.motion_phase_thinking else (demo.displayed ?: GenerationMotionPhase.STREAM).labelRes()
                        Text(
                            stringResource(Res.string.motion_preview_phase, stringResource(phaseName)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp).testTag("${tag}_phase"),
                        )
                    }
                    val followSelected = selected == null
                    Surface(
                        shape = InfinityShapeTokens.Large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            if (followSelected) 2.dp else 1.dp,
                            if (followSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth()
                            .clip(InfinityShapeTokens.Large)
                            .selectable(selected = followSelected, role = Role.RadioButton) {
                                haptics.select(followSelected)
                                onSelect(null)
                                show = false
                            }
                            .testTag("${tag}_follow_agent"),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                    Text(
                                        text = stringResource(Res.string.motion_theater_follow_agent),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                    Text(
                                        text = stringResource(
                                            Res.string.motion_theater_follow_agent_desc,
                                            stringResource(label(inherited).name),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            RadioButton(selected = followSelected, onClick = null)
                        }
                    }
                    options.forEach { option ->
                        val isSelected = option == selected
                        val text = label(option)
                        Surface(
                            shape = InfinityShapeTokens.Large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth()
                                .clip(InfinityShapeTokens.Large)
                                .selectable(selected = isSelected, role = Role.RadioButton) {
                                    haptics.select(isSelected)
                                    onSelect(option)
                                    show = false
                                }
                                .testTag("${tag}_${option.name.lowercase()}"),
                        ) {
                            Column {
                                preview(option)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .padding(start = 16.dp, end = 8.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                            Text(
                                                stringResource(text.name),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        text.description?.let {
                                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                                Text(
                                                    stringResource(it),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                    RadioButton(selected = isSelected, onClick = null)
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
private fun <T : Enum<T>> MotionStylePicker(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> MotionStyleLabel,
    tag: String,
    onSelect: (T) -> Unit,
    /** 预览按演示脚本轮播各生成阶段，面板顶部显示当前阶段。 */
    phaseDemo: Boolean = false,
    preview: @Composable (T) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    val anchor = rememberInfinityPopoverAnchor()
    val haptics = LocalInfinityHaptics.current
    InfinityValueRow(
        title = title,
        value = stringResource(label(selected).name),
        modifier = Modifier.infinityPopoverAnchor(anchor).testTag(tag),
        onClick = { if (!anchor.consumeRecentDismiss()) show = true },
    )
    if (show) {
        InfinityBottomSheet(show = true, title = title, onDismiss = { show = false }, scrollContent = true, popover = InfinityPopoverSpec(anchor)) {
            val demo = if (phaseDemo) {
                rememberDemoGenerationMotion(minFrameIntervalNanos = MOTION_PREVIEW_FRAME_INTERVAL_NANOS)
            } else {
                LocalGenerationMotion.current
            }
            CompositionLocalProvider(LocalGenerationMotion provides demo) {
                Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (phaseDemo) {
                        // 演示脚本的思考段属于流式家族，阶段名单独标出“思考”。
                        val phaseName = if (demo.demoThinking) Res.string.motion_phase_thinking else (demo.displayed ?: GenerationMotionPhase.STREAM).labelRes()
                        Text(
                            stringResource(Res.string.motion_preview_phase, stringResource(phaseName)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp).testTag("${tag}_phase"),
                        )
                    }
                    options.forEach { option ->
                        val isSelected = option == selected
                        val text = label(option)
                        Surface(
                            shape = InfinityShapeTokens.Large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth()
                                .clip(InfinityShapeTokens.Large)
                                .selectable(selected = isSelected, role = Role.RadioButton) {
                                    haptics.select(isSelected)
                                    onSelect(option)
                                    show = false
                                }
                                .testTag("${tag}_${option.name.lowercase()}"),
                        ) {
                            Column {
                                preview(option)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .padding(start = 16.dp, end = 8.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                            Text(
                                                stringResource(text.name),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        text.description?.let {
                                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                                Text(
                                                    stringResource(it),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                    RadioButton(selected = isSelected, onClick = null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 浮岛材质：分段控件加一块生成中的预览，示例正文垫在浮岛后面，毛玻璃时能看到它被模糊。 */
@Composable
private fun ComposerSurfaceOptions(motion: InfinityMotionStyles, onSelect: (ComposerSurfaceStyle) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            stringResource(Res.string.motion_surface_title),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(ComposerSurfaceStyle.FROSTED, stringResource(Res.string.motion_surface_frosted), tag = "theme_motion_surface_frosted"),
                InfinitySegment(ComposerSurfaceStyle.AMBIENT, stringResource(Res.string.motion_surface_ambient), tag = "theme_motion_surface_ambient"),
            ),
            selected = motion.surface,
            onSelect = onSelect,
            fillWidth = true,
            compact = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("theme_motion_surface"),
        )
    }
    // 内联预览统一走单条 30fps 节流演示时钟，滚出视口即停钟，消除外观页常驻高刷空转。
    var previewVisible by remember { mutableStateOf(true) }
    val demo = rememberDemoGenerationMotion(
        running = previewVisible,
        minFrameIntervalNanos = MOTION_PREVIEW_FRAME_INTERVAL_NANOS,
    )
    CompositionLocalProvider(LocalGenerationMotion provides demo) {
        Box(
            Modifier
                .padding(horizontal = 8.dp)
                .padding(bottom = 8.dp)
                .onGloballyPositioned { previewVisible = !it.boundsInWindow().isEmpty }
                .testTag("theme_motion_surface_preview"),
        ) {
            MotionComposerPreview(motion.composer)
        }
    }
}

/** 全局厚玻璃光效浸润独立开关：仅在毛玻璃材质下启用；环境光省电档自动置灰。 */
@Composable
private fun GlassInfiltrationOption(
    motion: InfinityMotionStyles,
    onChange: (Boolean) -> Unit,
) {
    val frosted = motion.surface == ComposerSurfaceStyle.FROSTED
    SettingsToggle(
        title = stringResource(Res.string.motion_glass_infiltration),
        description = stringResource(
            if (frosted) Res.string.motion_glass_infiltration_desc else Res.string.motion_glass_infiltration_frosted_only,
        ),
        checked = frosted && motion.glassLightInfiltration,
        enabled = frosted,
        onCheckedChange = onChange,
        modifier = Modifier.testTag("theme_motion_glass_infiltration"),
    )
}

/** 运行坞点阵屏开关；打开时另有“显示数字”。 */
@Composable
private fun RunDockScopeOptions(
    motion: InfinityMotionStyles,
    onScopeChange: (Boolean) -> Unit,
    onDigitsChange: (Boolean) -> Unit,
) {
    SettingsToggle(
        title = stringResource(Res.string.motion_run_dock_scope),
        description = stringResource(Res.string.motion_run_dock_scope_desc),
        checked = motion.runDockScope,
        onCheckedChange = onScopeChange,
        modifier = Modifier.testTag("theme_motion_run_dock_scope"),
    )
    if (motion.runDockScope) {
        SettingsToggle(
            title = stringResource(Res.string.motion_scope_digits),
            description = stringResource(Res.string.motion_scope_digits_desc),
            checked = motion.scopeDigits,
            onCheckedChange = onDigitsChange,
            modifier = Modifier.testTag("theme_motion_scope_digits"),
        )
    }
}

/** 生成阶段在设置预览中的名称。 */
internal fun GenerationMotionPhase.labelRes(): StringResource = when (this) {
    GenerationMotionPhase.WAIT -> Res.string.motion_phase_wait
    GenerationMotionPhase.STREAM -> Res.string.motion_phase_stream
    GenerationMotionPhase.TOOL -> Res.string.motion_phase_tool
    GenerationMotionPhase.APPROVAL -> Res.string.motion_phase_approval
    GenerationMotionPhase.RETRY -> Res.string.motion_phase_retry
}

/**
 * 浮岛预览：Android 复用真实输入浮岛与运行坞原语；桌面端采用等价纯 Compose 预览卡片。
 */
@Composable
internal expect fun MotionComposerPreview(
    style: ComposerGlowStyle,
    generating: Boolean = true,
    showRunDockScope: Boolean = true,
)

/** 指示预览：左边放大两倍看清细节，右边是实际大小。 */
@Composable
private fun IndicatorPreview(style: GenerationIndicatorStyle) {
    Row(
        Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            GenerationDots(dotSize = 12.dp, gap = 10.dp, lift = 8.dp, style = style)
        }
        Box(Modifier.size(width = 72.dp, height = 40.dp), contentAlignment = Alignment.Center) {
            GenerationDots(style = style)
        }
    }
}

/** 空会话预览：缩小的画布与较少的粒子。 */
@Composable
private fun EmptyChatPreview(style: EmptyChatStyle) {
    Box(
        Modifier.fillMaxWidth().height(156.dp).padding(8.dp).clip(InfinityShapeTokens.Medium)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        if (style == EmptyChatStyle.FLOW) {
            ParticleWordmark(dispersed = false, modifier = Modifier.fillMaxSize(), centerFraction = 0.5f, maxTextSizeDp = 36f, logoLimit = 380, ambientCount = 60)
        } else {
            LedEmptyChat(style = style, dispersed = false, modifier = Modifier.fillMaxSize(), centerFraction = 0.5f, particleScale = 0.35f)
        }
    }
}
