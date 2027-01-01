package com.promenar.infinity.ui.media

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Size as CoilSize
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_action_next
import com.promenar.infinity.resources.media_action_previous
import com.promenar.infinity.resources.media_action_view
import com.promenar.infinity.resources.media_carousel_page
import com.promenar.infinity.resources.media_cd_audio
import com.promenar.infinity.resources.media_cd_file
import com.promenar.infinity.resources.media_cd_image
import com.promenar.infinity.resources.media_cd_video
import com.promenar.infinity.resources.media_long_image
import com.promenar.infinity.resources.media_loading
import com.promenar.infinity.resources.media_unavailable_title
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.MarkdownMediaReference
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 混合画带按原始位置映射，重复路径也有独立的收回落点。 */
internal fun mediaGroupImageIndices(items: List<MarkdownMediaReference>): List<Int> =
    items.indices.filter { mediaKindForFileName(mediaDisplayName(items[it].path)) == MediaKind.IMAGE }

/** 组内按扩展名判为图片的路径，全屏查看器在这些图片之间切换。 */
internal fun mediaGroupImagePaths(items: List<MarkdownMediaReference>): List<String> =
    mediaGroupImageIndices(items).map { items[it].path }

internal fun mediaGroupImageItems(
    items: List<MarkdownMediaReference>,
    indices: List<Int> = mediaGroupImageIndices(items),
): List<WorkspaceImageItem> = indices.map { index ->
    val item = items[index]
    WorkspaceImageItem(item.path, item.label ?: mediaDisplayName(item.path))
}

/** 第 [itemIndex] 项在 [mediaGroupImagePaths] 中的下标；该项不是图片时返回 -1。 */
internal fun mediaGroupImageViewerStart(items: List<MarkdownMediaReference>, itemIndex: Int): Int {
    return mediaGroupImageIndices(items).indexOf(itemIndex)
}

private val GalleryCellShape = InfinityShapeTokens.Small
private val CarouselFrameShape = InfinityShapeTokens.Medium
private val GroupMaxWidth = 560.dp
private val FilmstripThumbDecodeSize = CoilSize(768, 512)
private val CarouselThumbDecodeSize = CoilSize(1280, 960)

/** 明确声明的画廊和工具结果共用同一条等高画带，比例在可见项解析后补齐。 */
@Composable
internal fun WorkspaceMediaGallery(
    items: List<MarkdownMediaReference>,
    modifier: Modifier = Modifier,
    hints: List<MediaRef>? = null,
    allPictures: List<WorkspaceImageItem>? = null,
    allPositions: List<Int>? = null,
    startOffset: Int = 0,
) {
    if (items.isEmpty()) return
    val session = LocalWorkspaceMedia.current?.sessionId
    var viewerStart by remember(session, items) { mutableStateOf<Int?>(null) }
    val indices = remember(items, hints) {
        if (hints == null) mediaGroupImageIndices(items)
        else hints.indices.filter { hints[it].kind == MediaKind.IMAGE }
    }
    val base = modifier.widthIn(max = GroupMaxWidth).fillMaxWidth()
    if (items.size == 1) {
        WorkspaceMediaReference(path = items[0].path, alt = items[0].label, modifier = base, hint = hints?.firstOrNull())
        return
    }
    val film = rememberFilmstripState(items.size)
    val ratios = remember(session, items) { mutableStateMapOf<Int, Float>() }
    Filmstrip(
        count = items.size,
        modifier = base,
        state = film,
        aspectRatio = { index ->
            val hint = hints?.getOrNull(index)
            ratios[index] ?: mediaAspectRatio(hint?.width, hint?.height, 1.5f)
        },
    ) { index, cell ->
        MediaGroupCell(
            reference = items[index],
            contentScale = ContentScale.Crop,
            onOpenImage = {
                viewerStart = (allPositions?.indexOf(index + startOffset) ?: indices.indexOf(index)).takeIf { it >= 0 }
            },
            modifier = cell,
            shape = GalleryCellShape,
            background = MaterialTheme.colorScheme.surfaceContainerHigh,
            onRatio = { ratio -> if (ratios[index] != ratio) ratios[index] = ratio },
            tool = hints != null,
            decodeSize = FilmstripThumbDecodeSize,
        )
    }
    viewerStart?.let { start ->
        WorkspaceImageGroupViewer(
            items = allPictures ?: remember(items, indices) { mediaGroupImageItems(items, indices) },
            startIndex = start,
            onDismiss = { viewerStart = null },
            filmState = film,
            filmIndex = { (allPositions?.getOrNull(it)?.minus(startOffset) ?: indices.getOrNull(it) ?: -1) },
        )
    }
}

/**
 * ```carousel 内嵌查看器：固定 4:3 画框，左右滑动或点两侧按钮切换，右下角页码，画框下方单行说明。
 * 点击图片打开组内全屏查看器并定位到当前项。
 */
@Composable
internal fun WorkspaceMediaCarousel(items: List<MarkdownMediaReference>, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    // 流式生成中项数增长：页数读取最新列表，已翻到的页不回跳。
    val currentItems by rememberUpdatedState(items)
    val pagerState = rememberPagerState(pageCount = { currentItems.size })
    val scope = rememberCoroutineScope()
    var viewerStart by remember { mutableStateOf<Int?>(null) }
    val page = pagerState.currentPage.coerceIn(0, items.lastIndex)
    Column(
        modifier = modifier.widthIn(max = GroupMaxWidth).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(CarouselFrameShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.matchParentSize()) { index ->
                val reference = currentItems.getOrNull(index) ?: return@HorizontalPager
                MediaGroupCell(
                    reference = reference,
                    contentScale = ContentScale.Fit,
                    onOpenImage = {
                        mediaGroupImageViewerStart(currentItems, index).takeIf { it >= 0 }?.let { viewerStart = it }
                    },
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    background = Color.Transparent,
                    decodeSize = CarouselThumbDecodeSize,
                )
            }
            MediaPagerControls(
                index = page,
                count = items.size,
                onPrevious = { scope.launch { pagerState.animateScrollToPage(page - 1) } },
                onNext = { scope.launch { pagerState.animateScrollToPage(page + 1) } },
                counterAlignment = Alignment.BottomEnd,
            )
        }
        Text(
            text = items[page].label ?: mediaDisplayName(items[page].path),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
    val activeViewerStart = viewerStart
    if (activeViewerStart != null) {
        WorkspaceImageGroupViewer(items = mediaGroupImageItems(items), startIndex = activeViewerStart, onDismiss = { viewerStart = null })
    }
}

/**
 * 画框两侧的上一项/下一项圆形半透明按钮（首末项隐藏对应按钮）与页码角标；
 * 内嵌查看器与全屏查看器共用。
 */
@Composable
internal fun BoxScope.MediaPagerControls(
    index: Int,
    count: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    counterAlignment: Alignment,
    modifier: Modifier = Modifier,
) {
    if (count < 2) return
    val scrimFill = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)
    val overlayTint = MaterialTheme.infinityDomainColors.overlayContent
    if (index > 0) {
        InfinityIconButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(Res.string.media_action_previous),
            onClick = onPrevious,
            size = InfinityIconButtonSize.Compact,
            tint = overlayTint,
            modifier = modifier.align(Alignment.CenterStart).padding(8.dp).clip(CircleShape).background(scrimFill),
        )
    }
    if (index < count - 1) {
        InfinityIconButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(Res.string.media_action_next),
            onClick = onNext,
            size = InfinityIconButtonSize.Compact,
            tint = overlayTint,
            modifier = modifier.align(Alignment.CenterEnd).padding(8.dp).clip(CircleShape).background(scrimFill),
        )
    }
    Text(
        text = stringResource(Res.string.media_carousel_page, index + 1, count),
        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.infinityDomainColors.overlayContent,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .align(counterAlignment)
            .padding(8.dp)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/**
 * 画带格或轮播页：解析一次后按类别绘制。图片按 [contentScale] 显示，视频显示首帧并叠加播放图标，
 * 音频与其它文件显示类别图标；点击图片交给 [onOpenImage]，其它类别打开各自的查看器。
 */
@Composable
private fun MediaGroupCell(
    reference: MarkdownMediaReference,
    contentScale: ContentScale,
    onOpenImage: () -> Unit,
    modifier: Modifier,
    shape: Shape,
    background: Color,
    onRatio: ((Float) -> Unit)? = null,
    tool: Boolean = false,
    decodeSize: CoilSize = FilmstripThumbDecodeSize,
) {
    val environment = LocalWorkspaceMedia.current
    val resolved = if (environment != null) rememberWorkspaceMediaResolution(environment, reference.path) else null
    val loading = environment != null && resolved == null
    val available = resolved?.available
    val model = if (environment != null && available != null) {
        WorkspaceMediaModel(environment.sessionId, reference.path, resolved?.identity)
    } else {
        null
    }
    var showViewer by remember(reference.path) { mutableStateOf(false) }
    val name = reference.label ?: mediaDisplayName(reference.path)
    val description = when (available?.ref?.kind) {
        MediaKind.IMAGE -> stringResource(Res.string.media_cd_image, name)
        MediaKind.VIDEO -> stringResource(Res.string.media_cd_video, name)
        MediaKind.AUDIO -> stringResource(Res.string.media_cd_audio, name)
        MediaKind.FILE -> stringResource(Res.string.media_cd_file, name)
        null -> stringResource(if (loading) Res.string.media_loading else Res.string.media_unavailable_title)
    }
    val ref = available?.ref
    var lastReportedRatio by remember(reference.path) { mutableFloatStateOf(Float.NaN) }
    if (onRatio != null && ref?.width != null && ref.height != null && ref.width > 0 && ref.height > 0) {
        val ratio = mediaAspectRatio(ref.width, ref.height, 1.5f)
        SideEffect {
            if (lastReportedRatio != ratio) {
                lastReportedRatio = ratio
                onRatio(ratio)
            }
        }
    }
    val viewLabel = stringResource(Res.string.media_action_view)
    val clickModifier = if (available != null && model != null) {
        Modifier.clickable(role = Role.Image, onClickLabel = viewLabel) {
            if (available.ref.kind == MediaKind.IMAGE) onOpenImage() else showViewer = true
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(.65.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .105f), shape)
            .then(clickModifier)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            InfinityCircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else if (available != null && model != null) {
            AvailableCellContent(
                ref = available.ref,
                model = model,
                contentScale = contentScale,
                decodeSize = decodeSize,
            )
            if (tool && available.ref.kind == MediaKind.VIDEO) {
                WorkspaceFilmActions(available, Modifier.align(Alignment.TopEnd).padding(5.dp), overlay = true)
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (showViewer && available != null && model != null) {
        WorkspaceMediaViewerFor(available = available, model = model, onDismiss = { showViewer = false })
    }
}

@Composable
private fun BoxScope.AvailableCellContent(
    ref: MediaRef,
    model: WorkspaceMediaModel,
    contentScale: ContentScale,
    decodeSize: CoilSize,
) {
    if (ref.kind != MediaKind.IMAGE && ref.kind != MediaKind.VIDEO) {
        Icon(
            imageVector = mediaKindIcon(ref.kind, ref.mimeType),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
        )
        return
    }
    val video = ref.kind == MediaKind.VIDEO
    val longImage = !video && ref.isTallImage()
    var failed by remember(model) { mutableStateOf(false) }
    val platformContext = LocalPlatformContext.current
    val imageRequest = remember(platformContext, model, decodeSize) {
        ImageRequest.Builder(platformContext)
            .data(model)
            .size(decodeSize)
            .precision(Precision.INEXACT)
            .build()
    }
    if (video) Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.scrim))
    AsyncImage(
        model = imageRequest,
        contentDescription = null,
        modifier = Modifier.matchParentSize(),
        contentScale = contentScale,
        alignment = if (longImage && contentScale == ContentScale.Crop) Alignment.TopCenter else Alignment.Center,
        onState = { state -> failed = state is AsyncImagePainter.State.Error },
    )
    if (failed) {
        Icon(
            imageVector = if (video) mediaKindIcon(MediaKind.VIDEO) else Icons.Rounded.BrokenImage,
            contentDescription = null,
            tint = if (video) MaterialTheme.infinityDomainColors.overlayContent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(32.dp),
        )
    }
    if (contentScale == ContentScale.Crop && !failed) {
        val badge = when {
            longImage -> stringResource(Res.string.media_long_image)
            video -> formatMediaDuration(ref.durationMs)
            else -> null
        }
        if (badge != null) FilmCaption(badge, Modifier.align(Alignment.BottomEnd).padding(5.dp))
    }
    if (video) {
        // 视频格只显示首帧与播放图标，点击走现有的全屏播放。
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.infinityDomainColors.overlayContent,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
