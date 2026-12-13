package com.promenar.infinity.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.platformBlurEffect
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_progress_running
import com.promenar.infinity.resources.motion_preview_backdrop
import com.promenar.infinity.resources.motion_preview_placeholder
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import org.jetbrains.compose.resources.stringResource

/** 桌面端浮岛样式预览：纯跨端 Compose 实现，实时反映流光风格、毛玻璃/环境光材质与运行坞状态。 */
@Composable
internal actual fun MotionComposerPreview(
    style: ComposerGlowStyle,
    generating: Boolean,
    showRunDockScope: Boolean,
) {
    val styles = LocalInfinityMotionStyles.current.copy(
        composer = style,
        runDockScope = showRunDockScope && LocalInfinityMotionStyles.current.runDockScope,
    )
    val palette = rememberMotionPalette()
    val scheme = MaterialTheme.colorScheme
    val frosted = styles.surface == ComposerSurfaceStyle.FROSTED
    val phase = LocalGenerationMotion.current.displayed
    val accent = if (phase != null) palette.phaseAccent(phase) else palette.b

    val containerColor = if (frosted) {
        scheme.surfaceContainerHigh.copy(alpha = 0.72f)
    } else {
        scheme.surfaceContainerHigh
    }
    val borderBrush = when (style) {
        ComposerGlowStyle.MATERIAL_ONLY -> Brush.linearGradient(listOf(scheme.outlineVariant, scheme.outlineVariant))
        ComposerGlowStyle.BOTTOM_STRIP -> Brush.verticalGradient(listOf(scheme.outlineVariant.copy(alpha = 0.5f), accent))
        ComposerGlowStyle.BREATHE -> Brush.linearGradient(listOf(palette.a.copy(alpha = 0.75f), palette.mid.copy(alpha = 0.75f)))
        ComposerGlowStyle.AURORA,
        ComposerGlowStyle.MESH,
        ComposerGlowStyle.SWEEP_GRID,
        -> Brush.horizontalGradient(listOf(palette.a, palette.mid, accent))
    }

    Box(Modifier.fillMaxWidth().clipToBounds()) {
        Text(
            text = stringResource(Res.string.motion_preview_backdrop),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            modifier = Modifier
                .matchParentSize()
                .then(if (frosted) Modifier.platformBlurEffect(6.dp) else Modifier)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        )
        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 18.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = containerColor,
                border = BorderStroke(if (generating && style != ComposerGlowStyle.MATERIAL_ONLY) 1.5.dp else 1.dp, borderBrush),
            ) {
                Column {
                    if (styles.runDockScope) {
                        Row(
                            Modifier.fillMaxWidth().height(44.dp).padding(start = 16.dp, end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(Res.string.chat_progress_running),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            GenerationDots(style = styles.indicator)
                        }
                        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    }
                    Box(Modifier.fillMaxWidth().height(88.dp)) {
                        if (generating && style != ComposerGlowStyle.MATERIAL_ONLY) {
                            Canvas(Modifier.matchParentSize()) {
                                when (style) {
                                    ComposerGlowStyle.BOTTOM_STRIP -> {
                                        drawRect(
                                            brush = Brush.horizontalGradient(listOf(palette.a, palette.mid, accent)),
                                            topLeft = Offset(0f, size.height - 3.dp.toPx()),
                                            size = size.copy(height = 3.dp.toPx()),
                                        )
                                    }
                                    ComposerGlowStyle.SWEEP_GRID -> {
                                        val step = 14.dp.toPx()
                                        var x = step
                                        while (x < size.width) {
                                            drawLine(palette.a.copy(alpha = 0.10f), Offset(x, 0f), Offset(x, size.height), 1f)
                                            x += step
                                        }
                                        drawRect(
                                            brush = Brush.horizontalGradient(listOf(Color.Transparent, palette.a.copy(alpha = 0.16f), accent.copy(alpha = 0.14f), Color.Transparent)),
                                        )
                                    }
                                    else -> {
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(palette.a.copy(alpha = 0.18f), accent.copy(alpha = 0.08f), Color.Transparent),
                                                center = Offset(size.width * 0.25f, size.height * 0.85f),
                                                radius = size.width * 0.75f,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = stringResource(Res.string.motion_preview_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, top = 14.dp),
                        )
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 10.dp, bottom = 10.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(scheme.onSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(scheme.surface))
                        }
                    }
                }
            }
        }
    }
}
