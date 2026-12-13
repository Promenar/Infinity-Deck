package com.promenar.infinity.ui.annotation

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.platform.LegacyImageUri
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal actual fun rememberAnnotationPlatformImageLoader(): AnnotationPlatformImageLoader {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { AndroidAnnotationPlatformImageLoader(resolver) }
}

internal actual fun parseAnnotationImageUri(raw: String): LegacyImageUri = Uri.parse(raw)

private class AndroidAnnotationPlatformImageLoader(
    private val resolver: ContentResolver,
) : AnnotationPlatformImageLoader {
    override fun decodeWorkspace(bytes: ByteArray, maxPixels: Long): AnnotationPlatformBitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth.toLong() * bounds.outHeight > maxPixels) throw BoardImageTooLarge()
        return AnnotationPlatformBitmap(decodeSoftware(ImageDecoder.createSource(ByteBuffer.wrap(bytes)), maxEdge = null))
    }

    override fun decodeComposer(uri: LegacyImageUri, maxEdge: Int): AnnotationPlatformBitmap =
        AnnotationPlatformBitmap(decodeSoftware(ImageDecoder.createSource(resolver, uri), maxEdge))
}

private fun decodeSoftware(source: ImageDecoder.Source, maxEdge: Int?): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val width = info.size.width
        val height = info.size.height
        if (maxEdge != null && max(width, height) > maxEdge) {
            val scale = maxEdge.toFloat() / max(width, height)
            decoder.setTargetSize(
                (width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1),
            )
        }
    }
