package com.promenar.infinity.ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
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
    return remember(uiActions, noticeController) {
        DesktopImageLightboxDefaultActions(uiActions, noticeController)
    }
}

private class DesktopImageLightboxDefaultActions(
    private val uiActions: PlatformUiActions,
    private val noticeController: InfinityNoticeController?,
) : PlatformImageLightboxDefaultActions {
    override suspend fun saveImage(imageUrl: String, feedback: LightboxDefaultFeedback) {
        val pngBytes = withContext(Dispatchers.IO) { loadDesktopImagePngBytes(imageUrl) }
        if (pngBytes == null) {
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.loadFailed)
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
            noticeController?.show(InfinityNoticeSeverity.SUCCESS, feedback.savedToPhotos)
        } else {
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.saveFailed)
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
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.loadFailed)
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
            noticeController?.show(InfinityNoticeSeverity.ERROR, feedback.shareFailed)
        }
    }

    override suspend fun setAsWallpaper(model: Any, dark: Boolean, successMessage: String, failureMessage: String) {
        // 桌面端壁纸设置由调用方注入 onSetAsWallpaper 回调接入主题仓储；未提供时静默提示不可用。
        noticeController?.show(InfinityNoticeSeverity.WARNING, failureMessage)
    }
}

private val desktopLightboxHttpClient by lazy { OkHttpClient() }

private fun resolveLocalImageFile(source: String): File? {
    val trimmed = source.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("file://")) {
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
