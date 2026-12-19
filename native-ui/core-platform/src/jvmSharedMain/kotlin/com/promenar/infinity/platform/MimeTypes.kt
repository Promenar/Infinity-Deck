package com.promenar.infinity.platform

import java.util.Locale

object MimeTypes {
    private val types = buildMap {
        fun group(mime: String, vararg extensions: String) { extensions.forEach { put(it, mime) } }
        group("text/plain", "txt", "text", "log", "ini", "conf", "cfg", "env", "kt", "kts", "java", "py", "c", "h", "cpp", "hpp", "cc", "cs", "swift", "go", "rs", "sh", "bash", "zsh", "sql", "rb", "toml", "gradle")
        group("text/markdown", "md", "markdown", "mdown")
        group("text/html", "html", "htm")
        group("text/css", "css")
        group("text/javascript", "js", "mjs", "cjs", "jsx")
        group("text/typescript", "ts", "tsx")
        group("text/csv", "csv")
        group("text/tab-separated-values", "tsv")
        group("application/json", "json", "jsonl", "ipynb", "map")
        group("application/xml", "xml", "xsl", "xsd")
        group("application/yaml", "yml", "yaml")
        group("image/jpeg", "jpg", "jpeg", "jpe")
        group("image/png", "png")
        group("image/gif", "gif")
        group("image/webp", "webp")
        group("image/svg+xml", "svg", "svgz")
        group("image/avif", "avif")
        group("image/heic", "heic", "heif")
        group("image/bmp", "bmp")
        group("image/tiff", "tif", "tiff")
        group("image/x-icon", "ico")
        group("audio/mpeg", "mp3")
        group("audio/wav", "wav")
        group("audio/flac", "flac")
        group("audio/ogg", "ogg", "oga", "opus")
        group("audio/mp4", "m4a", "m4b")
        group("audio/aac", "aac")
        group("audio/aiff", "aif", "aiff")
        group("video/mp4", "mp4", "m4v")
        group("video/quicktime", "mov")
        group("video/webm", "webm")
        group("video/x-matroska", "mkv")
        group("video/x-msvideo", "avi")
        group("video/mpeg", "mpeg", "mpg")
        group("application/pdf", "pdf")
        group("application/msword", "doc", "dot")
        group("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx")
        group("application/vnd.ms-excel", "xls")
        group("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx")
        group("application/vnd.ms-powerpoint", "ppt")
        group("application/vnd.openxmlformats-officedocument.presentationml.presentation", "pptx")
        group("application/vnd.oasis.opendocument.text", "odt")
        group("application/vnd.oasis.opendocument.spreadsheet", "ods")
        group("application/vnd.oasis.opendocument.presentation", "odp")
        group("application/rtf", "rtf")
        group("application/epub+zip", "epub")
        group("application/zip", "zip", "idpet")
        group("application/gzip", "gz", "tgz")
        group("application/x-tar", "tar")
        group("application/x-7z-compressed", "7z")
        group("application/vnd.rar", "rar")
        group("application/x-bzip2", "bz2")
        group("application/x-xz", "xz")
    }
    fun fromExtension(extension: String): String? = types[extension.trim().removePrefix(".").lowercase(Locale.ROOT)]
    fun fromFileName(fileName: String): String? {
        val name = fileName.substringBefore('?').substringBefore('#').substringAfterLast('/').substringAfterLast('\\')
        if ('.' !in name || name.endsWith('.')) return null
        return fromExtension(name.substringAfterLast('.'))
    }
}
