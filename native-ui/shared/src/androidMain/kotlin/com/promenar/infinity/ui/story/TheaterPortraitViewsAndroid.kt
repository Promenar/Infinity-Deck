package com.promenar.infinity.ui.story

import android.graphics.Matrix
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal actual val theaterSupportsLoopVideoPlayback: Boolean = true

@Composable
internal actual fun TheaterAnimatedPortraitSurface(
    path: String,
    contentDescription: String?,
    playAnimation: Boolean,
    contentScaleFit: Boolean,
    cropAlignment: Alignment,
    modifier: Modifier,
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
            cropAlignment = cropAlignment,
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
internal actual fun TheaterLoopVideoPortraitSurface(
    path: String,
    posterAvailable: Boolean,
    playVideo: Boolean,
    contentScaleFit: Boolean,
    modifier: Modifier,
) {
    if (!playVideo || !File(path).isFile) return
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
