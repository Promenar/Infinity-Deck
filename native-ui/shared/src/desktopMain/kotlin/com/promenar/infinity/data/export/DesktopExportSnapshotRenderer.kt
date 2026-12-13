package com.promenar.infinity.data.export

import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.platform.LegacyContext
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.withContext

object DesktopExportSnapshotRenderer : ExportSnapshotRenderer {
    override suspend fun render(html: String, directory: File, base: String, format: SessionExportFormat): List<SessionExportFile> =
        withContext(Dispatchers.IO) {
            require(format == SessionExportFormat.PDF || format == SessionExportFormat.PNG)
            WkOffscreenClient.create(WIDTH, VIEWPORT).use { web ->
                web.loadExportHtml(html)
                web.awaitEvent("loaded")
                val metrics = withTimeout(30_000) {
                    var result = "null"
                    while (result == "null") {
                        result = web.eval("window.__sessionExportReady ? JSON.stringify(window.__sessionExportMetrics()) : null")
                        if (result == "null") delay(60)
                    }
                    Json.parseToJsonElement(result).jsonObject
                }
                val height = metrics.getValue("height").jsonPrimitive.int
                require(height in 1..MAX_HEIGHT) { "导出文档超过尺寸上限" }
                val boundaries = metrics.getValue("boundaries").jsonArray.map { it.jsonPrimitive.int }
                val blocks = metrics.getValue("blocks").jsonArray.map {
                    val block = it.jsonObject
                    ExportSlice(block.getValue("top").jsonPrimitive.int, block.getValue("bottom").jsonPrimitive.int)
                }
                val slices = if (format == SessionExportFormat.PDF) splitExportPdfHeight(height, blocks, VIEWPORT)
                    else splitExportHeight(height, boundaries, VIEWPORT)
                when (format) {
                    SessionExportFormat.PDF -> {
                        val parts = mutableListOf<File>()
                        try {
                            for (slice in slices) {
                                currentCoroutineContext().ensureActive()
                                val bytes = web.pdf(0.0, slice.top.toDouble(), WIDTH.toDouble(), slice.height.toDouble())
                                val part = File.createTempFile("export-page-", ".pdf", directory)
                                parts.add(part)
                                part.writeBytes(bytes)
                            }
                            val output = File(directory, "$base.pdf")
                            check(WkBridgeNative.joinPdfPages(parts.map(File::getAbsolutePath).toTypedArray(), output.path)) {
                                "无法合并导出 PDF"
                            }
                            listOf(SessionExportFile(output, output.name, format.mimeType))
                        } finally { parts.forEach(File::delete) }
                    }
                    SessionExportFormat.PNG -> {
                        val names = exportImageNames(base, slices.size)
                        slices.mapIndexed { index, slice ->
                            val scroll = web.eval("window.scrollTo(0,${slice.top}); Math.round(window.scrollY)").toInt()
                            val bytes = web.snapshot(0.0, (slice.top - scroll).toDouble(),
                                WIDTH.toDouble(), slice.height.toDouble()).png
                            val output = File(directory, names[index]).apply { writeBytes(bytes) }
                            SessionExportFile(output, output.name, format.mimeType)
                        }
                    }
                    else -> error("不支持的离屏导出格式")
                }
            }
        }

    private const val WIDTH = 1080
    private const val VIEWPORT = 1024
    private const val MAX_HEIGHT = 1024 * 256
}

internal actual class LegacyExportBitmap(val image: BufferedImage)

internal actual fun readLegacyExportBand(bitmap: LegacyExportBitmap, width: Int, rows: Int, pixels: IntArray) {
    try {
        require(bitmap.image.width == width && bitmap.image.height == rows) { "PNG 条带尺寸不匹配" }
        bitmap.image.getRGB(0, 0, width, rows, pixels, 0, width)
    } finally { bitmap.image.flush() }
}

internal actual fun platformSessionExport(context: LegacyContext): SessionExportPlatform =
    SessionExportPlatform(context.services.paths.cacheDir, ExportAssets(context.services.assets::readBytes),
        DesktopExportSnapshotRenderer, ::composeExportLabels, { error("附件没有可用的本地来源") })
