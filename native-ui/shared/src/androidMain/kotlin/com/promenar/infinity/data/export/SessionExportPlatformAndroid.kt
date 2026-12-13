package com.promenar.infinity.data.export

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.promenar.infinity.R
import java.io.File
import java.io.InputStream
import java.nio.file.Files

internal actual typealias LegacyExportBitmap = Bitmap

internal actual fun readLegacyExportBand(bitmap: LegacyExportBitmap, width: Int, rows: Int, pixels: IntArray) {
    try {
        require(bitmap.width == width && bitmap.height == rows) { "PNG 条带尺寸不匹配" }
        bitmap.getPixels(pixels, 0, width, 0, 0, width, rows)
    } finally {
        bitmap.recycle()
    }
}

internal actual fun platformSessionExport(context: Context): SessionExportPlatform {
    val app = context.applicationContext
    fun labels() = ExportLabels(
        user = context.getString(R.string.session_export_label_user),
        assistant = context.getString(R.string.session_export_label_assistant),
        tool = context.getString(R.string.session_export_label_tool),
        model = context.getString(R.string.session_export_label_model),
        exportedAt = context.getString(R.string.session_export_label_exported_at),
        thinking = context.getString(R.string.session_export_thinking),
        attachments = context.getString(R.string.session_export_attachments),
        noMessages = context.getString(R.string.session_export_label_no_messages),
        unreadable = context.getString(R.string.session_export_label_unreadable),
        imageAlt = context.getString(R.string.session_export_label_image_alt),
        htmlLang = context.getString(R.string.session_export_html_lang),
    )
    return SessionExportPlatform(app.cacheDir, ExportAssets { app.assets.open(it).use { stream -> stream.readBytes() } },
        ExportWebViewRenderer(app), ::labels, { openLocalExportAttachment(app, it) })
}

private fun openLocalExportAttachment(context: Context, source: String): InputStream {
        val uri = Uri.parse(source)
        if (uri.scheme == "content") return context.contentResolver.openInputStream(uri) ?: error("附件授权已失效")
        require(uri.scheme == null || uri.scheme == "file") { "不支持的附件来源" }
        // 旧附件真实路径只允许应用 files 目录；工作区文件必须经过 WorkspaceMediaResolver。
        val root = context.filesDir.toPath().toRealPath()
        val candidate = File(uri.path ?: source).toPath().toAbsolutePath().normalize()
        val alias = java.nio.file.Paths.get("/data/data", context.packageName, "files")
        val declared = context.filesDir.toPath().toAbsolutePath().normalize()
        val target = when {
            candidate.startsWith(declared) -> root.resolve(declared.relativize(candidate))
            candidate.startsWith(alias) -> root.resolve(alias.relativize(candidate))
            else -> candidate
        }
        require(target.startsWith(root) && target != root)
        var cursor = target
        while (cursor != root) { require(!Files.isSymbolicLink(cursor)); cursor = requireNotNull(cursor.parent) }
        require(Files.isRegularFile(target))
        return Files.newInputStream(target)
}
