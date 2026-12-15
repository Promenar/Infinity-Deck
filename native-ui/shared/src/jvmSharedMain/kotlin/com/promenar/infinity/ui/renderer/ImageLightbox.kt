package com.promenar.infinity.ui.renderer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.promenar.infinity.data.wallpaper.WallpaperAssetStore
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_media_saved
import com.promenar.infinity.resources.annotation_cd_edit_image
import com.promenar.infinity.resources.media_action_close
import com.promenar.infinity.resources.media_action_next
import com.promenar.infinity.resources.media_action_open_with
import com.promenar.infinity.resources.media_action_previous
import com.promenar.infinity.resources.media_action_reset_zoom
import com.promenar.infinity.resources.media_action_rotate
import com.promenar.infinity.resources.media_action_save
import com.promenar.infinity.resources.media_action_set_wallpaper
import com.promenar.infinity.resources.media_action_share
import com.promenar.infinity.resources.media_carousel_page
import com.promenar.infinity.resources.media_lightbox_action_annotate
import com.promenar.infinity.resources.media_lightbox_action_open_with
import com.promenar.infinity.resources.media_lightbox_action_reset
import com.promenar.infinity.resources.media_lightbox_action_rotate
import com.promenar.infinity.resources.media_lightbox_action_save
import com.promenar.infinity.resources.media_lightbox_action_share
import com.promenar.infinity.resources.media_lightbox_action_wallpaper
import com.promenar.infinity.resources.media_share_image_chooser
import com.promenar.infinity.resources.media_toast_load_image_failed
import com.promenar.infinity.resources.media_toast_save_failed
import com.promenar.infinity.resources.media_toast_saved_to_photos
import com.promenar.infinity.resources.media_toast_share_failed
import com.promenar.infinity.resources.wallpaper_notice_import_failed
import com.promenar.infinity.resources.wallpaper_notice_set_success
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.ReportInfinityNoticeTopOffset
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale
import kotlin.math.hypot
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 查看器底部操作；提供时替代按地址重新下载图片的旧保存与分享。 */
data class ImageLightboxActions(
    val onSave: () -> Unit,
    val onShare: () -> Unit,
    val onOpenWith: (() -> Unit)? = null,
    /** 进画板标注这张图；为 null 时不显示。 */
    val onAnnotate: (() -> Unit)? = null,
    /** 设为聊天壁纸；未提供时使用全站内置默认实现。 */
    val onSetAsWallpaper: (() -> Unit)? = null,
)

/** 多图大图查看器的一页数据。 */
data class ImageLightboxPage(
    val imageUrl: String,
    val model: Any? = null,
    val title: String? = null,
    val subtitle: String? = null,
)

/** 平台默认保存、分享与设壁纸提示文案集合。 */
internal data class LightboxDefaultFeedback(
    val loadFailed: String,
    val savedToPhotos: String,
    val saveFailed: String,
    val shareChooserTitle: String,
    val shareFailed: String,
)

/** 图片灯箱“设为壁纸”默认动作所需的共享仓储注入点（桌面端由应用宿主提供）。 */
data class LightboxWallpaperTarget(
    val themePreferenceStore: ThemePreferenceStore,
    val wallpaperAssetStore: WallpaperAssetStore,
)

val LocalLightboxWallpaperTarget = staticCompositionLocalOf<LightboxWallpaperTarget?> { null }

/** 跨平台默认图片灯箱动作桥：调用方未传入 [ImageLightboxActions] 时使用。 */
internal interface PlatformImageLightboxDefaultActions {
    val canSetAsWallpaper: Boolean
    suspend fun saveImage(imageUrl: String, feedback: LightboxDefaultFeedback)
    suspend fun shareImage(imageUrl: String, feedback: LightboxDefaultFeedback)
    suspend fun setAsWallpaper(model: Any, dark: Boolean, successMessage: String, failureMessage: String)
}

@Composable
internal expect fun rememberPlatformImageLightboxDefaultActions(): PlatformImageLightboxDefaultActions

/** 大图查看器缩放、边界夹紧拖拽与 90° 旋转纯数学计算辅助（便于独立单测验证）。 */
internal object ImageLightboxGestureMath {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 5f
    const val DOUBLE_TAP_SCALE = 2.5f
    const val ZOOM_EPSILON = 1.02f

    fun clampScale(scale: Float): Float = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    fun isZoomed(scale: Float): Boolean = scale > ZOOM_EPSILON

    fun nextQuarterTurns(quarterTurns: Int): Int = quarterTurns + 1

    fun displayDegrees(quarterTurns: Int): Int = (((quarterTurns % 4) + 4) % 4) * 90

    fun isTransformed(scale: Float, quarterTurns: Int): Boolean =
        isZoomed(scale) || displayDegrees(quarterTurns) != 0

    fun clampOffset(offset: Offset, viewportSize: IntSize, scale: Float): Offset {
        if (scale <= MIN_SCALE || viewportSize.width <= 0 || viewportSize.height <= 0) return Offset.Zero
        val maxX = ((scale - 1f) * viewportSize.width / 2f).coerceAtLeast(0f)
        val maxY = ((scale - 1f) * viewportSize.height / 2f).coerceAtLeast(0f)
        return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
    }

    fun formatTransformSummary(scale: Float, quarterTurns: Int): String? {
        val deg = displayDegrees(quarterTurns).takeIf { it != 0 }?.let { "${it}°" }
        val zoom = scale.takeIf { isZoomed(it) }?.let { String.format(Locale.ROOT, "%.1f×", it) }
        val parts = listOfNotNull(deg, zoom)
        return if (parts.isEmpty()) null else parts.joinToString(" · ") // wrap-check: allow 顶部固定单行变换摘要标签
    }
}

private data class LightboxActionItem(
    val icon: ImageVector,
    val shortLabel: String,
    val description: String,
    val enabled: Boolean = true,
    val testTag: String? = null,
    val onClick: () -> Unit,
)

/**
 * 单张图片放大查看。[model] 为交给 Coil 的数据，缺省时使用 [imageUrl]。
 */
@Composable
fun ImageLightbox(
    imageUrl: String,
    onDismiss: () -> Unit,
    model: Any? = null,
    actions: ImageLightboxActions? = null,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
) {
    val page = remember(imageUrl, model) { ImageLightboxPage(imageUrl = imageUrl, model = model) }
    ImageLightboxGallery(
        pages = listOf(page),
        startIndex = 0,
        onDismiss = onDismiss,
        actionsForPage = actions?.let { fixed -> { fixed } },
        overlay = overlay?.let { content -> { _ -> content() } },
    )
}

/**
 * 全站统一多图大图查看器：
 * - 未放大态左右滑动切换上下张，双指捏合或双击平滑缩放（1×–5×），放大态锁定翻页并做边界夹紧拖拽；
 * - 移除触摸无级旋转，改为底部按钮每次顺时针 90° 旋转，并提供一键复位与顶栏状态提示；
 * - 宽屏（>=600dp）保留左右辅助翻页按钮，360dp 大字号下工具栏自适应纯图标单行展示。
 */
@Composable
fun ImageLightboxGallery(
    pages: List<ImageLightboxPage>,
    startIndex: Int = 0,
    onDismiss: () -> Unit,
    actionsForPage: ((Int) -> ImageLightboxActions?)? = null,
    onPageChanged: ((Int) -> Unit)? = null,
    overlay: (@Composable BoxScope.(Int) -> Unit)? = null,
) {
    if (pages.isEmpty()) return
    val scope = rememberCoroutineScope()
    val reduceMotion = !rememberAnimationsEnabled()
    val defaultActions = rememberPlatformImageLightboxDefaultActions()
    val defaultFeedback = LightboxDefaultFeedback(
        loadFailed = stringResource(Res.string.media_toast_load_image_failed),
        savedToPhotos = stringResource(
            if (LocalPlatformCapabilities.current.isDesktop) Res.string.desktop_media_saved
            else Res.string.media_toast_saved_to_photos,
        ),
        saveFailed = stringResource(Res.string.media_toast_save_failed),
        shareChooserTitle = stringResource(Res.string.media_share_image_chooser),
        shareFailed = stringResource(Res.string.media_toast_share_failed),
    )

    val safeStart = startIndex.coerceIn(0, pages.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeStart, pageCount = { pages.size })
    val currentIndex = pagerState.currentPage.coerceIn(0, pages.lastIndex)
    val currentPage = pages[currentIndex]

    LaunchedEffect(currentIndex) {
        onPageChanged?.invoke(currentIndex)
    }

    var currentScale by remember { mutableFloatStateOf(ImageLightboxGestureMath.MIN_SCALE) }
    var currentOffset by remember { mutableStateOf(Offset.Zero) }
    var quarterTurns by remember { mutableIntStateOf(0) }
    var showChrome by remember { mutableStateOf(true) }
    var resetSignal by remember { mutableIntStateOf(0) }

    val resetTransform: () -> Unit = {
        currentScale = ImageLightboxGestureMath.MIN_SCALE
        currentOffset = Offset.Zero
        quarterTurns = 0
        resetSignal++
    }

    LaunchedEffect(currentIndex) {
        resetTransform()
    }

    val currentActions = actionsForPage?.invoke(currentIndex)
    val isZoomed = ImageLightboxGestureMath.isZoomed(currentScale)
    val transformSummary = ImageLightboxGestureMath.formatTransformSummary(currentScale, quarterTurns)
    val resetEnabled = ImageLightboxGestureMath.isTransformed(currentScale, quarterTurns)
    val compactLabels = with(LocalDensity.current) { fontScale >= 1.25f }

    val animatedRotation by animateFloatAsState(
        targetValue = quarterTurns * 90f,
        animationSpec = if (reduceMotion) snap() else tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
        label = "lightbox_rotation",
    )

    val scheme = MaterialTheme.colorScheme
    val overlayTint = MaterialTheme.infinityDomainColors.overlayContent
    val pillSurface = scheme.scrim.copy(alpha = 0.6f)

    InfinityFullscreenDialog(
        onDismissRequest = onDismiss,
        systemBarColor = scheme.scrim,
    ) {
        ReportInfinityNoticeTopOffset(12.dp)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.scrim.copy(alpha = 0.96f)),
        ) {
            val isWide = maxWidth >= 600.dp

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isZoomed,
                modifier = Modifier.fillMaxSize(),
            ) { pageIndex ->
                val pageItem = pages[pageIndex]
                val isActive = pageIndex == currentIndex
                LightboxZoomablePage(
                    page = pageItem,
                    isActive = isActive,
                    rotationDegrees = if (isActive) animatedRotation else 0f,
                    resetSignal = resetSignal,
                    reduceMotion = reduceMotion,
                    onTap = { showChrome = !showChrome },
                    onTransformChanged = { nextScale, nextOffset ->
                        if (isActive) {
                            currentScale = nextScale
                            currentOffset = nextOffset
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                LightboxTopBar(
                    currentIndex = currentIndex,
                    pageCount = pages.size,
                    title = currentPage.title,
                    subtitle = currentPage.subtitle,
                    transformSummary = transformSummary,
                    onDismiss = onDismiss,
                )
            }

            if (isWide && pages.size > 1) {
                AnimatedVisibility(
                    visible = showChrome && currentIndex > 0,
                    enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(Res.string.media_action_previous),
                        onClick = { scope.launch { pagerState.animateScrollToPage((currentIndex - 1).coerceAtLeast(0)) } },
                        tint = overlayTint,
                        modifier = Modifier.clip(CircleShape).background(pillSurface),
                    )
                }
                AnimatedVisibility(
                    visible = showChrome && currentIndex < pages.lastIndex,
                    enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(Res.string.media_action_next),
                        onClick = { scope.launch { pagerState.animateScrollToPage((currentIndex + 1).coerceAtMost(pages.lastIndex)) } },
                        tint = overlayTint,
                        modifier = Modifier.clip(CircleShape).background(pillSurface),
                    )
                }
            }

            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                val actionItems = buildList {
                    add(
                        LightboxActionItem(
                            icon = Icons.Rounded.RestartAlt,
                            shortLabel = stringResource(Res.string.media_lightbox_action_reset),
                            description = stringResource(Res.string.media_action_reset_zoom),
                            enabled = resetEnabled,
                            onClick = resetTransform,
                        ),
                    )
                    add(
                        LightboxActionItem(
                            icon = Icons.Rounded.RotateRight,
                            shortLabel = stringResource(Res.string.media_lightbox_action_rotate),
                            description = stringResource(Res.string.media_action_rotate),
                            onClick = { quarterTurns = ImageLightboxGestureMath.nextQuarterTurns(quarterTurns) },
                        ),
                    )
                    add(
                        LightboxActionItem(
                            icon = Icons.Rounded.SaveAlt,
                            shortLabel = stringResource(Res.string.media_lightbox_action_save),
                            description = stringResource(Res.string.media_action_save),
                            onClick = {
                                if (currentActions != null) currentActions.onSave()
                                else scope.launch { defaultActions.saveImage(currentPage.imageUrl, defaultFeedback) }
                            },
                        ),
                    )
                    add(
                        LightboxActionItem(
                            icon = Icons.Rounded.Share,
                            shortLabel = stringResource(Res.string.media_lightbox_action_share),
                            description = stringResource(Res.string.media_action_share),
                            onClick = {
                                if (currentActions != null) currentActions.onShare()
                                else scope.launch { defaultActions.shareImage(currentPage.imageUrl, defaultFeedback) }
                            },
                        ),
                    )
                    currentActions?.onAnnotate?.let { annotate ->
                        add(
                            LightboxActionItem(
                                icon = Icons.Rounded.Draw,
                                shortLabel = stringResource(Res.string.media_lightbox_action_annotate),
                                description = stringResource(Res.string.annotation_cd_edit_image),
                                testTag = UiTags.IMAGE_LIGHTBOX_ANNOTATE,
                                onClick = annotate,
                            ),
                        )
                    }
                    currentActions?.onOpenWith?.let { openWith ->
                        add(
                            LightboxActionItem(
                                icon = Icons.Rounded.OpenInNew,
                                shortLabel = stringResource(Res.string.media_lightbox_action_open_with),
                                description = stringResource(Res.string.media_action_open_with),
                                onClick = openWith,
                            ),
                        )
                    }
                    if (currentActions?.onSetAsWallpaper != null || defaultActions.canSetAsWallpaper) {
                        val wallpaperOkMsg = stringResource(Res.string.wallpaper_notice_set_success)
                        val wallpaperFailMsg = stringResource(Res.string.wallpaper_notice_import_failed)
                        val darkForWallpaper = scheme.background.luminance() < 0.5f
                        add(
                            LightboxActionItem(
                                icon = Icons.Rounded.Wallpaper,
                                shortLabel = stringResource(Res.string.media_lightbox_action_wallpaper),
                                description = stringResource(Res.string.media_action_set_wallpaper),
                                testTag = "IMAGE_LIGHTBOX_SET_WALLPAPER",
                                onClick = {
                                    val customHandler = currentActions?.onSetAsWallpaper
                                    if (customHandler != null) {
                                        customHandler()
                                    } else {
                                        scope.launch {
                                            defaultActions.setAsWallpaper(
                                                model = currentPage.model ?: currentPage.imageUrl,
                                                dark = darkForWallpaper,
                                                successMessage = wallpaperOkMsg,
                                                failureMessage = wallpaperFailMsg,
                                            )
                                        }
                                    }
                                },
                            ),
                        )
                    }
                }
                LightboxBottomBar(
                    currentIndex = currentIndex,
                    pageCount = pages.size,
                    actions = actionItems,
                    compactLabels = compactLabels || actionItems.size >= 6,
                )
            }

            overlay?.invoke(this, currentIndex)
        }
    }
}

@Composable
private fun LightboxZoomablePage(
    page: ImageLightboxPage,
    isActive: Boolean,
    rotationDegrees: Float,
    resetSignal: Int,
    reduceMotion: Boolean,
    onTap: () -> Unit,
    onTransformChanged: (Float, Offset) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(page.model ?: page.imageUrl) { mutableFloatStateOf(ImageLightboxGestureMath.MIN_SCALE) }
    var offset by remember(page.model ?: page.imageUrl) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(isActive, resetSignal) {
        if (!isActive || resetSignal > 0) {
            scale = ImageLightboxGestureMath.MIN_SCALE
            offset = Offset.Zero
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
            .pointerInput(isActive, viewportSize) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (!isActive) return@detectTapGestures
                        val targetScale = if (ImageLightboxGestureMath.isZoomed(scale)) {
                            ImageLightboxGestureMath.MIN_SCALE
                        } else {
                            ImageLightboxGestureMath.DOUBLE_TAP_SCALE
                        }
                        val targetOffset = if (targetScale <= ImageLightboxGestureMath.MIN_SCALE || viewportSize.width <= 0 || viewportSize.height <= 0) {
                            Offset.Zero
                        } else {
                            val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
                            val desired = (center - tap) * (targetScale - 1f)
                            ImageLightboxGestureMath.clampOffset(desired, viewportSize, targetScale)
                        }
                        if (reduceMotion) {
                            scale = targetScale
                            offset = targetOffset
                            onTransformChanged(scale, offset)
                        } else {
                            val startScale = scale
                            val startOffset = offset
                            scope.launch {
                                val progress = Animatable(0f)
                                progress.animateTo(1f, tween(InfinityMotion.effectiveDurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) {
                                    val t = value
                                    scale = startScale + (targetScale - startScale) * t
                                    offset = Offset(
                                        startOffset.x + (targetOffset.x - startOffset.x) * t,
                                        startOffset.y + (targetOffset.y - startOffset.y) * t,
                                    )
                                    onTransformChanged(scale, offset)
                                }
                            }
                        }
                    },
                )
            }
            .pointerInput(isActive, viewportSize) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var passedSlop = false
                    var accumulatedPan = Offset.Zero
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) break
                        if (!isActive) continue
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        if (pressedCount >= 2) {
                            // 双指捏合只响应缩放与跟随平移，绝不响应旋转。
                            scale = ImageLightboxGestureMath.clampScale(scale * zoomChange)
                            offset = ImageLightboxGestureMath.clampOffset(offset + panChange, viewportSize, scale)
                            onTransformChanged(scale, offset)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            passedSlop = true
                        } else if (ImageLightboxGestureMath.isZoomed(scale)) {
                            if (!passedSlop) {
                                accumulatedPan += panChange
                                if (hypot(accumulatedPan.x.toDouble(), accumulatedPan.y.toDouble()) >= viewConfig.touchSlop) {
                                    passedSlop = true
                                }
                            }
                            if (passedSlop && panChange != Offset.Zero) {
                                offset = ImageLightboxGestureMath.clampOffset(offset + panChange, viewportSize, scale)
                                onTransformChanged(scale, offset)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                        // 未放大且单指触摸：不消费事件，完全交还外层 HorizontalPager 翻页。
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = page.model ?: page.imageUrl,
            contentDescription = page.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                    rotationZ = rotationDegrees
                },
        )
    }
}

@Composable
private fun LightboxTopBar(
    currentIndex: Int,
    pageCount: Int,
    title: String?,
    subtitle: String?,
    transformSummary: String?,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val overlayTint = MaterialTheme.infinityDomainColors.overlayContent
    val pillSurface = scheme.scrim.copy(alpha = 0.6f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(scheme.scrim.copy(alpha = 0.85f), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (pageCount > 1) {
                Surface(shape = CircleShape, color = pillSurface) {
                    Text(
                        text = stringResource(Res.string.media_carousel_page, currentIndex + 1, pageCount),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = overlayTint,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                title?.takeIf(String::isNotBlank)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = overlayTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                subtitle?.takeIf(String::isNotBlank)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = overlayTint.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            transformSummary?.let { summary ->
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer.copy(alpha = 0.92f),
                ) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            InfinityIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(Res.string.media_action_close),
                onClick = onDismiss,
                tint = overlayTint,
                modifier = Modifier.clip(CircleShape).background(pillSurface),
            )
        }
    }
}

@Composable
private fun LightboxBottomBar(
    currentIndex: Int,
    pageCount: Int,
    actions: List<LightboxActionItem>,
    compactLabels: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val overlayTint = MaterialTheme.infinityDomainColors.overlayContent
    val toolbarSurface = scheme.scrim.copy(alpha = 0.82f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, scheme.scrim.copy(alpha = 0.86f))))
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (pageCount > 1) {
            // 深色半透明胶囊底托确保白底角色设定图等高亮度画面下分页指示点依然清晰可辨。
            Surface(
                shape = CircleShape,
                color = scheme.scrim.copy(alpha = 0.62f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val dotCount = pageCount.coerceAtMost(9)
                    val mappedActive = if (pageCount <= 9) currentIndex else (currentIndex * (dotCount - 1) / (pageCount - 1).coerceAtLeast(1))
                    for (i in 0 until dotCount) {
                        val active = i == mappedActive
                        Box(
                            Modifier
                                .height(6.dp)
                                .width(if (active) 16.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) overlayTint else overlayTint.copy(alpha = 0.45f)),
                        )
                    }
                }
            }
        }

        Surface(
            shape = InfinityShapeTokens.XLarge,
            color = toolbarSurface,
            border = BorderStroke(0.5.dp, overlayTint.copy(alpha = 0.16f)),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (compactLabels) 6.dp else 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEach { item ->
                    val tint = if (item.enabled) overlayTint else overlayTint.copy(alpha = 0.38f)
                    Surface(
                        shape = InfinityShapeTokens.Large,
                        color = Color.Transparent,
                        onClick = item.onClick,
                        enabled = item.enabled,
                        modifier = Modifier.weight(1f).let { mod -> item.testTag?.let { mod.testTag(it) } ?: mod },
                    ) {
                        Column(
                            Modifier.padding(horizontal = 2.dp, vertical = if (compactLabels) 8.dp else 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.description,
                                tint = tint,
                                modifier = Modifier.size(20.dp),
                            )
                            if (!compactLabels) {
                                Text(
                                    text = item.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
