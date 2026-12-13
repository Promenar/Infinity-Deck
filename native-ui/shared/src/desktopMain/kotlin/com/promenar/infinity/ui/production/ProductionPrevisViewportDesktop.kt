package com.promenar.infinity.ui.production

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.production.PrevisScene
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_next_clip
import com.promenar.infinity.resources.p3_previs_play_short
import com.promenar.infinity.resources.p3_previs_prev_shot
import com.promenar.infinity.resources.p3_previs_stop_short
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.common.resolveInfinityButtonSpec
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import org.jetbrains.compose.resources.stringResource

/** 桌面端不包含 Android WebView 3D 预演与 MediaCodec 导出器。 */
internal actual class PrevisViewportController actual constructor() {
    actual suspend fun captureStillPng(
        shotIndex: Int,
        localTime: Double,
        shaderMode: PrevisShaderMode,
        width: Int,
        height: Int,
    ): ByteArray {
        throw UnsupportedOperationException("桌面端不支持离线 3D 预演静帧抓取。")
    }

    actual suspend fun exportEpisodeMp4(
        scene: PrevisScene,
        width: Int,
        height: Int,
        fps: Int,
        outputFile: File,
        onProgress: (Float) -> Unit,
    ) {
        throw UnsupportedOperationException("桌面端不支持离线 3D 预演视频导出。")
    }
}

@Composable
internal actual fun PrevisStageViewport(
    scene: PrevisScene,
    controller: PrevisViewportController,
    shotIndex: Int,
    localTime: Double,
    seekGeneration: Int,
    playing: Boolean,
    viewMode: PrevisViewMode,
    shaderMode: PrevisShaderMode,
    showThirdsGrid: Boolean,
    showAxisGuide: Boolean,
    onTick: (shotIndex: Int, localTime: Double, globalTime: Double, playing: Boolean) -> Unit,
    onComplete: () -> Unit,
    onEngineError: (String) -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.background(scheme.scrim),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.VideocamOff,
            contentDescription = null,
            tint = MaterialTheme.infinityDomainColors.overlayContent.copy(alpha = 0.55f),
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
internal actual fun UnifiedCutMonitorCard(
    shotIndex: Int,
    totalShots: Int,
    playing: Boolean,
    localTimeSeconds: Double,
    seekGeneration: Int,
    currentTimeSeconds: Double,
    totalDurationSeconds: Double,
    canPrev: Boolean,
    canNext: Boolean,
    playEnabled: Boolean,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier,
    previsScene: PrevisScene?,
    previsController: PrevisViewportController?,
    viewMode: PrevisViewMode,
    shaderMode: PrevisShaderMode,
    showThirdsGrid: Boolean,
    cameraTelemetry: String?,
    onToggleViewMode: (() -> Unit)?,
    onToggleShaderMode: (() -> Unit)?,
    onToggleGrid: (() -> Unit)?,
    onOpenFullscreen: (() -> Unit)?,
    onPrevisTick: (Int, Double, Double, Boolean) -> Unit,
    onPrevisComplete: () -> Unit,
    onPrevisError: (String) -> Unit,
    fallbackContent: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            fallbackContent()
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                InfinityIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(Res.string.p3_previs_prev_shot),
                    onClick = onPrev,
                    enabled = canPrev,
                    modifier = Modifier.testTag(ProductionCutTags.PREV_CLIP),
                )
                InfinityButton(
                    text = stringResource(if (playing) Res.string.p3_previs_stop_short else Res.string.p3_previs_play_short),
                    onClick = onTogglePlay,
                    variant = if (playing) InfinityButtonVariant.Primary else InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    enabled = playEnabled,
                    icon = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    modifier = Modifier.testTag("p2_cut_play"),
                )
                InfinityIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(Res.string.p2_next_clip),
                    onClick = onNext,
                    enabled = canNext,
                    modifier = Modifier.testTag(ProductionCutTags.NEXT_CLIP),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatTimecodeRatio(currentTimeSeconds, totalDurationSeconds),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
        }
    }
}

@Composable
internal actual fun PrevisOverlayPill(
    text: String,
    highlighted: Boolean,
    darkSurface: Boolean,
    onClick: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val overlayText = MaterialTheme.infinityDomainColors.overlayContent
    val buttonSpec = when {
        onClick != null && highlighted -> resolveInfinityButtonSpec(InfinityButtonVariant.Primary, enabled = true)
        onClick != null && !darkSurface -> resolveInfinityButtonSpec(InfinityButtonVariant.Surface, enabled = true)
        else -> null
    }
    if (buttonSpec != null && onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(CircleShape)
                .drawWithCache {
                    val bgBrush = Brush.verticalGradient(listOf(buttonSpec.topFill, buttonSpec.bottomFill))
                    onDrawBehind { drawRect(brush = bgBrush) }
                }
                .obsidianTopGlint(
                    buttonSpec.topGlint,
                    cornerRadius = 12.dp,
                    strokeWidth = buttonSpec.topGlintWidth,
                )
                .then(
                    if (buttonSpec.borderWidth > 0.dp && buttonSpec.borderColor.alpha > 0f) {
                        Modifier.border(buttonSpec.borderWidth, buttonSpec.borderColor, CircleShape)
                    } else {
                        Modifier
                    },
                )
                .infinityPointerHand()
                .clickable(
                    interactionSource = interactionSource,
                    indication = InfinityIndication,
                    role = Role.Button,
                    onClick = onClick,
                ),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = buttonSpec.content,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(50),
            color = when {
                highlighted -> scheme.primaryContainer.copy(alpha = 0.92f)
                darkSurface -> scheme.scrim.copy(alpha = 0.62f)
                else -> scheme.surfaceContainerHighest.copy(alpha = 0.88f)
            },
            border = BorderStroke(
                0.5.dp,
                if (highlighted) scheme.primary.copy(alpha = 0.55f) else overlayText.copy(alpha = 0.16f),
            ),
            modifier = if (onClick != null) {
                Modifier
                    .clip(RoundedCornerShape(50))
                    .infinityPointerHand()
                    .clickable(role = Role.Button, onClick = onClick)
            } else {
                Modifier
            },
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = if (highlighted) scheme.onPrimaryContainer else overlayText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
internal actual fun PrevisOverlayIconButton(
    icon: ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val overlayText = MaterialTheme.infinityDomainColors.overlayContent
    val activeSpec = if (active) resolveInfinityButtonSpec(InfinityButtonVariant.Primary, enabled = true) else null
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .then(
                if (activeSpec != null) {
                    Modifier
                        .drawWithCache {
                            val bgBrush = Brush.verticalGradient(listOf(activeSpec.topFill, activeSpec.bottomFill))
                            onDrawBehind { drawRect(brush = bgBrush) }
                        }
                        .obsidianTopGlint(
                            activeSpec.topGlint,
                            cornerRadius = 16.dp,
                            strokeWidth = activeSpec.topGlintWidth,
                        )
                        .then(
                            if (activeSpec.borderWidth > 0.dp && activeSpec.borderColor.alpha > 0f) {
                                Modifier.border(activeSpec.borderWidth, activeSpec.borderColor, CircleShape)
                            } else {
                                Modifier
                            },
                        )
                } else {
                    Modifier
                        .background(scheme.scrim.copy(alpha = 0.62f))
                        .border(0.5.dp, overlayText.copy(alpha = 0.16f), CircleShape)
                },
            )
            .infinityPointerHand()
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = InfinityIndication,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = activeSpec?.content ?: overlayText,
            modifier = Modifier.size(17.dp),
        )
    }
}
