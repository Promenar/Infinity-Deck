package com.promenar.infinity.ui.story

import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.OpenableColumns
import android.view.TextureView
import android.widget.ImageView
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.promenar.infinity.R
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.StoryPortraitMediaKind
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityDarkDomainColors
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val THEATER_PORTRAIT_MIME_TYPES = arrayOf(
    "image/png",
    "image/webp",
    "image/jpeg",
    "image/gif",
    "video/mp4",
    "video/webm",
)

@StringRes
internal fun storyMoodLabelRes(mood: String?): Int = when (StoryMood.fromKey(mood)) {
    StoryMood.HAPPY -> R.string.theater_mood_happy
    StoryMood.SAD -> R.string.theater_mood_sad
    StoryMood.ANGRY -> R.string.theater_mood_angry
    StoryMood.SURPRISED -> R.string.theater_mood_surprised
    StoryMood.NERVOUS -> R.string.theater_mood_nervous
    StoryMood.SERIOUS -> R.string.theater_mood_serious
    else -> R.string.theater_mood_neutral
}

@StringRes
internal fun storyPortraitModeLabelRes(mode: StoryPortraitDisplayMode): Int = when (mode) {
    StoryPortraitDisplayMode.AMBIENT -> R.string.theater_portrait_mode_ambient
    StoryPortraitDisplayMode.CARD_BACKDROP -> R.string.theater_portrait_mode_card_backdrop
    StoryPortraitDisplayMode.INLINE_CARD -> R.string.theater_portrait_mode_inline
    StoryPortraitDisplayMode.OFF -> R.string.theater_portrait_mode_off
}

@StringRes
internal fun storyPortraitModeShortLabelRes(mode: StoryPortraitDisplayMode): Int = when (mode) {
    StoryPortraitDisplayMode.AMBIENT -> R.string.theater_portrait_mode_ambient_short
    StoryPortraitDisplayMode.CARD_BACKDROP -> R.string.theater_portrait_mode_card_backdrop_short
    StoryPortraitDisplayMode.INLINE_CARD -> R.string.theater_portrait_mode_inline_short
    StoryPortraitDisplayMode.OFF -> R.string.theater_portrait_mode_off
}

internal fun storyPortraitModeIcon(mode: StoryPortraitDisplayMode): ImageVector = when (mode) {
    StoryPortraitDisplayMode.AMBIENT -> Icons.Rounded.Wallpaper
    StoryPortraitDisplayMode.CARD_BACKDROP -> Icons.Rounded.PhotoLibrary
    StoryPortraitDisplayMode.INLINE_CARD -> Icons.Rounded.Portrait
    StoryPortraitDisplayMode.OFF -> Icons.Rounded.HideImage
}

@StringRes
internal fun storyPortraitMediaKindLabelRes(kind: StoryPortraitMediaKind): Int = when (kind) {
    StoryPortraitMediaKind.STATIC_IMAGE -> R.string.theater_portrait_kind_static
    StoryPortraitMediaKind.ANIMATED_IMAGE -> R.string.theater_portrait_kind_animated
    StoryPortraitMediaKind.LOOP_VIDEO -> R.string.theater_portrait_kind_video
}

internal fun StoryPortraitAsset.isDynamicMotion(): Boolean =
    mediaKind == StoryPortraitMediaKind.ANIMATED_IMAGE || mediaKind == StoryPortraitMediaKind.LOOP_VIDEO

internal fun matchMoodFromFileName(rawName: String?): StoryMood? {
    val name = rawName?.substringBeforeLast('.')?.lowercase(Locale.ROOT)?.trim().orEmpty()
    if (name.isEmpty()) return null
    return when {
        listOf("happy", "smile", "joy", "开心", "微笑", "高兴", "喜悦").any(name::contains) -> StoryMood.HAPPY
        listOf("sad", "cry", "sorrow", "难过", "悲伤", "哭", "失落").any(name::contains) -> StoryMood.SAD
        listOf("angry", "mad", "fury", "愤怒", "生气", "怒").any(name::contains) -> StoryMood.ANGRY
        listOf("surprised", "shock", "wow", "惊讶", "吃惊", "震惊").any(name::contains) -> StoryMood.SURPRISED
        listOf("nervous", "shy", "blush", "anxious", "紧张", "害羞", "慌张").any(name::contains) -> StoryMood.NERVOUS
        listOf("serious", "stern", "calm_focus", "严肃", "认真", "冷峻").any(name::contains) -> StoryMood.SERIOUS
        listOf("neutral", "default", "normal", "idle", "平静", "默认", "常规").any(name::contains) -> StoryMood.NEUTRAL
        else -> null
    }
}

internal fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull() ?: uri.lastPathSegment

internal suspend fun importPortraitFromUri(
    context: Context,
    catalog: StoryCatalogRepository,
    uri: Uri,
): StoryPortraitAsset = withContext(Dispatchers.IO) {
    val tempFile = File.createTempFile("theater-portrait-", ".tmp", context.cacheDir)
    try {
        val maxBytes = StoryPortraitStore.MAX_VIDEO_BYTES.toLong()
        context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= maxBytes) { "立绘文件超出大小限制" }
                    output.write(buffer, 0, read)
                }
            }
        } ?: error("无法读取所选立绘文件")
        catalog.importPortraitAssetFromFile(tempFile, context.contentResolver.getType(uri))
    } finally {
        runCatching { tempFile.delete() }
    }
}

@Composable
private fun rememberLifecycleResumed(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return resumed
}

@Composable
internal fun TheaterPortraitMediaSurface(
    asset: StoryPortraitAsset,
    contentDescription: String?,
    playMotion: Boolean,
    contentScaleFit: Boolean = false,
    cropAlignment: Alignment = Alignment.TopCenter,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val lifecycleResumed = rememberLifecycleResumed()
    val shouldAnimate = playMotion && animationsEnabled && lifecycleResumed

    when (asset.mediaKind) {
        StoryPortraitMediaKind.STATIC_IMAGE -> {
            StaticPortraitImage(
                path = asset.path,
                contentDescription = contentDescription,
                contentScaleFit = contentScaleFit,
                cropAlignment = cropAlignment,
                crossfade = animationsEnabled,
                modifier = modifier,
            )
        }

        StoryPortraitMediaKind.ANIMATED_IMAGE -> {
            AnimatedDrawablePortraitSurface(
                path = asset.path,
                contentDescription = contentDescription,
                playAnimation = shouldAnimate,
                contentScaleFit = contentScaleFit,
                modifier = modifier,
            )
        }

        StoryPortraitMediaKind.LOOP_VIDEO -> {
            Box(modifier = modifier) {
                val poster = asset.posterPath?.takeIf { File(it).isFile }
                if (poster != null) {
                    StaticPortraitImage(
                        path = poster,
                        contentDescription = contentDescription,
                        contentScaleFit = contentScaleFit,
                        cropAlignment = cropAlignment,
                        crossfade = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (shouldAnimate && File(asset.path).isFile) {
                    MutedLoopVideoPortraitSurface(
                        path = asset.path,
                        contentScaleFit = contentScaleFit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun StaticPortraitImage(
    path: String,
    contentDescription: String?,
    contentScaleFit: Boolean,
    cropAlignment: Alignment = Alignment.TopCenter,
    crossfade: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request = remember(path, crossfade) {
        ImageRequest.Builder(context)
            .data(File(path))
            .crossfade(crossfade)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = if (contentScaleFit) ContentScale.Fit else ContentScale.Crop,
        alignment = if (contentScaleFit) Alignment.Center else cropAlignment,
        modifier = modifier,
    )
}

@Composable
private fun AnimatedDrawablePortraitSurface(
    path: String,
    contentDescription: String?,
    playAnimation: Boolean,
    contentScaleFit: Boolean,
    modifier: Modifier = Modifier,
) {
    var decoded by remember(path) { mutableStateOf<Drawable?>(null) }
    var failed by remember(path) { mutableStateOf(false) }

    LaunchedEffect(path) {
        failed = false
        val drawable = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.isFile) return@runCatching null
                val source = android.graphics.ImageDecoder.createSource(file)
                android.graphics.ImageDecoder.decodeDrawable(source) { decoder, _, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        }
        if (drawable == null) failed = true else decoded = drawable
    }

    DisposableEffect(decoded) {
        onDispose {
            (decoded as? Animatable)?.stop()
        }
    }

    if (failed || decoded == null) {
        StaticPortraitImage(
            path = path,
            contentDescription = contentDescription,
            contentScaleFit = contentScaleFit,
            crossfade = false,
            modifier = modifier,
        )
        return
    }

    val activeDrawable = decoded!!
    LaunchedEffect(activeDrawable, playAnimation) {
        if (activeDrawable is AnimatedImageDrawable) {
            activeDrawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        }
        if (activeDrawable is Animatable) {
            if (playAnimation) activeDrawable.start() else activeDrawable.stop()
        }
    }

    AndroidView(
        factory = { viewContext ->
            ImageView(viewContext).apply {
                this.contentDescription = contentDescription
                scaleType = if (contentScaleFit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.MATRIX
                addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                    val iv = view as ImageView
                    if (iv.scaleType == ImageView.ScaleType.MATRIX) {
                        applyTopCenterCropMatrix(iv)
                    }
                }
            }
        },
        update = { imageView ->
            imageView.contentDescription = contentDescription
            val desiredType = if (contentScaleFit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.MATRIX
            if (imageView.scaleType != desiredType) {
                imageView.scaleType = desiredType
            }
            if (imageView.drawable !== activeDrawable) {
                imageView.setImageDrawable(activeDrawable)
            }
            if (desiredType == ImageView.ScaleType.MATRIX) {
                applyTopCenterCropMatrix(imageView)
            }
        },
        modifier = modifier,
    )
}

private fun applyTopCenterCropMatrix(imageView: ImageView) {
    val drawable = imageView.drawable ?: return
    val dWidth = drawable.intrinsicWidth
    val dHeight = drawable.intrinsicHeight
    val vWidth = imageView.width - imageView.paddingLeft - imageView.paddingRight
    val vHeight = imageView.height - imageView.paddingTop - imageView.paddingBottom
    if (dWidth <= 0 || dHeight <= 0 || vWidth <= 0 || vHeight <= 0) return
    val scale = maxOf(vWidth.toFloat() / dWidth.toFloat(), vHeight.toFloat() / dHeight.toFloat())
    val dx = (vWidth - dWidth * scale) * 0.5f
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate(dx, 0f)
    }
    imageView.imageMatrix = matrix
}

@Composable
private fun MutedLoopVideoPortraitSurface(
    path: String,
    contentScaleFit: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var videoWidth by remember(path) { mutableFloatStateOf(0f) }
    var videoHeight by remember(path) { mutableFloatStateOf(0f) }
    var firstFrameReady by remember(path) { mutableStateOf(false) }

    val player = remember(path) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameReady = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width.toFloat()
                    videoHeight = videoSize.height.toFloat()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    AndroidView(
        factory = { viewContext ->
            TextureView(viewContext).apply {
                isOpaque = false
                player.setVideoTextureView(this)
                addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                    applyTextureTransform(view as TextureView, videoWidth, videoHeight, contentScaleFit)
                }
            }
        },
        update = { textureView ->
            applyTextureTransform(textureView, videoWidth, videoHeight, contentScaleFit)
        },
        modifier = modifier.alpha(if (firstFrameReady) 1f else 0f),
    )
}

private fun applyTextureTransform(
    textureView: TextureView,
    videoWidth: Float,
    videoHeight: Float,
    contentScaleFit: Boolean,
) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0f || videoHeight <= 0f) return
    val videoAspect = videoWidth / videoHeight
    val viewAspect = viewWidth / viewHeight
    val sx: Float
    val sy: Float
    if (contentScaleFit) {
        if (videoAspect > viewAspect) {
            sx = 1f
            sy = viewAspect / videoAspect
        } else {
            sx = videoAspect / viewAspect
            sy = 1f
        }
        val tx = (viewWidth - viewWidth * sx) * 0.5f
        val ty = (viewHeight - viewHeight * sy) * 0.5f
        textureView.setTransform(Matrix().apply {
            setScale(sx, sy)
            postTranslate(tx, ty)
        })
    } else {
        if (videoAspect > viewAspect) {
            sx = videoAspect / viewAspect
            sy = 1f
        } else {
            sx = 1f
            sy = viewAspect / videoAspect
        }
        val tx = (viewWidth - viewWidth * sx) * 0.5f
        textureView.setTransform(Matrix().apply {
            setScale(sx, sy)
            postTranslate(tx, 0f)
        })
    }
}

@Composable
internal fun TheaterAmbientPortraitBackdrop(
    actorName: String,
    actorAvatarPath: String?,
    actorSeed: String,
    actorColor: String?,
    isGm: Boolean,
    asset: StoryPortraitAsset,
    moodKey: String?,
    presentPortraitCount: Int,
    selectedPortraitIndex: Int,
    wideLayout: Boolean,
    clearViewMode: Boolean,
    palette: TheaterObsidianPalette,
    onCycleActor: () -> Unit,
    onOpenLightbox: () -> Unit,
    onToggleClearView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()
    val accent = theaterActorAccent(actorSeed, actorColor, isGm)
    val moodLabel = moodKey?.takeIf { it != StoryMood.NEUTRAL.key }?.let { stringResource(storyMoodLabelRes(it)) }
    val pillBg = if (palette.isDark) {
        InfinityObsidianDialogContainer.copy(alpha = 0.76f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = 0.86f)
    }
    val pillInk = if (palette.isDark) InfinityPureWhite else scheme.onSurface
    val pillMuted = if (palette.isDark) InfinityPureWhite.copy(alpha = 0.64f) else scheme.onSurfaceVariant
    val pillBorder = if (palette.isDark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.55f)

    if (wideLayout) {
        Box(modifier = modifier.fillMaxSize()) {
            // Right-anchored full-height editorial portrait bleeding seamlessly into reading canvas
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(if (clearViewMode) 1f else 0.56f)
                    .fillMaxHeight(),
            ) {
                if (asset.hasAlpha) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(size.width * 0.58f, size.height * 0.36f),
                                radius = minOf(size.width, size.height) * 0.72f,
                            ),
                            radius = minOf(size.width, size.height) * 0.72f,
                            center = Offset(size.width * 0.58f, size.height * 0.36f),
                        )
                    }
                }
                Crossfade(
                    targetState = asset,
                    animationSpec = tween(if (animationsEnabled) 260 else 0),
                    label = "ambient-wide-portrait",
                ) { targetAsset ->
                    TheaterPortraitMediaSurface(
                        asset = targetAsset,
                        contentDescription = actorName,
                        playMotion = true,
                        contentScaleFit = clearViewMode && targetAsset.hasAlpha,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (!clearViewMode) {
                    // Wide silky horizontal feathering dissolve into canvas (ZERO vertical border!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.00f to palette.canvas,
                                    0.20f to palette.canvas.copy(alpha = 0.96f),
                                    0.42f to palette.canvas.copy(alpha = 0.60f),
                                    0.64f to palette.canvas.copy(alpha = 0.14f),
                                    1.00f to Color.Transparent,
                                ),
                            ),
                    )
                }
                // Gentle top & bottom vignettes
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(palette.canvas.copy(alpha = 0.62f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, palette.canvas.copy(alpha = 0.78f)),
                            ),
                        ),
                )
            }

            // Whisper-quiet Floating Glass Nameplate tucked softly at bottom-right
            if (!clearViewMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 18.dp, bottom = 16.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .clickable(enabled = presentPortraitCount > 1, role = Role.Button, onClick = onCycleActor)
                            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TheaterActorAvatar(
                            name = actorName,
                            avatarPath = actorAvatarPath,
                            avatarColor = actorColor,
                            seed = actorSeed,
                            isGm = isGm,
                            size = 26.dp,
                            highlighted = true,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = actorName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (moodLabel != null) {
                                    TheaterTagBadge(text = moodLabel, accent = accent)
                                }
                                if (asset.isDynamicMotion()) {
                                    Icon(
                                        imageVector = Icons.Rounded.MotionPhotosOn,
                                        contentDescription = stringResource(R.string.theater_portrait_badge_dynamic),
                                        tint = scheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            if (presentPortraitCount > 1) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    repeat(minOf(presentPortraitCount, 5)) { idx ->
                                        val active = idx == (selectedPortraitIndex % presentPortraitCount)
                                        Box(
                                            modifier = Modifier
                                                .size(width = if (active) 12.dp else 4.dp, height = 4.dp)
                                                .clip(CircleShape)
                                                .background(if (active) scheme.primary else pillMuted.copy(alpha = 0.45f)),
                                        )
                                    }
                                    InfinityMetaLine(
                                        segments = listOf(
                                            stringResource(R.string.theater_portrait_present_short, presentPortraitCount),
                                            stringResource(R.string.theater_portrait_tap_switch),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pillMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        InfinityIconButton(
                            onClick = onOpenLightbox,
                            variant = InfinityIconButtonVariant.Surface,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(R.string.theater_portrait_lightbox_cd),
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    } else {
        // Folded compact outer screen: full-bleed top portrait dissolving seamlessly into canvas
        Box(
            modifier = modifier
                .fillMaxWidth()
                .then(if (clearViewMode) Modifier.fillMaxHeight() else Modifier.height(424.dp)),
        ) {
            if (asset.hasAlpha) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.width * 0.68f,
                        ),
                        radius = size.width * 0.68f,
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                    )
                }
            }
            Crossfade(
                targetState = asset,
                animationSpec = tween(if (animationsEnabled) 260 else 0),
                label = "ambient-compact-portrait",
            ) { targetAsset ->
                TheaterPortraitMediaSurface(
                    asset = targetAsset,
                    contentDescription = actorName,
                    playMotion = true,
                    contentScaleFit = clearViewMode && targetAsset.hasAlpha,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Top legibility protection under translucent top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.canvas.copy(alpha = 0.68f),
                                palette.canvas.copy(alpha = 0.24f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            if (!clearViewMode) {
                // Zero-seam bottom dissolve into canvas (NO hard divider!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color.Transparent,
                                0.32f to palette.canvas.copy(alpha = 0.34f),
                                0.66f to palette.canvas.copy(alpha = 0.84f),
                                0.88f to palette.canvas.copy(alpha = 0.98f),
                                1.00f to palette.canvas,
                            ),
                        ),
                )
                // Whisper-quiet floating actor badge + clear-view button cleanly positioned above chat
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable(role = Role.Button) {
                                    if (presentPortraitCount > 1) onCycleActor() else onOpenLightbox()
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = actorName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = pillInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (moodLabel != null) {
                                Text(
                                    text = moodLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (asset.isDynamicMotion()) {
                                Icon(
                                    imageVector = Icons.Rounded.MotionPhotosOn,
                                    contentDescription = stringResource(R.string.theater_portrait_badge_dynamic),
                                    tint = scheme.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            if (presentPortraitCount > 1) {
                                Text(
                                    text = stringResource(R.string.theater_portrait_present_short, presentPortraitCount),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = pillMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    InfinityIconButton(
                        onClick = onToggleClearView,
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(R.string.theater_portrait_clear_view_cd),
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun TheaterInlinePortraitCard(
    asset: StoryPortraitAsset,
    actorName: String,
    actorSeed: String,
    actorColor: String?,
    isGm: Boolean,
    cardWidth: Dp,
    cardHeight: Dp,
    allowAnimatedGif: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = theaterActorAccent(actorSeed, actorColor, isGm)
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(shape)
            .background(
                if (asset.hasAlpha) {
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), scheme.surfaceContainerLow))
                } else {
                    Brush.verticalGradient(listOf(scheme.surfaceContainer, scheme.surfaceContainerLow))
                },
            )
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        // Keep scrolling 120fps: video loops show poster in list & play live on tap in Lightbox
        val playMotion = allowAnimatedGif && asset.mediaKind == StoryPortraitMediaKind.ANIMATED_IMAGE
        TheaterPortraitMediaSurface(
            asset = asset,
            contentDescription = actorName,
            playMotion = playMotion,
            modifier = Modifier.fillMaxSize(),
        )
        if (asset.isDynamicMotion()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(InfinityPureBlack.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MotionPhotosOn,
                    contentDescription = stringResource(R.string.theater_portrait_badge_dynamic),
                    tint = InfinityPureWhite,
                    modifier = Modifier.size(10.dp),
                )
            }
        }
    }
}

@Composable
internal fun TheaterPortraitLightbox(
    actorName: String,
    subtitle: String?,
    avatarPath: String?,
    actorSeed: String,
    actorColor: String?,
    isGm: Boolean,
    manifest: StoryPortraitManifest,
    roomOverride: StoryPortraitAsset?,
    roomOverrideLabel: String?,
    initialMood: String?,
    onDismiss: () -> Unit,
    roomOverrideManifest: StoryPortraitManifest? = roomOverride?.let { StoryPortraitManifest(default = it) },
) {
    val accent = theaterActorAccent(actorSeed, actorColor, isGm)
    val effectiveOverride = remember(roomOverrideManifest, roomOverride) {
        roomOverrideManifest?.takeIf { it.default != null || it.expressions.isNotEmpty() }
            ?: roomOverride?.let { StoryPortraitManifest(default = it) }
    }
    val deck = remember(manifest, effectiveOverride) {
        buildLightboxPortraitDeck(libraryManifest = manifest, overrideManifest = effectiveOverride)
    }
    if (deck.slots.isEmpty()) return

    var selectedKey by remember(initialMood, deck) {
        mutableStateOf(resolveInitialLightboxSlotKey(deck, initialMood) ?: deck.slots.first().key)
    }
    var motionPlaying by remember { mutableStateOf(true) }
    val currentSlot = deck.slots.firstOrNull { it.key == selectedKey } ?: deck.slots.first()
    val currentAsset = currentSlot.asset
    val currentSlotLabel = if (currentSlot.mood == null) {
        stringResource(R.string.theater_portrait_override_slot_default)
    } else {
        stringResource(storyMoodLabelRes(currentSlot.mood.key))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack.copy(alpha = 0.96f))
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding(),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TheaterActorAvatar(
                    name = actorName,
                    avatarPath = avatarPath,
                    avatarColor = actorColor,
                    seed = actorSeed,
                    isGm = isGm,
                    size = 34.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = actorName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = InfinityPureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (deck.isRoomOverride) {
                            TheaterTagBadge(
                                text = stringResource(R.string.theater_portrait_lightbox_room_badge),
                                accent = InfinityDarkDomainColors.warning,
                            )
                        }
                    }
                    val tag = when {
                        deck.isRoomOverride && !roomOverrideLabel.isNullOrBlank() -> roomOverrideLabel
                        deck.isRoomOverride -> stringResource(R.string.theater_portrait_room_override_tag)
                        else -> stringResource(R.string.theater_portrait_primary_tag)
                    }
                    InfinityMetaLine(
                        segments = listOf(
                            tag,
                            stringResource(R.string.theater_portrait_current_mood, currentSlotLabel),
                            stringResource(storyPortraitMediaKindLabelRes(currentAsset.mediaKind)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = InfinityPureWhite.copy(alpha = 0.68f),
                        maxLines = 1,
                    )
                }
                if (currentAsset.isDynamicMotion()) {
                    InfinityIconButton(
                        onClick = { motionPlaying = !motionPlaying },
                        variant = InfinityIconButtonVariant.Surface,
                        contentDescription = stringResource(
                            if (motionPlaying) R.string.theater_portrait_pause_cd
                            else R.string.theater_portrait_play_cd,
                        ),
                    ) {
                        Icon(
                            imageVector = if (motionPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                    }
                }
                InfinityIconButton(
                    onClick = onDismiss,
                    variant = InfinityIconButtonVariant.Surface,
                    contentDescription = stringResource(R.string.theater_action_close),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                }
            }

            // Center high-res portrait showcase
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp, vertical = 82.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .aspectRatio(0.68f),
                contentAlignment = Alignment.Center,
            ) {
                if (currentAsset.hasAlpha) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.45f),
                                radius = size.width * 0.72f,
                            ),
                            radius = size.width * 0.72f,
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                        )
                    }
                    TheaterPortraitMediaSurface(
                        asset = currentAsset,
                        contentDescription = actorName,
                        playMotion = motionPlaying,
                        contentScaleFit = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val frameShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(frameShape)
                            .background(InfinityObsidianSolidContainer)
                            .border(1.dp, InfinityPureWhite.copy(alpha = 0.14f), frameShape),
                    ) {
                        TheaterPortraitMediaSurface(
                            asset = currentAsset,
                            contentDescription = actorName,
                            playMotion = motionPlaying,
                            contentScaleFit = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, InfinityPureBlack.copy(alpha = 0.82f)),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = actorName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InfinityPureWhite,
                                )
                                TheaterTagBadge(
                                    text = currentSlotLabel,
                                    accent = accent,
                                )
                            }
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InfinityPureWhite.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Bottom mood switcher (strictly scoped to room override pack when active, zero library leakage)
            if (deck.slots.size > 1 || deck.isRoomOverride) {
                val moodsScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .horizontalFadingEdges(moodsScroll)
                        .horizontalScroll(moodsScroll)
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    deck.slots.forEach { slot ->
                        val slotText = if (slot.mood == null) {
                            stringResource(R.string.theater_portrait_override_slot_default)
                        } else {
                            stringResource(storyMoodLabelRes(slot.mood.key))
                        }
                        InfinityFilterChip(
                            selected = selectedKey == slot.key,
                            onClick = { selectedKey = slot.key },
                            label = { Text(slotText, maxLines = 1, softWrap = false) },
                        )
                    }
                    if (deck.isRoomOverride) {
                        TheaterTagBadge(
                            text = stringResource(R.string.theater_portrait_lightbox_pack_badge, deck.slots.size),
                            accent = InfinityDarkDomainColors.warning,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TheaterPortraitModePickerSheet(
    show: Boolean,
    title: String,
    selectedMode: StoryPortraitDisplayMode?,
    followDefaultMode: StoryPortraitDisplayMode?,
    onSelect: (StoryPortraitDisplayMode?) -> Unit,
    onDismiss: () -> Unit,
) {
    TheaterCompactOptionSheet(
        show = show,
        onDismiss = onDismiss,
        title = title,
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            var itemIndex = 0
            if (followDefaultMode != null) {
                TheaterPickerOptionRow(
                    label = stringResource(
                        R.string.theater_portrait_mode_follow_default,
                        stringResource(storyPortraitModeLabelRes(followDefaultMode)),
                    ),
                    selected = selectedMode == null,
                    leadingIcon = storyPortraitModeIcon(followDefaultMode),
                    onClick = {
                        onSelect(null)
                        onDismiss()
                    },
                )
                itemIndex++
            }
            val options = listOf(
                Triple(
                    StoryPortraitDisplayMode.AMBIENT,
                    R.string.theater_portrait_mode_ambient,
                    R.string.theater_portrait_mode_ambient_desc,
                ),
                Triple(
                    StoryPortraitDisplayMode.CARD_BACKDROP,
                    R.string.theater_portrait_mode_card_backdrop,
                    R.string.theater_portrait_mode_card_backdrop_desc,
                ),
                Triple(
                    StoryPortraitDisplayMode.INLINE_CARD,
                    R.string.theater_portrait_mode_inline,
                    R.string.theater_portrait_mode_inline_desc,
                ),
                Triple(
                    StoryPortraitDisplayMode.OFF,
                    R.string.theater_portrait_mode_off,
                    R.string.theater_portrait_mode_off_desc,
                ),
            )
            options.forEach { (mode, labelRes, descRes) ->
                if (itemIndex > 0) InfinityGroupDivider()
                TheaterPickerOptionRow(
                    label = stringResource(labelRes),
                    subtitle = stringResource(descRes),
                    selected = selectedMode == mode,
                    leadingIcon = storyPortraitModeIcon(mode),
                    onClick = {
                        onSelect(mode)
                        onDismiss()
                    },
                )
                itemIndex++
            }
        }
    }
}

/**
 * 卡片映影立绘背景层：在消息卡右侧智能偏上取景（保留角色脸部、视线与肩颈比例，宽屏约束最大视口宽度防止过裁），
 * 并叠加左深右透的定向阅读遮罩与底部微压暗，确保正文对比度的同时呈现每条气泡对应的角色氛围。
 */
@Composable
internal fun TheaterCardBackdropLayer(
    asset: StoryPortraitAsset,
    actorName: String,
    accent: Color,
    allowAnimatedGif: Boolean,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scrimBase = if (palette.isDark) palette.card else MaterialTheme.colorScheme.surfaceContainerLowest
    val upperFaceAlignment = remember { BiasAlignment(horizontalBias = 0f, verticalBias = -0.78f) }

    Box(modifier = modifier.background(scrimBase)) {
        // 角色主题微氛围光晕
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (palette.isDark) 0.20f else 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.36f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
        }
        // 右侧受控高度的贴顶偏上取景立绘：封顶 300dp 并底部柔和羽化融入卡片底色，长消息绝不纵向拉伸变形
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(0.60f)
                .widthIn(max = 260.dp)
                .heightIn(max = 300.dp),
        ) {
            TheaterPortraitMediaSurface(
                asset = asset,
                contentDescription = actorName,
                playMotion = asset.mediaKind == StoryPortraitMediaKind.ANIMATED_IMAGE && allowAnimatedGif,
                contentScaleFit = false,
                cropAlignment = upperFaceAlignment,
                modifier = Modifier.fillMaxSize(),
            )
            // 立绘左缘水平羽化 + 底部垂直羽化自然过渡到卡片基底
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to scrimBase,
                        0.32f to scrimBase.copy(alpha = if (palette.isDark) 0.72f else 0.78f),
                        0.68f to scrimBase.copy(alpha = if (palette.isDark) 0.24f else 0.34f),
                        1.0f to Color.Transparent,
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.58f to scrimBase.copy(alpha = if (palette.isDark) 0.14f else 0.18f),
                        0.86f to scrimBase.copy(alpha = if (palette.isDark) 0.78f else 0.84f),
                        1.0f to scrimBase,
                    ),
                )
            }
        }
        // 全卡左深右透阅读渐变 + 底部操作栏压暗，保障文字与按钮稳定清晰
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to scrimBase.copy(alpha = if (palette.isDark) 0.94f else 0.96f),
                    0.44f to scrimBase.copy(alpha = if (palette.isDark) 0.84f else 0.88f),
                    0.74f to scrimBase.copy(alpha = if (palette.isDark) 0.42f else 0.50f),
                    1.0f to scrimBase.copy(alpha = if (palette.isDark) 0.16f else 0.24f),
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to scrimBase.copy(alpha = if (palette.isDark) 0.14f else 0.18f),
                    0.70f to Color.Transparent,
                    1.0f to scrimBase.copy(alpha = if (palette.isDark) 0.56f else 0.62f),
                ),
            )
        }
    }
}
