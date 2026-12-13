package com.promenar.infinity.ui.story

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.story.catalog.StoryPortraitContainer
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data

internal actual val theaterSupportsLoopVideoPlayback: Boolean = false

private class DesktopDecodedAnimatedPortrait(
    val codec: Codec,
    val durationsMs: List<Long>,
) : AutoCloseable {
    fun decodeFrame(index: Int): ImageBitmap? = runCatching {
        val bitmap = SkiaBitmap()
        if (!bitmap.allocN32Pixels(codec.width, codec.height, false)) {
            bitmap.close()
            return null
        }
        codec.readPixels(bitmap, index)
        bitmap.setImmutable()
        bitmap.asComposeImageBitmap()
    }.getOrNull()

    override fun close() {
        runCatching { codec.close() }
    }
}

@Composable
internal actual fun TheaterAnimatedPortraitSurface(
    path: String,
    contentDescription: String?,
    playAnimation: Boolean,
    contentScaleFit: Boolean,
    cropAlignment: Alignment,
    modifier: Modifier,
) {
    var animation by remember(path) { mutableStateOf<DesktopDecodedAnimatedPortrait?>(null) }
    var currentFrame by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(path) { mutableStateOf(false) }

    LaunchedEffect(path) {
        failed = false
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                val filePath = file.toPath()
                if (!Files.isRegularFile(filePath, LinkOption.NOFOLLOW_LINKS)) return@runCatching null
                val bytes = Files.newInputStream(filePath, LinkOption.NOFOLLOW_LINKS).use { input ->
                    readBoundedStreamBytes(
                        input = input,
                        maxBytes = StoryPortraitStore.MAX_IMAGE_BYTES,
                        tooLargeMessage = "立绘文件超出大小限制",
                        emptyMessage = "立绘文件为空",
                    )
                }
                val format = StoryPortraitContainer.detect(bytes)
                val data = Data.makeFromBytes(bytes)
                val codec = try {
                    Codec.makeFromData(data)
                } finally {
                    data.close()
                }
                try {
                    StoryPortraitStore.validateDimensions(codec.width, codec.height)
                    val infos = codec.framesInfo
                    if (infos.isEmpty()) {
                        codec.close()
                        return@runCatching null
                    }
                    val durations = infos.map { frame ->
                        val raw = frame.duration
                        if (format.extension == "gif" && raw <= 10) 100L else raw.coerceAtLeast(16).toLong()
                    }
                    DesktopDecodedAnimatedPortrait(codec, durations)
                } catch (error: Throwable) {
                    codec.close()
                    throw error
                }
            }.getOrNull()
        }
        if (loaded == null) {
            failed = true
        } else {
            val first = withContext(Dispatchers.IO) { loaded.decodeFrame(0) }
            if (first == null) {
                loaded.close()
                failed = true
            } else {
                animation = loaded
                currentFrame = first
            }
        }
    }

    DisposableEffect(animation) {
        val current = animation
        onDispose { current?.close() }
    }

    LaunchedEffect(animation, playAnimation) {
        val active = animation ?: return@LaunchedEffect
        val count = active.durationsMs.size
        if (!playAnimation || count <= 1) return@LaunchedEffect
        var frameIdx = 0
        while (isActive) {
            delay(active.durationsMs[frameIdx].coerceAtLeast(16L))
            frameIdx = (frameIdx + 1) % count
            val next = withContext(Dispatchers.IO) { active.decodeFrame(frameIdx) }
            if (next != null) {
                currentFrame = next
            }
        }
    }

    val frame = currentFrame
    if (failed || frame == null) {
        StaticPortraitImage(
            path = path,
            contentDescription = contentDescription,
            contentScaleFit = contentScaleFit,
            cropAlignment = cropAlignment,
            crossfade = false,
            modifier = modifier,
        )
        return
    }

    Image(
        bitmap = frame,
        contentDescription = contentDescription,
        contentScale = if (contentScaleFit) ContentScale.Fit else ContentScale.Crop,
        alignment = if (contentScaleFit) Alignment.Center else cropAlignment,
        modifier = modifier,
    )
}

@Composable
internal actual fun TheaterLoopVideoPortraitSurface(
    path: String,
    posterAvailable: Boolean,
    playVideo: Boolean,
    contentScaleFit: Boolean,
    modifier: Modifier,
) {
    // 桌面端不启用 FFmpeg / 视频解码管线：静态封面已由上层 StaticPortraitImage 清晰呈现；
    // 仅在缺少静态封面时展示极简占位，绝不崩溃。
    if (!posterAvailable) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MotionPhotosOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
