package com.promenar.infinity.ui.production

import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.FullscreenHeader
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.production.PrevisScene
import com.promenar.infinity.data.production.totalDurationSeconds
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.theme.InfinityDarkColorScheme
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapes
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import java.io.File
import java.util.Locale
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_next_clip
import com.promenar.infinity.resources.p3_previs_axis
import com.promenar.infinity.resources.p3_previs_camera_view
import com.promenar.infinity.resources.p3_previs_cancel
import com.promenar.infinity.resources.p3_previs_capture_beauty
import com.promenar.infinity.resources.p3_previs_capture_depth
import com.promenar.infinity.resources.p3_previs_clay_short
import com.promenar.infinity.resources.p3_previs_depth_short
import com.promenar.infinity.resources.p3_previs_exit_fullscreen
import com.promenar.infinity.resources.p3_previs_grid
import com.promenar.infinity.resources.p3_previs_orbit_hint
import com.promenar.infinity.resources.p3_previs_orbit_view
import com.promenar.infinity.resources.p3_previs_play_short
import com.promenar.infinity.resources.p3_previs_prev_shot
import com.promenar.infinity.resources.p3_previs_shot_label_prefix
import com.promenar.infinity.resources.p3_previs_stop_short
import com.promenar.infinity.resources.p3_previs_suggest
import com.promenar.infinity.resources.p3_previs_suggest_confirm
import com.promenar.infinity.resources.p3_previs_suggest_hint
import com.promenar.infinity.resources.p3_previs_suggest_title
import org.jetbrains.compose.resources.stringResource

internal enum class PrevisViewMode(val wireValue: String) {
    CAMERA("camera"),
    ORBIT("orbit"),
}

internal enum class PrevisShaderMode(val wireValue: String) {
    CLAY("clay"),
    DEPTH("depth"),
}

/** 3D 预演视口控制器：Android 由离线 Three.js WebView + MediaCodec 编码器实现；桌面端不启用本地视频剪辑时为降级空实现。 */
internal expect class PrevisViewportController() {
    suspend fun captureStillPng(
        shotIndex: Int,
        localTime: Double,
        shaderMode: PrevisShaderMode,
        width: Int,
        height: Int,
    ): ByteArray

    suspend fun exportEpisodeMp4(
        scene: PrevisScene,
        width: Int,
        height: Int,
        fps: Int = 24,
        outputFile: File,
        onProgress: (Float) -> Unit,
    )
}

@Composable
internal expect fun PrevisStageViewport(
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
    modifier: Modifier = Modifier,
)

@Composable
internal expect fun UnifiedCutMonitorCard(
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
    modifier: Modifier = Modifier,
    previsScene: PrevisScene? = null,
    previsController: PrevisViewportController? = null,
    viewMode: PrevisViewMode = PrevisViewMode.CAMERA,
    shaderMode: PrevisShaderMode = PrevisShaderMode.CLAY,
    showThirdsGrid: Boolean = true,
    cameraTelemetry: String? = null,
    onToggleViewMode: (() -> Unit)? = null,
    onToggleShaderMode: (() -> Unit)? = null,
    onToggleGrid: (() -> Unit)? = null,
    onOpenFullscreen: (() -> Unit)? = null,
    onPrevisTick: (Int, Double, Double, Boolean) -> Unit = { _, _, _, _ -> },
    onPrevisComplete: () -> Unit = {},
    onPrevisError: (String) -> Unit = {},
    fallbackContent: @Composable () -> Unit = {},
)

@Composable
internal expect fun PrevisOverlayPill(
    text: String,
    highlighted: Boolean = false,
    darkSurface: Boolean = true,
    onClick: (() -> Unit)? = null,
)

@Composable
internal expect fun PrevisOverlayIconButton(
    icon: ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
)

internal fun formatTimecodeRatio(currentSeconds: Double, totalSeconds: Double): String {
    val cur = currentSeconds.coerceAtLeast(0.0)
    val tot = totalSeconds.coerceAtLeast(0.0)
    return String.format(Locale.US, "%04.1fs / %04.1fs", cur, tot)
}

/**
 * 全屏 3D 白模预演与自由视角/180° 轴线检查弹窗。
 * 视口模态固定采用深色暗房主题以突出 3D 素模与线性深度灰阶对比，建议输入弹窗保持宿主主题。
 * 不支持本地视频剪辑与 WebView 3D 预演的平台由能力门控自动收口。
 */
@Composable
internal fun ProductionPrevisFullscreenDialog(
    scene: PrevisScene,
    controller: PrevisViewportController,
    shotIndex: Int,
    localTimeSeconds: Double,
    seekGeneration: Int,
    playing: Boolean,
    currentTimeSeconds: Double,
    viewMode: PrevisViewMode,
    shaderMode: PrevisShaderMode,
    showThirdsGrid: Boolean,
    showAxisGuide: Boolean,
    busyCapture: Boolean,
    onDismiss: () -> Unit,
    onSelectShot: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleShaderMode: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleAxis: () -> Unit,
    onCaptureStill: (PrevisShaderMode) -> Unit,
    onSubmitSuggestion: (shotCode: String, note: String) -> Unit,
    onTick: (Int, Double, Double, Boolean) -> Unit,
    onComplete: () -> Unit,
    onEngineError: (String) -> Unit,
    viewportSlot: (@Composable (Modifier) -> Unit)? = null,
) {
    if (!LocalPlatformCapabilities.current.supportsVideoEditingFfmpeg && viewportSlot == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val shots = scene.shots
    val clampedIndex = shotIndex.coerceIn(0, (shots.size - 1).coerceAtLeast(0))
    val currentShot = shots.getOrNull(clampedIndex)
    var suggestDialogShot by remember { mutableStateOf<String?>(null) }
    var suggestText by remember { mutableStateOf("") }

    InfinityFullscreenDialog(
        onDismissRequest = onDismiss,
        systemBarColor = InfinityDarkColorScheme.background,
    ) {
        MaterialTheme(
            colorScheme = InfinityDarkColorScheme,
            typography = InfinityTypography,
            shapes = InfinityShapes,
        ) {
            val scheme = MaterialTheme.colorScheme
            Surface(
                color = scheme.background,
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background)
                    .safeDrawingPadding(),
            ) {
                Column(Modifier.fillMaxSize()) {
                    // 顶栏
                    FullscreenHeader(
                        onClose = onDismiss,
                        closeLabel = stringResource(Res.string.p3_previs_exit_fullscreen),
                    ) {
                        Column(Modifier.weight(1f)) {
                            val prefix = stringResource(
                                Res.string.p3_previs_shot_label_prefix,
                                clampedIndex + 1,
                                shots.size.coerceAtLeast(1),
                            )
                            val titleSegments = listOfNotNull(
                                prefix,
                                currentShot?.code,
                                currentShot?.label,
                            )
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                InfinityMetaLine(
                                    segments = titleSegments,
                                    style = InfinityTypography.titleSmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                            val lensLabel = currentShot?.camera?.focalLengthMm?.let { "${it.toInt()}mm" }
                                ?: currentShot?.camera?.fov?.let { "${it.toInt()}° FOV" }
                            val meta = listOfNotNull(
                                lensLabel,
                                currentShot?.duration?.let { secondsLabel(it) },
                                if (viewMode == PrevisViewMode.ORBIT && showAxisGuide) {
                                    stringResource(Res.string.p3_previs_axis)
                                } else null,
                            )
                            if (meta.isNotEmpty()) {
                                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                    InfinityMetaLine(
                                        segments = meta,
                                        style = InfinityTypography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        PrevisDisplayMenu(
                            viewMode = viewMode,
                            shaderMode = shaderMode,
                            showAxisGuide = showAxisGuide,
                            onToggleViewMode = onToggleViewMode,
                            onToggleShaderMode = onToggleShaderMode,
                            onToggleAxis = onToggleAxis,
                        )
                        PrevisOverlayIconButton(
                            icon = Icons.Rounded.GridView,
                            active = showThirdsGrid,
                            contentDescription = stringResource(Res.string.p3_previs_grid),
                            onClick = onToggleGrid,
                        )
                    }

                    // 中央 3D 视口
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clip(InfinityShapeTokens.Field)
                            .border(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f), InfinityShapeTokens.Field),
                    ) {
                        if (viewportSlot != null) {
                            viewportSlot(Modifier.fillMaxSize())
                        } else {
                            PrevisStageViewport(
                                scene = scene,
                                controller = controller,
                                shotIndex = clampedIndex,
                                localTime = localTimeSeconds,
                                seekGeneration = seekGeneration,
                                playing = playing,
                                viewMode = viewMode,
                                shaderMode = shaderMode,
                                showThirdsGrid = showThirdsGrid,
                                showAxisGuide = showAxisGuide,
                                onTick = onTick,
                                onComplete = onComplete,
                                onEngineError = onEngineError,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (viewMode == PrevisViewMode.ORBIT) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp),
                            ) {
                                PrevisOverlayPill(text = stringResource(Res.string.p3_previs_orbit_hint))
                            }
                        }
                    }

                    // 底部常驻分镜切换条 + 播控 + 快捷抓取/提意见
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val shotsScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalFadingEdges(shotsScroll)
                                .horizontalScroll(shotsScroll),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            shots.forEachIndexed { idx, shot ->
                                val selected = idx == clampedIndex
                                InfinityFilterChip(
                                    selected = selected,
                                    onClick = { onSelectShot(idx) },
                                    label = {
                                        Text(
                                            text = "${idx + 1} ${shot.label ?: shot.code} ${secondsLabel(shot.duration)}",
                                            style = InfinityTypography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    showSelectedCheck = false,
                                    modifier = Modifier.widthIn(min = 96.dp),
                                )
                            }
                        }

                        val canPrev = clampedIndex > 0
                        val canNext = clampedIndex + 1 < shots.size
                        val totalDur = scene.totalDurationSeconds()
                        val playLabel = if (playing) {
                            "${stringResource(Res.string.p3_previs_stop_short)} · ${formatTimecodeRatio(currentTimeSeconds, totalDur)}" // wrap-check: allow 全屏停止胶囊固定单行时间码
                        } else {
                            stringResource(Res.string.p3_previs_play_short)
                        }

                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val singleRow = maxWidth >= 560.dp
                            if (singleRow) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    InfinityIconButton(
                                        icon = Icons.Rounded.SkipPrevious,
                                        contentDescription = stringResource(Res.string.p3_previs_prev_shot),
                                        onClick = { if (canPrev) onSelectShot(clampedIndex - 1) },
                                        enabled = canPrev,
                                    )
                                    InfinityPillButton(
                                        text = playLabel,
                                        onClick = onTogglePlay,
                                        tone = InfinityPillTone.PRIMARY,
                                        icon = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        compact = true,
                                    )
                                    InfinityIconButton(
                                        icon = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(Res.string.p2_next_clip),
                                        onClick = { if (canNext) onSelectShot(clampedIndex + 1) },
                                        enabled = canNext,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    InfinityPillButton(
                                        text = stringResource(Res.string.p3_previs_capture_beauty),
                                        onClick = { onCaptureStill(PrevisShaderMode.CLAY) },
                                        enabled = !busyCapture,
                                        icon = Icons.Rounded.PhotoCamera,
                                        compact = true,
                                    )
                                    InfinityPillButton(
                                        text = stringResource(Res.string.p3_previs_capture_depth),
                                        onClick = { onCaptureStill(PrevisShaderMode.DEPTH) },
                                        enabled = !busyCapture,
                                        icon = Icons.Rounded.Layers,
                                        compact = true,
                                    )
                                    InfinityPillButton(
                                        text = stringResource(Res.string.p3_previs_suggest),
                                        onClick = { currentShot?.let { suggestDialogShot = it.code } },
                                        enabled = currentShot != null,
                                        icon = Icons.Rounded.RateReview,
                                        compact = true,
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        InfinityIconButton(
                                            icon = Icons.Rounded.SkipPrevious,
                                            contentDescription = stringResource(Res.string.p3_previs_prev_shot),
                                            onClick = { if (canPrev) onSelectShot(clampedIndex - 1) },
                                            enabled = canPrev,
                                        )
                                        InfinityPillButton(
                                            text = stringResource(if (playing) Res.string.p3_previs_stop_short else Res.string.p3_previs_play_short),
                                            onClick = onTogglePlay,
                                            tone = InfinityPillTone.PRIMARY,
                                            icon = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            compact = true,
                                        )
                                        InfinityIconButton(
                                            icon = Icons.Rounded.SkipNext,
                                            contentDescription = stringResource(Res.string.p2_next_clip),
                                            onClick = { if (canNext) onSelectShot(clampedIndex + 1) },
                                            enabled = canNext,
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = formatTimecodeRatio(currentTimeSeconds, totalDur),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = InfinityMonospace,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        InfinityPillButton(
                                            text = stringResource(Res.string.p3_previs_capture_beauty),
                                            onClick = { onCaptureStill(PrevisShaderMode.CLAY) },
                                            enabled = !busyCapture,
                                            icon = Icons.Rounded.PhotoCamera,
                                            compact = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InfinityPillButton(
                                            text = stringResource(Res.string.p3_previs_capture_depth),
                                            onClick = { onCaptureStill(PrevisShaderMode.DEPTH) },
                                            enabled = !busyCapture,
                                            icon = Icons.Rounded.Layers,
                                            compact = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InfinityPillButton(
                                            text = stringResource(Res.string.p3_previs_suggest),
                                            onClick = { currentShot?.let { suggestDialogShot = it.code } },
                                            enabled = currentShot != null,
                                            icon = Icons.Rounded.RateReview,
                                            compact = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    suggestDialogShot?.let { targetShotCode ->
        InfinityBottomSheet(
            show = true,
            onDismiss = { suggestDialogShot = null },
            title = stringResource(Res.string.p3_previs_suggest_title),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Small),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = targetShotCode,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                InfinityTextField(
                    value = suggestText,
                    onValueChange = { suggestText = it.take(500) },
                    label = { Text(stringResource(Res.string.p3_previs_suggest)) },
                    placeholder = { Text(stringResource(Res.string.p3_previs_suggest_hint)) },
                    textStyle = LocalTextStyle.current.forInput(),
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    InfinityPillButton(
                        text = stringResource(Res.string.p3_previs_cancel),
                        onClick = { suggestDialogShot = null },
                        modifier = Modifier.weight(1f),
                    )
                    InfinityPillButton(
                        text = stringResource(Res.string.p3_previs_suggest_confirm),
                        onClick = {
                            val note = suggestText.trim()
                            if (note.isNotEmpty()) {
                                onSubmitSuggestion(targetShotCode, note)
                                suggestText = ""
                                suggestDialogShot = null
                            }
                        },
                        enabled = suggestText.trim().isNotEmpty(),
                        tone = InfinityPillTone.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** 将显示选项收在机位按钮里，窄屏仍能读到镜头编号并直接开关构图网格。 */
@Composable
private fun PrevisDisplayMenu(
    viewMode: PrevisViewMode,
    shaderMode: PrevisShaderMode,
    showAxisGuide: Boolean,
    onToggleViewMode: () -> Unit,
    onToggleShaderMode: () -> Unit,
    onToggleAxis: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val orbit = viewMode == PrevisViewMode.ORBIT
    val depth = shaderMode == PrevisShaderMode.DEPTH
    Box {
        PrevisOverlayPill(
            text = stringResource(if (orbit) Res.string.p3_previs_orbit_view else Res.string.p3_previs_camera_view),
            highlighted = orbit,
            onClick = { expanded = true },
        )
        InfinityDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            alignToAnchorEnd = true,
        ) {
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.p3_previs_camera_view)) },
                selected = !orbit,
                onClick = { expanded = false; if (orbit) onToggleViewMode() },
            )
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.p3_previs_orbit_view)) },
                selected = orbit,
                onClick = { expanded = false; if (!orbit) onToggleViewMode() },
            )
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.p3_previs_clay_short)) },
                selected = !depth,
                onClick = { expanded = false; if (depth) onToggleShaderMode() },
            )
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.p3_previs_depth_short)) },
                selected = depth,
                onClick = { expanded = false; if (!depth) onToggleShaderMode() },
            )
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.p3_previs_axis)) },
                selected = showAxisGuide,
                enabled = orbit,
                onClick = { expanded = false; onToggleAxis() },
            )
        }
    }
}
