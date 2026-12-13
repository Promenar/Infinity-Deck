package com.promenar.infinity.ui.avatar

import androidx.compose.runtime.Composable
import com.promenar.infinity.platform.LegacyImageUri
import java.io.File
import java.util.UUID

internal class AvatarCropLauncher internal constructor(
    private val launchPicker: () -> Unit,
) {
    fun launch() = launchPicker()
}

internal class AvatarDirectCropLauncher internal constructor(
    private val launchWithSource: (LegacyImageUri) -> Unit,
) {
    fun launch(source: LegacyImageUri) = launchWithSource(source)
}

/** 直接以指定源图 Uri 启动 1:1 圆形头像裁切器（例如从已有角色立绘取景头像）。 */
@Composable
internal expect fun rememberAvatarCropFromUriLauncher(
    onCropped: (LegacyImageUri) -> Unit,
    onFailure: () -> Unit = {},
): AvatarDirectCropLauncher

/** Agent 与用户头像共用同一选择、圆形取景、实时预览和方形输出合同。 */
@Composable
internal expect fun rememberAvatarCropLauncher(
    onCropped: (LegacyImageUri) -> Unit,
    onFailure: () -> Unit = {},
): AvatarCropLauncher

internal object AvatarCropFiles {
    private const val DIRECTORY = "avatar-crops"

    fun createDestinationFile(cacheDirectory: File): File {
        val directory = File(cacheDirectory, DIRECTORY)
        check(directory.exists() || directory.mkdirs()) { "无法创建头像裁剪缓存目录" }
        directory.listFiles()
            ?.filter { it.isFile && System.currentTimeMillis() - it.lastModified() > MAX_AGE_MILLIS }
            ?.forEach(File::delete)
        return File(directory, "crop-${UUID.randomUUID()}.jpg")
    }

    fun createDestination(cacheDirectory: File): LegacyImageUri =
        avatarFileImageUri(createDestinationFile(cacheDirectory))

    fun deleteFileIfOwned(cacheDirectory: File, file: File?) {
        if (file == null) return
        val expectedParent = File(cacheDirectory, DIRECTORY)
        val owned = runCatching {
            file.canonicalFile.parentFile == expectedParent.canonicalFile
        }.getOrDefault(false)
        if (owned) file.delete()
    }

    fun deleteIfOwned(cacheDirectory: File, uri: LegacyImageUri?) {
        deleteFileIfOwned(cacheDirectory, avatarFileFromImageUri(uri))
    }

    private const val MAX_AGE_MILLIS = 24L * 60L * 60L * 1000L
}
