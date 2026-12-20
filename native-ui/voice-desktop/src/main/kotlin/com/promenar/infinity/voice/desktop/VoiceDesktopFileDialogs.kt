package com.promenar.infinity.voice.desktop

import com.promenar.infinity.recording.DesktopAudioCaptureSource
import com.promenar.infinity.recording.RecordingExportFile
import com.promenar.infinity.recording.RecordingExportFormat
import com.promenar.infinity.recording.RecordingExportResult
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportFormats
import com.promenar.infinity.voice.ui.VoiceExportDeliveryRequest
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Window
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * macOS 原生文件对话框与系统设置桥接：
 * 1. 基于 [FileDialog.LOAD] 选择外部音视频文件（严格按 [ExternalAudioImportFormats] 后缀过滤）；
 * 2. 基于 [FileDialog.SAVE] / 目录选择模式保存单文件或多页 PNG 导出产物，并支持 `open -R` 在访达中定位；
 * 3. 通过 `x-apple.systempreferences` 打开 macOS 系统麦克风隐私授权面板。
 */
internal object VoiceDesktopFileDialogs {
    const val MACOS_MICROPHONE_PRIVACY_URI: String =
        "x-apple.systempreferences:com.apple.preference.security?Privacy_Microphone"

    private const val PROP_FILE_DIALOG_DIRECTORIES = "apple.awt.fileDialogForDirectories"

    /** 判断文件选择器中的文件名是否属于受支持音视频后缀。 */
    fun isImportableMediaFileName(fileName: String): Boolean =
        ExternalAudioImportFormats.isSupportedFileName(fileName)

    /** 判断文件名是否为本地 GGUF 模型文件。 */
    fun isLocalModelFileName(fileName: String): Boolean =
        fileName.trim().endsWith(".gguf", ignoreCase = true)

    /** 判断文件名是否为支持的 `.ivb` 或 `.iwb` 备份文件。 */
    fun isBackupArchiveFileName(fileName: String): Boolean {
        val clean = fileName.trim().lowercase(Locale.ROOT)
        return clean.endsWith(".ivb") || clean.endsWith(".iwb")
    }

    /** 规范化备份保存目标路径：若用户移除了扩展名则自动补齐 `.ivb`。 */
    fun ensureBackupArchiveExtension(chosenFile: File, expectedExtension: String = "ivb"): File {
        val ext = expectedExtension.lowercase(Locale.ROOT)
        val leafName = chosenFile.name.trim()
        if (leafName.isEmpty()) {
            return File(chosenFile.parentFile, "infinity-voice-backup.$ext")
        }
        val dotIndex = leafName.lastIndexOf('.')
        return when {
            dotIndex > 0 && leafName.substring(dotIndex + 1).equals(ext, ignoreCase = true) -> chosenFile
            dotIndex <= 0 -> File(chosenFile.parentFile, "$leafName.$ext")
            else -> chosenFile
        }
    }

    /**
     * 规范化单文件保存对话框返回的目标路径：
     * 若用户清除了扩展名则自动补齐 `.${format.extension}`，已有目标扩展名时保持不变。
     */
    fun ensureExportFileExtension(chosenFile: File, format: RecordingExportFormat): File {
        val expectedExt = format.extension.lowercase(Locale.ROOT)
        val leafName = chosenFile.name.trim()
        if (leafName.isEmpty()) {
            return File(chosenFile.parentFile, "recording.$expectedExt")
        }
        val dotIndex = leafName.lastIndexOf('.')
        return when {
            dotIndex > 0 && leafName.substring(dotIndex + 1).equals(expectedExt, ignoreCase = true) -> chosenFile
            dotIndex <= 0 -> File(chosenFile.parentFile, "$leafName.$expectedExt")
            else -> chosenFile
        }
    }

    /** 清洗导出文件名中的路径分隔符与控制字符，杜绝目录穿越。 */
    fun sanitizeExportLeafName(displayName: String, fallbackName: String): String {
        val leaf = displayName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\x00-\\x1F]+"), "_")
            .trim()
        return if (leaf.isEmpty() || leaf == "." || leaf == "..") fallbackName else leaf
    }

    /** 为多页 PNG 等多文件导出规划目标目录中的落盘映射列表。 */
    fun planMultiFileExportTargets(
        targetDirectory: File,
        files: List<RecordingExportFile>,
        defaultExtension: String = "png",
    ): List<Pair<File, File>> {
        val usedNames = mutableSetOf<String>()
        return files.mapIndexed { index, item ->
            val fallback = "export-${index + 1}.$defaultExtension"
            val baseLeaf = sanitizeExportLeafName(item.displayName, fallback)
            val uniqueLeaf = allocateUniqueFileName(baseLeaf, usedNames)
            item.file to File(targetDirectory, uniqueLeaf)
        }
    }

    /** 将暂存导出文件集合复制到目标路径列表并返回写入成功的文件。 */
    fun copyStagedExportFiles(targets: List<Pair<File, File>>): List<File> {
        val written = mutableListOf<File>()
        for ((source, destination) in targets) {
            if (!source.isFile) {
                throw IOException("导出源文件不存在：${source.path}")
            }
            val parent = destination.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw IOException("无法创建导出目标目录：${parent.path}")
            }
            Files.copy(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            written += destination
        }
        return written
    }

    /**
     * 在 `onDeliverExportedFile` 同步返回前为导出结果建立瞬时快照（优先同卷 `Files.createLink` 硬链接，回退复制）：
     * 防止用户在原生 [FileDialog] 中浏览目录期间上游提前回收 `workDir`。
     */
    fun snapshotExportResult(
        result: RecordingExportResult,
        cacheRootDir: File,
    ): StagedExportSnapshot {
        val baseDir = File(cacheRootDir, "voice-desktop-export-staging").apply { mkdirs() }
        val snapshotDir = Files.createTempDirectory(baseDir.toPath(), "delivery-").toFile()
        val pinnedFiles = result.files.mapIndexed { index, exportFile ->
            val safeName = sanitizeExportLeafName(exportFile.displayName, "file-${index + 1}")
            val pinned = File(snapshotDir, "$index-$safeName")
            if (exportFile.file.isFile) {
                val linked = runCatching {
                    Files.createLink(pinned.toPath(), exportFile.file.toPath())
                }.isSuccess
                if (!linked) {
                    Files.copy(exportFile.file.toPath(), pinned.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
            }
            RecordingExportFile(
                file = pinned,
                displayName = exportFile.displayName,
                mimeType = exportFile.mimeType,
            )
        }
        return StagedExportSnapshot(snapshotDir = snapshotDir, files = pinnedFiles)
    }

    /** 弹出 macOS 原生文件选择对话框挑选单个受支持外部音视频文件。 */
    fun pickImportMediaFile(
        parentWindow: Window? = null,
        title: String = "导入音视频",
    ): File? {
        if (GraphicsEnvironment.isHeadless()) return null
        return runFileDialog(
            parentWindow = parentWindow,
            title = title,
            mode = FileDialog.LOAD,
            selectDirectory = false,
            suggestedFileName = null,
            filenameFilter = { name -> isImportableMediaFileName(name) },
        ).firstOrNull { it.isFile && isImportableMediaFileName(it.name) }
    }

    /** 弹出 macOS 原生文件选择对话框挑选本地 `.gguf` 模型文件。 */
    fun pickLocalModelFile(
        parentWindow: Window? = null,
        title: String = "选择本地模型 (.gguf)",
    ): File? {
        if (GraphicsEnvironment.isHeadless()) return null
        return runFileDialog(
            parentWindow = parentWindow,
            title = title,
            mode = FileDialog.LOAD,
            selectDirectory = false,
            suggestedFileName = null,
            filenameFilter = { name -> isLocalModelFileName(name) },
        ).firstOrNull { it.isFile && isLocalModelFileName(it.name) }
    }

    /** 弹出 macOS 原生保存对话框写出加密 `.ivb` 备份，并支持在访达中定位。 */
    fun saveBackupArchiveFile(
        parentWindow: Window? = null,
        stagedFile: File,
        suggestedFileName: String,
        revealInFinderAfterSave: Boolean = true,
        title: String = "保存加密备份",
    ): File? {
        if (GraphicsEnvironment.isHeadless() || !stagedFile.isFile) return null
        val safeSuggested = sanitizeExportLeafName(suggestedFileName, "infinity-voice-backup.ivb")
        val chosen = runFileDialog(
            parentWindow = parentWindow,
            title = title,
            mode = FileDialog.SAVE,
            selectDirectory = false,
            suggestedFileName = safeSuggested,
        ).firstOrNull() ?: return null
        val target = ensureBackupArchiveExtension(chosen, expectedExtension = "ivb")
        val saved = copyStagedExportFiles(listOf(stagedFile to target)).firstOrNull()
        if (saved != null && revealInFinderAfterSave) {
            revealInFinder(saved)
        }
        return saved
    }

    /** 弹出 macOS 原生文件选择对话框挑选 `.ivb` 或 `.iwb` 备份归档文件。 */
    fun pickBackupArchiveFile(
        parentWindow: Window? = null,
        title: String = "选择备份文件 (.ivb / .iwb)",
    ): File? {
        if (GraphicsEnvironment.isHeadless()) return null
        return runFileDialog(
            parentWindow = parentWindow,
            title = title,
            mode = FileDialog.LOAD,
            selectDirectory = false,
            suggestedFileName = null,
            filenameFilter = { name -> isBackupArchiveFileName(name) },
        ).firstOrNull { it.isFile && isBackupArchiveFileName(it.name) }
    }

    /**
     * 交付录音导出产物：
     * - 单文件弹出 [FileDialog.SAVE] 另存为；
     * - 多页 PNG 弹出原生目录选择对话框整组写入；
     * - 写入完成后通过 `open -R` 在 Finder 中高亮显示。
     */
    fun deliverExportedFiles(
        parentWindow: Window? = null,
        request: VoiceExportDeliveryRequest,
        stagedFiles: List<RecordingExportFile> = request.result.files,
        revealInFinderAfterSave: Boolean = true,
    ): List<File> {
        if (GraphicsEnvironment.isHeadless() || stagedFiles.isEmpty()) return emptyList()
        val savedFiles = if (stagedFiles.size == 1) {
            val single = stagedFiles.single()
            val suggested = sanitizeExportLeafName(
                single.displayName,
                "recording.${request.format.extension}",
            )
            val chosen = runFileDialog(
                parentWindow = parentWindow,
                title = "导出录音",
                mode = FileDialog.SAVE,
                selectDirectory = false,
                suggestedFileName = suggested,
            ).firstOrNull() ?: return emptyList()
            val target = ensureExportFileExtension(chosen, request.format)
            copyStagedExportFiles(listOf(single.file to target))
        } else {
            val chosenDir = runFileDialog(
                parentWindow = parentWindow,
                title = "选择导出保存目录",
                mode = FileDialog.LOAD,
                selectDirectory = true,
                suggestedFileName = null,
            ).firstOrNull() ?: return emptyList()
            val targetDirectory = if (chosenDir.exists() && !chosenDir.isDirectory) {
                chosenDir.parentFile ?: return emptyList()
            } else {
                chosenDir
            }
            val planned = planMultiFileExportTargets(
                targetDirectory = targetDirectory,
                files = stagedFiles,
                defaultExtension = request.format.extension,
            )
            copyStagedExportFiles(planned)
        }

        if (revealInFinderAfterSave && savedFiles.isNotEmpty()) {
            revealInFinder(savedFiles.first())
        }
        return savedFiles
    }

    /** 调用 `/usr/bin/open -R` 在 macOS 访达中选中指定文件。 */
    fun revealInFinder(target: File): Boolean {
        if (GraphicsEnvironment.isHeadless()) return false
        val absolute = target.absoluteFile
        if (!absolute.exists()) return false
        return runCatching {
            val process = ProcessBuilder("/usr/bin/open", "-R", absolute.path).start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                false
            } else {
                process.exitValue() == 0
            }
        }.getOrDefault(false)
    }

    /** 打开 macOS 系统设置中的麦克风隐私授权页。 */
    fun openSystemMicrophoneSettings(): Boolean {
        if (GraphicsEnvironment.isHeadless()) return false
        val openedByUrl = runCatching {
            val process = ProcessBuilder("/usr/bin/open", MACOS_MICROPHONE_PRIVACY_URI).start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                false
            } else {
                process.exitValue() == 0
            }
        }.getOrDefault(false)
        return openedByUrl || runCatching { DesktopAudioCaptureSource.openMicrophonePrivacySettings() }.getOrDefault(false)
    }

    private fun runFileDialog(
        parentWindow: Window?,
        title: String,
        mode: Int,
        selectDirectory: Boolean,
        suggestedFileName: String?,
        filenameFilter: ((String) -> Boolean)? = null,
    ): List<File> = invokeOnEdt {
        val previousDirMode = System.getProperty(PROP_FILE_DIALOG_DIRECTORIES)
        System.setProperty(PROP_FILE_DIALOG_DIRECTORIES, selectDirectory.toString())
        val dialog = FileDialog(parentWindow as? Frame, title, mode)
        try {
            dialog.isMultipleMode = false
            if (suggestedFileName != null) {
                dialog.file = suggestedFileName
            }
            if (filenameFilter != null) {
                dialog.setFilenameFilter { _, name -> filenameFilter(name) }
            }
            dialog.isVisible = true
            val selectedFiles = dialog.files.toList()
            if (selectedFiles.isNotEmpty()) {
                selectedFiles
            } else {
                val dir = dialog.directory
                val file = dialog.file
                if (!dir.isNullOrEmpty() && !file.isNullOrEmpty()) {
                    listOf(File(dir, file))
                } else {
                    emptyList()
                }
            }
        } finally {
            dialog.dispose()
            if (previousDirMode == null) {
                System.clearProperty(PROP_FILE_DIALOG_DIRECTORIES)
            } else {
                System.setProperty(PROP_FILE_DIALOG_DIRECTORIES, previousDirMode)
            }
        }
    }

    private fun allocateUniqueFileName(candidate: String, usedLowerNames: MutableSet<String>): String {
        if (usedLowerNames.add(candidate.lowercase(Locale.ROOT))) {
            return candidate
        }
        val dot = candidate.lastIndexOf('.')
        val stem = if (dot > 0) candidate.substring(0, dot) else candidate
        val ext = if (dot > 0) candidate.substring(dot) else ""
        var suffix = 2
        while (true) {
            val next = "$stem-$suffix$ext"
            if (usedLowerNames.add(next.lowercase(Locale.ROOT))) {
                return next
            }
            suffix += 1
        }
    }

    private fun <T> invokeOnEdt(block: () -> T): T {
        if (EventQueue.isDispatchThread()) return block()
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(block) }
        return requireNotNull(result).getOrThrow()
    }
}

internal class StagedExportSnapshot(
    private val snapshotDir: File,
    val files: List<RecordingExportFile>,
) : Closeable {
    private val closed = AtomicBoolean(false)

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runCatching { snapshotDir.deleteRecursively() }
    }
}
