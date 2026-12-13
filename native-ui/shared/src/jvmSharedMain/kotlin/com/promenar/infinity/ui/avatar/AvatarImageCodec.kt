package com.promenar.infinity.ui.avatar

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.promenar.infinity.platform.LegacyImageUri
import java.io.File

/** 平台头像预览位图句柄：Android 侧类型别名至 android.graphics.Bitmap，桌面侧封装 Skia Bitmap。 */
expect class PlatformAvatarBitmap

internal expect fun PlatformAvatarBitmap.toComposeImageBitmap(): ImageBitmap
internal expect fun PlatformAvatarBitmap.hasAlphaChannel(): Boolean
internal expect fun PlatformAvatarBitmap.release()

/** 按仿射矩阵把预览位图绘制到裁剪画布，供取景区与多尺寸实时预览共用。 */
internal expect fun DrawScope.drawAvatarTransformedBitmap(bitmap: ImageBitmap, transform: AvatarAffine)

internal expect fun avatarFileImageUri(file: File): LegacyImageUri
internal expect fun avatarParseImageUri(raw: String): LegacyImageUri
internal expect fun avatarFileFromImageUri(uri: LegacyImageUri?): File?

/** 编辑器使用的源图：原始像素尺寸、EXIF 方向，以及按长边上限采样后的显示位图。 */
internal class AvatarSourceImage(
    val uri: LegacyImageUri,
    val geometry: AvatarCropGeometry,
    val preview: PlatformAvatarBitmap,
) {
    fun toEditorImage(): AvatarEditorImage = AvatarEditorImage(preview.toComposeImageBitmap(), geometry)
}

/** 头像编辑器使用的跨平台读写端口：Android 走 ContentResolver，桌面端走本地文件。 */
internal interface AvatarImagePlatformIO {
    fun load(source: LegacyImageUri, cropAspectRatio: Float = 1f): AvatarSourceImage

    fun exportCropped(
        source: AvatarSourceImage,
        state: AvatarCropState,
        destination: LegacyImageUri,
        outputWidth: Int,
        outputHeight: Int,
        preserveAlphaPng: Boolean,
    )

    fun export(source: AvatarSourceImage, state: AvatarCropState, destination: LegacyImageUri) =
        exportCropped(
            source = source,
            state = state,
            destination = destination,
            outputWidth = AvatarCropGeometry.OUTPUT_SIZE,
            outputHeight = AvatarCropGeometry.OUTPUT_SIZE,
            preserveAlphaPng = false,
        )
}

/** 头像源图解码与输出。所有方法都会阻塞，调用方负责放到 IO 线程。 */
internal expect object AvatarImageCodec {
    fun hasAlpha(source: AvatarSourceImage): Boolean

    fun loadFile(file: File, cropAspectRatio: Float = 1f): AvatarSourceImage

    fun exportFile(
        source: AvatarSourceImage,
        state: AvatarCropState,
        destination: File,
        outputWidth: Int = AvatarCropGeometry.OUTPUT_SIZE,
        outputHeight: Int = AvatarCropGeometry.OUTPUT_SIZE,
        preserveAlphaPng: Boolean = false,
    )
}
