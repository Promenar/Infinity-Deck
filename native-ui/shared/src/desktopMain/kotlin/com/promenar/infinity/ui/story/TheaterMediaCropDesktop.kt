package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitContainer
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.data.story.catalog.importAnimatedPortraitWithCover
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.avatar.AvatarCropGeometry
import com.promenar.infinity.ui.avatar.AvatarCropState
import com.promenar.infinity.ui.avatar.AvatarImageCodec
import com.promenar.infinity.ui.avatar.AvatarSourceImage
import com.promenar.infinity.ui.avatar.release
import com.promenar.infinity.ui.avatar.toComposeImageBitmap
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DESKTOP_CROP_IMAGE_MIME_TYPES = listOf(
    "image/png",
    "image/webp",
    "image/jpeg",
    "image/gif",
)

private sealed interface DesktopLoadedCropMedia {
    val stagedFile: File
    val sourceImage: AvatarSourceImage
    val hasAlpha: Boolean

    data class StaticImage(
        override val stagedFile: File,
        override val sourceImage: AvatarSourceImage,
        override val hasAlpha: Boolean,
    ) : DesktopLoadedCropMedia

    data class AnimatedImage(
        override val stagedFile: File,
        override val sourceImage: AvatarSourceImage,
        override val hasAlpha: Boolean,
    ) : DesktopLoadedCropMedia
}

@Composable
internal actual fun rememberTheaterPortraitCropLauncher(
    onImported: (StoryPortraitAsset) -> Unit,
    onError: (String) -> Unit,
): TheaterPortraitCropLauncher {
    val host = rememberPlatformTheaterHost()
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestUiActions by rememberUpdatedState(uiActions)
    val currentOnImported by rememberUpdatedState(onImported)
    val currentOnError by rememberUpdatedState(onError)
    var activeSourcePath by remember { mutableStateOf<String?>(null) }

    val initialPath = activeSourcePath
    if (initialPath != null) {
        TheaterMediaCropDialog(
            initialPathOrUri = initialPath,
            catalog = host.catalog,
            stagingRootDir = host.stagingCacheDir,
            onPickReplacement = {
                withContext(Dispatchers.IO) {
                    latestUiActions.pickFiles(
                        mimeTypes = DESKTOP_CROP_IMAGE_MIME_TYPES,
                        allowMultiple = false,
                    ).firstOrNull()?.pathOrUri
                }
            },
            onCancel = { activeSourcePath = null },
            onImported = { asset ->
                activeSourcePath = null
                currentOnImported(asset)
            },
            onFatalError = { message ->
                activeSourcePath = null
                currentOnError(message)
            },
        )
    }

    return remember(scope) {
        TheaterPortraitCropLauncher(
            launchPicker = {
                scope.launch {
                    val picked = withContext(Dispatchers.IO) {
                        latestUiActions.pickFiles(
                            mimeTypes = DESKTOP_CROP_IMAGE_MIME_TYPES,
                            allowMultiple = false,
                        ).firstOrNull()
                    } ?: return@launch
                    activeSourcePath = picked.pathOrUri
                }
            },
            launchWithSource = { pathOrUri ->
                activeSourcePath = pathOrUri
            },
        )
    }
}

@Composable
private fun TheaterMediaCropDialog(
    initialPathOrUri: String,
    catalog: StoryCatalogRepository,
    stagingRootDir: File,
    onPickReplacement: suspend () -> String?,
    onCancel: () -> Unit,
    onImported: (StoryPortraitAsset) -> Unit,
    onFatalError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var currentSource by remember { mutableStateOf(initialPathOrUri) }
    var loaded by remember { mutableStateOf<DesktopLoadedCropMedia?>(null) }
    var loading by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var ratioPreset by remember { mutableStateOf(PortraitRatioPreset.PORTRAIT_2_3) }
    var freeRatio by remember { mutableFloatStateOf(2f / 3f) }
    var cropState by remember { mutableStateOf(AvatarCropState()) }

    val stagingDir = remember(stagingRootDir) {
        File(stagingRootDir, "theater-media-crop-${UUID.randomUUID()}").apply { mkdirs() }
    }

    DisposableEffect(stagingDir) {
        onDispose {
            loaded?.sourceImage?.preview?.release()
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    LaunchedEffect(currentSource) {
        loading = true
        errorMessage = null
        val previous = loaded
        val result = runCatching {
            loadDesktopCropMedia(currentSource, stagingDir)
        }
        result.onSuccess { media ->
            previous?.sourceImage?.preview?.release()
            previous?.stagedFile?.let { runCatching { it.delete() } }
            loaded = media
            ratioPreset = PortraitRatioPreset.PORTRAIT_2_3
            val rawRatio = (media.sourceImage.geometry.rawWidth.toFloat() /
                media.sourceImage.geometry.rawHeight.toFloat().coerceAtLeast(1f)).coerceIn(0.45f, 1.8f)
            freeRatio = rawRatio
            cropState = AvatarCropState()
            loading = false
        }.onFailure { err ->
            if (err is CancellationException) throw err
            loading = false
            val msg = err.message ?: err.javaClass.simpleName
            if (loaded == null) {
                onFatalError(msg)
            } else {
                errorMessage = msg
            }
        }
    }

    val activeAspectRatio = remember(loaded, ratioPreset, freeRatio, cropState.orientation) {
        val media = loaded ?: return@remember 2f / 3f
        val (dispW, dispH) = media.sourceImage.geometry.displayedSize(cropState)
        val origRatio = (dispW.toFloat() / dispH.toFloat().coerceAtLeast(1f)).coerceIn(0.4f, 2.2f)
        when (ratioPreset) {
            PortraitRatioPreset.PORTRAIT_2_3 -> 2f / 3f
            PortraitRatioPreset.ORIGINAL -> origRatio
            PortraitRatioPreset.FREE -> freeRatio.coerceIn(0.45f, 1.8f)
        }
    }

    val activeGeometry = remember(loaded, activeAspectRatio) {
        val media = loaded ?: return@remember null
        AvatarCropGeometry(
            rawWidth = media.sourceImage.geometry.rawWidth,
            rawHeight = media.sourceImage.geometry.rawHeight,
            exif = media.sourceImage.geometry.exif,
            cropAspectRatio = activeAspectRatio,
        )
    }

    LaunchedEffect(activeGeometry) {
        activeGeometry?.let { geom ->
            cropState = geom.clamp(cropState)
        }
    }

    val previewBitmap = remember(loaded) {
        loaded?.sourceImage?.preview?.toComposeImageBitmap()
    }

    InfinityFullscreenDialog(
        onDismissRequest = { if (!exporting) onCancel() },
    ) {
        TheaterImageMediaCropContent(
            isAnimated = loaded is DesktopLoadedCropMedia.AnimatedImage,
            allowConvertToMp4 = false,
            animatedMode = AnimatedImportMode.KEEP_ANIMATED,
            onAnimatedModeChange = {},
            previewBitmap = previewBitmap,
            hasAlpha = loaded?.hasAlpha == true,
            loading = loading,
            exporting = exporting,
            errorMessage = errorMessage,
            ratioPreset = ratioPreset,
            freeRatio = freeRatio,
            cropState = cropState,
            activeGeometry = activeGeometry,
            onSelectPreset = { ratioPreset = it },
            onFreeRatioChange = { freeRatio = it },
            onChangeState = { fn -> activeGeometry?.let { cropState = fn(it, cropState) } },
            onReplace = {
                scope.launch {
                    val replacement = onPickReplacement()
                    if (!replacement.isNullOrBlank()) {
                        currentSource = replacement
                    }
                }
            },
            onCancel = onCancel,
            onConfirm = {
                val media = loaded ?: return@TheaterImageMediaCropContent
                val geom = activeGeometry ?: return@TheaterImageMediaCropContent
                if (exporting) return@TheaterImageMediaCropContent
                exporting = true
                errorMessage = null
                scope.launch {
                    try {
                        val asset = exportDesktopCropMedia(
                            catalog = catalog,
                            media = media,
                            geometry = geom,
                            cropState = cropState,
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
        )
    }
}

private suspend fun loadDesktopCropMedia(
    sourcePathOrUri: String,
    stagingDir: File,
): DesktopLoadedCropMedia = withContext(Dispatchers.IO) {
    val file = resolveDesktopFileOrUri(sourcePathOrUri) ?: error("无法解析所选立绘路径")
    val path = file.toPath()
    require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) { "所选目标不是有效文件" }
    val bytes = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
        readBoundedStreamBytes(
            input = input,
            maxBytes = StoryPortraitStore.MAX_IMAGE_BYTES,
            tooLargeMessage = "立绘图片超出大小限制",
            emptyMessage = "立绘文件为空",
        )
    }
    val detected = StoryPortraitContainer.detect(bytes)
    require(!detected.video) { "当前桌面端暂不支持视频立绘裁剪，请选择 PNG、WebP、JPG 或 GIF 图片" }
    val stagedWithExt = File(stagingDir, "src-${UUID.randomUUID()}.${detected.extension}")
    Files.newOutputStream(stagedWithExt.toPath()).use { it.write(bytes) }
    val sourceImage = AvatarImageCodec.loadFile(stagedWithExt, cropAspectRatio = 2f / 3f)
    if (detected.animation != null) {
        DesktopLoadedCropMedia.AnimatedImage(
            stagedFile = stagedWithExt,
            sourceImage = sourceImage,
            hasAlpha = detected.animation.hasAlpha,
        )
    } else {
        DesktopLoadedCropMedia.StaticImage(
            stagedFile = stagedWithExt,
            sourceImage = sourceImage,
            hasAlpha = AvatarImageCodec.hasAlpha(sourceImage),
        )
    }
}

private suspend fun exportDesktopCropMedia(
    catalog: StoryCatalogRepository,
    media: DesktopLoadedCropMedia,
    geometry: AvatarCropGeometry,
    cropState: AvatarCropState,
    stagingDir: File,
): StoryPortraitAsset = withContext(Dispatchers.IO) {
    when (media) {
        is DesktopLoadedCropMedia.StaticImage -> {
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
                AvatarImageCodec.exportFile(
                    source = updatedSource,
                    state = cropState,
                    destination = outFile,
                    outputWidth = outW,
                    outputHeight = outH,
                    preserveAlphaPng = true,
                )
                val outBytes = Files.newInputStream(outFile.toPath(), LinkOption.NOFOLLOW_LINKS).use { input ->
                    readBoundedStreamBytes(
                        input = input,
                        maxBytes = StoryPortraitStore.MAX_IMAGE_BYTES,
                        tooLargeMessage = "导出立绘超出大小限制",
                        emptyMessage = "导出立绘为空",
                    )
                }
                catalog.importPortraitAsset(outBytes)
            } finally {
                runCatching { outFile.delete() }
            }
        }

        is DesktopLoadedCropMedia.AnimatedImage -> {
            val cropRect = geometry.normalizedCropRect(cropState)
            catalog.importAnimatedPortraitWithCover(
                source = media.stagedFile,
                crop = cropRect,
            )
        }
    }
}
