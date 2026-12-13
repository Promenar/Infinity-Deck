package com.promenar.infinity.ui.story

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.story.catalog.Media3PortraitVideoCropper
import com.promenar.infinity.data.story.catalog.exportAnimatedPortraitAsMp4
import com.promenar.infinity.data.story.catalog.importAnimatedPortraitWithCover
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitContainer
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.data.story.catalog.readVideoMetadata
import com.promenar.infinity.ui.avatar.AvatarCropGeometry
import com.promenar.infinity.ui.avatar.AvatarCropState
import com.promenar.infinity.ui.avatar.AvatarImageCodec
import com.promenar.infinity.ui.avatar.AvatarOrientation
import com.promenar.infinity.ui.avatar.AvatarSourceImage
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.util.LocaleHelper
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal sealed interface TheaterMediaCropResult {
    data class Imported(val asset: StoryPortraitAsset) : TheaterMediaCropResult
    data class Failed(val message: String) : TheaterMediaCropResult
    data object Cancelled : TheaterMediaCropResult
}

internal class TheaterMediaCropContract : ActivityResultContract<Uri, TheaterMediaCropResult>() {
    override fun createIntent(context: Context, input: Uri): Intent =
        Intent(context, TheaterMediaCropActivity::class.java)
            .setData(input)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    override fun parseResult(resultCode: Int, intent: Intent?): TheaterMediaCropResult {
        return when (resultCode) {
            Activity.RESULT_OK -> {
                val raw = intent?.getStringExtra(EXTRA_ASSET_JSON) ?: return TheaterMediaCropResult.Failed("缺少立绘结果")
                runCatching { Json.decodeFromString<StoryPortraitAsset>(raw) }
                    .fold(
                        onSuccess = { TheaterMediaCropResult.Imported(it) },
                        onFailure = { TheaterMediaCropResult.Failed(it.message ?: "立绘解析失败") },
                    )
            }
            RESULT_FAILED -> TheaterMediaCropResult.Failed(intent?.getStringExtra(EXTRA_ERROR) ?: "媒体处理失败")
            else -> TheaterMediaCropResult.Cancelled
        }
    }

    companion object {
        const val EXTRA_ASSET_JSON = "com.promenar.infinity.story.PORTRAIT_ASSET_JSON"
        const val EXTRA_ERROR = "com.promenar.infinity.story.PORTRAIT_ERROR"
        const val RESULT_FAILED = Activity.RESULT_FIRST_USER + 1
    }
}

internal class TheaterPortraitCropLauncher internal constructor(
    private val launchPicker: () -> Unit,
) {
    fun launch() = launchPicker()
}

/** 剧场统一立绘选材 + 默认裁切/时长裁剪启动器（覆盖静态图、动图与循环视频）。 */
@Composable
internal fun rememberTheaterPortraitCropLauncher(
    onImported: (StoryPortraitAsset) -> Unit,
    onError: (String) -> Unit,
): TheaterPortraitCropLauncher {
    val currentOnImported by rememberUpdatedState(onImported)
    val currentOnError by rememberUpdatedState(onError)

    val cropLauncher = rememberLauncherForActivityResult(TheaterMediaCropContract()) { result ->
        when (result) {
            is TheaterMediaCropResult.Imported -> currentOnImported(result.asset)
            is TheaterMediaCropResult.Failed -> currentOnError(result.message)
            TheaterMediaCropResult.Cancelled -> Unit
        }
    }

    val pickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            cropLauncher.launch(uri)
        }
    }

    return remember(pickerLauncher) {
        TheaterPortraitCropLauncher {
            pickerLauncher.launch(THEATER_PORTRAIT_MIME_TYPES)
        }
    }
}

private enum class PortraitRatioPreset { PORTRAIT_2_3, ORIGINAL, FREE }
private enum class AnimatedImportMode { KEEP_ANIMATED, CONVERT_MP4 }

private sealed interface LoadedCropMedia {
    val stagedFile: File
    val sourceWidth: Int
    val sourceHeight: Int

    data class StaticImage(
        override val stagedFile: File,
        val sourceImage: AvatarSourceImage,
        val hasAlpha: Boolean,
    ) : LoadedCropMedia {
        override val sourceWidth: Int get() = sourceImage.geometry.rawWidth
        override val sourceHeight: Int get() = sourceImage.geometry.rawHeight
    }

    data class AnimatedImage(
        override val stagedFile: File,
        val sourceImage: AvatarSourceImage,
        val hasAlpha: Boolean,
        val durationMs: Long,
    ) : LoadedCropMedia {
        override val sourceWidth: Int get() = sourceImage.geometry.rawWidth
        override val sourceHeight: Int get() = sourceImage.geometry.rawHeight
    }

    data class Video(
        override val stagedFile: File,
        override val sourceWidth: Int,
        override val sourceHeight: Int,
        val durationMs: Long,
        val thumbnails: List<ImageBitmap>,
    ) : LoadedCropMedia
}

/**
 * 剧场统一默认媒体裁切与视频时长裁剪页：
 * - 静态图：支持 2:3 / 原图比例 / 自由比例 + 旋转镜像缩放，保透明通道输出 PNG；
 * - 循环视频：ExoPlayer 实时预览 + 空间裁切 + ≤20s 时间裁剪条，经 Media3 Transformer 硬件导出无声 MP4；
 * - 动态图（GIF / 动态 WebP）：默认保留原动图无损导入并框选静态封面，或一键转为静音循环 MP4 裁切。
 */
class TheaterMediaCropActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLanguage(newBase, LocaleHelper.getSavedLanguage(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialUri = intent?.data
        if (initialUri == null) {
            setResult(TheaterMediaCropContract.RESULT_FAILED, Intent().putExtra(TheaterMediaCropContract.EXTRA_ERROR, "未提供媒体文件"))
            finish()
            return
        }
        setResult(Activity.RESULT_CANCELED)
        val app = application as InfinityApplication
        setContent {
            val preferences by app.themePreferenceStore.state.collectAsStateWithLifecycle()
            InfinityTheme(preferences = preferences) {
                TheaterMediaCropScreen(
                    initialUri = initialUri,
                    onCancel = {
                        setResult(Activity.RESULT_CANCELED)
                        finish()
                    },
                    onImported = { asset ->
                        setResult(
                            Activity.RESULT_OK,
                            Intent().putExtra(TheaterMediaCropContract.EXTRA_ASSET_JSON, Json.encodeToString(asset)),
                        )
                        finish()
                    },
                    onFatalError = { msg ->
                        setResult(
                            TheaterMediaCropContract.RESULT_FAILED,
                            Intent().putExtra(TheaterMediaCropContract.EXTRA_ERROR, msg),
                        )
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun TheaterMediaCropScreen(
    initialUri: Uri,
    onCancel: () -> Unit,
    onImported: (StoryPortraitAsset) -> Unit,
    onFatalError: (String) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    var currentSourceUri by remember { mutableStateOf(initialUri) }
    var loaded by remember { mutableStateOf<LoadedCropMedia?>(null) }
    var loading by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var ratioPreset by remember { mutableStateOf(PortraitRatioPreset.PORTRAIT_2_3) }
    var freeRatio by remember { mutableFloatStateOf(2f / 3f) }
    var cropState by remember { mutableStateOf(AvatarCropState()) }
    var animatedMode by remember { mutableStateOf(AnimatedImportMode.KEEP_ANIMATED) }
    var trimStartMs by remember { mutableLongStateOf(0L) }
    var trimEndMs by remember { mutableLongStateOf(0L) }
    var videoPlaying by remember { mutableStateOf(true) }
    var videoPositionMs by remember { mutableLongStateOf(0L) }

    val stagingDir = remember(context) {
        File(context.cacheDir, "theater-media-crop").apply { mkdirs() }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                stagingDir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    LaunchedEffect(currentSourceUri) {
        loading = true
        errorMessage = null
        val previousFile = loaded?.stagedFile
        val result = runCatching {
            loadCropMedia(context, currentSourceUri, stagingDir)
        }
        previousFile?.let { runCatching { it.delete() } }
        result.onSuccess { media ->
            loaded = media
            ratioPreset = PortraitRatioPreset.PORTRAIT_2_3
            val rawRatio = (media.sourceWidth.toFloat() / media.sourceHeight.toFloat()).coerceIn(0.45f, 1.8f)
            freeRatio = rawRatio
            cropState = AvatarCropState()
            animatedMode = AnimatedImportMode.KEEP_ANIMATED
            when (media) {
                is LoadedCropMedia.Video -> {
                    trimStartMs = 0L
                    trimEndMs = min(media.durationMs, 20_000L)
                    videoPositionMs = 0L
                    videoPlaying = true
                }
                is LoadedCropMedia.AnimatedImage -> {
                    trimStartMs = 0L
                    trimEndMs = min(media.durationMs.coerceAtLeast(1000L), 20_000L)
                }
                is LoadedCropMedia.StaticImage -> {
                    trimStartMs = 0L
                    trimEndMs = 0L
                }
            }
            loading = false
        }.onFailure { err ->
            loading = false
            if (loaded == null) {
                onFatalError(err.message ?: "无法读取媒体文件")
            } else {
                errorMessage = err.message ?: "无法读取媒体文件"
            }
        }
    }

    val replacePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            currentSourceUri = uri
        }
    }

    val activeAspectRatio = remember(loaded, ratioPreset, freeRatio, cropState.orientation) {
        val media = loaded ?: return@remember 2f / 3f
        val (dispW, dispH) = when (media) {
            is LoadedCropMedia.StaticImage -> media.sourceImage.geometry.displayedSize(cropState)
            is LoadedCropMedia.AnimatedImage -> media.sourceImage.geometry.displayedSize(cropState)
            is LoadedCropMedia.Video -> {
                if (cropState.orientation.swapsAxes) media.sourceHeight to media.sourceWidth
                else media.sourceWidth to media.sourceHeight
            }
        }
        val origRatio = (dispW.toFloat() / dispH.toFloat().coerceAtLeast(1f)).coerceIn(0.4f, 2.2f)
        when (ratioPreset) {
            PortraitRatioPreset.PORTRAIT_2_3 -> 2f / 3f
            PortraitRatioPreset.ORIGINAL -> origRatio
            PortraitRatioPreset.FREE -> freeRatio.coerceIn(0.45f, 1.8f)
        }
    }

    val activeGeometry = remember(loaded, activeAspectRatio) {
        val media = loaded ?: return@remember null
        when (media) {
            is LoadedCropMedia.StaticImage -> AvatarCropGeometry(
                rawWidth = media.sourceImage.geometry.rawWidth,
                rawHeight = media.sourceImage.geometry.rawHeight,
                exif = media.sourceImage.geometry.exif,
                cropAspectRatio = activeAspectRatio,
            )
            is LoadedCropMedia.AnimatedImage -> AvatarCropGeometry(
                rawWidth = media.sourceImage.geometry.rawWidth,
                rawHeight = media.sourceImage.geometry.rawHeight,
                exif = media.sourceImage.geometry.exif,
                cropAspectRatio = activeAspectRatio,
            )
            is LoadedCropMedia.Video -> AvatarCropGeometry(
                rawWidth = media.sourceWidth,
                rawHeight = media.sourceHeight,
                exif = AvatarOrientation.IDENTITY,
                cropAspectRatio = activeAspectRatio,
            )
        }
    }

    LaunchedEffect(activeGeometry) {
        activeGeometry?.let { geom ->
            cropState = geom.clamp(cropState)
        }
    }

    val titleRes = when (loaded) {
        is LoadedCropMedia.Video -> R.string.theater_media_crop_title_video
        is LoadedCropMedia.AnimatedImage -> R.string.theater_media_crop_title_animated
        else -> R.string.theater_media_crop_title_portrait
    }

    val doneLabelRes = when (loaded) {
        is LoadedCropMedia.Video -> R.string.theater_media_crop_done_export
        is LoadedCropMedia.AnimatedImage ->
            if (animatedMode == AnimatedImportMode.CONVERT_MP4) R.string.theater_media_crop_done_export
            else R.string.avatar_editor_done
        else -> R.string.avatar_editor_done
    }

    Surface(modifier = Modifier.fillMaxSize(), color = scheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 12.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = 6.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityIconButton(onClick = onCancel, enabled = !exporting) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.avatar_editor_close))
                }
                InfinityHeaderTitle(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp),
                )
                val showAlphaBadge = when (val m = loaded) {
                    is LoadedCropMedia.StaticImage -> m.hasAlpha
                    is LoadedCropMedia.AnimatedImage -> m.hasAlpha && animatedMode == AnimatedImportMode.KEEP_ANIMATED
                    else -> false
                }
                if (showAlphaBadge) {
                    TheaterTagBadge(
                        text = stringResource(R.string.theater_media_crop_badge_alpha),
                        accent = domain.success,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                InfinityButton(
                    onClick = {
                        val media = loaded ?: return@InfinityButton
                        val geom = activeGeometry ?: return@InfinityButton
                        if (exporting) return@InfinityButton
                        exporting = true
                        errorMessage = null
                        scope.launch {
                            try {
                                val asset = exportAndImportMedia(
                                    context = context,
                                    app = app,
                                    media = media,
                                    geometry = geom,
                                    cropState = cropState,
                                    animatedMode = animatedMode,
                                    trimStartMs = trimStartMs,
                                    trimEndMs = trimEndMs,
                                    stagingDir = stagingDir,
                                )
                                onImported(asset)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (err: Exception) {
                                exporting = false
                                errorMessage = err.message ?: err.javaClass.simpleName
                            }
                        }
                    },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    enabled = loaded != null && !loading && !exporting,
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
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Center interactive crop viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                val media = loaded
                val geom = activeGeometry
                if (loading || media == null || geom == null) {
                    InfinityCircularProgressIndicator()
                } else {
                    when (media) {
                        is LoadedCropMedia.StaticImage -> {
                            PortraitImageCropViewport(
                                bitmap = remember(media.sourceImage) { media.sourceImage.preview.asImageBitmap() },
                                geometry = geom,
                                state = cropState,
                                showTransparencyChecker = media.hasAlpha,
                                enabled = !exporting,
                                onChange = { fn -> cropState = fn(geom, cropState) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        is LoadedCropMedia.AnimatedImage -> {
                            PortraitImageCropViewport(
                                bitmap = remember(media.sourceImage) { media.sourceImage.preview.asImageBitmap() },
                                geometry = geom,
                                state = cropState,
                                showTransparencyChecker = media.hasAlpha,
                                enabled = !exporting,
                                onChange = { fn -> cropState = fn(geom, cropState) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        is LoadedCropMedia.Video -> {
                            VideoCropViewport(
                                videoFile = media.stagedFile,
                                geometry = geom,
                                state = cropState,
                                trimStartMs = trimStartMs,
                                trimEndMs = trimEndMs,
                                playing = videoPlaying,
                                onTogglePlay = { videoPlaying = !videoPlaying },
                                onPositionChanged = { videoPositionMs = it },
                                enabled = !exporting,
                                onChange = { fn -> cropState = fn(geom, cropState) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            // Mode-specific controls below viewport
            when (val media = loaded) {
                is LoadedCropMedia.Video -> {
                    VideoTrimCard(
                        durationMs = media.durationMs,
                        startMs = trimStartMs,
                        endMs = trimEndMs,
                        positionMs = videoPositionMs,
                        thumbnails = media.thumbnails,
                        enabled = !exporting,
                        onRangeChange = { s, e ->
                            trimStartMs = s
                            trimEndMs = e
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfinityFilterChip(
                            selected = ratioPreset == PortraitRatioPreset.PORTRAIT_2_3,
                            onClick = { ratioPreset = PortraitRatioPreset.PORTRAIT_2_3 },
                            label = { Text(stringResource(R.string.theater_media_crop_ratio_portrait)) },
                        )
                        InfinityFilterChip(
                            selected = ratioPreset == PortraitRatioPreset.ORIGINAL,
                            onClick = { ratioPreset = PortraitRatioPreset.ORIGINAL },
                            label = { Text(stringResource(R.string.theater_media_crop_ratio_original)) },
                        )
                        InfinityButton(
                            text = stringResource(R.string.theater_media_crop_replace_video),
                            onClick = { replacePicker.launch(THEATER_PORTRAIT_MIME_TYPES) },
                            enabled = !exporting,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Videocam,
                        )
                    }
                }

                is LoadedCropMedia.AnimatedImage -> {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityFilterChip(
                                    selected = animatedMode == AnimatedImportMode.KEEP_ANIMATED,
                                    onClick = { animatedMode = AnimatedImportMode.KEEP_ANIMATED },
                                    label = { Text(stringResource(R.string.theater_media_crop_animated_keep)) },
                                )
                                InfinityFilterChip(
                                    selected = animatedMode == AnimatedImportMode.CONVERT_MP4,
                                    onClick = { animatedMode = AnimatedImportMode.CONVERT_MP4 },
                                    label = { Text(stringResource(R.string.theater_media_crop_animated_mp4)) },
                                )
                            }
                            Text(
                                text = stringResource(R.string.theater_media_crop_animated_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    RatioAndZoomControls(
                        ratioPreset = ratioPreset,
                        freeRatio = freeRatio,
                        cropState = cropState,
                        geometry = activeGeometry,
                        enabled = !exporting,
                        onSelectPreset = { ratioPreset = it },
                        onFreeRatioChange = { freeRatio = it },
                        onChangeState = { fn -> activeGeometry?.let { cropState = fn(it, cropState) } },
                        onReplace = { replacePicker.launch(THEATER_PORTRAIT_MIME_TYPES) },
                    )
                }

                is LoadedCropMedia.StaticImage -> {
                    RatioAndZoomControls(
                        ratioPreset = ratioPreset,
                        freeRatio = freeRatio,
                        cropState = cropState,
                        geometry = activeGeometry,
                        enabled = !exporting,
                        onSelectPreset = { ratioPreset = it },
                        onFreeRatioChange = { freeRatio = it },
                        onChangeState = { fn -> activeGeometry?.let { cropState = fn(it, cropState) } },
                        onReplace = { replacePicker.launch(THEATER_PORTRAIT_MIME_TYPES) },
                    )
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun RatioAndZoomControls(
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
            label = { Text(stringResource(R.string.theater_media_crop_ratio_portrait)) },
        )
        InfinityFilterChip(
            selected = ratioPreset == PortraitRatioPreset.ORIGINAL,
            onClick = { onSelectPreset(PortraitRatioPreset.ORIGINAL) },
            label = { Text(stringResource(R.string.theater_media_crop_ratio_original)) },
        )
        InfinityFilterChip(
            selected = ratioPreset == PortraitRatioPreset.FREE,
            onClick = { onSelectPreset(PortraitRatioPreset.FREE) },
            label = { Text(stringResource(R.string.theater_media_crop_ratio_free)) },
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
            Text("1:2", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            InfinitySlider(
                value = ((freeRatio - 0.45f) / (1.8f - 0.45f)).coerceIn(0f, 1f),
                onValueChange = { pos -> onFreeRatioChange(0.45f + pos * (1.8f - 0.45f)) },
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            Text("9:5", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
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
            text = stringResource(R.string.avatar_editor_rotate),
            onClick = { onChangeState { g, s -> g.rotateClockwise(s) } },
            enabled = enabled && geometry != null,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.Rotate90DegreesCw,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = stringResource(R.string.avatar_editor_mirror),
            onClick = { onChangeState { g, s -> g.mirrorHorizontally(s) } },
            enabled = enabled && geometry != null,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.Flip,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = stringResource(R.string.avatar_editor_reset),
            onClick = { onChangeState { g, _ -> g.initialState() } },
            enabled = enabled && geometry != null,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.RestartAlt,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = stringResource(R.string.avatar_editor_replace),
            onClick = onReplace,
            enabled = enabled,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.AddPhotoAlternate,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun computeCropRect(canvasWidth: Float, canvasHeight: Float, aspectRatio: Float): Rect {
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

@Composable
private fun PortraitImageCropViewport(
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
                                val cropRect = computeCropRect(size.width.toFloat(), size.height.toFloat(), currentAspect)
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
                        val cropRect = computeCropRect(size.width.toFloat(), size.height.toFloat(), currentAspect)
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
            val cropRect = computeCropRect(size.width, size.height, geometry.cropAspectRatio)
            val androidBitmap = bitmap.asAndroidBitmap()
            val previewToRaw = com.promenar.infinity.ui.avatar.AvatarAffine.scaleTranslate(
                scaleX = geometry.rawWidth.toFloat() / androidBitmap.width,
                scaleY = geometry.rawHeight.toFloat() / androidBitmap.height,
                translateX = 0f,
                translateY = 0f,
            )
            val affine = previewToRaw.then(geometry.transform(state, cropRect.height, center.x, center.y))
            drawIntoCanvas { canvas ->
                val matrix = Matrix().apply { setValues(affine.toMatrixValues()) }
                canvas.nativeCanvas.drawBitmap(
                    androidBitmap,
                    matrix,
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                )
            }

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

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoCropViewport(
    videoFile: File,
    geometry: AvatarCropGeometry,
    state: AvatarCropState,
    trimStartMs: Long,
    trimEndMs: Long,
    playing: Boolean,
    onTogglePlay: () -> Unit,
    onPositionChanged: (Long) -> Unit,
    enabled: Boolean,
    onChange: ((AvatarCropGeometry, AvatarCropState) -> AvatarCropState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val overlay = MaterialTheme.infinityDomainColors.overlayContent
    val scrim = scheme.scrim.copy(alpha = 0.58f)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentAspect by rememberUpdatedState(geometry.cropAspectRatio)
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val exoPlayer = remember(videoFile) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(videoFile)))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }
    LaunchedEffect(exoPlayer, playing) {
        exoPlayer.playWhenReady = playing
    }
    LaunchedEffect(exoPlayer, trimStartMs, trimEndMs) {
        if (exoPlayer.currentPosition < trimStartMs || exoPlayer.currentPosition > trimEndMs) {
            exoPlayer.seekTo(trimStartMs)
        }
        while (true) {
            val pos = exoPlayer.currentPosition
            onPositionChanged(pos)
            if (trimEndMs > trimStartMs && pos >= trimEndMs) {
                exoPlayer.seekTo(trimStartMs)
            }
            delay(80L)
        }
    }

    val gestures = if (enabled) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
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
                        val cropRect = computeCropRect(size.width.toFloat(), size.height.toFloat(), currentAspect)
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
            }
        }
    } else Modifier

    Box(
        modifier = modifier
            .clip(InfinityShapeTokens.Medium)
            .background(InfinityPureBlack)
            .onSizeChanged { viewportSize = it }
            .then(gestures),
        contentAlignment = Alignment.Center,
    ) {
        val vpW = viewportSize.width.toFloat().coerceAtLeast(1f)
        val vpH = viewportSize.height.toFloat().coerceAtLeast(1f)
        val cropRect = computeCropRect(vpW, vpH, geometry.cropAspectRatio)
        val srcAspect = geometry.rawWidth.toFloat() / geometry.rawHeight.toFloat().coerceAtLeast(1f)
        val fitH = min(vpH, vpW / srcAspect)
        val coverH = max(cropRect.height, cropRect.width / srcAspect)
        val baseFitScale = (coverH / fitH.coerceAtLeast(1f)).coerceAtLeast(1f)

        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    exoPlayer.setVideoTextureView(this)
                }
            },
            update = { view ->
                exoPlayer.setVideoTextureView(view)
            },
            modifier = Modifier
                .aspectRatio(srcAspect)
                .graphicsLayer {
                    val scale = baseFitScale * state.zoom
                    scaleX = scale * if (state.orientation.mirrored) -1f else 1f
                    scaleY = scale
                    rotationZ = state.orientation.quarterTurns * 90f
                    translationX = state.offsetX * cropRect.height
                    translationY = state.offsetY * cropRect.height
                },
        )

        Canvas(Modifier.fillMaxSize()) {
            val rect = computeCropRect(size.width, size.height, geometry.cropAspectRatio)
            val scrimPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addRect(rect)
            }
            drawPath(scrimPath, scrim)
            drawRect(overlay.copy(alpha = 0.92f), rect.topLeft, rect.size, style = Stroke(1.5.dp.toPx()))
        }

        // Play/pause & selected duration pill neatly inside crop frame
        val selectedSec = ((trimEndMs - trimStartMs).coerceAtLeast(0L)) / 1000f
        Surface(
            onClick = onTogglePlay,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            shape = RoundedCornerShape(999.dp),
            color = InfinityPureBlack.copy(alpha = 0.72f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = InfinityPureWhite,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%s – %s (%.1fs)",
                        formatTrimTime(trimStartMs),
                        formatTrimTime(trimEndMs),
                        selectedSec,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = InfinityPureWhite,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = null,
                    tint = InfinityPureWhite.copy(alpha = 0.8f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun VideoTrimCard(
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    positionMs: Long,
    thumbnails: List<ImageBitmap>,
    enabled: Boolean,
    onRangeChange: (Long, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val safeDuration = durationMs.coerceAtLeast(1000L)
    val selectedSec = ((endMs - startMs).coerceAtLeast(0L)) / 1000f
    val currentStart by rememberUpdatedState(startMs)
    val currentEnd by rememberUpdatedState(endMs)
    val currentOnRange by rememberUpdatedState(onRangeChange)

    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.theater_media_crop_trim_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                }
                TheaterTagBadge(
                    text = stringResource(R.string.theater_media_crop_trim_selected, selectedSec),
                    accent = domain.success,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .pointerInput(enabled, safeDuration) {
                        if (!enabled) return@pointerInput
                        var draggingStart: Boolean? = null
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val startX = (currentStart.toFloat() / safeDuration) * w
                                val endX = (currentEnd.toFloat() / safeDuration) * w
                                draggingStart = abs(offset.x - startX) <= abs(offset.x - endX)
                            },
                            onDragEnd = { draggingStart = null },
                            onDragCancel = { draggingStart = null },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val deltaMs = ((dragAmount / w) * safeDuration).toLong()
                                val minSpan = min(500L, safeDuration)
                                val maxSpan = min(20_000L, safeDuration)
                                if (draggingStart == true) {
                                    var nextStart = (currentStart + deltaMs).coerceIn(0L, currentEnd - minSpan)
                                    var nextEnd = currentEnd
                                    if (nextEnd - nextStart > maxSpan) {
                                        nextEnd = (nextStart + maxSpan).coerceAtMost(safeDuration)
                                        nextStart = (nextEnd - maxSpan).coerceAtLeast(0L)
                                    }
                                    currentOnRange(nextStart, nextEnd)
                                } else {
                                    var nextEnd = (currentEnd + deltaMs).coerceIn(currentStart + minSpan, safeDuration)
                                    var nextStart = currentStart
                                    if (nextEnd - nextStart > maxSpan) {
                                        nextStart = (nextEnd - maxSpan).coerceAtLeast(0L)
                                        nextEnd = (nextStart + maxSpan).coerceAtMost(safeDuration)
                                    }
                                    currentOnRange(nextStart, nextEnd)
                                }
                            },
                        )
                    },
            ) {
                Row(Modifier.fillMaxSize()) {
                    if (thumbnails.isEmpty()) {
                        Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHigh))
                    } else {
                        thumbnails.forEach { thumb ->
                            Image(
                                bitmap = thumb,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
                Canvas(Modifier.fillMaxSize()) {
                    val totalW = size.width
                    val h = size.height
                    val startX = (startMs.toFloat() / safeDuration) * totalW
                    val endX = (endMs.toFloat() / safeDuration) * totalW
                    drawRect(scheme.scrim.copy(alpha = 0.58f), Offset.Zero, Size(startX, h))
                    drawRect(scheme.scrim.copy(alpha = 0.58f), Offset(endX, 0f), Size((totalW - endX).coerceAtLeast(0f), h))
                    drawRoundRect(
                        color = scheme.primary,
                        topLeft = Offset(startX, 1.dp.toPx()),
                        size = Size((endX - startX).coerceAtLeast(2.dp.toPx()), h - 2.dp.toPx()),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        style = Stroke(2.5.dp.toPx()),
                    )
                    val handleW = 10.dp.toPx()
                    drawRoundRect(scheme.primary, Offset((startX - handleW / 2f).coerceIn(0f, totalW - handleW), 0f), Size(handleW, h), CornerRadius(4.dp.toPx()))
                    drawRoundRect(scheme.primary, Offset((endX - handleW / 2f).coerceIn(0f, totalW - handleW), 0f), Size(handleW, h), CornerRadius(4.dp.toPx()))
                    val playX = ((positionMs.coerceIn(startMs, endMs)).toFloat() / safeDuration) * totalW
                    drawLine(InfinityPureWhite, Offset(playX, 0f), Offset(playX, h), 2.dp.toPx())
                }
            }

            Text(
                text = stringResource(R.string.theater_media_crop_video_hint),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatTrimTime(ms: Long): String {
    val totalTenths = (ms.coerceAtLeast(0L) / 100L)
    val tenths = totalTenths % 10
    val totalSecs = totalTenths / 10
    val secs = totalSecs % 60
    val mins = totalSecs / 60
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

private suspend fun loadCropMedia(
    context: Context,
    sourceUri: Uri,
    stagingDir: File,
): LoadedCropMedia = withContext(Dispatchers.IO) {
    val staged = File(stagingDir, "src-${UUID.randomUUID()}.bin")
    context.contentResolver.openInputStream(sourceUri)?.use { input ->
        FileOutputStream(staged).use { out ->
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                total += read
                require(total <= StoryPortraitStore.MAX_VIDEO_BYTES) { "立绘文件超出 24 MB 限制" }
                out.write(buf, 0, read)
            }
            require(total > 0) { "立绘文件为空" }
        }
    } ?: error("无法读取所选媒体")

    val header = staged.readBytes()
    val detected = StoryPortraitContainer.detect(header)
    val stagedWithExt = File(stagingDir, "src-${UUID.randomUUID()}.${detected.extension}")
    if (!staged.renameTo(stagedWithExt)) {
        staged.copyTo(stagedWithExt, overwrite = true)
        staged.delete()
    }

    if (detected.video) {
        val meta = readVideoMetadata(context, Uri.fromFile(stagedWithExt))
        val thumbs = extractVideoThumbnails(stagedWithExt, meta.durationMs, count = 8)
        LoadedCropMedia.Video(
            stagedFile = stagedWithExt,
            sourceWidth = meta.width,
            sourceHeight = meta.height,
            durationMs = meta.durationMs,
            thumbnails = thumbs,
        )
    } else if (detected.animation != null) {
        val src = AvatarImageCodec.load(context.contentResolver, Uri.fromFile(stagedWithExt), cropAspectRatio = 2f / 3f)
        LoadedCropMedia.AnimatedImage(
            stagedFile = stagedWithExt,
            sourceImage = src,
            hasAlpha = detected.animation.hasAlpha,
            durationMs = detected.animation.durationMs,
        )
    } else {
        val src = AvatarImageCodec.load(context.contentResolver, Uri.fromFile(stagedWithExt), cropAspectRatio = 2f / 3f)
        LoadedCropMedia.StaticImage(
            stagedFile = stagedWithExt,
            sourceImage = src,
            hasAlpha = AvatarImageCodec.hasAlpha(src),
        )
    }
}

private fun extractVideoThumbnails(file: File, durationMs: Long, count: Int): List<ImageBitmap> {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val safeDur = durationMs.coerceAtLeast(1000L)
        (0 until count).mapNotNull { idx ->
            val timeUs = ((idx + 0.5) / count * safeDur * 1000.0).toLong()
            val frame = runCatching {
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 160, 160)
            }.getOrNull() ?: runCatching {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull()
            frame?.asImageBitmap()
        }
    } catch (_: Exception) {
        emptyList()
    } finally {
        runCatching { retriever.release() }
    }
}

private suspend fun exportAndImportMedia(
    context: Context,
    app: InfinityApplication,
    media: LoadedCropMedia,
    geometry: AvatarCropGeometry,
    cropState: AvatarCropState,
    animatedMode: AnimatedImportMode,
    trimStartMs: Long,
    trimEndMs: Long,
    stagingDir: File,
): StoryPortraitAsset = withContext(Dispatchers.IO) {
    when (media) {
        is LoadedCropMedia.StaticImage -> {
            val aspect = geometry.cropAspectRatio
            val maxEdge = 1536
            val (outW, outH) = if (aspect >= 1f) {
                maxEdge to (maxEdge / aspect).roundToInt().coerceAtLeast(1)
            } else {
                (maxEdge * aspect).roundToInt().coerceAtLeast(1) to maxEdge
            }
            val outFile = File(stagingDir, "cropped-${UUID.randomUUID()}.png")
            try {
                val updatedSource = AvatarSourceImage(
                    uri = media.sourceImage.uri,
                    geometry = geometry,
                    preview = media.sourceImage.preview,
                )
                AvatarImageCodec.exportCropped(
                    resolver = context.contentResolver,
                    source = updatedSource,
                    state = cropState,
                    destination = Uri.fromFile(outFile),
                    outputWidth = outW,
                    outputHeight = outH,
                    preserveAlphaPng = true,
                )
                app.storyCatalogRepository.importPortraitAsset(outFile.readBytes())
            } finally {
                outFile.delete()
            }
        }

        is LoadedCropMedia.Video -> {
            val outMp4 = File(stagingDir, "cropped-${UUID.randomUUID()}.mp4")
            try {
                val cropRect = geometry.normalizedCropRect(cropState)
                Media3PortraitVideoCropper(context).export(
                    source = media.stagedFile,
                    crop = cropRect,
                    rotationDegrees = cropState.orientation.quarterTurns * 90,
                    mirrored = cropState.orientation.mirrored,
                    startMs = trimStartMs,
                    endMs = trimEndMs.coerceIn(trimStartMs + 100L, media.durationMs),
                    maxEdge = 1080,
                    destination = outMp4,
                )
                app.storyCatalogRepository.importPortraitAssetFromFile(outMp4)
            } finally {
                outMp4.delete()
            }
        }

        is LoadedCropMedia.AnimatedImage -> {
            val cropRect = geometry.normalizedCropRect(cropState)
            when (animatedMode) {
                AnimatedImportMode.KEEP_ANIMATED -> {
                    app.storyCatalogRepository.importAnimatedPortraitWithCover(
                        source = media.stagedFile,
                        crop = cropRect,
                    )
                }
                AnimatedImportMode.CONVERT_MP4 -> {
                    val outMp4 = File(stagingDir, "anim-${UUID.randomUUID()}.mp4")
                    try {
                        app.storyCatalogRepository.exportAnimatedPortraitAsMp4(
                            context = context,
                            source = media.stagedFile,
                            crop = cropRect,
                            startMs = trimStartMs,
                            endMs = trimEndMs.takeIf { it > trimStartMs },
                            destination = outMp4,
                        )
                        app.storyCatalogRepository.importPortraitAssetFromFile(outMp4)
                    } finally {
                        outMp4.delete()
                    }
                }
            }
        }
    }
}
