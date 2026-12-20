package com.promenar.infinity.desktop.dragdrop

import java.awt.Graphics2D
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.image.BufferedImage
import java.awt.image.MultiResolutionImage
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.Reader
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.UUID
import javax.imageio.ImageIO
import javax.swing.ImageIcon

/**
 * macOS / JVM 桌面端统一剪贴板与原生拖放载荷解包器：
 * - 同时覆盖 Finder 文件列表、`text/uri-list`（String/Reader/InputStream）、`file://` URL、`DataFlavor.imageFlavor`
 *   （含 macOS Retina `MultiResolutionImage` / `CImage` 同步解包）与常见图片字节流（PNG/JPEG/WebP/GIF/BMP/TIFF）；
 * - 供 `DesktopWindowDropTarget`、聊天输入框 `⌘V` 与右键菜单「粘贴」共享，避免多套实现分裂。
 */
internal object DesktopTransferableExtractor {
    private val URI_LIST_STRING_FLAVOR: DataFlavor? = runCatching {
        DataFlavor("text/uri-list;class=java.lang.String")
    }.getOrNull()

    private val JAVA_URL_FLAVOR: DataFlavor? = runCatching {
        DataFlavor("application/x-java-url;class=java.net.URL")
    }.getOrNull()

    private val CLIPBOARD_IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "tif", "tiff")
    private const val MAX_CLIPBOARD_IMAGE_BYTES = 25L * 1024L * 1024L
    private const val MAX_CLIPBOARD_IMAGE_COUNT = 8
    private const val MAX_DROP_IMAGE_DIMENSION = 8192
    private const val TEMP_IMAGE_STALE_MS = 24L * 60L * 60L * 1000L

    private val DIRECT_COPY_IMAGE_MIME_TO_EXT = mapOf(
        "image/png" to "png",
        "image/jpeg" to "jpg",
        "image/jpg" to "jpg",
        "image/webp" to "webp",
        "image/gif" to "gif",
        "image/bmp" to "bmp",
    )

    private val DECODABLE_IMAGE_MIMES = DIRECT_COPY_IMAGE_MIME_TO_EXT.keys + setOf(
        "image/tiff",
        "image/x-tiff",
        "image/pict",
        "image/x-pict",
    )

    fun currentSystemClipboardTransferable(): Transferable? = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard?.getContents(null)
    }.getOrNull()

    /** 当前载荷是否可能承载可拖入的文件、URI 列表或图片位图/流。 */
    fun supportsDropFlavors(flavors: Array<DataFlavor>?): Boolean {
        val list = flavors ?: return false
        if (list.isEmpty()) return false
        return list.any { flavor ->
            flavor.equals(DataFlavor.javaFileListFlavor) ||
                flavor.equals(DataFlavor.imageFlavor) ||
                isUriListFlavor(flavor) ||
                isJavaUrlFlavor(flavor) ||
                isImageStreamFlavor(flavor)
        }
    }

    /** 兼容仅能按单个 DataFlavor 查询的环境（如部分测试桩或拖放事件）。 */
    fun supportsDropFlavorCheck(
        flavors: Array<DataFlavor>? = null,
        check: (DataFlavor) -> Boolean,
    ): Boolean {
        if (supportsDropFlavors(flavors)) return true
        if (runCatching { check(DataFlavor.javaFileListFlavor) }.getOrDefault(false)) return true
        val uriFlavor = URI_LIST_STRING_FLAVOR
        if (uriFlavor != null && runCatching { check(uriFlavor) }.getOrDefault(false)) return true
        val urlFlavor = JAVA_URL_FLAVOR
        if (urlFlavor != null && runCatching { check(urlFlavor) }.getOrDefault(false)) return true
        if (runCatching { check(DataFlavor.imageFlavor) }.getOrDefault(false)) return true
        return false
    }

    fun hasImageFlavor(
        flavors: Array<DataFlavor>? = null,
        check: ((DataFlavor) -> Boolean)? = null,
    ): Boolean {
        if (flavors != null && flavors.any { it.equals(DataFlavor.imageFlavor) || isImageStreamFlavor(it) }) {
            return true
        }
        return check != null && runCatching { check(DataFlavor.imageFlavor) }.getOrDefault(false)
    }

    /** 仅提取文件列表 / `file://` URI 列表，不触碰位图落盘（适合拖拽悬停预读）。 */
    fun extractFileListOnly(transferable: Transferable): List<File> {
        if (runCatching { transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) }.getOrDefault(false)) {
            @Suppress("UNCHECKED_CAST")
            val rawList = runCatching { transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*> }.getOrNull()
            val files = rawList.orEmpty().filterIsInstance<File>()
            if (files.isNotEmpty()) return files.distinct()
        }

        val flavors = runCatching { transferable.transferDataFlavors }.getOrNull().orEmpty()
        for (flavor in flavors) {
            if (!isUriListFlavor(flavor)) continue
            val raw = readTextFromFlavor(transferable, flavor) ?: continue
            val parsed = parseUriListFiles(raw)
            if (parsed.isNotEmpty()) return parsed.distinct()
        }

        val uriStringFlavor = URI_LIST_STRING_FLAVOR
        if (uriStringFlavor != null && runCatching { transferable.isDataFlavorSupported(uriStringFlavor) }.getOrDefault(false)) {
            val raw = runCatching { transferable.getTransferData(uriStringFlavor) as? String }.getOrNull()
            val parsed = parseUriListFiles(raw.orEmpty())
            if (parsed.isNotEmpty()) return parsed.distinct()
        }

        for (flavor in flavors) {
            if (!isJavaUrlFlavor(flavor)) continue
            val url = runCatching { transferable.getTransferData(flavor) as? URL }.getOrNull() ?: continue
            val file = parseSingleFileUri(url.toString())
            if (file != null) return listOf(file)
        }

        if (runCatching { transferable.isDataFlavorSupported(DataFlavor.stringFlavor) }.getOrDefault(false)) {
            val text = runCatching { transferable.getTransferData(DataFlavor.stringFlavor) as? String }.getOrNull()
            if (!text.isNullOrBlank()) {
                val parsed = parseUriListFiles(text)
                if (parsed.isNotEmpty()) return parsed.distinct()
            }
        }

        return emptyList()
    }

    /** 提取拖放松手后的最终文件列表（文件列表 -> `file://` URI -> 位图/图片流落盘临时文件）。 */
    fun extractDroppedFiles(
        transferable: Transferable,
        tempDirName: String = "infinity-drop-images",
    ): List<File> {
        val fileList = extractFileListOnly(transferable)
        if (fileList.isNotEmpty()) return fileList

        val imageFile = extractImageFlavorToTempFile(transferable, tempDirName, prefix = "drop")
        if (imageFile != null) return listOf(imageFile)

        return emptyList()
    }

    /** 剪贴板是否包含可作为图片附件粘贴的内容（图片文件列表、位图或图片流）。 */
    fun hasClipboardImages(transferable: Transferable? = currentSystemClipboardTransferable()): Boolean {
        val t = transferable ?: return false
        val files = extractFileListOnly(t)
        if (files.any(::isValidClipboardImageFile)) return true
        val flavors = runCatching { t.transferDataFlavors }.getOrNull()
        return hasImageFlavor(flavors) { flavor ->
            runCatching { t.isDataFlavorSupported(flavor) }.getOrDefault(false)
        }
    }

    /** 从系统剪贴板或指定 [Transferable] 提取可粘贴图片文件列表（与 `⌘V` 和右键粘贴共享）。 */
    fun extractClipboardImageFiles(
        transferable: Transferable? = currentSystemClipboardTransferable(),
        tempDirName: String = "infinity-clipboard-images",
    ): List<File> {
        val t = transferable ?: return emptyList()
        val imageFiles = extractFileListOnly(t)
            .filter(::isValidClipboardImageFile)
            .take(MAX_CLIPBOARD_IMAGE_COUNT)
        if (imageFiles.isNotEmpty()) return imageFiles

        val imageFile = extractImageFlavorToTempFile(t, tempDirName, prefix = "paste")
        return if (imageFile != null) listOf(imageFile) else emptyList()
    }

    /** 剪贴板是否包含可粘贴的纯文本内容（覆盖 `stringFlavor` 与外部应用 `text/plain` 字符流）。 */
    fun hasClipboardText(transferable: Transferable? = currentSystemClipboardTransferable()): Boolean {
        val t = transferable ?: return false
        if (runCatching { t.isDataFlavorSupported(DataFlavor.stringFlavor) }.getOrDefault(false)) return true
        val flavors = runCatching { t.transferDataFlavors }.getOrNull() ?: return false
        val best = runCatching { DataFlavor.selectBestTextFlavor(flavors) }.getOrNull() ?: return false
        return best.primaryType.equals("text", ignoreCase = true) && !best.subType.equals("uri-list", ignoreCase = true)
    }

    /** 从系统剪贴板或指定 [Transferable] 读取纯文本（优先 `stringFlavor`，回退 `selectBestTextFlavor`）。 */
    fun readClipboardPlainText(transferable: Transferable? = currentSystemClipboardTransferable()): String? {
        val t = transferable ?: return null
        if (runCatching { t.isDataFlavorSupported(DataFlavor.stringFlavor) }.getOrDefault(false)) {
            val direct = runCatching { t.getTransferData(DataFlavor.stringFlavor) as? String }.getOrNull()
            if (!direct.isNullOrEmpty()) return direct
        }
        val flavors = runCatching { t.transferDataFlavors }.getOrNull() ?: return null
        val best = runCatching { DataFlavor.selectBestTextFlavor(flavors) }.getOrNull() ?: return null
        if (best.subType.equals("uri-list", ignoreCase = true)) return null
        return runCatching {
            best.getReaderForText(t)?.use { reader -> reader.readText() }
        }.getOrNull()?.takeIf { it.isNotEmpty() }
            ?: readTextFromFlavor(t, best)?.takeIf { it.isNotEmpty() }
    }

    fun hasSystemClipboardPasteableContent(allowImages: Boolean): Boolean {
        val t = currentSystemClipboardTransferable() ?: return false
        if (allowImages && hasClipboardImages(t)) return true
        return hasClipboardText(t)
    }

    internal fun parseUriListFiles(raw: String): List<File> = raw
        .lineSequence()
        .map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull(::parseSingleFileUri)
        .toList()

    private fun parseSingleFileUri(line: String): File? {
        val uri = runCatching { URI(line) }.getOrNull() ?: return null
        if (!uri.scheme.equals("file", ignoreCase = true) || uri.isOpaque) return null
        return runCatching { File(uri) }.getOrNull()
    }

    private fun isValidClipboardImageFile(file: File): Boolean =
        file.isFile &&
            file.length() in 1L..MAX_CLIPBOARD_IMAGE_BYTES &&
            file.extension.lowercase() in CLIPBOARD_IMAGE_EXTENSIONS

    private fun isUriListFlavor(flavor: DataFlavor): Boolean =
        flavor.primaryType.equals("text", ignoreCase = true) &&
            flavor.subType.equals("uri-list", ignoreCase = true)

    private fun isJavaUrlFlavor(flavor: DataFlavor): Boolean =
        URL::class.java.isAssignableFrom(flavor.representationClass) ||
            (flavor.primaryType.equals("application", ignoreCase = true) &&
                flavor.subType.equals("x-java-url", ignoreCase = true))

    private fun isImageStreamFlavor(flavor: DataFlavor): Boolean {
        if (!flavor.primaryType.equals("image", ignoreCase = true)) return false
        val mime = "${flavor.primaryType.lowercase()}/${flavor.subType.lowercase()}"
        if (mime !in DECODABLE_IMAGE_MIMES) return false
        val rep = flavor.representationClass
        return InputStream::class.java.isAssignableFrom(rep) ||
            ByteArray::class.java.isAssignableFrom(rep) ||
            ByteBuffer::class.java.isAssignableFrom(rep)
    }

    private fun readTextFromFlavor(transferable: Transferable, flavor: DataFlavor): String? = runCatching {
        val data = transferable.getTransferData(flavor) ?: return@runCatching null
        when (data) {
            is String -> data
            is Reader -> data.use { it.readText() }
            is InputStream -> data.use { stream ->
                val charsetName = flavor.getParameter("charset")
                val charset = runCatching { if (charsetName != null) java.nio.charset.Charset.forName(charsetName) else StandardCharsets.UTF_8 }
                    .getOrDefault(StandardCharsets.UTF_8)
                stream.readBytes().toString(charset)
            }
            is ByteBuffer -> {
                val dup = data.duplicate()
                val bytes = ByteArray(dup.remaining())
                dup.get(bytes)
                bytes.toString(StandardCharsets.UTF_8)
            }
            else -> null
        }
    }.getOrNull()

    private fun extractImageFlavorToTempFile(
        transferable: Transferable,
        tempDirName: String,
        prefix: String,
    ): File? {
        // 1. 优先尝试原生图片字节流（如浏览器/微信/截图提供的 image/png、image/jpeg、image/tiff）。
        val flavors = runCatching { transferable.transferDataFlavors }.getOrNull().orEmpty()
        val orderedImageFlavors = flavors
            .filter(::isImageStreamFlavor)
            .sortedBy { flavor ->
                when (flavor.subType.lowercase()) {
                    "png" -> 0
                    "webp" -> 1
                    "jpeg", "jpg" -> 2
                    "gif" -> 3
                    "tiff", "x-tiff" -> 4
                    else -> 5
                }
            }
        for (flavor in orderedImageFlavors) {
            val bytes = readBytesFromFlavor(transferable, flavor) ?: continue
            if (bytes.isEmpty() || bytes.size.toLong() > MAX_CLIPBOARD_IMAGE_BYTES) continue
            val mime = "${flavor.primaryType.lowercase()}/${flavor.subType.lowercase()}"
            val directExt = DIRECT_COPY_IMAGE_MIME_TO_EXT[mime]
            if (directExt != null && matchesImageMagic(bytes, directExt)) {
                val out = allocateTempImageFile(tempDirName, prefix, directExt)
                val wrote = runCatching { out.writeBytes(bytes); out.isFile && out.length() > 0L }.getOrDefault(false)
                if (wrote) return out
            }
            val decoded = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull()
            if (decoded != null) {
                val saved = saveBufferedImageToTempPng(decoded, tempDirName, prefix)
                if (saved != null) return saved
            }
        }

        // 2. 回退标准 AWT DataFlavor.imageFlavor（兼容 macOS Retina MultiResolutionImage / CImage）。
        if (runCatching { transferable.isDataFlavorSupported(DataFlavor.imageFlavor) }.getOrDefault(false)) {
            val awtImage = runCatching { transferable.getTransferData(DataFlavor.imageFlavor) as? Image }.getOrNull()
                ?: return null
            val buffered = materializeAwtImage(awtImage) ?: return null
            return saveBufferedImageToTempPng(buffered, tempDirName, prefix)
        }
        return null
    }

    private fun readBytesFromFlavor(transferable: Transferable, flavor: DataFlavor): ByteArray? = runCatching {
        when (val data = transferable.getTransferData(flavor)) {
            is ByteArray -> data
            is InputStream -> data.use { it.readBytes() }
            is ByteBuffer -> {
                val dup = data.duplicate()
                val bytes = ByteArray(dup.remaining())
                dup.get(bytes)
                bytes
            }
            else -> null
        }
    }.getOrNull()

    private fun matchesImageMagic(bytes: ByteArray, ext: String): Boolean {
        if (bytes.size < 4) return false
        return when (ext) {
            "png" -> bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
            "jpg" -> bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
            "gif" -> bytes[0] == 0x47.toByte() && bytes[1] == 0x49.toByte() && bytes[2] == 0x46.toByte()
            "bmp" -> bytes[0] == 0x42.toByte() && bytes[1] == 0x4D.toByte()
            "webp" -> bytes.size >= 12 &&
                bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() && bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte() &&
                bytes[8] == 0x57.toByte() && bytes[9] == 0x45.toByte() && bytes[10] == 0x42.toByte() && bytes[11] == 0x50.toByte()
            else -> false
        }
    }

    /** 将任意 AWT [Image]（含 macOS Retina [MultiResolutionImage] 或异步加载位图）同步物化为 [BufferedImage]。 */
    internal fun materializeAwtImage(awtImage: Image): BufferedImage? = runCatching {
        val candidate = unwrapHighestResolutionVariant(awtImage)
        if (candidate is BufferedImage) {
            if (candidate.width in 1..MAX_DROP_IMAGE_DIMENSION && candidate.height in 1..MAX_DROP_IMAGE_DIMENSION) {
                return@runCatching candidate
            }
            return@runCatching null
        }
        // ImageIcon 内部通过 MediaTracker 同步等待异步/CImage 完成尺寸与像素加载，避免 getWidth(null) 返回 -1。
        val loaded = ImageIcon(candidate).image ?: candidate
        val width = loaded.getWidth(null)
        val height = loaded.getHeight(null)
        if (width !in 1..MAX_DROP_IMAGE_DIMENSION || height !in 1..MAX_DROP_IMAGE_DIMENSION) {
            return@runCatching null
        }
        BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).also { target ->
            val g: Graphics2D = target.createGraphics()
            try {
                g.drawImage(loaded, 0, 0, null)
            } finally {
                g.dispose()
            }
        }
    }.getOrNull()

    private fun unwrapHighestResolutionVariant(image: Image): Image {
        if (image !is MultiResolutionImage) return image
        val variants = runCatching { image.resolutionVariants }.getOrNull().orEmpty()
        return variants.maxByOrNull { variant ->
            val w = variant.getWidth(null).coerceAtLeast(0).toLong()
            val h = variant.getHeight(null).coerceAtLeast(0).toLong()
            w * h
        } ?: image
    }

    private fun saveBufferedImageToTempPng(
        buffered: BufferedImage,
        tempDirName: String,
        prefix: String,
    ): File? = runCatching {
        val out = allocateTempImageFile(tempDirName, prefix, "png")
        if (ImageIO.write(buffered, "png", out) && out.isFile && out.length() > 0L) out else null
    }.getOrNull()

    private fun allocateTempImageFile(tempDirName: String, prefix: String, ext: String): File {
        val dir = File(System.getProperty("java.io.tmpdir"), tempDirName).apply { mkdirs() }
        pruneStaleTempImages(dir)
        return File(dir, "$prefix-${UUID.randomUUID()}.$ext")
    }

    private fun pruneStaleTempImages(dir: File) {
        val cutoff = System.currentTimeMillis() - TEMP_IMAGE_STALE_MS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() in 1L until cutoff) {
                runCatching { file.delete() }
            }
        }
    }
}
