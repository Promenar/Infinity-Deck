package com.promenar.infinity.ui.media

import androidx.compose.ui.graphics.Brush
import com.promenar.infinity.resources.media_unavailable_title
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaUnavailableReason
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_card_reveal
import com.promenar.infinity.resources.doc_viewer_save_as
import com.promenar.infinity.resources.fm_copy_path
import com.promenar.infinity.resources.media_action_locate
import com.promenar.infinity.resources.media_action_open_with
import com.promenar.infinity.resources.media_action_pause
import com.promenar.infinity.resources.media_action_fullscreen
import com.promenar.infinity.resources.media_action_play
import com.promenar.infinity.resources.media_action_save
import com.promenar.infinity.resources.media_action_share
import com.promenar.infinity.resources.media_action_view
import com.promenar.infinity.resources.media_cd_audio
import com.promenar.infinity.resources.media_cd_file
import com.promenar.infinity.resources.media_cd_image
import com.promenar.infinity.resources.media_cd_video
import com.promenar.infinity.resources.media_kind_audio
import com.promenar.infinity.resources.media_kind_video
import com.promenar.infinity.resources.media_action_retry
import com.promenar.infinity.resources.media_long_image
import com.promenar.infinity.resources.media_loading
import com.promenar.infinity.resources.media_playback_progress
import com.promenar.infinity.resources.media_unavailable_detail
import com.promenar.infinity.resources.media_unavailable_directory
import com.promenar.infinity.resources.media_unavailable_invalid_path
import com.promenar.infinity.resources.media_unavailable_no_session
import com.promenar.infinity.resources.media_unavailable_not_found
import com.promenar.infinity.resources.media_unavailable_unreadable
import com.promenar.infinity.resources.tool_step_reference_label
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.MarkdownMediaReference
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** 卡片所处位置：正文中的块级卡片，或工具步骤中沿用缩略图视觉的卡片。 */
enum class MediaCardStyle { MARKDOWN, TOOL }

private val CardShape = InfinityShapeTokens.Medium
private val ToolThumbnailShape = InfinityShapeTokens.Small
private const val DEFAULT_IMAGE_RATIO = 4f / 3f
private const val DEFAULT_VIDEO_RATIO = 16f / 9f

/** 宽高比：已知时按实际比例（限制在 1:2 至 3:1），未知时用默认比例。 */
fun mediaAspectRatio(width: Int?, height: Int?, fallback: Float): Float {
    if (width == null || height == null || width <= 0 || height <= 0) return fallback
    return (width.toFloat() / height.toFloat()).coerceIn(0.5f, 3f)
}

/** `mm:ss` 或 `h:mm:ss`；未知时返回 null。不足 1 秒的非零时长记为 1 秒。 */
fun formatMediaDuration(durationMs: Long?): String? {
    if (durationMs == null || durationMs < 0) return null
    val totalSeconds = if (durationMs in 1..999) 1 else durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds) else String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
}

fun formatMediaSize(bytes: Long): String = when {
    bytes < 0 -> "--"
    bytes < 1024 -> "$bytes B"
    bytes < 1024L * 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
}

/** 文件类型短标签：取扩展名大写（如 PDF），没有扩展名时退回 MIME。 */
fun mediaTypeLabel(ref: MediaRef): String? =
    mediaDisplayName(ref.path).substringAfterLast('.', missingDelimiterValue = "")
        .takeIf { it.isNotBlank() && it.length <= 8 }
        ?.uppercase(Locale.ROOT)
        ?: ref.mimeType.takeIf(String::isNotBlank)

internal fun mediaKindIcon(kind: MediaKind, mimeType: String? = null): ImageVector = when (kind) {
    MediaKind.IMAGE -> Icons.Rounded.Image
    MediaKind.VIDEO -> Icons.Rounded.Movie
    MediaKind.AUDIO -> Icons.Rounded.AudioFile
    MediaKind.FILE -> if (mimeType?.startsWith("text/") == true || mimeType == "application/pdf") {
        Icons.Rounded.Description
    } else {
        Icons.Rounded.InsertDriveFile
    }
}

/** 工作区内路径可定位到资源管理器；`/mnt` 挂载与 `/skills` 由其它面板管理，不提供定位。 */
fun canLocateInExplorer(path: String): Boolean {
    val absolute = if (path.startsWith('/')) path else "/$path"
    return absolute != "/mnt" && !absolute.startsWith("/mnt/") && absolute != "/skills" && !absolute.startsWith("/skills/")
}

@Composable
internal fun MediaCardSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        content = content,
    )
}

/**
 * 工作区媒体引用：解析一次后按类别渲染卡片。[asLink] 为 Markdown 链接，通常以文件卡片呈现，
 * 但音频链接直出可内联播放的 [WorkspaceAudioCard]（同时保留保存/分享/外部打开能力）。
 * [hint] 为工具结果携带的元数据，解析完成前据此预留尺寸。
 */
@Composable
fun WorkspaceMediaReference(
    path: String,
    modifier: Modifier = Modifier,
    alt: String? = null,
    asLink: Boolean = false,
    hint: MediaRef? = null,
    style: MediaCardStyle = MediaCardStyle.MARKDOWN,
    onOpenImage: (() -> Unit)? = null,
) {
    val environment = LocalWorkspaceMedia.current
    if (environment == null) {
        WorkspaceMediaUnavailable(path = path, reason = null, onLocate = null, modifier = modifier)
        return
    }
    var attempt by remember(environment.sessionId, path) { mutableStateOf(0) }
    val resolved = key(attempt) { rememberWorkspaceMediaResolution(environment, path) }
    when (val resolution = resolved?.resolution) {
        null -> WorkspaceMediaLoading(hint = hint, style = style, modifier = modifier)
        is MediaResolution.Unavailable -> WorkspaceMediaUnavailable(
            path = path,
            reason = resolution.reason,
            onRetry = if (resolution.reason == MediaUnavailableReason.UNREADABLE) {
                {
                    environment.cache.invalidate(environment.sessionId, path)
                    attempt++
                }
            } else null,
            onLocate = environment.onLocate
                ?.takeIf { canLocateInExplorer(path) }
                ?.let { locate -> mediaParentPath(path)?.let { parent -> { locate(parent) } } },
            modifier = modifier,
        )
        is MediaResolution.Available -> {
            val model = WorkspaceMediaModel(environment.sessionId, path, resolved.identity)
            if (asLink && resolution.ref.kind != MediaKind.AUDIO) {
                WorkspaceFileCard(available = resolution, model = model, title = alt, modifier = modifier)
            } else {
                AvailableMediaCard(available = resolution, model = model, alt = alt, style = style, modifier = modifier, onOpenImage = onOpenImage)
            }
        }
    }
}

@Composable
private fun AvailableMediaCard(
    available: MediaResolution.Available,
    model: WorkspaceMediaModel,
    alt: String?,
    style: MediaCardStyle,
    modifier: Modifier = Modifier,
    onOpenImage: (() -> Unit)? = null,
) {
    when (available.ref.kind) {
        MediaKind.IMAGE -> WorkspaceImageCard(available = available, model = model, alt = alt, style = style, modifier = modifier, onOpen = onOpenImage)
        MediaKind.VIDEO -> WorkspaceVideoCard(available = available, model = model, alt = alt, modifier = modifier)
        MediaKind.AUDIO -> WorkspaceAudioCard(available = available, title = alt, modifier = modifier)
        MediaKind.FILE -> WorkspaceFileCard(available = available, model = model, title = alt, modifier = modifier)
    }
}

internal fun MediaRef.isTallImage(): Boolean =
    kind == MediaKind.IMAGE && width != null && width > 0 && height != null && height > width * 2.2f

@Composable
fun WorkspaceImageCard(
    available: MediaResolution.Available,
    model: WorkspaceMediaModel,
    alt: String?,
    modifier: Modifier = Modifier,
    style: MediaCardStyle = MediaCardStyle.MARKDOWN,
    cropToFill: Boolean = false,
    onOpen: (() -> Unit)? = null,
) {
    val ref = available.ref
    val name = mediaDisplayName(ref.path)
    val description = stringResource(Res.string.media_cd_image, alt?.takeIf(String::isNotBlank) ?: name)
    var showViewer by remember(model) { mutableStateOf(false) }
    var failed by remember(model) { mutableStateOf(false) }
    val ratio = mediaAspectRatio(ref.width, ref.height, DEFAULT_IMAGE_RATIO).coerceIn(.62f, 2.8f)
    val shape = if (cropToFill) ToolThumbnailShape else InfinityShapeTokens.Large
    val tall = ref.isTallImage()
    val sizing = when {
        cropToFill -> Modifier.fillMaxSize()
        style == MediaCardStyle.TOOL -> toolMediaSizing(ratio)
        else -> Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 480.dp).aspectRatio(ratio, matchHeightConstraintsFirst = true)
    }
    Box(
        modifier = modifier
            .then(sizing)
            .clip(shape)
            .border(.65.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .105f), shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Image, onClickLabel = stringResource(Res.string.media_action_view)) {
                if (onOpen != null) onOpen() else showViewer = true
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alignment = if (tall) Alignment.TopCenter else Alignment.Center,
            onState = { state -> failed = state is AsyncImagePainter.State.Error },
        )
        if (failed) {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
        }
        if (!cropToFill) {
            WorkspaceFilmActions(available, Modifier.align(Alignment.TopEnd).padding(6.dp), overlay = true)
        }
        if (tall && !failed) {
            FilmCaption(stringResource(Res.string.media_long_image), Modifier.align(Alignment.BottomEnd).padding(10.dp))
        }
    }
    if (showViewer) {
        WorkspaceImageViewer(available = available, model = model, onDismiss = { showViewer = false })
    }
}

@Composable
fun WorkspaceVideoCard(
    available: MediaResolution.Available,
    model: WorkspaceMediaModel,
    alt: String?,
    modifier: Modifier = Modifier,
) {
    val ref = available.ref
    val name = alt?.takeIf(String::isNotBlank) ?: mediaDisplayName(ref.path)
    val inline = LocalPlatformCapabilities.current.supportsVideoEditingFfmpeg
    val ratio = mediaAspectRatio(ref.width, ref.height, DEFAULT_VIDEO_RATIO)
    val durationText = formatMediaDuration(ref.durationMs?.takeIf { it > 0 })
    val environment = LocalWorkspaceMedia.current
    val runner = if (!inline && environment != null) rememberMediaActionRunner(environment) else null
    val session = rememberMediaPlayerSession(available)
    val frames = rememberFilmFrames(available)
    val scheme = MaterialTheme.colorScheme
    val overlay = MaterialTheme.infinityDomainColors.overlayContent
    var fullscreen by rememberSaveable(model.path) { mutableStateOf(false) }
    var resumePositionMs by rememberMediaPosition(session, model.path)
    var resumePlaying by rememberMediaIntent(session, model.path)
    val active = session.isActive
    val playing = rememberPlayerIsPlaying(session)
    val visible = com.promenar.infinity.ui.sync.LocalWorkspaceVisible.current
    LaunchedEffect(session, visible) { if (!visible) session.pause() }
    // 定期记下进度：滚出屏幕后回来、全屏中旋转导致界面重建时都能从原位置继续。
    LaunchedEffect(session, active, playing) {
        if (!active) return@LaunchedEffect
        while (true) {
            resumePositionMs = session.currentPositionMs
            resumePlaying = session.playWhenReady
            if (!playing) break
            delay(1_000)
        }
    }
    LaunchedEffect(session) {
        if (visible && fullscreen && !session.isActive) {
            session.play(resumePositionMs)
            if (!resumePlaying) session.pause()
        }
    }
    val open: () -> Unit = {
        if (runner != null) runner.openWith(available)
        else session.play(resumePositionMs)
    }
    CompositionLocalProvider(LocalFilmFrames provides frames) {
        Column(modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    .aspectRatio(ratio, matchHeightConstraintsFirst = true)
                    .clip(InfinityShapeTokens.Large)
                    .background(scheme.scrim)
                    .border(.7.dp, overlay.copy(alpha = .14f), InfinityShapeTokens.Large),
                contentAlignment = Alignment.Center,
            ) {
                if (active && !fullscreen) {
                    VideoSurface(session, Modifier.fillMaxSize())
                } else {
                    if (!inline && frames.isNotEmpty()) {
                        androidx.compose.foundation.Image(frames[frames.size / 2], name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else VideoCover(model, stringResource(Res.string.media_cd_video, name))
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = !active,
                    enter = fadeIn(tween(InfinityMotion.effectiveDurationShort)),
                    exit = fadeOut(tween(InfinityMotion.effectiveDurationShort)),
                    modifier = Modifier.matchParentSize(),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        InfinityIconButton(
                            onClick = open,
                            size = InfinityIconButtonSize.Large,
                            contentDescription = stringResource(if (inline) Res.string.media_action_play else Res.string.media_action_open_with),
                            accentOverride = overlay,
                            modifier = Modifier.size(48.dp).align(Alignment.Center)
                                .background(scheme.scrim.copy(alpha = .44f), CircleShape)
                                .border(.8.dp, overlay.copy(alpha = .42f), CircleShape),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(28.dp))
                        }
                        if (durationText != null) MediaBadge(
                            text = durationText,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                        )
                        if (!inline) MediaBadge(
                            text = name,
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 10.dp, end = 86.dp),
                        )
                    }
                }
                if (environment != null) WorkspaceFilmActions(
                    available, Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .background(scheme.scrim.copy(alpha = .38f), CircleShape), overlay = true,
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = active && !fullscreen,
                    enter = fadeIn(tween(InfinityMotion.DurationShort)) +
                        slideInVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) { it / 2 },
                    exit = fadeOut(tween(InfinityMotion.DurationShort)) +
                        slideOutVertically(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) { it / 2 },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    if (active) {
                        MediaPlaybackControls(
                            session = session,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, scheme.scrim.copy(alpha = .9f))))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            onFullscreen = { fullscreen = true },
                            compactOverlay = true,
                        )
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = session.hasError,
                    enter = fadeIn(tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.matchParentSize(),
                ) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                        MediaPlaybackError(onRetry = session::retry, contentColor = MaterialTheme.infinityDomainColors.overlayContent)
                    }
                }
            }
            AnimatedVisibility(!active && frames.size >= 2, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                FilmStrip(frames, Modifier.fillMaxWidth().padding(top = 5.dp).height(44.dp)
                    .clickable(role = Role.Button, onClickLabel = stringResource(if (inline) Res.string.media_action_fullscreen else Res.string.media_action_open_with)) {
                        open()
                        fullscreen = inline
                    })
            }
        }
        if (fullscreen && active) {
            FullscreenVideoDialog(session = session, onDismiss = { fullscreen = false })
        }
    }
}

@Composable
private fun VideoCover(model: WorkspaceMediaModel, description: String) {
    var failed by remember(model) { mutableStateOf(false) }
    Box(
        modifier = Modifier.fillMaxSize().semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Fit,
            onState = { state -> failed = state is AsyncImagePainter.State.Error },
        )
        if (failed) {
            Icon(Icons.Rounded.Movie, null, Modifier.align(Alignment.TopStart).padding(12.dp).size(22.dp),
                tint = MaterialTheme.infinityDomainColors.overlayContent.copy(alpha = .7f))
        }
    }
}

@Composable
private fun MediaBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = InfinityTypography.labelSmall,
        color = MaterialTheme.infinityDomainColors.overlayContent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun WorkspaceAudioCard(
    available: MediaResolution.Available,
    modifier: Modifier = Modifier,
    title: String? = null,
    autoPlay: Boolean = false,
    showActions: Boolean = true,
) {
    val environment = LocalWorkspaceMedia.current
    InlineAudioPlayerCard(
        available = available,
        title = title,
        autoPlay = autoPlay,
        modifier = modifier,
        trailingActions = if (showActions && environment != null) {
            {
                WorkspaceFilmActions(available)
            }
        } else {
            null
        },
    )
}

/**
 * 统一内联音频播放器卡片：供对话正文气泡、工具详情、产物查看器与工作区文件预览共用。
 * 播放、标题与更多操作共用一行，真实采样与进度刻度共用同一尺寸。
 */
@Composable
fun InlineAudioPlayerCard(
    available: MediaResolution.Available,
    modifier: Modifier = Modifier,
    title: String? = null,
    autoPlay: Boolean = false,
    trailingActions: (@Composable () -> Unit)? = null,
) {
    val ref = available.ref
    val displayTitle = title?.takeIf(String::isNotBlank) ?: mediaDisplayName(ref.path)
    val session = rememberMediaPlayerSession(available)
    var resumePositionMs by rememberMediaPosition(session, ref.path)
    val active = session.isActive
    val playing = rememberPlayerIsPlaying(session)
    val visible = com.promenar.infinity.ui.sync.LocalWorkspaceVisible.current
    LaunchedEffect(session, visible) { if (!visible) session.pause() }
    val levels = rememberFilmPeaks(available, session.durationMs)
    var fullscreen by rememberSaveable(ref.path) { mutableStateOf(false) }
    LaunchedEffect(session, active, playing) {
        if (!active) return@LaunchedEffect
        do {
            resumePositionMs = session.currentPositionMs
            if (!playing) break
            delay(1_000)
        } while (true)
    }
    val playOnRestore by rememberMediaIntent(session, ref.path)
    LaunchedEffect(session, autoPlay) {
        if (visible && (autoPlay || fullscreen) && !session.isActive) {
            session.play(resumePositionMs)
            if (!playOnRestore) session.pause()
        }
    }
    val audioDescription = stringResource(Res.string.media_cd_audio, displayTitle)
    val scheme = MaterialTheme.colorScheme
    val typeLabel = mediaTypeLabel(ref) ?: stringResource(Res.string.media_kind_audio)
    val sizeLabel = ref.sizeBytes.takeIf { it > 0 }?.let(::formatMediaSize)
    val meta = listOfNotNull(formatMediaDuration(ref.durationMs?.takeIf { it > 0 }), typeLabel, sizeLabel)
    val dark = MaterialTheme.infinityDomainColors.isDark
    val touch = stringResource(Res.string.media_action_fullscreen)
    val play: () -> Unit = {
        if (playing) session.pause()
        else session.play(if (active) session.currentPositionMs else resumePositionMs)
    }
    Column(
        modifier = modifier.widthIn(max = 560.dp).fillMaxWidth()
            .clip(InfinityShapeTokens.Large)
            .background(scheme.surfaceVariant.copy(alpha = if (dark) .34f else .45f))
            .background(Brush.horizontalGradient(listOf(scheme.primary.copy(alpha = .055f), Color.Transparent)))
            .border(.7.dp, if (playing) scheme.primary.copy(alpha = .45f) else scheme.onSurface.copy(alpha = .09f),
                InfinityShapeTokens.Large)
            .padding(start = 12.dp, top = 10.dp, end = 6.dp, bottom = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            InfinityIconButton(
                onClick = play,
                modifier = Modifier.size(42.dp),
                variant = InfinityIconButtonVariant.Primary,
                contentDescription = stringResource(if (playing) Res.string.media_action_pause else Res.string.media_action_play),
            ) {
                AnimatedContent(targetState = playing, transitionSpec = { InfinityMotion.fadeThrough() },
                    label = "audio_play_slot") { running ->
                    Icon(if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, Modifier.size(26.dp))
                }
            }
            Column(
                Modifier.weight(1f).semantics { contentDescription = audioDescription }
                    .clickable(role = Role.Button, onClickLabel = touch) {
                        if (!active) session.play(resumePositionMs)
                        fullscreen = true
                    },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(displayTitle, style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    if (active && !fullscreen) {
                        CompositionLocalProvider(LocalContentColor provides if (playing) scheme.primary else scheme.onSurfaceVariant) {
                            ProvideTextStyle(InfinityTypography.labelSmall) { MediaPositionText(session) }
                        }
                    } else {
                        InfinityMetaLine(segments = meta, style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            trailingActions?.invoke()
        }
        val timeline = Modifier.fillMaxWidth().padding(top = 6.dp, end = 6.dp).height(40.dp)
        if (active && !fullscreen) {
            CompositionLocalProvider(LocalFilmLevels provides levels) {
                MediaProgressSlider(session, timeline)
            }
        } else {
            FilmTimeline(resumePositionMs, ref.durationMs ?: 0L, { resumePositionMs = it }, timeline, levels = levels)
        }
        AnimatedVisibility(session.hasError, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
            MediaPlaybackError(onRetry = session::retry, modifier = Modifier.fillMaxWidth())
        }
    }
    if (fullscreen) FilmAudioDialog(session, levels, displayTitle, { fullscreen = false }, trailingActions)
}

@Composable
fun WorkspaceFileCard(
    available: MediaResolution.Available,
    model: WorkspaceMediaModel,
    modifier: Modifier = Modifier,
    title: String? = null,
) {
    val environment = LocalWorkspaceMedia.current ?: return
    val ref = available.ref
    val runner = rememberMediaActionRunner(environment)
    val name = title?.takeIf(String::isNotBlank) ?: mediaDisplayName(ref.path)
    var showViewer by remember(model) { mutableStateOf(false) }
    val viewable = ref.kind != MediaKind.FILE
    val description = stringResource(Res.string.media_cd_file, name)
    FilmRecord(
        modifier = modifier.widthIn(max = 560.dp),
        onClickLabel = stringResource(if (viewable) Res.string.media_action_view else Res.string.media_action_open_with),
        onClick = { if (viewable) showViewer = true else runner.openWith(available) },
    ) {
        FilmRecordIcon(mediaKindIcon(ref.kind, ref.mimeType))
        Column(
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = name,
                    style = InfinityTypography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = listOfNotNull(mediaTypeLabel(ref), formatMediaSize(ref.sizeBytes)),
                    style = InfinityTypography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        WorkspaceFilmActions(available)
    }
    if (showViewer) {
        WorkspaceMediaViewerFor(available = available, model = model, onDismiss = { showViewer = false })
    }
}

@Composable
internal fun MediaActionButtons(
    available: MediaResolution.Available,
    runner: MediaActionRunner,
    includeOpen: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    if (isDesktop) {
        if (includeOpen) {
            InfinityIconButton(
                icon = Icons.Rounded.OpenInNew,
                contentDescription = stringResource(Res.string.media_action_open_with),
                onClick = { runner.openWith(available) },
                tint = tint,
            )
        }
        InfinityIconButton(
            icon = Icons.Rounded.SaveAlt,
            contentDescription = stringResource(Res.string.doc_viewer_save_as),
            onClick = { runner.save(available) },
            tint = tint,
        )
        InfinityIconButton(
            icon = Icons.Rounded.FolderOpen,
            contentDescription = stringResource(Res.string.canvas_card_reveal),
            onClick = { runner.revealInFileManager(available) },
            tint = tint,
        )
        InfinityIconButton(
            icon = Icons.Rounded.ContentCopy,
            contentDescription = stringResource(Res.string.fm_copy_path),
            onClick = { runner.copyPath(available) },
            tint = tint,
        )
        return
    }
    if (includeOpen) {
        InfinityIconButton(
            icon = Icons.Rounded.OpenInNew,
            contentDescription = stringResource(Res.string.media_action_open_with),
            onClick = { runner.openWith(available) },
            tint = tint,
        )
    }
    InfinityIconButton(
        icon = Icons.Rounded.SaveAlt,
        contentDescription = stringResource(Res.string.media_action_save),
        onClick = { runner.save(available) },
        tint = tint,
    )
    InfinityIconButton(
        icon = Icons.Rounded.Share,
        contentDescription = stringResource(Res.string.media_action_share),
        onClick = { runner.share(available) },
        tint = tint,
    )
}

@Composable
fun WorkspaceMediaUnavailable(
    path: String,
    reason: MediaUnavailableReason?,
    onLocate: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val reasonText = stringResource(
        when (reason) {
            MediaUnavailableReason.NOT_FOUND -> Res.string.media_unavailable_not_found
            MediaUnavailableReason.INVALID_PATH -> Res.string.media_unavailable_invalid_path
            MediaUnavailableReason.IS_DIRECTORY -> Res.string.media_unavailable_directory
            MediaUnavailableReason.UNREADABLE -> Res.string.media_unavailable_unreadable
            null -> Res.string.media_unavailable_no_session
        },
    )
    val colors = MaterialTheme.colorScheme
    val accent = if (onRetry != null) colors.error else colors.onSurfaceVariant
    val action = onRetry ?: onLocate
    val label = when {
        onRetry != null -> stringResource(Res.string.media_action_retry)
        onLocate != null -> stringResource(Res.string.media_action_locate)
        else -> null
    }
    FilmRecord(modifier.widthIn(max = 560.dp), accent, action, label) {
        FilmRecordIcon(when {
            onRetry != null -> Icons.Rounded.Refresh
            onLocate != null -> Icons.Rounded.FolderOpen
            else -> Icons.Rounded.BrokenImage
        }, accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(mediaDisplayName(path), style = InfinityTypography.bodyMedium, fontWeight = FontWeight.Medium,
                    color = colors.onSurface, maxLines = 1, softWrap = false)
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.media_unavailable_detail, reasonText, path),
                    style = InfinityTypography.labelMedium, color = accent, maxLines = 1, softWrap = false)
            }
        }
        if (onLocate != null) {
            InfinityIconButton(
                icon = Icons.Rounded.TravelExplore,
                contentDescription = stringResource(Res.string.media_action_locate),
                onClick = onLocate,
                size = InfinityIconButtonSize.Compact,
                tint = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun WorkspaceMediaLoading(hint: MediaRef?, style: MediaCardStyle, modifier: Modifier = Modifier, fill: Boolean = false) {
    val loadingText = stringResource(Res.string.media_loading)
    val visual = hint?.kind == MediaKind.IMAGE || hint?.kind == MediaKind.VIDEO
    if (!visual && !fill) {
        FilmRecord(modifier.widthIn(max = 560.dp), accent = MaterialTheme.colorScheme.onSurfaceVariant) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                InfinityCircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            Text(loadingText, Modifier.padding(start = 11.dp), style = InfinityTypography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    val ratio = if (hint?.kind == MediaKind.VIDEO) {
        mediaAspectRatio(hint.width, hint.height, DEFAULT_VIDEO_RATIO)
    } else {
        mediaAspectRatio(hint?.width, hint?.height, DEFAULT_IMAGE_RATIO).coerceIn(.62f, 2.8f)
    }
    val sizing = when {
        fill -> Modifier.fillMaxSize()
        style == MediaCardStyle.TOOL -> toolMediaSizing(ratio)
        else -> Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 480.dp)
            .aspectRatio(ratio, matchHeightConstraintsFirst = true)
    }
    Box(
        modifier = modifier
            .then(sizing)
            .clip(if (fill) ToolThumbnailShape else InfinityShapeTokens.Large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics { contentDescription = loadingText },
        contentAlignment = Alignment.Center,
    ) {
        InfinityCircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

/** 工具卡里的单张图片按原始比例显示：横图占满可用宽度，竖图限高居中，不再压进固定高度的横条。 */
private fun toolMediaSizing(ratio: Float): Modifier =
    Modifier.widthIn(max = 560.dp).heightIn(max = 320.dp).aspectRatio(ratio, matchHeightConstraintsFirst = true)

/** 工具混合回执保持原顺序，连续的图像和影片共用画带，音频和文档各占一行。 */
internal fun toolMediaSections(kinds: List<MediaKind>): List<IntRange> = buildList {
    fun isVisual(kind: MediaKind) = kind == MediaKind.IMAGE || kind == MediaKind.VIDEO
    var from = 0
    while (from < kinds.size) {
        var end = from + 1
        if (isVisual(kinds[from])) {
            while (end < kinds.size && isVisual(kinds[end])) end++
        }
        add(from until end)
        from = end
    }
}

internal fun toolImagePositions(kinds: List<MediaKind>): List<Int> =
    kinds.indices.filter { kinds[it] == MediaKind.IMAGE }

@Composable
fun ToolMediaList(media: List<MediaRef>, modifier: Modifier = Modifier) {
    val sections = remember(media) { toolMediaSections(media.map { it.kind }) }
    val positions = remember(media) { toolImagePositions(media.map { it.kind }) }
    val pictures = remember(media) { positions.map { WorkspaceImageItem(media[it].path) } }
    var selected by remember(media) { mutableStateOf<Int?>(null) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        sections.forEach { range ->
            if (range.first == range.last) {
                val ref = media[range.first]
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    WorkspaceMediaReference(
                        path = ref.path, hint = ref, style = MediaCardStyle.TOOL,
                        onOpenImage = if (ref.kind == MediaKind.IMAGE && positions.size > 1)
                            ({ selected = positions.indexOf(range.first) }) else null,
                    )
                }
            } else {
                val section = remember(media, range) { media.slice(range) }
                val references = remember(section) {
                    section.map { MarkdownMediaReference(it.path, null, isLink = false) }
                }
                WorkspaceMediaGallery(
                    items = references, hints = section,
                    allPictures = pictures, allPositions = positions, startOffset = range.first,
                )
            }
        }
    }
    selected?.let { WorkspaceImageGroupViewer(items = pictures, startIndex = it, onDismiss = { selected = null }) }
}

/** 生图编辑参考图沿用相同的画带、页序与收回定位。 */
@Composable
fun ToolReferenceThumbnails(paths: List<String>, modifier: Modifier = Modifier) {
    if (paths.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(Res.string.tool_step_reference_label),
            style = InfinityTypography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        val refs = remember(paths) { paths.map { MediaRef(it, mediaMimeFromPath(it), MediaKind.IMAGE, -1) } }
        ToolMediaList(refs)
    }
}

private fun mediaMimeFromPath(path: String): String = when (path.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
    "jpg", "jpeg" -> "image/jpeg"
    "webp" -> "image/webp"
    else -> "image/png"
}
