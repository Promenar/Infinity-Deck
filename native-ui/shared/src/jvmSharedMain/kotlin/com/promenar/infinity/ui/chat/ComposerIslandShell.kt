package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.promenar.infinity.platform.LocalPlatformCapabilities
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.promenar.infinity.ui.renderer.infinityMarkdownPlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.chat.components.TaskPanelSizeSpring
import com.promenar.infinity.ui.common.AmbientLightEmitter
import com.promenar.infinity.ui.common.AmbientLightSample
import com.promenar.infinity.ui.common.AmbientMinVisibleEnergy
import com.promenar.infinity.ui.common.ComposerKeyAction
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.LocalAmbientLightField
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.RegisterAmbientLightEmitter
import com.promenar.infinity.ui.common.desktopEditablePasteContextMenu
import com.promenar.infinity.ui.common.infinityImeSafeKeyEvent
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.publishAmbientLightBounds
import com.promenar.infinity.ui.common.resolveAmbientPhaseEmission
import com.promenar.infinity.ui.common.resolveComposerKeyAction
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors

/** 输入浮岛在限宽会话列内的水平内边距；智能体会话与剧场会话共用。 */
internal val ComposerIslandHorizontalPadding = 12.dp

/** 占位文字在 onSurfaceVariant 上再降的不透明度。 */
internal const val ComposerPlaceholderAlpha = 0.62f

/** 附件行距浮岛左右边缘，与顶边留白一致。 */
internal val ComposerShellAttachmentInset = 12.dp

/**
 * 智能体会话与剧场会话共用的半透明毛玻璃 / 环境光输入浮岛外壳。
 * 统一承载毛玻璃表面、生成流光与灯效、环境光场播报、顶槽（运行坞/点名条）、多行输入框与 40dp 工具行。
 */
@Composable
internal fun ChatComposerIslandShell(
    text: String,
    placeholder: String,
    onTextChange: (String) -> Unit,
    canSubmit: Boolean,
    onSubmit: () -> Unit,
    onDismissKey: () -> Unit = {},
    isGenerating: Boolean = false,
    isError: Boolean = false,
    borderOverride: BorderStroke? = null,
    hasAttachments: Boolean = false,
    runDockVisible: Boolean = false,
    runDockSessionKey: Any? = null,
    runDock: @Composable () -> Unit = {},
    showRunDockStrip: Boolean = true,
    topContent: @Composable ColumnScope.() -> Unit = {},
    attachmentContent: @Composable () -> Unit = {},
    placeholderSingleLine: Boolean = false,
    compactTextTopPadding: Boolean = false,
    toolbarHorizontalInset: Dp = ComposerToolbarInset,
    toolbarBottomInset: Dp = ComposerToolbarInset,
    textHorizontalInset: Dp = ComposerTextInset,
    surfaceTestTag: String? = null,
    inputTestTag: String? = null,
    toolbarTestTag: String? = null,
    /** 桌面端 ⌘+V / Ctrl+V 粘贴剪贴板图片时的回调；非图片粘贴放行给输入框文本粘贴。 */
    onPasteImages: ((List<PlatformChatUri>) -> Unit)? = null,
    actionRail: (@Composable () -> Unit)? = null,
    toolbarContent: @Composable RowScope.(ComposerIslandMaterial) -> Unit,
) {
    val inputStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
        platformStyle = infinityMarkdownPlatformTextStyle(),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
    )
    val material = composerIslandMaterial()
    val islandStyle = LocalComposerIslandStyle.current
    // 有末端操作区时，工具行与发送键共用中心线，胶囊的可见左缘和底缘等距。
    val actionInset = if (actionRail == null) 0.dp else TideActionInset
    val chipInset = if (actionRail == null) 0.dp else actionInset + (ChatCompactIconSize - ComposerChipHeight) / 2
    val awaitingUser = LocalGenerationMotion.current.actual == GenerationMotionPhase.APPROVAL
    val glow = rememberComposerGlowState(
        generating = isGenerating || awaitingUser,
        error = isError,
    )
    val ambientField = LocalAmbientLightField.current
    val ambientMotion = LocalGenerationMotion.current
    val ambientPalette = rememberMotionPalette()
    val ambientErrorColor = MaterialTheme.infinityDomainColors.signalDown
    val ambientEmitter = remember(glow) {
        object : AmbientLightEmitter {
            var motion = ambientMotion
            var palette = ambientPalette
            var errorColor = ambientErrorColor

            override fun isActive(): Boolean =
                glow.generating.value > AmbientMinVisibleEnergy ||
                    glow.error.value > AmbientMinVisibleEnergy

            override fun sampleInto(out: AmbientLightSample) {
                resolveAmbientPhaseEmission(
                    generating = glow.generating.value,
                    error = glow.error.value,
                    timeSeconds = glow.timeSeconds,
                    act = glow.act,
                    weightOf = motion::weight,
                    palette = palette,
                    errorColor = errorColor,
                    out = out,
                )
            }
        }
    }
    SideEffect {
        ambientEmitter.motion = ambientMotion
        ambientEmitter.palette = ambientPalette
        ambientEmitter.errorColor = ambientErrorColor
    }
    RegisterAmbientLightEmitter(emitter = ambientEmitter)

    Column(horizontalAlignment = Alignment.End) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .publishAmbientLightBounds(ambientField, ambientEmitter)
                .composerIslandGlow(glow, material.topHighlight)
                .then(if (surfaceTestTag != null) Modifier.testTag(surfaceTestTag) else Modifier),
            shape = RoundedCornerShape(islandStyle.corner),
            color = material.container,
            border = borderOverride ?: material.border,
            tonalElevation = 0.dp,
            shadowElevation = islandStyle.shadowElevation,
        ) {
            val motionStyle = LocalInfinityMotionStyles.current.composer
            CompositionLocalProvider(LocalComposerGlow provides glow) {
                Box(Modifier.onGloballyPositioned { glow.islandOriginInRoot = it.positionInRoot() }) {
                    ComposerIslandSurface(glow, Modifier.matchParentSize())
                    ComposerIslandLights(glow, motionStyle, Modifier.matchParentSize())
                    Column {
                        val runDockPolicy = remember(runDockSessionKey) {
                            RunDockEntryTransitionPolicy(
                                enteredAtMs = System.nanoTime() / 1_000_000L,
                                initiallyVisible = runDockVisible,
                            )
                        }
                        val runDockNowMs = System.nanoTime() / 1_000_000L
                        val runDockSnapGeneration = runDockPolicy.previewSnapGeneration(
                            visible = runDockVisible,
                            isGenerating = isGenerating,
                            nowMs = runDockNowMs,
                        )
                        SideEffect {
                            runDockPolicy.commit(
                                visible = runDockVisible,
                                isGenerating = isGenerating,
                                nowMs = runDockNowMs,
                            )
                        }
                        val runDockTransitionState = remember(runDockSessionKey, runDockSnapGeneration) {
                            MutableTransitionState(runDockVisible)
                        }
                        SideEffect {
                            runDockTransitionState.targetState = runDockVisible
                        }
                        AnimatedVisibility(
                            visibleState = runDockTransitionState,
                            enter = fadeIn(tween(220, delayMillis = 60)) + expandVertically(TaskPanelSizeSpring, expandFrom = Alignment.Bottom),
                            exit = fadeOut(tween(160)) + shrinkVertically(TaskPanelSizeSpring, shrinkTowards = Alignment.Bottom),
                        ) {
                            Column {
                                runDock()
                                if (showRunDockStrip) ComposerDockStrip(glow)
                            }
                        }
                        topContent()
                        Column(
                            Modifier
                                .onPlaced { glow.lightsTop = it.positionInParent().y }
                                .padding(
                                    start = toolbarHorizontalInset,
                                    end = toolbarHorizontalInset,
                                    top = if (hasAttachments) 12.dp else 0.dp,
                                    bottom = toolbarBottomInset,
                                ),
                        ) {
                            Box(Modifier.padding(horizontal = (ComposerShellAttachmentInset - toolbarHorizontalInset).coerceAtLeast(0.dp))) {
                                attachmentContent()
                            }
                            ComposerEntryLayout(actionRail) {
                                val inputFocusManager = LocalFocusManager.current
                                val isDesktop = LocalPlatformCapabilities.current.isDesktop
                                var fieldValueState by remember {
                                    mutableStateOf(TextFieldValue(text = text))
                                }
                                val fieldValue = if (fieldValueState.text == text) {
                                    fieldValueState
                                } else {
                                    TextFieldValue(
                                        text = text,
                                        selection = TextRange(text.length),
                                    )
                                }
                                val cursor = LocalReferenceCursor.current
                                val keys = LocalComposerKeys.current
                                SideEffect {
                                    cursor?.atEnd = fieldValue.selection.collapsed && fieldValue.selection.end == text.length
                                    if (fieldValueState.text != text) {
                                        fieldValueState = fieldValue
                                    }
                                }
                                // `BasicTextField` 内部 `CommonContextMenuArea` 的右键节点会沿祖先链向上收集菜单项，
                                // 因此必须在 `BasicTextField` 外层祖先 Box 上挂载桌面粘贴覆盖修饰符。
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .desktopEditablePasteContextMenu(
                                            enabled = isDesktop,
                                            allowImages = onPasteImages != null,
                                            onPasteImages = onPasteImages,
                                            onPasteText = { pasted ->
                                                val current = if (fieldValueState.text == text) fieldValueState else fieldValue
                                                val start = current.selection.min.coerceIn(0, current.text.length)
                                                val end = current.selection.max.coerceIn(start, current.text.length)
                                                val merged = buildString(current.text.length - (end - start) + pasted.length) {
                                                    append(current.text, 0, start)
                                                    append(pasted)
                                                    append(current.text, end, current.text.length)
                                                }
                                                val nextCaret = start + pasted.length
                                                val nextValue = TextFieldValue(
                                                    text = merged,
                                                    selection = TextRange(nextCaret),
                                                )
                                                fieldValueState = nextValue
                                                if (merged != text) onTextChange(merged)
                                            },
                                        ),
                                ) {
                                BasicTextField(
                                    value = fieldValue,
                                    onValueChange = { next ->
                                        fieldValueState = next
                                        if (next.text != text) onTextChange(next.text)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(InfinityMotion.contentSizeSpec())
                                        .heightIn(min = if (compactTextTopPadding) 42.dp else InfinitySpacing.MinimumTouchTarget)
                                        .infinityImeSafeKeyEvent { keyEvent ->
                                            val isComposing = fieldValue.composition != null
                                            if (!isComposing && keys?.handle?.invoke(keyEvent) == true) {
                                                return@infinityImeSafeKeyEvent true
                                            }
                                            if (isDesktop && !isComposing) {
                                                // 桌面端支持 ⌘+Enter 发送与 ⌘+V / Ctrl+V 粘贴剪贴板图片。
                                                if (keyEvent.isMetaPressed && !keyEvent.isShiftPressed && !keyEvent.isCtrlPressed && !keyEvent.isAltPressed &&
                                                    (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                                                ) {
                                                    if (keyEvent.type == KeyEventType.KeyDown && canSubmit) onSubmit()
                                                    return@infinityImeSafeKeyEvent keyEvent.type == KeyEventType.KeyDown || keyEvent.type == KeyEventType.KeyUp
                                                }
                                                if (onPasteImages != null && keyEvent.type == KeyEventType.KeyDown &&
                                                    (keyEvent.isMetaPressed || keyEvent.isCtrlPressed) &&
                                                    !keyEvent.isShiftPressed && !keyEvent.isAltPressed &&
                                                    keyEvent.key == Key.V
                                                ) {
                                                    val pastedImages = readPlatformClipboardImages()
                                                    if (pastedImages.isNotEmpty()) {
                                                        onPasteImages(pastedImages)
                                                        return@infinityImeSafeKeyEvent true
                                                    }
                                                }
                                            }
                                            when (
                                                resolveComposerKeyAction(
                                                    key = keyEvent.key,
                                                    type = keyEvent.type,
                                                    isShiftPressed = keyEvent.isShiftPressed,
                                                    isCtrlPressed = keyEvent.isCtrlPressed,
                                                    isAltPressed = keyEvent.isAltPressed,
                                                    isMetaPressed = keyEvent.isMetaPressed,
                                                    isComposing = isComposing,
                                                    canSubmit = canSubmit,
                                                )
                                            ) {
                                                ComposerKeyAction.SUBMIT -> {
                                                    onSubmit()
                                                    true
                                                }
                                                ComposerKeyAction.CONSUME_NOOP -> true
                                                ComposerKeyAction.DISMISS -> {
                                                    onDismissKey()
                                                    inputFocusManager.clearFocus()
                                                    true
                                                }
                                                ComposerKeyAction.PASS_THROUGH -> false
                                            }
                                        }
                                        .semantics { if (placeholder.isNotBlank()) contentDescription = placeholder }
                                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier),
                                    textStyle = inputStyle.forInput(),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    enabled = true,
                                    minLines = 1,
                                    maxLines = 6,
                                    decorationBox = { innerTextField ->
                                        val textSide = (textHorizontalInset - toolbarHorizontalInset).coerceAtLeast(0.dp)
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    start = textSide,
                                                    end = textSide,
                                                    top = when {
                                                        compactTextTopPadding -> 10.dp
                                                        hasAttachments -> 12.dp
                                                        else -> 16.dp
                                                    },
                                                    bottom = 8.dp - actionInset,
                                                ),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (text.isEmpty()) {
                                                Text(
                                                    placeholder,
                                                    style = inputStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = ComposerPlaceholderAlpha),
                                                    maxLines = if (placeholderSingleLine) 1 else Int.MAX_VALUE,
                                                    overflow = if (placeholderSingleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
                                                )
                                            }
                                            innerTextField()
                                        }
                                    },
                                )
                                }
                                if (islandStyle.toolbarTray) Spacer(Modifier.height(ComposerToolbarInset))
                                val trayColor = MaterialTheme.colorScheme.surfaceContainerLow
                                val trayLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = chipInset, bottom = actionInset)
                                        .height(ChatCompactIconSize)
                                        .then(
                                            if (islandStyle.toolbarTray) {
                                                Modifier.drawWithContent {
                                                    val inset = ComposerToolbarInset.toPx()
                                                    drawRect(
                                                        trayColor,
                                                        topLeft = Offset(-inset, -inset),
                                                        size = Size(size.width + inset * 2, size.height + inset * 2),
                                                    )
                                                    drawRect(
                                                        trayLine,
                                                        topLeft = Offset(-inset, -inset),
                                                        size = Size(size.width + inset * 2, 1.dp.toPx()),
                                                    )
                                                    drawContent()
                                                }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .then(if (toolbarTestTag != null) Modifier.testTag(toolbarTestTag) else Modifier),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    toolbarContent(material)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 浮岛工具行通用胶囊：与 [ChatModelSelector] / [ChatReasoningChip] 同款 40dp 触控区 + 32dp 半透胶囊，
 * 供剧场会话复用智能体会话浮岛工具行视觉规范。
 */
@Composable
internal fun ChatComposerToolChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    showArrow: Boolean = false,
    accentOverride: Color? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val accent = accentOverride ?: scheme.primary
    val fg = when {
        accentOverride != null -> accentOverride
        selected -> accent
        else -> scheme.onSurfaceVariant
    }
    val fill = if (selected || accentOverride != null) accent.copy(alpha = 0.16f) else containerColor
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(40.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
            ) {
                haptics.perform(InfinityHapticEvent.SELECTION)
                onClick()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .height(ComposerChipHeight)
                .composerChip(interaction, fill, outlined = false)
                .padding(start = 10.dp, end = if (showArrow) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showArrow) {
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = fg.copy(alpha = 0.78f), modifier = Modifier.size(15.dp))
            }
        }
    }
}


/** 附件与运行坞占满浮岛。仅会话输入框将末端操作区与编辑区并排放置。 */
@Composable
private fun ComposerEntryLayout(actionRail: (@Composable () -> Unit)?, content: @Composable () -> Unit) {
    if (actionRail == null) {
        Column { content() }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) { content() }
            actionRail()
        }
    }
}
