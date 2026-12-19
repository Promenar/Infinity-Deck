package com.promenar.infinity.doctext

import java.io.File
import java.io.Writer

/** 逐页写出 PDF 文本；便于测试注入或替换平台实现。 */
public interface PdfPageTextWriter {
    /**
     * 每写完一页调用一次 [pageCompleted]，返回 false 时停止后续页面；返回值为文档总页数。
     * [output] 抛出的 [java.io.IOException] 必须原样向上传播，以便调用方在预算耗尽时中止。
     */
    public fun writePages(file: File, output: Writer, pageCompleted: () -> Boolean): Int
}

/**
 * 平台 PDF 文本提取：Android 使用 `pdfbox-android`，桌面使用 Apache PDFBox。
 *
 * Android 宿主须在 `Application.onCreate` 中调用一次 `PdfTextExtractor.initialize(context)` 载入字体资源。
 */
public expect object PdfTextExtractor : PdfPageTextWriter {
    override fun writePages(file: File, output: Writer, pageCompleted: () -> Boolean): Int
}
