package com.promenar.infinity.data.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.promenar.infinity.platform.AndroidPlatformPaths
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.LegacyImageUri
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

actual typealias LegacyWallpaperBitmap = Bitmap

internal actual fun legacyWallpaperAccess(context: LegacyContext): LegacyWallpaperAccess {
    val paths = AndroidPlatformPaths(context)
    val decoder = AndroidWallpaperDecoder(context)
    val codec = object : WallpaperImageCodec {
        override fun decode(file: File, maxDimension: Int): WallpaperPixels? =
            decoder.decodeFileScaled(file, maxDimension)?.let { decoded ->
                val normalized = decoder.normalizeToArgb8888Scaled(decoded, maxDimension)
                try {
                    normalized.toPixels()
                } finally {
                    if (normalized !== decoded) normalized.recycle()
                    decoded.recycle()
                }
            }

        override fun encode(image: WallpaperPixels, format: WallpaperEncoding, quality: Int, output: OutputStream): Boolean {
            val bitmap = Bitmap.createBitmap(image.argb, image.width, image.height, Bitmap.Config.ARGB_8888)
            try {
                val compressFormat = when (format) {
                    WallpaperEncoding.WEBP -> Bitmap.CompressFormat.WEBP_LOSSY
                    WallpaperEncoding.JPEG -> Bitmap.CompressFormat.JPEG
                }
                return bitmap.compress(compressFormat, quality, output)
            } finally {
                bitmap.recycle()
            }
        }
    }
    return LegacyWallpaperAccess(paths, codec,
        decodeUri = { uri, limit ->
            val decoded = decoder.decodeNormalizedBitmap(uri, limit)
            try {
                decoded.toPixels()
            } finally {
                decoded.recycle()
            }
        },
        decodeBitmap = { source, limit ->
            val normalized = decoder.normalizeToArgb8888Scaled(source, limit)
            try {
                normalized.toPixels()
            } finally {
                if (normalized !== source) normalized.recycle()
            }
        },
    )
}

internal actual fun wallpaperUriScheme(uri: LegacyImageUri): String? = uri.scheme

private fun Bitmap.toPixels(): WallpaperPixels {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    return WallpaperPixels(width, height, pixels)
}

private class AndroidWallpaperDecoder(private val context: LegacyContext) {
    private val importScratchDir: File
        get() = context.cacheDir.resolve("wallpaper-import").apply { mkdirs() }

    fun decodeNormalizedBitmap(uri: Uri, maxDimension: Int): Bitmap {
        // 优先走 ImageDecoder 单次原子解码（原生兼容 HEIC/HEIF/AVIF/UltraHDR/自动 EXIF 方向，不重复打开 URI 流）。
        val direct = runCatching {
            decodeWithImageDecoder(ImageDecoder.createSource(context.contentResolver, uri), maxDimension)
        }.getOrNull()
        if (direct != null) return normalizeToArgb8888Scaled(direct, maxDimension).also {
            if (it !== direct) direct.recycle()
        }

        // 部分第三方图库/云端选择器返回一次性不可回绕管道流：先单次拷贝到私有缓存文件，再走本地安全解码。
        val scratch = copyUriToScratchFile(uri)
        try {
            val fromFile = runCatching {
                decodeWithImageDecoder(ImageDecoder.createSource(scratch), maxDimension)
            }.getOrNull() ?: decodeFileWithBitmapFactory(scratch, maxDimension)
                ?: throw IOException("Unable to decode image from URI")
            return normalizeToArgb8888Scaled(fromFile, maxDimension).also {
                if (it !== fromFile) fromFile.recycle()
            }
        } finally {
            runCatching { scratch.delete() }
        }
    }

    private fun copyUriToScratchFile(uri: Uri): File {
        val temp = File(importScratchDir, "import-${UUID.randomUUID()}.bin")
        val resolver = context.contentResolver
        val opened = runCatching { resolver.openInputStream(uri) }.getOrNull()
            ?: runCatching { resolver.openAssetFileDescriptor(uri, "r")?.createInputStream() }.getOrNull()
            ?: throw IOException("Unable to open image stream")
        opened.use { input ->
            temp.outputStream().use { output ->
                val copied = input.copyTo(output)
                if (copied <= 0L) throw IOException("Image stream is empty")
            }
        }
        return temp
    }

    private fun decodeWithImageDecoder(source: ImageDecoder.Source, maxDimension: Int): Bitmap =
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val width = info.size.width
            val height = info.size.height
            val longest = max(width, height)
            if (longest > maxDimension && width > 0 && height > 0) {
                val ratio = maxDimension.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (width * ratio).roundToInt().coerceAtLeast(1),
                    (height * ratio).roundToInt().coerceAtLeast(1),
                )
            }
        }

    fun decodeFileScaled(file: File, maxDimension: Int): Bitmap? =
        runCatching { decodeWithImageDecoder(ImageDecoder.createSource(file), maxDimension) }.getOrNull()
            ?: decodeFileWithBitmapFactory(file, maxDimension)

    private fun decodeFileWithBitmapFactory(file: File, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val options = BitmapFactory.Options().apply {
            inSampleSize = WallpaperAssetStore.computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val oriented = applyExifOrientation(decoded, orientation)
        val scaled = scaleDownIfNeeded(oriented, maxDimension)
        if (scaled !== oriented) oriented.recycle()
        if (oriented !== decoded && scaled !== decoded) decoded.recycle()
        return scaled
    }

    fun normalizeToArgb8888Scaled(source: Bitmap, maxDimension: Int): Bitmap {
        val scaled = scaleDownIfNeeded(source, maxDimension)
        val argb = ensureArgb8888Software(scaled)
        if (argb !== scaled && scaled !== source) scaled.recycle()
        return argb
    }

    /** 统一绘制到 sRGB ARGB_8888 软位图，剥离 10-bit / F16 / HARDWARE / Gainmap 以避免编码器失败。 */
    private fun ensureArgb8888Software(bitmap: Bitmap): Bitmap {
        val hasGainmap = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && bitmap.hasGainmap()
        val isSrgb = bitmap.colorSpace == null || bitmap.colorSpace == ColorSpace.get(ColorSpace.Named.SRGB)
        if (bitmap.config == Bitmap.Config.ARGB_8888 && !hasGainmap && isSrgb) return bitmap
        val out = Bitmap.createBitmap(bitmap.width.coerceAtLeast(1), bitmap.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(bitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
