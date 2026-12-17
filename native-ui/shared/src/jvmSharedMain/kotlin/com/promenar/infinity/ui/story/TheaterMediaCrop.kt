package com.promenar.infinity.ui.story

import com.promenar.infinity.resources.avatar_editor_saving
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.FullscreenHeader
import com.promenar.infinity.platform.LocalPlatformCapabilities
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.avatar_editor_close
import com.promenar.infinity.resources.avatar_editor_done
import com.promenar.infinity.resources.avatar_editor_mirror
import com.promenar.infinity.resources.avatar_editor_replace
import com.promenar.infinity.resources.avatar_editor_reset
import com.promenar.infinity.resources.avatar_editor_rotate
import com.promenar.infinity.resources.theater_media_crop_animated_hint
import com.promenar.infinity.resources.theater_media_crop_animated_keep
import com.promenar.infinity.resources.theater_media_crop_animated_mp4
import com.promenar.infinity.resources.theater_media_crop_badge_alpha
import com.promenar.infinity.resources.theater_media_crop_done_export
import com.promenar.infinity.resources.theater_media_crop_ratio_free
import com.promenar.infinity.resources.theater_media_crop_ratio_original
import com.promenar.infinity.resources.theater_media_crop_ratio_portrait
import com.promenar.infinity.resources.theater_media_crop_title_animated
import com.promenar.infinity.resources.theater_media_crop_title_portrait
import com.promenar.infinity.ui.avatar.AvatarAffine
import com.promenar.infinity.ui.avatar.AvatarCropGeometry
import com.promenar.infinity.ui.avatar.AvatarCropState
import com.promenar.infinity.ui.avatar.drawAvatarTransformedBitmap
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal class TheaterPortraitCropLauncher internal constructor(
    private val launchPicker: () -> Unit,
    private val launchWithSource: ((String) -> Unit)? = null,
) {
    fun launch() = launchPicker()

    /** 桌面端拖入图片时直接进入裁切对话框，无需再次弹出系统文件选择器。 */
    fun launchWithPathOrUri(pathOrUri: String): Boolean {
        val handler = launchWithSource ?: return false
        handler(pathOrUri)
        return true
    }
}

/** 剧场统一立绘选材与裁切启动器：Android 启动原生裁切 Activity（含视频时长裁剪），Desktop 打开跨端静态/动图裁切对话框。 */
@Composable
internal expect fun rememberTheaterPortraitCropLauncher(
    onImported: (StoryPortraitAsset) -> Unit,
    onError: (String) -> Unit,
): TheaterPortraitCropLauncher

internal enum class PortraitRatioPreset { PORTRAIT_2_3, ORIGINAL, FREE }

internal enum class AnimatedImportMode { KEEP_ANIMATED, CONVERT_MP4 }

internal fun computePortraitCropRect(canvasWidth: Float, canvasHeight: Float, aspectRatio: Float): Rect {
    val maxW = canvasWidth * 0.86f
    val maxH = canvasHeight * 0.88f
    val boxH = min(maxH, maxW / aspectRatio)
    val boxW = boxH * aspectRatio
    return Rect(
        left = (canvasWidth - boxW) / 2f,
        top = (canvasHeight - boxH) / 2f,
        right = (canvasWidth + boxW) / 2f,
        bottom = (canvasHeight + boxH) / 2f,
    )
}

internal fun formatPortraitTrimTime(ms: Long): String {
    val totalTenths = (ms.coerceAtLeast(0L) / 100L)
    val tenths = totalTenths % 10
    val totalSecs = totalTenths / 10
    val secs = totalSecs % 60
    val mins = totalSecs / 60
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

/**
 * 跨平台静图 / 动图立绘裁切视口：
 * 统一经 [drawAvatarTransformedBitmap] 渲染（Android 原生画布 / Desktop Skia 画布），支持透明棋盘格、双指/双击缩放与三分构图线。
 */
@Composable
internal fun PortraitImageCropViewport(
    bitmap: ImageBitmap,
    geometry: AvatarCropGeometry,
    state: AvatarCropState,
    showTransparencyChecker: Boolean,
    enabled: Boolean,
    onChange: ((AvatarCropGeometry, AvatarCropState) -> AvatarCropState) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    val gridAlpha by animateFloatAsState(if (dragging) 1f else 0.35f, label = "portraitCropGrid")
    val currentOnChange by rememberUpdatedState(onChange)
    val currentAspect by rememberUpdatedState(geometry.cropAspectRatio)
    val scheme = MaterialTheme.colorScheme
    val overlay = MaterialTheme.infinityDomainColors.overlayContent
    val scrim = scheme.scrim.copy(alpha = 0.56f)
    val checkerLight = scheme.surfaceContainerHigh
    val checkerDark = scheme.surfaceContainerLow

    val gestures = if (enabled) {
        Modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    try {
                        var pastSlop = false
                        var pendingZoom = 1f
                        var pendingPan = Offset.Zero
                        do {
                            val event = awaitPointerEvent()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (!pastSlop) {
                                pendingZoom *= zoomChange
                                pendingPan += panChange
                                val zoomMotion = abs(1f - pendingZoom) * event.calculateCentroidSize(useCurrent = false)
                                pastSlop = zoomMotion > viewConfiguration.touchSlop || pendingPan.getDistance() > viewConfiguration.touchSlop
                            }
                            if (pastSlop) {
                                val cropRect = computePortraitCropRect(size.width.toFloat(), size.height.toFloat(), currentAspect)
                                val cropH = cropRect.height
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (cropH > 0f && centroid != Offset.Unspecified) {
                                    val focusX = (centroid.x - size.width / 2f) / cropH
                                    val focusY = (centroid.y - size.height / 2f) / cropH
                                    currentOnChange { g, current ->
                                        g.pan(
                                            g.zoomBy(current, zoomChange, focusX, focusY),
                                            panChange.x / cropH,
                                            panChange.y / cropH,
                                        )
                                    }
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        dragging = false
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        val cropRect = computePortraitCropRect(size.width.toFloat(), size.height.toFloat(), currentAspect)
                        val cropH = cropRect.height
                        if (cropH > 0f) {
                            currentOnChange { g, current ->
                                g.toggleZoom(
                                    current,
                                    (tap.x - size.width / 2f) / cropH,
                                    (tap.y - size.height / 2f) / cropH,
                                )
                            }
                        }
                    },
                )
            }
    } else Modifier

    Box(
        modifier = modifier
            .clip(InfinityShapeTokens.Medium)
            .background(scheme.surfaceContainerHighest)
            .then(gestures),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (showTransparencyChecker) {
                val cell = 12.dp.toPx()
                var y = 0f
                var row = 0
                while (y < size.height) {
                    var x = 0f
                    var col = row % 2
                    while (x < size.width) {
                        drawRect(if (col % 2 == 0) checkerLight else checkerDark, Offset(x, y), Size(cell, cell))
                        x += cell
                        col++
                    }
                    y += cell
                    row++
                }
            }
            val cropRect = computePortraitCropRect(size.width, size.height, geometry.cropAspectRatio)
            val previewToRaw = AvatarAffine.scaleTranslate(
                scaleX = geometry.rawWidth.toFloat() / bitmap.width.coerceAtLeast(1),
                scaleY = geometry.rawHeight.toFloat() / bitmap.height.coerceAtLeast(1),
                translateX = 0f,
                translateY = 0f,
            )
            val affine = previewToRaw.then(geometry.transform(state, cropRect.height, center.x, center.y))
            drawAvatarTransformedBitmap(bitmap, affine)

            val scrimPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addRect(cropRect)
            }
            drawPath(scrimPath, scrim)
            drawRect(overlay.copy(alpha = 0.92f), cropRect.topLeft, cropRect.size, style = Stroke(1.5.dp.toPx()))
            if (gridAlpha > 0f) {
                val stroke = 0.75.dp.toPx()
                val color = overlay.copy(alpha = 0.45f * gridAlpha)
                for (fraction in listOf(1f / 3f, 2f / 3f)) {
                    val x = cropRect.left + cropRect.width * fraction
                    val y = cropRect.top + cropRect.height * fraction
                    drawLine(color, Offset(x, cropRect.top), Offset(x, cropRect.bottom), stroke)
                    drawLine(color, Offset(cropRect.left, y), Offset(cropRect.right, y), stroke)
                }
            }
        }
    }
}

@Composable
internal fun PortraitRatioAndZoomControls(
    ratioPreset: PortraitRatioPreset,
    freeRatio: Float,
    cropState: AvatarCropState,
    geometry: AvatarCropGeometry?,
    enabled: Boolean,
    onSelectPreset: (PortraitRatioPreset) -> Unit,
    onFreeRatioChange: (Float) -> Unit,
    onChangeState: ((AvatarCropGeometry, AvatarCropState) -> AvatarCropState) -> Unit,
    onReplace: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        InfinityFilterChip(
            selected = ratioPreset == PortraitRatioPreset.PORTRAIT_2_3,
            onClick = { onSelectPreset(PortraitRatioPreset.PORTRAIT_2_3) },
            label = { Text(stringResource(Res.string.theater_media_crop_ratio_portrait), maxLines = 1, softWrap = false) },
        )
        InfinityFilterChip(
            selected = ratioPreset == PortraitRatioPreset.ORIGINAL,
            onClick = { onSelectPreset(PortraitRatioPreset.ORIGINAL) },
            label = { Text(stringResource(Res.string.theater_media_crop_ratio_original), maxLines = 1, softWrap = false) },
        )
        InfinityFilterChip(
            selected = ratioPreset == PortraitRatioPreset.FREE,
            onClick = { onSelectPreset(PortraitRatioPreset.FREE) },
            label = { Text(stringResource(Res.string.theater_media_crop_ratio_free), maxLines = 1, softWrap = false) },
        )
    }

    if (ratioPreset == PortraitRatioPreset.FREE) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("1:2", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            InfinitySlider(
                value = ((freeRatio - 0.45f) / (1.8f - 0.45f)).coerceIn(0f, 1f),
                onValueChange = { pos -> onFreeRatioChange(0.45f + pos * (1.8f - 0.45f)) },
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            Text("9:5", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.ZoomOut, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        InfinitySlider(
            value = AvatarCropGeometry.zoomToSlider(cropState.zoom),
            onValueChange = { pos ->
                onChangeState { g, s -> g.withZoom(s, AvatarCropGeometry.sliderToZoom(pos)) }
            },
            enabled = enabled && geometry != null,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfinityButton(
            text = stringResource(Res.string.avatar_editor_rotate),
            onClick = { onChangeState { g, s -> g.rotateClockwise(s) } },
            enabled = enabled && geometry != null,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.Rotate90DegreesCw,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = stringResource(Res.string.avatar_editor_mirror),
            onClick = { onChangeState { g, s -> g.mirrorHorizontally(s) } },
            enabled = enabled && geometry != null,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.Flip,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = stringResource(Res.string.avatar_editor_reset),
            onClick = { onChangeState { g, _ -> g.initialState() } },
            enabled = enabled && geometry != null,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.RestartAlt,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = stringResource(Res.string.avatar_editor_replace),
            onClick = onReplace,
            enabled = enabled,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.AddPhotoAlternate,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 跨平台静图/动图裁切主体界面：桌面端直接承载于全屏对话框（隐藏视频时长裁剪条与 MP4 转换项）。 */
@Composable
internal fun TheaterImageMediaCropContent(
    isAnimated: Boolean,
    allowConvertToMp4: Boolean,
    animatedMode: AnimatedImportMode,
    onAnimatedModeChange: (AnimatedImportMode) -> Unit,
    previewBitmap: ImageBitmap?,
    hasAlpha: Boolean,
    loading: Boolean,
    exporting: Boolean,
    errorMessage: String?,
    ratioPreset: PortraitRatioPreset,
    freeRatio: Float,
    cropState: AvatarCropState,
    activeGeometry: AvatarCropGeometry?,
    onSelectPreset: (PortraitRatioPreset) -> Unit,
    onFreeRatioChange: (Float) -> Unit,
    onChangeState: ((AvatarCropGeometry, AvatarCropState) -> AvatarCropState) -> Unit,
    onReplace: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val titleRes: StringResource = if (isAnimated) {
        Res.string.theater_media_crop_title_animated
    } else {
        Res.string.theater_media_crop_title_portrait
    }
    val doneLabelRes: StringResource = if (isAnimated && allowConvertToMp4 && animatedMode == AnimatedImportMode.CONVERT_MP4) {
        Res.string.theater_media_crop_done_export
    } else {
        Res.string.avatar_editor_done
    }

    Surface(modifier = Modifier.fillMaxSize(), color = scheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 12.dp),
        ) {
            val desktop = LocalPlatformCapabilities.current.isDesktop
            FullscreenHeader(
                onClose = onCancel,
                closeLabel = stringResource(Res.string.avatar_editor_close),
                closeEnabled = !exporting,
                desktopHeight = 60.dp,
                desktopGap = 12.dp,
            ) {
                InfinityHeaderTitle(
                    text = stringResource(titleRes),
                    style = if (desktop) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                val showAlphaBadge = hasAlpha && (!isAnimated || animatedMode == AnimatedImportMode.KEEP_ANIMATED)
                if (showAlphaBadge) {
                    TheaterTagBadge(
                        text = stringResource(Res.string.theater_media_crop_badge_alpha),
                        accent = domain.success,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                val canConfirm = previewBitmap != null && activeGeometry != null && !loading && !exporting
                if (!desktop) {
                    InfinityPillButton(
                        text = stringResource(if (exporting) Res.string.avatar_editor_saving else doneLabelRes),
                        onClick = onConfirm,
                        enabled = canConfirm,
                        compact = true,
                        tone = InfinityPillTone.PRIMARY,
                    )
                } else InfinityButton(
                    onClick = onConfirm,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    enabled = canConfirm,
                ) {
                    if (exporting) {
                        InfinityCircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(stringResource(doneLabelRes), maxLines = 1, softWrap = false)
                }
            }

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = InfinityShapeTokens.Medium,
                    color = scheme.errorContainer,
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    InfinityCircularProgressIndicator()
                } else if (previewBitmap != null && activeGeometry != null) {
                    PortraitImageCropViewport(
                        bitmap = previewBitmap,
                        geometry = activeGeometry,
                        state = cropState,
                        showTransparencyChecker = hasAlpha,
                        enabled = !exporting,
                        onChange = onChangeState,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (isAnimated && previewBitmap != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (allowConvertToMp4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityFilterChip(
                                    selected = animatedMode == AnimatedImportMode.KEEP_ANIMATED,
                                    onClick = { onAnimatedModeChange(AnimatedImportMode.KEEP_ANIMATED) },
                                    label = { Text(stringResource(Res.string.theater_media_crop_animated_keep), maxLines = 1, softWrap = false) },
                                )
                                InfinityFilterChip(
                                    selected = animatedMode == AnimatedImportMode.CONVERT_MP4,
                                    onClick = { onAnimatedModeChange(AnimatedImportMode.CONVERT_MP4) },
                                    label = { Text(stringResource(Res.string.theater_media_crop_animated_mp4), maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                        Text(
                            text = stringResource(Res.string.theater_media_crop_animated_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (previewBitmap != null) {
                PortraitRatioAndZoomControls(
                    ratioPreset = ratioPreset,
                    freeRatio = freeRatio,
                    cropState = cropState,
                    geometry = activeGeometry,
                    enabled = !exporting,
                    onSelectPreset = onSelectPreset,
                    onFreeRatioChange = onFreeRatioChange,
                    onChangeState = onChangeState,
                    onReplace = onReplace,
                )
            }
        }
    }
}
