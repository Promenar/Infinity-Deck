package com.promenar.infinity.desktop.dragdrop

import com.promenar.infinity.data.document.MAX_RAW_WORKSPACE_ATTACHMENT_BYTES
import com.promenar.infinity.data.story.interop.SillyTavernPngCodec
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

data class DesktopChatDropPlan(
    val folderPathsToPaste: List<String>,
    val workspaceFilePathsToPaste: List<String>,
    val imageFiles: List<File>,
    val externalFiles: List<File>,
    val oversizedExternalPathsToPaste: List<String>,
    val skippedCount: Int,
)

private val portraitExtensions = setOf("png", "jpg", "jpeg", "webp", "gif")
private val chatImageExtensions = portraitExtensions + "bmp"

fun classifyDesktopChatDrop(
    files: List<File>,
    activeWorkspaceRoot: File?,
    toolsEnabled: Boolean,
    maxRawAttachmentBytes: Long = MAX_RAW_WORKSPACE_ATTACHMENT_BYTES,
    maxImageBytes: Long = 25L * 1024L * 1024L,
): DesktopChatDropPlan {
    val root = activeWorkspaceRoot?.readableDropEntry()?.takeIf { it.attributes.isDirectory }?.path
    val folders = mutableListOf<String>()
    val workspaceFiles = mutableListOf<String>()
    val images = mutableListOf<File>()
    val external = mutableListOf<File>()
    val oversized = mutableListOf<String>()
    var skipped = 0
    for (file in files) {
        val entry = file.readableDropEntry()
        if (entry == null) {
            skipped++
            continue
        }
        val relative = root?.takeIf { entry.path.startsWith(it) }?.relativize(entry.path)
            ?.joinToString("/")?.ifEmpty { "." }
        val isImage = file.extension.lowercase() in chatImageExtensions
        val size = entry.attributes.size()
        when {
            entry.attributes.isDirectory -> folders += relative ?: entry.path.toString()
            isImage && size <= maxImageBytes -> images += file
            !isImage && toolsEnabled && relative != null -> workspaceFiles += relative
            !isImage && toolsEnabled && size > maxRawAttachmentBytes -> oversized += entry.path.toString()
            else -> external += file
        }
    }
    return DesktopChatDropPlan(folders, workspaceFiles, images, external, oversized, skipped)
}

private const val SHELL_SPECIAL_CHARACTERS = "'\"\$`()&;|<>*?[]#\\!{}~"

fun formatDroppedPathToken(path: String): String =
    if (path.isEmpty() || path.any { it.isWhitespace() || it in SHELL_SPECIAL_CHARACTERS }) {
        "'" + path.replace("'", "'\\''") + "'"
    } else {
        path
    }

fun appendDroppedPathsToDraft(existingText: String, paths: List<String>): String {
    if (paths.isEmpty()) return existingText
    return buildString {
        append(existingText)
        if (existingText.isNotEmpty() && !existingText.last().isWhitespace()) append(' ')
        append(paths.joinToString(" ", transform = ::formatDroppedPathToken))
        append(' ')
    }
}

data class DesktopTheaterDropPlan(
    val characterOrLoreJsonFiles: List<File>,
    val characterCardPngFiles: List<File>,
    val portraitImageFiles: List<File>,
    val folderPathsToPaste: List<String>,
    val unsupportedCount: Int,
    val regularImageFiles: List<File> = emptyList(),
)

fun classifyDesktopTheaterDrop(files: List<File>, acceptsPortraitDrop: Boolean): DesktopTheaterDropPlan {
    val json = mutableListOf<File>()
    val cards = mutableListOf<File>()
    val portraits = mutableListOf<File>()
    val regularImages = mutableListOf<File>()
    val folders = mutableListOf<String>()
    var unsupported = 0
    for (file in files) {
        val entry = file.readableDropEntry()
        val extension = file.extension.lowercase()
        when {
            entry == null -> unsupported++
            entry.attributes.isDirectory -> folders += entry.path.toString()
            extension == "json" -> json += file
            acceptsPortraitDrop && extension in portraitExtensions -> portraits += file
            !acceptsPortraitDrop && extension == "png" && SillyTavernPngCodec.hasCharacterCardChunk(file) -> cards += file
            !acceptsPortraitDrop && extension in chatImageExtensions -> regularImages += file
            else -> unsupported++
        }
    }
    return DesktopTheaterDropPlan(json, cards, portraits, folders, unsupported, regularImages)
}

data class DesktopLibraryDropPlan(
    val importableFiles: List<File>,
    val directoryCount: Int,
    /** 递归展开因达到上限而提前停止的目录数。 */
    val truncatedCount: Int,
)

private const val LIBRARY_DIRECTORY_FILE_LIMIT = 200
private const val LIBRARY_DIRECTORY_ENTRY_LIMIT = 10_000

fun classifyDesktopLibraryDrop(files: List<File>): DesktopLibraryDropPlan {
    val importable = mutableListOf<File>()
    var directories = 0
    var truncated = 0
    var recursiveFiles = 0
    var visitedEntries = 0
    for (file in files) {
        val path = file.toPath()
        if (file.name.startsWith('.') || Files.isSymbolicLink(path)) continue
        val entry = file.readableDropEntry(allowEmpty = true) ?: continue
        if (!entry.attributes.isDirectory) {
            importable += file
            continue
        }
        if (entry.path.fileName?.toString()?.startsWith('.') == true) continue
        directories++
        try {
            Files.walkFileTree(entry.path, object : SimpleFileVisitor<Path>() {
                private fun limitReached(): Boolean {
                    if (++visitedEntries <= LIBRARY_DIRECTORY_ENTRY_LIMIT) return false
                    truncated++
                    return true
                }

                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult = when {
                    limitReached() -> FileVisitResult.TERMINATE
                    dir.fileName?.toString()?.startsWith('.') == true -> FileVisitResult.SKIP_SUBTREE
                    else -> FileVisitResult.CONTINUE
                }

                override fun visitFile(path: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (limitReached()) return FileVisitResult.TERMINATE
                    if (attrs.isRegularFile && !path.fileName.toString().startsWith('.') && Files.isReadable(path)) {
                        if (recursiveFiles == LIBRARY_DIRECTORY_FILE_LIMIT) {
                            truncated++
                            return FileVisitResult.TERMINATE
                        }
                        importable += path.toFile()
                        recursiveFiles++
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(path: Path, exc: IOException): FileVisitResult =
                    if (limitReached()) FileVisitResult.TERMINATE else FileVisitResult.CONTINUE
            })
        } catch (_: IOException) {
            // 已收集的文件仍可导入。
        } catch (_: SecurityException) {
            // 无法访问的目录不影响其它拖入项。
        }
    }
    return DesktopLibraryDropPlan(importable, directories, truncated)
}

private data class DropEntry(val path: Path, val attributes: BasicFileAttributes)

private fun File.readableDropEntry(allowEmpty: Boolean = false): DropEntry? = try {
    val path = canonicalFile.toPath()
    val attributes = Files.readAttributes(path, BasicFileAttributes::class.java)
    if (Files.isReadable(path) && (attributes.isDirectory ||
            attributes.isRegularFile && (allowEmpty || attributes.size() > 0L))
    ) DropEntry(path, attributes) else null
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
} catch (_: IllegalArgumentException) {
    null
}
