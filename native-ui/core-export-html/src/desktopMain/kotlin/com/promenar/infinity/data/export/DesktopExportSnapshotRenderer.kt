package com.promenar.infinity.data.export

import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import javax.imageio.ImageIO
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * macOS 离屏 WKWebView 导出渲染器（经 `WkBridge.m`）。
 *
 * - [render]：会话式分页输出，PNG 按 1024 CSS 像素视口切成多张，PDF 按视口高度分页后由 PDFKit 合并；
 * - [renderUnbounded]：与 Android `ExportWebViewRenderer.renderUnbounded` 对称的不限页高输出，
 *   PNG 为单张长图（流式编码，内存只与条带大小相关），PDF 为按块保护的加长页文档。
 *
 * 调用方需保证 AppKit 主线程事件循环已启动（桌面应用天然满足；无窗口测试可先调用 `Toolkit.getDefaultToolkit()`）。
 */
object DesktopExportSnapshotRenderer : ExportSnapshotRenderer {
    override suspend fun render(html: String, directory: File, base: String, format: SessionExportFormat): List<SessionExportFile> =
        withContext(Dispatchers.IO) {
            require(format == SessionExportFormat.PDF || format == SessionExportFormat.PNG)
            WkOffscreenClient.create(WIDTH, VIEWPORT).use { web ->
                val metrics = loadMetrics(web, html)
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
                    SessionExportFormat.PDF -> writeJoinedPdf(web, directory, base, slices.map { PdfRect(it.top.toDouble(), it.height.toDouble()) }, WIDTH.toDouble())
                    SessionExportFormat.PNG -> {
                        val names = exportImageNames(base, slices.size)
                        slices.mapIndexed { index, slice ->
                            currentCoroutineContext().ensureActive()
                            val scroll = scrollTo(web, slice.top)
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

    /**
     * 不限页高输出。HTML 应由 `unbounded` 版式构建（例如 [RecordingHtmlDocumentBuilder] 的 PDF / PNG 输出）。
     *
     * @param baseWidthPx 输出像素宽度，对应 720 CSS 像素基准宽度；内容（宽表、长代码行、宽图表）更宽时按比例加宽。
     */
    suspend fun renderUnbounded(
        html: String,
        directory: File,
        base: String,
        format: SessionExportFormat,
        baseWidthPx: Int = HtmlDocumentSnapshotRenderer.DEFAULT_UNBOUNDED_WIDTH_PX,
    ): List<SessionExportFile> = withContext(Dispatchers.IO) {
        require(format == SessionExportFormat.PNG || format == SessionExportFormat.PDF)
        require(baseWidthPx > 0)
        val scale = baseWidthPx / ExportHtmlFoundation.UNBOUNDED_CSS_WIDTH.toDouble()
        var cssWidth = ExportHtmlFoundation.UNBOUNDED_CSS_WIDTH
        var web = WkOffscreenClient.create(cssWidth, VIEWPORT)
        try {
            var metrics = loadMetrics(web, html)
            // macOS WebKit 不采用 viewport meta，视图宽度即 CSS 宽度；内容更宽时重建更宽的离屏视图完整呈现。
            val contentWidth = ceil(maxOf(metrics.dimension("width"), metrics.dimension("scrollWidth"))).toInt()
            if (contentWidth > cssWidth) {
                web.close()
                cssWidth = contentWidth.coerceAtMost(MAX_VIEW_WIDTH)
                web = WkOffscreenClient.create(cssWidth, VIEWPORT)
                metrics = loadMetrics(web, html)
            }
            val cssHeight = ceil(metrics.dimension("height")).toInt()
            require(cssHeight in 1..MAX_HEIGHT) { "导出文档超过尺寸上限" }
            val file = File(directory, "$base.${format.extension}")
            try {
                if (format == SessionExportFormat.PNG) {
                    writeUnboundedPng(web, file, cssWidth, cssHeight, scale)
                } else {
                    val blocks = metrics.getValue("blocks").jsonArray.map { item ->
                        val block = item.jsonObject
                        ExportSlice(floor(block.dimension("top") * scale).toInt(), ceil(block.dimension("bottom") * scale).toInt())
                    }
                    writeUnboundedPdf(web, directory, base, cssWidth, cssHeight, scale, baseWidthPx, blocks)
                }
            } catch (failure: Throwable) {
                withContext(NonCancellable) { file.delete() }
                throw failure
            }
            listOf(SessionExportFile(file, file.name, format.mimeType))
        } finally {
            web.close()
        }
    }

    private suspend fun writeUnboundedPng(web: WkOffscreenClient, file: File, cssWidth: Int, cssHeight: Int, scale: Double) {
        val width = pixelDimension(cssWidth * scale)
        val height = pixelDimension(cssHeight * scale)
        // 每条带对应不超过一屏的 CSS 区域，并限制单带像素量，整图高度只受 PNG 规格约束。
        val rows = minOf(height, floor((VIEWPORT - 2) * scale).toInt().coerceAtLeast(1), (2_097_152 / width).coerceAtLeast(1))
        val band = BufferedImage(width, rows, BufferedImage.TYPE_INT_ARGB)
        try {
            file.outputStream().buffered().use { output ->
                PngStreamEncoder.encodeBands(width, height, output, rows) { top, bandWidth, bandRows, pixels ->
                    currentCoroutineContext().ensureActive()
                    val cssTop = floor(top / scale).toInt().coerceIn(0, cssHeight - 1)
                    val cssBottom = ceil((top + bandRows) / scale).toInt().coerceIn(cssTop + 1, cssHeight)
                    val scroll = scrollTo(web, cssTop)
                    val shot = web.snapshot(0.0, (cssTop - scroll).toDouble(), cssWidth.toDouble(), (cssBottom - cssTop).toDouble())
                    val image = ImageIO.read(ByteArrayInputStream(shot.png)) ?: throw IOException("无法解码 WebKit 快照")
                    val graphics = band.createGraphics()
                    try {
                        graphics.color = Color.WHITE
                        graphics.fillRect(0, 0, width, rows)
                        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                        val destinationTop = (cssTop * scale - top).roundToInt()
                        val destinationHeight = ((cssBottom - cssTop) * scale).roundToInt().coerceAtLeast(1)
                        graphics.drawImage(image, 0, destinationTop, width, destinationHeight, null)
                    } finally {
                        graphics.dispose()
                        image.flush()
                    }
                    band.getRGB(0, 0, bandWidth, bandRows, pixels, 0, bandWidth)
                }
            }
        } finally {
            band.flush()
        }
    }

    private suspend fun writeUnboundedPdf(
        web: WkOffscreenClient,
        directory: File,
        base: String,
        cssWidth: Int,
        cssHeight: Int,
        scale: Double,
        baseWidthPx: Int,
        blocks: List<ExportSlice>,
    ) {
        // 与 Android 一致：以 A4 内容区高度换算标准页的像素行数，超高完整块获得加长页。
        val ratio = (A4_WIDTH_PT - A4_MARGIN_PT * 2).toDouble() / baseWidthPx
        val standardRows = floor((A4_HEIGHT_PT - A4_MARGIN_PT * 2) / ratio).toInt().coerceAtLeast(1)
        val height = pixelDimension(cssHeight * scale)
        val pages = splitUnboundedExportPdfHeight(height, blocks, standardRows).map { slice ->
            val top = slice.top / scale
            PdfRect(top, (slice.bottom / scale).coerceAtMost(cssHeight.toDouble()) - top)
        }.filter { it.height > 0 }
        writeJoinedPdf(web, directory, base, pages, cssWidth.toDouble())
    }

    private suspend fun writeJoinedPdf(
        web: WkOffscreenClient,
        directory: File,
        base: String,
        pages: List<PdfRect>,
        cssWidth: Double,
    ): List<SessionExportFile> {
        val parts = mutableListOf<File>()
        try {
            for (page in pages) {
                currentCoroutineContext().ensureActive()
                val bytes = web.pdf(0.0, page.top, cssWidth, page.height)
                val part = File.createTempFile("export-page-", ".pdf", directory)
                parts.add(part)
                part.writeBytes(bytes)
            }
            val output = File(directory, "$base.pdf")
            check(WkBridgeNative.joinPdfPages(parts.map(File::getAbsolutePath).toTypedArray(), output.path)) {
                "无法合并导出 PDF"
            }
            return listOf(SessionExportFile(output, output.name, SessionExportFormat.PDF.mimeType))
        } finally {
            parts.forEach(File::delete)
        }
    }

    private suspend fun loadMetrics(web: WkOffscreenClient, html: String): JsonObject {
        web.loadExportHtml(html)
        web.awaitEvent("loaded")
        return withTimeout(30_000) {
            var result = "null"
            while (result == "null" || result == "<null>") {
                result = web.eval("${ExportHtmlFoundation.READY_FLAG} ? JSON.stringify(${ExportHtmlFoundation.METRICS_FUNCTION}()) : null")
                if (result == "null" || result == "<null>") delay(60)
            }
            val parsed = Json.parseToJsonElement(result)
            check(parsed is JsonObject) { "离屏页面测量返回值异常（非 JSON 对象）：${result.take(200)}" }
            parsed
        }
    }

    private suspend fun scrollTo(web: WkOffscreenClient, top: Int): Int =
        web.eval("window.scrollTo(0,$top); Math.round(window.scrollY)").toDouble().roundToInt()

    private fun JsonObject.dimension(name: String) = getValue(name).jsonPrimitive.double

    private fun pixelDimension(value: Double): Int {
        require(value.isFinite() && value > 0 && value <= Int.MAX_VALUE) { "导出尺寸超出支持范围" }
        return ceil(value).toInt()
    }

    private data class PdfRect(val top: Double, val height: Double)

    private const val WIDTH = 1080
    private const val VIEWPORT = 1024
    private const val MAX_HEIGHT = 1024 * 256
    private const val MAX_VIEW_WIDTH = 4096
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842
    private const val A4_MARGIN_PT = 42
}

/**
 * 兼容入口：历史调用点曾向平台导出工厂传入宿主上下文（`:shared` 的 `LegacyContext`）。
 * 本模块不依赖宿主上下文，[context] 仅为保持签名兼容而保留，可为 null。
 */
@Suppress("UNUSED_PARAMETER")
fun desktopExportSnapshotRenderer(context: Any? = null): ExportSnapshotRenderer = DesktopExportSnapshotRenderer
