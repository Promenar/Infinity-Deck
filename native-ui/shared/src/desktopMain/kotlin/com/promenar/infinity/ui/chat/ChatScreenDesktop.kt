package com.promenar.infinity.ui.chat

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import com.promenar.infinity.data.generation.TailnetWaitState
import com.promenar.infinity.domain.generation.GenerationPhase
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage
import java.io.File
import java.util.UUID
import javax.imageio.ImageIO

@Composable
internal actual fun BoxScope.PlatformTailnetConnectOverlaySlot(
    wait: TailnetWaitState?,
    onCancel: () -> Unit,
    bottomInset: Dp,
) = Unit

@Composable
internal actual fun rememberCanScheduleExact(): Boolean = true

@Composable
internal actual fun rememberChatPlatformToastFallback(): (String) -> Unit = {}

internal actual fun PlatformChatUri.toImageModel(): Any = resolveDesktopChatFile(value) ?: value

private val CLIPBOARD_IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
private const val MAX_CLIPBOARD_IMAGE_BYTES = 25L * 1024L * 1024L

internal actual fun readPlatformClipboardImages(): List<PlatformChatUri> = runCatching {
    val clipboard = Toolkit.getDefaultToolkit().systemClipboard
    val transferable = clipboard.getContents(null) ?: return@runCatching emptyList()

    // 优先处理 Finder 复制的本地图片文件列表（如 ⌘+C 复制截图文件）。
    if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
        @Suppress("UNCHECKED_CAST")
        val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
        val imageFiles = files.orEmpty()
            .filterIsInstance<File>()
            .filter { file ->
                file.isFile &&
                    file.length() in 1L..MAX_CLIPBOARD_IMAGE_BYTES &&
                    file.extension.lowercase() in CLIPBOARD_IMAGE_EXTENSIONS
            }
            .take(8)
        if (imageFiles.isNotEmpty()) {
            return@runCatching imageFiles.map(::fileToPlatformChatUri)
        }
    }

    // 处理系统剪贴板直接承载的位图（如 macOS 截图到剪贴板 ⌘+Ctrl+Shift+4）。
    if (transferable.isDataFlavorSupported(DataFlavor.imageFlavor)) {
        val awtImage = transferable.getTransferData(DataFlavor.imageFlavor) as? Image ?: return@runCatching emptyList()
        val width = awtImage.getWidth(null)
        val height = awtImage.getHeight(null)
        if (width <= 0 || height <= 0 || width > 8192 || height > 8192) return@runCatching emptyList()
        val buffered = if (awtImage is BufferedImage) {
            awtImage
        } else {
            BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).also { target ->
                val g = target.createGraphics()
                try {
                    g.drawImage(awtImage, 0, 0, null)
                } finally {
                    g.dispose()
                }
            }
        }
        val dir = File(System.getProperty("java.io.tmpdir"), "infinity-clipboard-images").apply { mkdirs() }
        val file = File(dir, "paste-${UUID.randomUUID()}.png")
        if (ImageIO.write(buffered, "png", file) && file.isFile && file.length() > 0L) {
            return@runCatching listOf(fileToPlatformChatUri(file))
        }
    }
    emptyList()
}.getOrDefault(emptyList())

@Composable
internal actual fun PlatformChatPetOverlay(
    islandBounds: Rect,
    phase: GenerationPhase?,
    awaitingApproval: Boolean,
    awaitingAnswer: Boolean,
    contentLength: Int,
    reasoningLength: Int,
    modelId: String?,
    toolName: String?,
    sessionId: String?,
    emptySession: Boolean,
    sessionTitle: String?,
    modelName: String?,
    outputChars: Int,
    startedAt: Long?,
    question: String?,
) = Unit
