package com.promenar.infinity.platform

import java.util.Locale
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PlatformFormattersAndMimeTest {
    @Test fun `字节格式使用稳定的二进制单位`() {
        assertEquals("0 B", PlatformFormatters.formatFileSize(-1))
        assertEquals("1023 B", PlatformFormatters.formatFileSize(1023))
        assertEquals("1.0 KB", PlatformFormatters.formatFileSize(1024))
        assertEquals("1.5 MB", PlatformFormatters.formatFileSize(1_572_864))
        assertEquals("8.0 EB", PlatformFormatters.formatFileSize(Long.MAX_VALUE))
    }
    @Test fun `相对时间覆盖阈值过去未来及双语`() {
        val now = 1_800_000_000_000L
        assertEquals("刚刚", PlatformFormatters.formatRelativeTime(now - 59_000, now, Locale.CHINA))
        assertEquals("1分钟前", PlatformFormatters.formatRelativeTime(now - 60_000, now, Locale.CHINA))
        assertEquals("2 hours ago", PlatformFormatters.formatRelativeTime(now - 7_200_000, now, Locale.US))
        assertEquals("in 1 day", PlatformFormatters.formatRelativeTime(now + 86_400_000, now, Locale.US))
        assertEquals("1年后", PlatformFormatters.formatRelativeTime(now + 31_536_000_000, now, Locale.CHINA))
        assertTrue(PlatformFormatters.formatRelativeTime(Long.MIN_VALUE, Long.MAX_VALUE, Locale.US).endsWith("years ago"))
    }
    @Test fun `日期遵循传入语言并包含年月信息`() {
        val timestamp = 1_800_000_000_000L
        val en = PlatformFormatters.formatDateTime(timestamp, Locale.US)
        val zh = PlatformFormatters.formatDateTime(timestamp, Locale.CHINA)
        assertTrue(en.contains("2027"))
        assertTrue(zh.contains("2027"))
        assertNotEquals(en, zh)
    }
    @Test fun `常见资源扩展名覆盖且大小写及路径稳定`() {
        val expected = mapOf(
            "md" to "text/markdown", "JSON" to "application/json", "svg" to "image/svg+xml",
            "kt" to "text/plain", "png" to "image/png", "mp3" to "audio/mpeg", "mp4" to "video/mp4",
            "pdf" to "application/pdf", "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "zip" to "application/zip", "7z" to "application/x-7z-compressed",
        )
        expected.forEach { (extension, mime) -> assertEquals(mime, MimeTypes.fromExtension(extension)) }
        assertEquals("image/jpeg", MimeTypes.fromFileName("/images/Photo.JPG?download=1"))
        assertEquals("application/gzip", MimeTypes.fromFileName("archive.tar.gz"))
        assertEquals("text/plain", MimeTypes.fromExtension(".txt"))
        assertNull(MimeTypes.fromExtension("unknown"))
        assertNull(MimeTypes.fromFileName("README"))
    }
}
