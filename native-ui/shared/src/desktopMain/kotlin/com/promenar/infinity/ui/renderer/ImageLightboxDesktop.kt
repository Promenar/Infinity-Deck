package com.promenar.infinity.ui.renderer

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig
import java.io.File
import java.net.URI
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

@Composable
internal actual fun rememberPlatformImageLightboxDefaultActions(): PlatformImageLightboxDefaultActions {
    val uiActions = LocalPlatformUiActions.current
    val noticeController = LocalInfinityNoticeController.current
    val wallpaperTarget = LocalLightboxWallpaperTarget.current
    return remember(uiActions, noticeController, wallpaperTarget) {
        DesktopImageLightboxDefaultActions(uiActions, noticeController, wallpaperTarget)
    }
}

private class DesktopImageLightboxDefaultActions(
    private val uiActions: PlatformUiActions,
    private val noticeController: InfinityNoticeController?,
    private val wallpaperTarget: LightboxWallpaperTarget?,
) : PlatformImageLightboxDefaultActions {
    override val canSetAsWallpaper: Boolean get() = wallpaperTarget != null

    override suspend fun saveImage(imageUrl: String, feedback: LightboxDefaultFeedback) {
        val pngBytes = withContext(Dispatchers.IO) { loadDesktopImagePngBytes(imageUrl) }
        if (pngBytes == null) {
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.loadFailed, source = InfinityNoticeSource.MEDIA)
            return
        }
        val targetPath = withContext(Dispatchers.IO) {
            uiActions.saveFile("infinity_${System.currentTimeMillis()}.png", "image/png")
        } ?: return
        val saved = withContext(Dispatchers.IO) {
            runCatching {
                val target = File(targetPath)
                target.parentFile?.mkdirs()
                target.writeBytes(pngBytes)
                true
            }.getOrDefault(false)
        }
        if (saved) {
            noticeController?.show(InfinityNoticeSeverity.SUCCESS, feedback.savedToPhotos, source = InfinityNoticeSource.MEDIA)
        } else {
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.saveFailed, source = InfinityNoticeSource.MEDIA)
        }
    }

    override suspend fun shareImage(imageUrl: String, feedback: LightboxDefaultFeedback) {
        val localFile = resolveLocalImageFile(imageUrl)
        if (localFile != null && uiActions.revealInFileManager(localFile.absolutePath)) return
        if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
            if (!uiActions.shareText(imageUrl, feedback.shareChooserTitle)) {
                uiActions.copyToClipboard(imageUrl)
            }
            return
        }
        val pngBytes = withContext(Dispatchers.IO) { loadDesktopImagePngBytes(imageUrl) }
        if (pngBytes == null) {
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.loadFailed, source = InfinityNoticeSource.MEDIA)
            return
        }
        val revealed = withContext(Dispatchers.IO) {
            runCatching {
                val staged = File.createTempFile("infinity_share_", ".png")
                staged.writeBytes(pngBytes)
                uiActions.revealInFileManager(staged.absolutePath)
            }.getOrDefault(false)
        }
        if (!revealed) {
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.shareFailed, source = InfinityNoticeSource.MEDIA)
        }
    }

    override suspend fun setAsWallpaper(model: Any, dark: Boolean, successMessage: String, failureMessage: String) {
        val target = wallpaperTarget
        if (target == null) {
            noticeController?.show(InfinityNoticeSeverity.WARNING, failureMessage, source = InfinityNoticeSource.MEDIA)
            return
        }
        val prepared = withContext(Dispatchers.IO) { prepareWallpaperSourceFile(model) }
        if (prepared == null) {
            noticeController?.show(InfinityNoticeSeverity.ERROR, failureMessage, source = InfinityNoticeSource.MEDIA)
            return
        }
        val imported = try {
            target.wallpaperAssetStore.importFromFile(prepared.file)
        } finally {
            if (prepared.deleteAfter) runCatching { prepared.file.delete() }
        }
        imported.onSuccess { result ->
            val config = ChatWallpaperConfig.forImportedImage(
                fileName = result.fileName,
                extractedAccentArgb = result.extractedAccentArgb,
                dark = dark,
            )
            target.themePreferenceStore.setWallpaper(config)
            target.wallpaperAssetStore.resolveDisplayFile(result.fileName, config.clampedBlurDp)
            target.wallpaperAssetStore.enforceLibraryLimit(keepFileName = result.fileName)
            noticeController?.show(InfinityNoticeSeverity.SUCCESS, successMessage, source = InfinityNoticeSource.MEDIA)
        }.onFailure {
            noticeController?.show(InfinityNoticeSeverity.ERROR, failureMessage, source = InfinityNoticeSource.MEDIA)
        }
    }
}

private data class PreparedWallpaperFile(
    val file: File,
    val deleteAfter: Boolean,
)

private fun prepareWallpaperSourceFile(model: Any): PreparedWallpaperFile? {
    when (model) {
        is File -> return model.takeIf(File::isFile)?.let { PreparedWallpaperFile(it, deleteAfter = false) }
        is ByteArray -> {
            if (model.isEmpty()) return null
            return writeTemporaryWallpaperBytes(model, suffix = ".img")
        }
    }
    val text = model.toString()
    resolveLocalImageFile(text)?.let { return PreparedWallpaperFile(it, deleteAfter = false) }
    val bytes = loadDesktopImagePngBytes(text) ?: return null
    return writeTemporaryWallpaperBytes(bytes, suffix = ".png")
}

private fun writeTemporaryWallpaperBytes(bytes: ByteArray, suffix: String): PreparedWallpaperFile? {
    var staged: File? = null
    return try {
        val file = File.createTempFile("infinity_wallpaper_", suffix)
        staged = file
        file.writeBytes(bytes)
        PreparedWallpaperFile(file, deleteAfter = true)
    } catch (cancelled: CancellationException) {
        staged?.delete()
        throw cancelled
    } catch (_: Exception) {
        staged?.delete()
        null
    }
}

private val desktopLightboxHttpClient by lazy { OkHttpClient() }

private fun resolveLocalImageFile(source: String): File? {
    val trimmed = source.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("file:", ignoreCase = true)) {
        return runCatching { File(URI(trimmed)) }.getOrNull()?.takeIf(File::isFile)
    }
    return File(trimmed).takeIf(File::isFile)
}

private fun loadDesktopImagePngBytes(source: String): ByteArray? {
    val raw = try {
        resolveLocalImageFile(source)?.readBytes()
            ?: when {
                source.startsWith("data:image/", ignoreCase = true) -> {
                    val comma = source.indexOf(',')
                    if (comma < 0) null
                    else if (source.substring(0, comma).contains(";base64", ignoreCase = true)) {
                        Base64.getDecoder().decode(source.substring(comma + 1))
                    } else null
                }
                source.startsWith("http://", ignoreCase = true) || source.startsWith("https://", ignoreCase = true) -> {
                    desktopLightboxHttpClient.newCall(Request.Builder().url(source).build()).execute().use { response ->
                        if (response.isSuccessful) response.body?.bytes() else null
                    }
                }
                else -> null
            }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    } ?: return null

    return runCatching {
        Image.makeFromEncoded(raw).use { image ->
            image.encodeToData(EncodedImageFormat.PNG, 100)?.use { it.bytes }
        }
    }.getOrNull() ?: raw
}
