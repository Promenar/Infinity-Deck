package com.promenar.infinity.voice.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.recording.RecordingExportFile
import com.promenar.infinity.recording.RecordingExportFormat
import com.promenar.infinity.recording.RecordingExportResult
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingScreenState
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.voice.ui.VoiceAppCommand
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Path
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class VoiceDesktopShellTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `启动参数解析支持命令行标志、内联赋值与系统属性回退`() {
        val defaults = parseVoiceDesktopLaunchOptions(emptyArray()) { null }
        assertThat(defaults.baseDir).isNull()
        assertThat(defaults.ephemeral).isFalse()
        assertThat(defaults.darkTheme).isNull()
        assertThat(defaults.initialSessionId).isNull()
        assertThat(defaults.importFiles).isEmpty()
        assertThat(defaults.importFile).isNull()
        assertThat(defaults.autoStartRecording).isFalse()
        assertThat(defaults.enableSystemTray).isTrue()

        val parsed = parseVoiceDesktopLaunchOptions(
            arrayOf(
                "-psn_0_481516",
                "--ephemeral",
                "--dark",
                "--base-dir",
                "/tmp/voice-sandbox",
                "--open-session",
                "session-001",
                "--import-file",
                "/tmp/meeting.m4a",
                "--import-file=/tmp/screen.mov",
                "--auto-start-recording",
            ),
        ) { null }
        assertThat(parsed.ephemeral).isTrue()
        assertThat(parsed.darkTheme).isTrue()
        assertThat(parsed.baseDir).isEqualTo(File("/tmp/voice-sandbox"))
        assertThat(parsed.initialSessionId).isEqualTo("session-001")
        assertThat(parsed.importFiles).containsExactly(File("/tmp/meeting.m4a"), File("/tmp/screen.mov")).inOrder()
        assertThat(parsed.importFile).isEqualTo(File("/tmp/meeting.m4a"))
        assertThat(parsed.autoStartRecording).isTrue()
        assertThat(parsed.enableSystemTray).isFalse()

        val fromProps = parseVoiceDesktopLaunchOptions(
            arrayOf("--light"),
        ) { key ->
            when (key) {
                VoiceDesktopLaunchPropertyKeys.BASE_DIR -> "/tmp/prop-voice"
                VoiceDesktopLaunchPropertyKeys.DARK -> "true"
                VoiceDesktopLaunchPropertyKeys.OPEN_SESSION -> "prop-session"
                VoiceDesktopLaunchPropertyKeys.IMPORT_FILE -> "/tmp/prop.wav"
                VoiceDesktopLaunchPropertyKeys.NO_TRAY -> "true"
                else -> null
            }
        }
        assertThat(fromProps.baseDir).isEqualTo(File("/tmp/prop-voice"))
        // 命令行 --light 应覆盖系统属性中的深色预设
        assertThat(fromProps.darkTheme).isFalse()
        assertThat(fromProps.initialSessionId).isEqualTo("prop-session")
        assertThat(fromProps.importFiles).containsExactly(File("/tmp/prop.wav"))
        assertThat(fromProps.enableSystemTray).isFalse()
    }

    @Test
    fun `启动参数对缺失必填值与冲突系统属性抛出清晰异常`() {
        assertThrows<IllegalArgumentException> {
            parseVoiceDesktopLaunchOptions(arrayOf("--base-dir")) { null }
        }
        assertThrows<IllegalArgumentException> {
            parseVoiceDesktopLaunchOptions(arrayOf("--open-session", "--dark")) { null }
        }
        assertThrows<IllegalArgumentException> {
            parseVoiceDesktopLaunchOptions(arrayOf("--import-file=")) { null }
        }
        assertThrows<IllegalArgumentException> {
            parseVoiceDesktopLaunchOptions(emptyArray()) { key ->
                when (key) {
                    VoiceDesktopLaunchPropertyKeys.LIGHT -> "true"
                    VoiceDesktopLaunchPropertyKeys.DARK -> "true"
                    else -> null
                }
            }
        }
    }

    @Test
    fun `Finder 拖放严格按支持音视频后缀过滤、去重并排除目录与无效路径`() {
        val root = tempDir.toFile()
        val mp3 = File(root, "Interview.MP3").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val m4a = File(root, "会议纪要.m4a").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val wav = File(root, "sample.wav").apply { writeBytes(byteArrayOf(7, 8)) }
        val aac = File(root, "clip.AAC").apply { writeBytes(byteArrayOf(9)) }
        val flac = File(root, "studio.flac").apply { writeBytes(byteArrayOf(10)) }
        val mp4 = File(root, "capture.mp4").apply { writeBytes(byteArrayOf(11)) }
        val mov = File(root, "quicktime.MOV").apply { writeBytes(byteArrayOf(12)) }
        val markdown = File(root, "notes.md").apply { writeText("# ignore") }
        val image = File(root, "cover.png").apply { writeBytes(byteArrayOf(13)) }
        val disguisedDir = File(root, "folder.mp3").apply { mkdirs() }
        val missingFile = File(root, "missing.wav")
        val hiddenDotFile = File(root, ".mp3").apply { writeBytes(byteArrayOf(14)) }

        val candidates = listOf(
            markdown,
            mp3,
            disguisedDir,
            m4a,
            mp3,
            image,
            missingFile,
            hiddenDotFile,
            wav,
            aac,
            flac,
            mp4,
            mov,
        )

        val filtered = VoiceDesktopDropTarget.filterSupportedImportFiles(candidates, requireRegularFile = true)
        assertThat(filtered).containsExactly(mp3, m4a, wav, aac, flac, mp4, mov).inOrder()

        val commands = VoiceDesktopDropTarget.toImportCommands(listOf(m4a, markdown, mov), requireRegularFile = true)
        assertThat(commands).containsExactly(
            VoiceAppCommand.ImportExternalFile(file = m4a, displayName = "会议纪要.m4a"),
            VoiceAppCommand.ImportExternalFile(file = mov, displayName = "quicktime.MOV"),
        ).inOrder()
    }

    @Test
    fun `Finder URI 列表与 Transferable 解包支持中文空格路径并忽略非本地链接`() {
        val target = tempDir.resolve("访谈 录音 01.m4a").toFile().apply { writeBytes(byteArrayOf(1, 2)) }
        val uriListText = buildString {
            appendLine("# Finder URI list")
            appendLine(target.toURI().toASCIIString())
            appendLine("https://example.com/remote.mp3")
            appendLine("")
        }

        val parsedFromUri = VoiceDesktopDropTarget.parseDroppedUriList(uriListText)
        assertThat(parsedFromUri).containsExactly(target)

        val uriFlavor = DataFlavor("text/uri-list;class=java.lang.String")
        val fakeTransferable = object : Transferable {
            override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(uriFlavor)
            override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor.match(uriFlavor)
            override fun getTransferData(flavor: DataFlavor): Any {
                if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
                return uriListText
            }
        }
        assertThat(VoiceDesktopDropTarget.extractTransferableFiles(fakeTransferable)).containsExactly(target)
    }

    @Test
    fun `系统托盘计时与状态文案准确区分空闲、录音中、暂停与跨小时时长`() {
        assertThat(formatVoiceTrayDuration(-500L)).isEqualTo("00:00")
        assertThat(formatVoiceTrayDuration(0L)).isEqualTo("00:00")
        assertThat(formatVoiceTrayDuration(135_000L)).isEqualTo("02:15")
        assertThat(formatVoiceTrayDuration(3_725_000L)).isEqualTo("1:02:05")

        val idleSnapshot = deriveVoiceTraySnapshot(
            brandName = "Infinity Voice",
            screenState = RecordingScreenState(),
            windowVisible = true,
        )
        assertThat(idleSnapshot.status).isEqualTo(VoiceTrayRecordingStatus.IDLE)
        assertThat(idleSnapshot.isCaptureActive).isFalse()
        val idleLabels = formatVoiceTrayMenuLabels(idleSnapshot)
        assertThat(idleLabels.tooltip).isEqualTo("Infinity Voice")
        assertThat(idleLabels.showWindowLabel).isEqualTo("显示主窗口")
        assertThat(idleLabels.recordActionLabel).isEqualTo("开始录音")
        assertThat(idleLabels.importMediaLabel).isEqualTo("导入音视频")
        assertThat(idleLabels.quitLabel).isEqualTo("退出")

        val activeSession = RecordingSession(
            id = "rec-1",
            createdAt = 1_700_000_000_000L,
            title = "产品评审",
            phase = RecordingPhase.Recording,
            audioBytes = 32L * 83_000L,
        )
        val recordingSnapshot = deriveVoiceTraySnapshot(
            brandName = "Infinity Voice",
            screenState = RecordingScreenState(
                sessions = listOf(activeSession),
                activeId = "rec-1",
                durationMs = 83_000L,
            ),
            windowVisible = false,
        )
        assertThat(recordingSnapshot.status).isEqualTo(VoiceTrayRecordingStatus.RECORDING)
        assertThat(recordingSnapshot.isCaptureActive).isTrue()
        val recordingLabels = formatVoiceTrayMenuLabels(recordingSnapshot)
        assertThat(recordingLabels.recordActionLabel).isEqualTo("停止录音（01:23）")
        assertThat(recordingLabels.tooltip).isEqualTo("Infinity Voice · 录音中 01:23")

        val pausedSession = activeSession.copy(
            phase = RecordingPhase.Paused,
            audioBytes = 32L * 45_000L,
        )
        val pausedSnapshot = deriveVoiceTraySnapshot(
            brandName = "Infinity Voice",
            screenState = RecordingScreenState(
                sessions = listOf(pausedSession),
                activeId = "rec-1",
                durationMs = 0L,
            ),
            windowVisible = false,
        )
        assertThat(pausedSnapshot.status).isEqualTo(VoiceTrayRecordingStatus.PAUSED)
        val pausedLabels = formatVoiceTrayMenuLabels(pausedSnapshot)
        assertThat(pausedLabels.recordActionLabel).isEqualTo("停止录音（已暂停 00:45）")
        assertThat(pausedLabels.tooltip).isEqualTo("Infinity Voice · 已暂停 00:45")
    }

    @Test
    fun `矢量托盘图标在空闲与录音状态绘制清晰的声波纹与高亮状态点`() {
        val idleDark = renderVoiceTrayIconImage(
            sizePx = 36,
            status = VoiceTrayRecordingStatus.IDLE,
            darkMenuBar = true,
        )
        val recordingDark = renderVoiceTrayIconImage(
            sizePx = 36,
            status = VoiceTrayRecordingStatus.RECORDING,
            darkMenuBar = true,
        )
        val pausedLight = renderVoiceTrayIconImage(
            sizePx = 36,
            status = VoiceTrayRecordingStatus.PAUSED,
            darkMenuBar = false,
        )

        assertThat(countVisiblePixels(idleDark)).isGreaterThan(40)
        assertThat(countRedHighlightPixels(idleDark)).isEqualTo(0)
        assertThat(countRedHighlightPixels(recordingDark)).isGreaterThan(15)
        assertThat(countAmberHighlightPixels(pausedLight)).isGreaterThan(15)
    }

    @Test
    fun `导出文件辅助函数正确补齐扩展名、阻断路径穿越并支持多页快照复制`() {
        val dir = tempDir.toFile()
        assertThat(
            VoiceDesktopFileDialogs.ensureExportFileExtension(File(dir, "纪要"), RecordingExportFormat.MARKDOWN).name,
        ).isEqualTo("纪要.md")
        assertThat(
            VoiceDesktopFileDialogs.ensureExportFileExtension(File(dir, "纪要.MD"), RecordingExportFormat.MARKDOWN).name,
        ).isEqualTo("纪要.MD")

        assertThat(VoiceDesktopFileDialogs.sanitizeExportLeafName("../../etc/passwd", "fallback.png"))
            .isEqualTo("passwd")
        assertThat(VoiceDesktopFileDialogs.sanitizeExportLeafName("..", "fallback.png"))
            .isEqualTo("fallback.png")

        val stageWorkDir = File(dir, "work").apply { mkdirs() }
        val page1 = File(stageWorkDir, "p1.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val page2 = File(stageWorkDir, "p2.png").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val exportResult = RecordingExportResult(
            files = listOf(
                RecordingExportFile(page1, "../report-page.png", "image/png"),
                RecordingExportFile(page2, "report-page.png", "image/png"),
            ),
            workDir = stageWorkDir,
        )

        val snapshot = VoiceDesktopFileDialogs.snapshotExportResult(exportResult, cacheRootDir = File(dir, "cache"))
        try {
            // 即便原始导出工作目录提前被清理，快照中的文件依然完整可读
            stageWorkDir.deleteRecursively()
            val outDir = File(dir, "exported-pages")
            val planned = VoiceDesktopFileDialogs.planMultiFileExportTargets(outDir, snapshot.files)
            val saved = VoiceDesktopFileDialogs.copyStagedExportFiles(planned)

            assertThat(saved.map(File::getName)).containsExactly("report-page.png", "report-page-2.png").inOrder()
            assertThat(saved[0].readBytes()).isEqualTo(byteArrayOf(1, 2, 3))
            assertThat(saved[1].readBytes()).isEqualTo(byteArrayOf(4, 5, 6))
        } finally {
            snapshot.close()
        }
    }

    @Test
    fun `一次性沙箱内存密钥存储隔离读写并做防御性拷贝`() {
        val store = InMemoryVoiceSecretStore()
        val id = SecretId("byok.openai")
        val raw = byteArrayOf(10, 20, 30)
        store.put(id, raw)
        raw.fill(0)

        val loaded = store.get(id)
        assertThat(loaded).isEqualTo(byteArrayOf(10, 20, 30))
        loaded?.fill(99)
        assertThat(store.get(id)).isEqualTo(byteArrayOf(10, 20, 30))

        store.remove(id)
        assertThat(store.contains(id)).isFalse()
        assertThat(store.get(id)).isNull()
    }

    private fun countVisiblePixels(image: BufferedImage): Int {
        var count = 0
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val alpha = (image.getRGB(x, y) ushr 24) and 0xFF
                if (alpha > 32) count += 1
            }
        }
        return count
    }

    private fun countRedHighlightPixels(image: BufferedImage): Int {
        var count = 0
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val argb = image.getRGB(x, y)
                val a = (argb ushr 24) and 0xFF
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                if (a > 200 && r > 220 && g < 90 && b < 80) {
                    count += 1
                }
            }
        }
        return count
    }

    private fun countAmberHighlightPixels(image: BufferedImage): Int {
        var count = 0
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val argb = image.getRGB(x, y)
                val a = (argb ushr 24) and 0xFF
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                if (a > 200 && r > 220 && g in 120..195 && b < 50) {
                    count += 1
                }
            }
        }
        return count
    }
}
