package com.promenar.infinity.ui.renderer

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeController
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.toBitmap
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberPlatformImageLightboxDefaultActions(): PlatformImageLightboxDefaultActions {
    val context = LocalContext.current
    val notices = LocalInfinityNoticeController.current
    return remember(context, notices) { AndroidImageLightboxDefaultActions(context, notices) }
}

private class AndroidImageLightboxDefaultActions(
    private val context: Context,
    private val notices: InfinityNoticeController?,
) : PlatformImageLightboxDefaultActions {
    override val canSetAsWallpaper: Boolean = true

    override suspend fun saveImage(imageUrl: String, feedback: LightboxDefaultFeedback) {
        saveImageToGallery(context, notices, imageUrl, feedback)
    }

    override suspend fun shareImage(imageUrl: String, feedback: LightboxDefaultFeedback) {
        shareImage(context, notices, imageUrl, feedback)
    }

    override suspend fun setAsWallpaper(model: Any, dark: Boolean, successMessage: String, failureMessage: String) {
        applyLightboxImageAsWallpaper(
            context = context,
            notices = notices,
            model = model,
            dark = dark,
            successMessage = successMessage,
            failureMessage = failureMessage,
        )
    }
}

private const val WALLPAPER_MAX_DECODE_DIMENSION_PX = 4096

private suspend fun loadImageBitmap(
    context: Context,
    model: Any,
    maxDimensionPx: Int? = null,
): Bitmap? {
    return withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val loader = SingletonImageLoader.get(appContext)
            val request = ImageRequest.Builder(appContext)
                .data(model)
                .allowHardware(false)
                // 导出与导入返回独立位图并由调用方主动 recycle，绕过共享内存缓存避免回收命中缓存的位图。
                .memoryCachePolicy(CachePolicy.DISABLED)
                .apply {
                    if (maxDimensionPx != null) {
                        size(Size(maxDimensionPx, maxDimensionPx))
                        scale(Scale.FIT)
                        precision(Precision.INEXACT)
                    }
                }
                .build()
            val result = loader.execute(request)
            result.image?.toBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

private suspend fun applyLightboxImageAsWallpaper(
    context: Context,
    notices: InfinityNoticeController?,
    model: Any,
    dark: Boolean,
    successMessage: String,
    failureMessage: String,
) {
    val app = context.applicationContext as? InfinityApplication
    val bitmap = loadImageBitmap(context, model, maxDimensionPx = WALLPAPER_MAX_DECODE_DIMENSION_PX)
    if (app == null || bitmap == null) {
        withContext(Dispatchers.Main) {
            notices?.show(InfinityNoticeSeverity.ERROR, failureMessage, source = InfinityNoticeSource.MEDIA)
        }
        return
    }
    val imported = try {
        app.wallpaperAssetStore.importFromBitmap(bitmap)
    } finally {
        bitmap.recycle()
    }
    imported.onSuccess { result ->
        val config = ChatWallpaperConfig.forImportedImage(
            fileName = result.fileName,
            extractedAccentArgb = result.extractedAccentArgb,
            dark = dark,
        )
        app.themePreferenceStore.setWallpaper(config)
        app.wallpaperAssetStore.resolveDisplayFile(result.fileName, config.clampedBlurDp)
        app.wallpaperAssetStore.enforceLibraryLimit(keepFileName = result.fileName)
        withContext(Dispatchers.Main) {
            notices?.show(InfinityNoticeSeverity.SUCCESS, successMessage, source = InfinityNoticeSource.MEDIA)
        }
    }.onFailure {
        withContext(Dispatchers.Main) {
            notices?.show(InfinityNoticeSeverity.ERROR, failureMessage, source = InfinityNoticeSource.MEDIA)
        }
    }
}

private suspend fun saveImageToGallery(
    context: Context,
    notices: InfinityNoticeController?,
    imageUrl: String,
    feedback: LightboxDefaultFeedback,
) {
    val bitmap = loadImageBitmap(context, imageUrl)
    if (bitmap == null) {
        withContext(Dispatchers.Main) {
            notices?.show(InfinityNoticeSeverity.ERROR, feedback.loadFailed, source = InfinityNoticeSource.MEDIA)
        }
        return
    }

    withContext(Dispatchers.IO) {
        try {
            val filename = "infinity_${System.currentTimeMillis()}.png"
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/Infinity Deck",
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

            if (uri != null) {
                resolver.openOutputStream(uri)?.use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }
                withContext(Dispatchers.Main) {
                    notices?.show(InfinityNoticeSeverity.SUCCESS, feedback.savedToPhotos, source = InfinityNoticeSource.MEDIA)
                }
            } else {
                withContext(Dispatchers.Main) {
                    notices?.show(InfinityNoticeSeverity.ERROR, feedback.saveFailed, source = InfinityNoticeSource.MEDIA)
                }
            }
        } finally {
            bitmap.recycle()
        }
    }
}

private suspend fun shareImage(
    context: Context,
    notices: InfinityNoticeController?,
    imageUrl: String,
    feedback: LightboxDefaultFeedback,
) {
    val bitmap = loadImageBitmap(context, imageUrl)
    if (bitmap == null) {
        withContext(Dispatchers.Main) {
            notices?.show(InfinityNoticeSeverity.ERROR, feedback.loadFailed, source = InfinityNoticeSource.MEDIA)
        }
        return
    }

    withContext(Dispatchers.IO) {
        try {
            val filename = "infinity_share_${System.currentTimeMillis()}.png"
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/Infinity Deck",
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

            if (uri != null) {
                resolver.openOutputStream(uri)?.use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(
                        Intent.createChooser(shareIntent, feedback.shareChooserTitle)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            } else {
                withContext(Dispatchers.Main) {
                    notices?.show(InfinityNoticeSeverity.ERROR, feedback.shareFailed, source = InfinityNoticeSource.MEDIA)
                }
            }
        } finally {
            bitmap.recycle()
        }
    }
}
