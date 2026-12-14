package com.promenar.infinity.ui.sync

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.promenar.infinity.desktop.nativebridge.MacQrCameraBridge
import java.awt.Graphics2D
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface DesktopQrDecodeOutcome {
    data class Decoded(val payload: String) : DesktopQrDecodeOutcome
    data object NotFound : DesktopQrDecodeOutcome
    data object EmptyClipboard : DesktopQrDecodeOutcome
}

/**
 * 桌面端多源二维码识别器：
 * - 优先使用内置 ZXing（`HybridBinarizer` + `GlobalHistogramBinarizer` + `TRY_HARDER`）解码；
 * - 若图片为 macOS HEIC、屏幕摩尔纹或低对比度照片，无缝补位调用 macOS 原生 Apple Vision (`VNDetectBarcodesRequest`)；
 * - 支持本地图片文件、剪贴板截图（`⌘⌃⇧4` / 微信 / 预览复制的图片）、剪贴板文件列表与剪贴板配对链接文本。
 */
internal object DesktopSyncQrDecoder {
    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    suspend fun decodeFromFile(file: File): DesktopQrDecodeOutcome = withContext(Dispatchers.IO) {
        if (!file.isFile || !file.canRead()) return@withContext DesktopQrDecodeOutcome.NotFound
        val zxing = runCatching {
            val image = ImageIO.read(file) ?: return@runCatching null
            decodeBufferedImageWithZxing(image)
        }.getOrNull()
        if (!zxing.isNullOrBlank()) return@withContext DesktopQrDecodeOutcome.Decoded(zxing)

        val vision = if (MacQrCameraBridge.load()) {
            runCatching { MacQrCameraBridge.decodeQrFromImageFile(file.absolutePath) }.getOrNull()
        } else {
            null
        }
        if (!vision.isNullOrBlank()) DesktopQrDecodeOutcome.Decoded(vision) else DesktopQrDecodeOutcome.NotFound
    }

    fun decodeFromBufferedImage(image: BufferedImage): DesktopQrDecodeOutcome {
        val zxing = decodeBufferedImageWithZxing(image)
        if (!zxing.isNullOrBlank()) return DesktopQrDecodeOutcome.Decoded(zxing)
        if (MacQrCameraBridge.load()) {
            val pngBytes = runCatching {
                ByteArrayOutputStream().use { out ->
                    ImageIO.write(image, "png", out)
                    out.toByteArray()
                }
            }.getOrNull()
            if (pngBytes != null && pngBytes.isNotEmpty()) {
                val vision = runCatching { MacQrCameraBridge.decodeQrFromImageBytes(pngBytes) }.getOrNull()
                if (!vision.isNullOrBlank()) return DesktopQrDecodeOutcome.Decoded(vision)
            }
        }
        return DesktopQrDecodeOutcome.NotFound
    }

    suspend fun decodeFromClipboard(): DesktopQrDecodeOutcome = withContext(Dispatchers.IO) {
        val transferable = runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.getContents(null)
        }.getOrNull() ?: return@withContext DesktopQrDecodeOutcome.EmptyClipboard

        // 1. 优先识别剪贴板图片（macOS 截图 / 复制图片）
        if (transferable.isDataFlavorSupported(DataFlavor.imageFlavor)) {
            val awtImage = runCatching { transferable.getTransferData(DataFlavor.imageFlavor) as? Image }.getOrNull()
            if (awtImage != null) {
                val buffered = toBufferedImage(awtImage)
                if (buffered != null) {
                    return@withContext decodeFromBufferedImage(buffered)
                }
            }
        }

        // 2. 识别 Finder 复制的图片文件列表
        if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            @Suppress("UNCHECKED_CAST")
            val files = runCatching { transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File> }.getOrNull()
            val firstFile = files?.firstOrNull { it.isFile }
            if (firstFile != null) {
                return@withContext decodeFromFile(firstFile)
            }
        }

        // 3. 兼容剪贴板直接复制的配对文本链接
        if (transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
            val text = runCatching { transferable.getTransferData(DataFlavor.stringFlavor) as? String }
                .getOrNull()?.trim().orEmpty()
            if (text.startsWith("infinitydeck://sync/")) {
                return@withContext DesktopQrDecodeOutcome.Decoded(text)
            }
        }

        DesktopQrDecodeOutcome.EmptyClipboard
    }

    internal fun decodeBufferedImageWithZxing(image: BufferedImage): String? {
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        image.getRGB(0, 0, width, height, pixels, 0, width)
        val source: LuminanceSource = RGBLuminanceSource(width, height, pixels)
        val reader = QRCodeReader()
        val hybrid = runCatching { reader.decode(BinaryBitmap(HybridBinarizer(source)), decodeHints).text }.getOrNull()
        if (!hybrid.isNullOrBlank()) return hybrid
        reader.reset()
        return runCatching { reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), decodeHints).text }.getOrNull()
    }

    private fun toBufferedImage(image: Image): BufferedImage? {
        if (image is BufferedImage) return image
        val width = image.getWidth(null)
        val height = image.getHeight(null)
        if (width <= 0 || height <= 0) return null
        val buffered = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val graphics: Graphics2D = buffered.createGraphics()
        try {
            graphics.drawImage(image, 0, 0, null)
        } finally {
            graphics.dispose()
        }
        return buffered
    }
}
