package com.promenar.infinity.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_progress_running
import com.promenar.infinity.resources.motion_preview_backdrop
import com.promenar.infinity.resources.motion_preview_placeholder
import com.promenar.infinity.ui.chat.ComposerDockStrip
import com.promenar.infinity.ui.chat.ComposerIslandCorner
import com.promenar.infinity.ui.chat.ComposerIslandLights
import com.promenar.infinity.ui.chat.ComposerIslandSurface
import com.promenar.infinity.ui.chat.ComposerToolbarInset
import com.promenar.infinity.ui.chat.LocalComposerBackdrop
import com.promenar.infinity.ui.chat.LocalComposerGlow
import com.promenar.infinity.ui.chat.composerBackdropSource
import com.promenar.infinity.ui.chat.composerIslandGlow
import com.promenar.infinity.ui.chat.composerIslandMaterial
import com.promenar.infinity.ui.chat.components.RunDockScope
import com.promenar.infinity.ui.chat.components.RunDockScopeMode
import com.promenar.infinity.ui.chat.rememberComposerBackdrop
import com.promenar.infinity.ui.chat.rememberComposerGlowState
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.MOTION_PREVIEW_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import org.jetbrains.compose.resources.stringResource

/** 判定桌面端浮岛流光预览是否应申请动画帧；仅在前台可见、视口内、未暂停且允许动效时运行，杜绝后台与滚出视口空转。 */
internal fun shouldRunMotionComposerPreview(
    generating: Boolean,
    animationsEnabled: Boolean,
    reduceMotion: Boolean,
    workspaceVisible: Boolean,
    motionPaused: Boolean,
    viewportVisible: Boolean = true,
): Boolean = generating && animationsEnabled && !reduceMotion && workspaceVisible && !motionPaused && viewportVisible

/**
 * 桌面端浮岛样式预览：100% 直调同源生产版输入浮岛、实时毛玻璃采样（仅裁切于浮岛内）、网孔背光/灯语层与运行坞点阵屏，
 * 与 Android 端视觉完全一致；同时通过 [shouldRunMotionComposerPreview] 在离屏、滚出视口或减少动态时即时停帧。
 */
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
    var viewportVisible by remember { mutableStateOf(true) }
    val shouldAnimate = shouldRunMotionComposerPreview(
        generating = generating,
        animationsEnabled = rememberAnimationsEnabled(),
        reduceMotion = LocalDesktopReduceMotion.current,
        workspaceVisible = LocalWorkspaceVisible.current,
        motionPaused = LocalMotionPaused.current,
        viewportVisible = viewportVisible,
    )
    val pausedByGate = LocalMotionPaused.current || !shouldAnimate
    CompositionLocalProvider(
        LocalInfinityMotionStyles provides styles,
        LocalMotionPaused provides pausedByGate,
    ) {
        val glow = rememberComposerGlowState(
            generating = generating,
            error = false,
            minFrameIntervalNanos = MOTION_PREVIEW_FRAME_INTERVAL_NANOS,
        )
        val material = composerIslandMaterial()
        val backdrop = rememberComposerBackdrop(styles.surface)
        backdrop?.background = MaterialTheme.colorScheme.surfaceContainerLow
        Box(
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .onGloballyPositioned { viewportVisible = !it.boundsInWindow().isEmpty },
        ) {
            Text(
                stringResource(Res.string.motion_preview_backdrop),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .matchParentSize()
                    .composerBackdropSource(backdrop)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            )
            CompositionLocalProvider(LocalComposerBackdrop provides backdrop, LocalComposerGlow provides glow) {
                Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 18.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().composerIslandGlow(glow, material.topHighlight),
                        shape = RoundedCornerShape(ComposerIslandCorner),
                        color = material.container,
                        border = material.border,
                    ) {
                        Box(Modifier.onGloballyPositioned { glow.islandOriginInRoot = it.positionInRoot() }) {
                            ComposerIslandSurface(glow, Modifier.matchParentSize())
                            Column {
                                if (styles.runDockScope) {
                                    Row(
                                        Modifier.fillMaxWidth().height(44.dp).padding(start = 16.dp, end = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            stringResource(Res.string.chat_progress_running),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        RunDockScope(RunDockScopeMode.LIVE, Modifier.width(120.dp))
                                    }
                                    ComposerDockStrip(glow)
                                }
                                Box(Modifier.fillMaxWidth().height(88.dp)) {
                                    ComposerIslandLights(glow, style, Modifier.matchParentSize())
                                    Text(
                                        stringResource(Res.string.motion_preview_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, top = 14.dp),
                                    )
                                    Box(
                                        Modifier.align(Alignment.BottomEnd)
                                            .padding(end = ComposerToolbarInset, bottom = ComposerToolbarInset)
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurface),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.surface))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
