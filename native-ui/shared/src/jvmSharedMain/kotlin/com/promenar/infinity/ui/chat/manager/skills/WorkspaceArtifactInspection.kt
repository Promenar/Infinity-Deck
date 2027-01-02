package com.promenar.infinity.ui.chat.manager.skills

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val INSPECTION_BYTES = 8L * 1024 * 1024
private val inspectionLock = Mutex()

internal fun inspectionStatus(status: String) = buildJsonObject { put("status", status) }

/** 一次只解析一份快照，避免并发解码叠加内存。整个读取仍经原工作区的权限校验和受限句柄。 */
internal suspend fun inspectWorkspaceFile(
    entry: FileEntry,
    writable: Boolean,
    read: suspend (Long, suspend (InputStream) -> WorkspaceFileStat) -> WorkspaceFileStat,
): WorkspaceFileStat = inspectionLock.withLock {
    val bytes = ByteArray(entry.sizeBytes.toInt())
    val stat = read(INSPECTION_BYTES) { stream ->
        var offset = 0
        while (offset < bytes.size) {
            currentCoroutineContext().ensureActive()
            val count = stream.read(bytes, offset, minOf(65536, bytes.size - offset))
            if (count <= 0) break
            offset += count
        }
        if (offset != bytes.size || stream.read() != -1) {
            throw ExternalFolderException("CONFLICT", "文件长度与元数据不一致，请重新获取文件状态")
        }
        WorkspaceFileStat(Sha256Utils.hash(bytes), writable)
    }
    currentCoroutineContext().ensureActive()
    stat.copy(inspection = inspectArtifact(bytes, entry.name))
}

internal suspend fun inspectArtifact(bytes: ByteArray, name: String): JsonObject = try {
    when (name.substringAfterLast('.', "").lowercase()) {
        "png", "jpg", "jpeg" -> {
            val png = name.endsWith(".png", ignoreCase = true)
            if (png) {
                require(bytes.size >= 45 && bytes.take(8) == listOf<Byte>(-119, 80, 78, 71, 13, 10, 26, 10))
                require(bytes.takeLast(8) == listOf<Byte>(73, 69, 78, 68, -82, 66, 96, -126))
            } else {
                require(bytes.size >= 4 && bytes.take(3) == listOf<Byte>(-1, -40, -1) && bytes.takeLast(2) == listOf<Byte>(-1, -39))
            }
            inspectPlatformImage(bytes)
        }
        "xlsx", "docx", "pptx" -> inspectOffice(bytes, name.substringAfterLast('.').uppercase())
        else -> inspectionStatus("unsupported")
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: InspectionLimit) {
    inspectionStatus("limit")
} catch (_: Exception) {
    // 解码器的报错可能携带文件正文、路径或 XML 实体，禁止进入工具回执。
    inspectionStatus("unverified")
}

internal class InspectionLimit : Exception()

internal expect fun inspectPlatformImage(bytes: ByteArray): JsonObject

internal fun canDecodeInspectionImage(width: Int, height: Int): Boolean =
    width in 1..4096 && height in 1..4096 && width.toLong() * height <= 2_100_000

internal fun imageInspection(width: Int, height: Int, pixels: IntArray?): JsonObject = buildJsonObject {
    require(width > 0 && height > 0)
    put("width", width)
    put("height", height)
    put("status", if (pixels == null) "dimensions_only" else "decoded")
    if (pixels == null) {
        put("qr", "limit")
        return@buildJsonObject
    }
    require(canDecodeInspectionImage(width, height) && pixels.size == width * height)
    // 透明像素按白底合成，避免把完全不可见的 RGB 数据误判为可读二维码。
    for (index in pixels.indices) {
        val color = pixels[index]
        val alpha = color ushr 24
        if (alpha == 255) continue
        val gray = ((color ushr 16 and 255) + 2 * (color ushr 8 and 255) + (color and 255)) / 4
        val visible = 255 - (255 - gray) * alpha / 255
        pixels[index] = visible * 0x010101
    }
    val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
    val decoded = try {
        QRCodeReader().decode(bitmap)
    } catch (_: ReaderException) {
        null
    }
    put("qr", if (decoded == null) "undecoded" else "decoded")
    decoded?.text?.let { put("qrTextSha256", Sha256Utils.hash(it)) }
}
