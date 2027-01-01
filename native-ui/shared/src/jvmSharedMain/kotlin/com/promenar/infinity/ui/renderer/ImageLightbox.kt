package com.promenar.infinity.ui.renderer

import com.promenar.infinity.ui.common.fullscreenSideInsets
import com.promenar.infinity.ui.common.fullscreenBodyInsets
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.media_viewer_more
import com.promenar.infinity.resources.media_viewer_zoom
import com.promenar.infinity.resources.artifact_kind_image
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.media.FilmstripState
import com.promenar.infinity.ui.media.railWheel
import kotlin.math.abs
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Size as CoilSize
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
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale
import kotlin.math.hypot
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 查看器操作；提供时替代按地址重新下载图片的旧保存与分享。 */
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
 * - 移除触摸无级旋转，改为操作菜单每次顺时针 90° 旋转，并提供一键复位与顶栏状态提示；
 * - 宽屏（>=600dp）保留左右辅助翻页按钮，底部按真实页序展示带刻度的缩略图。
 */
@Composable
fun ImageLightboxGallery(
    pages: List<ImageLightboxPage>,
    startIndex: Int = 0,
    onDismiss: () -> Unit,
    actionsForPage: ((Int) -> ImageLightboxActions?)? = null,
    onPageChanged: ((Int) -> Unit)? = null,
    filmState: FilmstripState? = null,
    filmIndex: (Int) -> Int = { it },
    overlay: (@Composable BoxScope.(Int) -> Unit)? = null,
) {
    val feedback = com.promenar.infinity.ui.common.rememberChildNoticeController()
    androidx.compose.runtime.CompositionLocalProvider(
        com.promenar.infinity.ui.common.LocalInfinityNoticeController provides feedback,
    ) {
        ImageLightboxContent(pages, startIndex, onDismiss, actionsForPage, onPageChanged, filmState, filmIndex) { index ->
            overlay?.invoke(this, index)
            com.promenar.infinity.ui.common.InfinityNoticeHost(feedback, backdrop = null)
        }
    }
}

@Composable
private fun ImageLightboxContent(
    pages: List<ImageLightboxPage>,
    startIndex: Int = 0,
    onDismiss: () -> Unit,
    actionsForPage: ((Int) -> ImageLightboxActions?)? = null,
    onPageChanged: ((Int) -> Unit)? = null,
    filmState: FilmstripState? = null,
    filmIndex: (Int) -> Int = { it },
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

    val reveal = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var closing by remember { mutableStateOf(false) }
    val dismiss by rememberUpdatedState(onDismiss)
    val drag = remember { Animatable(0f) }
    var zoomSignal by remember { mutableIntStateOf(0) }
    val close: () -> Unit = { closing = true }
    LaunchedEffect(closing, reduceMotion) {
        if (closing) {
            if (!reduceMotion) reveal.animateTo(0f, tween(275))
            dismiss()
        } else if (reduceMotion) reveal.snapTo(1f) else reveal.animateTo(1f, tween(355))
    }
    LaunchedEffect(currentIndex, filmState) {
        onPageChanged?.invoke(currentIndex)
        filmState?.reveal(filmIndex(currentIndex))
    }
    val navigate: (Int) -> Unit = { index ->
        if (!closing && index in pages.indices && index != currentIndex) {
            scope.launch {
                if (reduceMotion) pagerState.scrollToPage(index)
                else pagerState.animateScrollToPage(index, animationSpec = tween(249))
            }
        }
    }

    var isZoomed by remember { mutableStateOf(false) }
    var transformSummary by remember { mutableStateOf<String?>(null) }
    var quarterTurns by remember { mutableIntStateOf(0) }
    var showChrome by remember { mutableStateOf(true) }
    var resetSignal by remember { mutableIntStateOf(0) }

    val resetTransform: () -> Unit = {
        isZoomed = false
        transformSummary = null
        quarterTurns = 0
        resetSignal++
    }

    LaunchedEffect(currentIndex) {
        resetTransform()
    }

    val currentActions = actionsForPage?.invoke(currentIndex)
    val resetEnabled = isZoomed || ImageLightboxGestureMath.displayDegrees(quarterTurns) != 0
    val zoom = { zoomSignal++; Unit }
    val keyboard = remember { FocusRequester() }

    val animatedRotation by animateFloatAsState(
        targetValue = quarterTurns * 90f,
        animationSpec = if (reduceMotion) snap() else tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
        label = "lightbox_rotation",
    )

    val scheme = MaterialTheme.colorScheme
    val overlayTint = MaterialTheme.infinityDomainColors.overlayContent
    val pillSurface = scheme.scrim.copy(alpha = 0.6f)
    // 完全不透明稳态才触发全屏遮挡停绘，入退场及跟手下拉透视期间保持底层动画流动。
    val fullyOpaque by remember {
        derivedStateOf { !closing && reveal.value >= 0.999f && drag.value <= 0f }
    }

    InfinityFullscreenDialog(
        onDismissRequest = close,
        systemBarColor = scheme.background,
        contentTransition = true,
        opaqueFullscreen = fullyOpaque,
    ) {
        ReportInfinityNoticeTopOffset(12.dp)
        LaunchedEffect(Unit) { keyboard.requestFocus() }
        var windowOffset by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { windowOffset = it.positionInWindow() }
                .focusRequester(keyboard)
                .onPreviewKeyEvent {
                    if (it.type != KeyEventType.KeyDown) false else when (it.key) {
                        Key.DirectionLeft -> { navigate(currentIndex - 1); true }
                        Key.DirectionRight -> { navigate(currentIndex + 1); true }
                        Key.Equals, Key.Plus, Key.NumPadAdd -> { if (!isZoomed) zoom(); true }
                        Key.Minus, Key.NumPadSubtract -> { resetTransform(); true }
                        else -> false
                    }
                }.focusable(),
        ) {
            val isWide = maxWidth >= 600.dp
            Canvas(Modifier.matchParentSize()) {
                val opacity = (1f - drag.value / size.height.coerceAtLeast(1f)).coerceIn(.35f, 1f)
                drawRect(scheme.background.copy(alpha = (reveal.value * 1.65f).coerceAtMost(1f) * opacity))
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isZoomed && !closing,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val fraction = reveal.value
                    val down = drag.value
                    val retreat = (down / size.height.coerceAtLeast(1f)).coerceIn(0f, .6f)
                    val target = if (fraction < 1f) filmState?.origin(filmIndex(currentIndex)) else null
                    val distance = 1f - fraction
                    val start = if (target == null) .94f else
                        maxOf(target.width / size.width, target.height / size.height).coerceIn(.05f, 1f)
                    scaleX = start * distance + fraction * (1f - retreat * .32f)
                    scaleY = scaleX
                    translationX = if (target != null) (target.center.x - windowOffset.x - size.width / 2) * distance else 0f
                    translationY = down * fraction + if (target != null) (target.center.y - windowOffset.y - size.height / 2) * distance else 0f
                    alpha = if (target == null) fraction else (fraction * 3f).coerceAtMost(1f)
                },
            ) { pageIndex ->
                val pageItem = pages[pageIndex]
                val isActive = pageIndex == currentIndex
                LightboxZoomablePage(
                    page = pageItem,
                    isActive = isActive,
                    quarterTurns = if (isActive) quarterTurns else 0,
                    rotationDegrees = if (isActive) animatedRotation else 0f,
                    resetSignal = resetSignal,
                    zoomSignal = zoomSignal,
                    drag = drag,
                    onDismiss = close,
                    reduceMotion = reduceMotion,
                    onTap = { showChrome = !showChrome },
                    onZoomedChanged = { nextZoomed ->
                        if (isActive && isZoomed != nextZoomed) isZoomed = nextZoomed
                    },
                    onTransformSummaryChanged = { nextSummary ->
                        if (isActive && transformSummary != nextSummary) transformSummary = nextSummary
                    },
                )
            }

            val chrome = showChrome && !closing
            // 第一帧先放置当前页，预览带稍后进入，避免首帧同时装载多张缩略图。
            var stripReady by remember { mutableStateOf(reduceMotion) }
            LaunchedEffect(reduceMotion) {
                if (!reduceMotion) androidx.compose.runtime.withFrameNanos { }
                stripReady = true
            }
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
            AnimatedVisibility(
                visible = chrome,
                enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                modifier = Modifier.align(Alignment.TopCenter).graphicsLayer {
                    alpha = reveal.value
                    translationY = -10.dp.toPx() * (1f - reveal.value)
                },
            ) {
                LightboxTopBar(
                    currentIndex = currentIndex,
                    pageCount = pages.size,
                    title = currentPage.title,
                    subtitle = currentPage.subtitle,
                    transformSummary = transformSummary,
                    onDismiss = close,
                    zoomed = isZoomed,
                    onZoom = zoom,
                    actions = actionItems,
                )
            }

            if (isWide && pages.size > 1) {
                AnimatedVisibility(
                    visible = chrome && currentIndex > 0,
                    enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.align(Alignment.CenterStart).fullscreenSideInsets().padding(start = 16.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(Res.string.media_action_previous),
                        onClick = { navigate(currentIndex - 1) },
                        tint = overlayTint,
                        modifier = Modifier.clip(CircleShape).background(pillSurface),
                    )
                }
                AnimatedVisibility(
                    visible = chrome && currentIndex < pages.lastIndex,
                    enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.align(Alignment.CenterEnd).fullscreenSideInsets().padding(end = 16.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(Res.string.media_action_next),
                        onClick = { navigate(currentIndex + 1) },
                        tint = overlayTint,
                        modifier = Modifier.clip(CircleShape).background(pillSurface),
                    )
                }
            }

            AnimatedVisibility(
                visible = chrome && stripReady && pages.size > 1,
                enter = fadeIn(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                exit = fadeOut(if (reduceMotion) snap() else tween(InfinityMotion.DurationShort)),
                modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer {
                    alpha = reveal.value
                    translationY = 15.dp.toPx() * (1f - reveal.value)
                },
            ) {
                if (pages.size > 1) LightboxBottomBar(pages, currentIndex, reduceMotion, navigate)
            }

            overlay?.invoke(this, currentIndex)
        }
    }
}

@Composable
private fun LightboxZoomablePage(
    page: ImageLightboxPage,
    isActive: Boolean,
    quarterTurns: Int,
    rotationDegrees: Float,
    resetSignal: Int,
    zoomSignal: Int,
    drag: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    onDismiss: () -> Unit,
    reduceMotion: Boolean,
    onTap: () -> Unit,
    onZoomedChanged: (Boolean) -> Unit,
    onTransformSummaryChanged: (String?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(page.model ?: page.imageUrl) { mutableFloatStateOf(ImageLightboxGestureMath.MIN_SCALE) }
    var offset by remember(page.model ?: page.imageUrl) { mutableStateOf(Offset.Zero) }
    val latestQuarterTurns by rememberUpdatedState(quarterTurns)
    val latestOnZoomedChanged by rememberUpdatedState(onZoomedChanged)
    val latestOnSummaryChanged by rememberUpdatedState(onTransformSummaryChanged)
    var reportedZoomed by remember(page.model ?: page.imageUrl) { mutableStateOf(false) }
    var reportedSummary by remember(page.model ?: page.imageUrl) { mutableStateOf<String?>(null) }

    fun publishTransform(currentScale: Float = scale, turns: Int = latestQuarterTurns) {
        if (!isActive) return
        val nextZoomed = ImageLightboxGestureMath.isZoomed(currentScale)
        if (nextZoomed != reportedZoomed) {
            reportedZoomed = nextZoomed
            latestOnZoomedChanged(nextZoomed)
        }
        val nextSummary = ImageLightboxGestureMath.formatTransformSummary(currentScale, turns)
        if (nextSummary != reportedSummary) {
            reportedSummary = nextSummary
            latestOnSummaryChanged(nextSummary)
        }
    }

    var imageRatio by remember(page.imageUrl) { mutableFloatStateOf(0f) }
    var lastZoom by remember { mutableIntStateOf(zoomSignal) }
    LaunchedEffect(isActive, resetSignal) {
        if (!isActive || resetSignal > 0) {
            scale = ImageLightboxGestureMath.MIN_SCALE
            offset = Offset.Zero
            reportedZoomed = false
            reportedSummary = null
        }
    }
    LaunchedEffect(isActive, quarterTurns) {
        if (isActive) publishTransform(scale, quarterTurns)
    }

    fun magnify(tap: Offset) {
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
            publishTransform(scale)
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
                    publishTransform(scale)
                }
            }
        }
    }
    LaunchedEffect(zoomSignal, isActive) {
        if (isActive && zoomSignal > 0 && zoomSignal != lastZoom) {
            magnify(Offset(viewportSize.width / 2f, viewportSize.height / 2f))
        }
        lastZoom = zoomSignal
    }
    val desktop = LocalPlatformCapabilities.current.isDesktop
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(desktop, isActive, viewportSize) {
                if (desktop && isActive) awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val change = event.changes.firstOrNull() ?: continue
                        val dy = change.scrollDelta.y
                        if (dy == 0f || change.isConsumed) continue
                        if (imageRatio in .001f..0.62f && !event.keyboardModifiers.isCtrlPressed) {
                            val target = (size.width / (size.height * imageRatio)).coerceIn(1f, 5f)
                            if (scale <= 1.01f) {
                                scale = target
                                offset = Offset(0f, size.height * (target - 1f) / 2)
                            }
                            offset = ImageLightboxGestureMath.clampOffset(offset - Offset(0f, dy * 54.dp.toPx()), viewportSize, scale)
                        } else {
                            val old = scale
                            scale = ImageLightboxGestureMath.clampScale(old * kotlin.math.exp((-dy * .15f).coerceIn(-1f, 1f)))
                            val relative = change.position - Offset(size.width / 2f, size.height / 2f)
                            offset = ImageLightboxGestureMath.clampOffset(relative + (offset - relative) * (scale / old), viewportSize, scale)
                        }
                        publishTransform(scale)
                        change.consume()
                    }
                }
            }
            .onSizeChanged { viewportSize = it }
            .pointerInput(isActive, viewportSize) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (!isActive) return@detectTapGestures
                        magnify(tap)
                    },
                )
            }
            .pointerInput(isActive, viewportSize) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var passedSlop = false
                    var accumulatedPan = Offset.Zero
                    var pulling = false
                    var pulled = 0f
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
                            publishTransform(scale)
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
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                        else if (!passedSlop && !event.changes.any { it.isConsumed }) {
                            accumulatedPan += panChange
                            if (!pulling && abs(accumulatedPan.x) > viewConfig.touchSlop) passedSlop = true
                            if (!passedSlop && accumulatedPan.y > viewConfig.touchSlop) pulling = true
                            if (pulling) {
                                pulled = accumulatedPan.y.coerceAtLeast(0f)
                                if (!reduceMotion) scope.launch { drag.snapTo(pulled) }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (pulling) {
                        if (!passedSlop && pulled > minOf(viewportSize.height * .17f, 120.dp.toPx())) onDismiss()
                        else scope.launch { drag.animateTo(0f, if (reduceMotion) snap() else tween(184)) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = page.model ?: page.imageUrl,
            contentDescription = page.title,
            onSuccess = { result ->
                val intrinsic = result.painter.intrinsicSize
                if (intrinsic.width > 0 && intrinsic.height > 0) imageRatio = intrinsic.width / intrinsic.height
            },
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
    zoomed: Boolean,
    onZoom: () -> Unit,
    actions: List<LightboxActionItem>,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val surface = Modifier.clip(CircleShape).background(ink.copy(alpha = .065f))
    var menu by remember(currentIndex) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(scheme.background, scheme.background.copy(.94f), scheme.background.copy(.83f), Color.Transparent)))
            .statusBarsPadding().fullscreenSideInsets()
            .padding(start = if (LocalPlatformCapabilities.current.supportsNativeMacWindowChrome) 84.dp else 10.dp,
                end = 10.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        InfinityIconButton(Icons.Rounded.Close, stringResource(Res.string.media_action_close), onDismiss,
            modifier = surface, tint = ink)
        if (pageCount > 1) {
            Text((currentIndex + 1).toString().padStart(2, '0'), color = scheme.primary, fontSize = 22.sp,
                fontFamily = InfinityMonospace, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Box(Modifier.width(1.dp).height(22.dp).background(ink.copy(.22f)))
        }
        Column(Modifier.weight(1f)) {
            Text(title?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.artifact_kind_image),
                color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val details = listOfNotNull(
                transformSummary, if (pageCount > 1) stringResource(Res.string.media_carousel_page, currentIndex + 1, pageCount) else null,
                subtitle?.takeIf { it.isNotBlank() },
            ).joinToString("  ·  ")
            if (details.isNotEmpty()) Text(details, color = ink.copy(.72f), style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        InfinityIconButton(if (zoomed) Icons.Rounded.ZoomOut else Icons.Rounded.ZoomIn,
            stringResource(if (zoomed) Res.string.media_action_reset_zoom else Res.string.media_viewer_zoom),
            onZoom, tint = ink, modifier = surface)
        Box {
            InfinityIconButton(Icons.Rounded.MoreHoriz, stringResource(Res.string.media_viewer_more),
                { menu = true }, tint = ink, modifier = surface)
            InfinityDropdownMenu(expanded = menu, onDismissRequest = { menu = false }, alignToAnchorEnd = true) {
                actions.forEach { item ->
                    InfinityMenuItem(
                        text = { Text(item.shortLabel) },
                        leadingIcon = { Icon(item.icon, item.description, Modifier.size(20.dp)) },
                        modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                        enabled = item.enabled,
                        onClick = { menu = false; item.onClick() },
                    )
                }
            }
        }
    }
}

private val LightboxThumbDecodeSize = CoilSize(256, 256)

@Composable
private fun LightboxBottomBar(
    pages: List<ImageLightboxPage>,
    currentIndex: Int,
    reduceMotion: Boolean,
    navigate: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val platformContext = LocalPlatformContext.current
    val cells = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex)
    val desktop = LocalPlatformCapabilities.current.isDesktop
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, scheme.background.copy(.91f), scheme.background.copy(.96f))))
            .fullscreenBodyInsets().height(84.dp),
        contentAlignment = Alignment.Center,
    ) {
        val centerOffset = with(LocalDensity.current) { -((maxWidth - 109.dp) / 2).roundToPx().coerceAtLeast(0) }
        LaunchedEffect(currentIndex, centerOffset) {
            if (reduceMotion || abs(cells.firstVisibleItemIndex - currentIndex) > 15)
                cells.scrollToItem(currentIndex, centerOffset)
            else cells.animateScrollToItem(currentIndex, centerOffset)
        }
        LazyRow(
            modifier = Modifier.railWheel(desktop, cells), state = cells,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(pages.size) { i ->
                val selected = i == currentIndex
                val page = pages[i]
                val amount by animateFloatAsState(if (selected) 1f else 0f,
                    if (reduceMotion) snap() else tween(210), label = "film_selection")
                val shape = InfinityShapeTokens.XSmall
                val data = page.model ?: page.imageUrl
                val thumbRequest = remember(platformContext, data) {
                    ImageRequest.Builder(platformContext)
                        .data(data)
                        .size(LightboxThumbDecodeSize)
                        .precision(Precision.INEXACT)
                        .build()
                }
                Box(
                    Modifier.width((49 + 28 * amount).dp).height(68.dp)
                        .clickable { navigate(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.matchParentSize()) {
                            for (tick in 0..4) {
                                val middle = tick == 2
                                val x = size.width * (tick + .5f) / 5
                                val length = if (middle) 6.dp.toPx() else 2.5.dp.toPx()
                                val y = size.height - 3.dp.toPx()
                                drawLine(
                                    if (middle && selected) scheme.primary else scheme.onSurface.copy(if (middle) .41f else .18f),
                                    Offset(x, y), Offset(x, y - length), if (middle) 1.4.dp.toPx() else .7.dp.toPx(),
                                )
                            }
                    }
                    // 缩略图固定解码像素与内部尺寸，选中展开仅靠外层裁切与 graphicsLayer 呈现，零重解码。
                    Box(
                        modifier = Modifier.fillMaxWidth().height((43 + 4 * amount).dp)
                            .clip(shape).background(scheme.surfaceVariant)
                            .border(1.5.dp, scheme.primary.copy(alpha = .95f * amount), shape),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = thumbRequest,
                            contentDescription = stringResource(Res.string.media_carousel_page, i + 1, pages.size),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .requiredSize(77.dp, 47.dp)
                                .graphicsLayer {
                                    val s = 1f + 0.03f * amount
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                    }
                }
            }
        }
    }
}
