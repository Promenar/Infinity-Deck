package com.promenar.infinity.voice.desktop

import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingScreenState
import com.promenar.infinity.recording.recordingTimestamp
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import java.awt.AlphaComposite
import java.awt.Color as AwtColor
import java.awt.EventQueue
import java.awt.GradientPaint
import java.awt.GraphicsEnvironment
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.geom.Ellipse2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BaseMultiResolutionImage
import java.awt.image.BufferedImage
import java.io.Closeable
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** 菜单栏托盘展示的录音采集状态。 */
internal enum class VoiceTrayRecordingStatus {
    IDLE,
    OPENING,
    RECORDING,
    PAUSED,
}

/** 菜单栏托盘不可变视图快照。 */
internal data class VoiceTraySnapshot(
    val brandName: String = VoiceBrandConfig.DEFAULT_DISPLAY_NAME,
    val status: VoiceTrayRecordingStatus = VoiceTrayRecordingStatus.IDLE,
    val durationMs: Long = 0L,
    val windowVisible: Boolean = true,
) {
    /** 当前是否存在活跃录音会话（含启动中、采集中或暂停待续录）。 */
    val isCaptureActive: Boolean
        get() = status != VoiceTrayRecordingStatus.IDLE
}

/** 菜单栏托盘提示与菜单项文案模型。 */
internal data class VoiceTrayMenuLabels(
    val tooltip: String,
    val showWindowLabel: String,
    val recordActionLabel: String,
    val importMediaLabel: String,
    val quitLabel: String,
)

/** 从 [RecordingScreenState] 派生菜单栏托盘快照。 */
internal fun deriveVoiceTraySnapshot(
    brandName: String,
    screenState: RecordingScreenState,
    windowVisible: Boolean,
): VoiceTraySnapshot {
    val activeSession = screenState.activeId?.let { activeId ->
        screenState.sessions.firstOrNull { it.id == activeId }
    }
    val status = when {
        screenState.opening -> VoiceTrayRecordingStatus.OPENING
        activeSession?.phase == RecordingPhase.Paused -> VoiceTrayRecordingStatus.PAUSED
        screenState.activeId != null -> VoiceTrayRecordingStatus.RECORDING
        else -> VoiceTrayRecordingStatus.IDLE
    }
    val rawDurationMs = when {
        screenState.durationMs > 0L -> screenState.durationMs
        activeSession != null -> activeSession.durationMs
        else -> 0L
    }
    return VoiceTraySnapshot(
        brandName = brandName.ifBlank { VoiceBrandConfig.DEFAULT_DISPLAY_NAME },
        status = status,
        durationMs = rawDurationMs.coerceAtLeast(0L),
        windowVisible = windowVisible,
    )
}

/** 将毫秒时长格式化为托盘实时计时文案（`00:00` 或 `1:02:03`）。 */
internal fun formatVoiceTrayDuration(durationMs: Long): String =
    recordingTimestamp(durationMs.coerceAtLeast(0L))

/** 生成菜单栏托盘标准轻量菜单文案。 */
internal fun formatVoiceTrayMenuLabels(snapshot: VoiceTraySnapshot): VoiceTrayMenuLabels {
    val timerText = formatVoiceTrayDuration(snapshot.durationMs)
    val tooltip = when (snapshot.status) {
        VoiceTrayRecordingStatus.IDLE -> snapshot.brandName
        VoiceTrayRecordingStatus.OPENING -> "${snapshot.brandName} · 录音准备中"
        VoiceTrayRecordingStatus.RECORDING -> "${snapshot.brandName} · 录音中 $timerText"
        VoiceTrayRecordingStatus.PAUSED -> "${snapshot.brandName} · 已暂停 $timerText"
    }
    val recordActionLabel = when (snapshot.status) {
        VoiceTrayRecordingStatus.IDLE -> "开始录音"
        VoiceTrayRecordingStatus.OPENING -> "停止录音（$timerText）"
        VoiceTrayRecordingStatus.RECORDING -> "停止录音（$timerText）"
        VoiceTrayRecordingStatus.PAUSED -> "停止录音（已暂停 $timerText）"
    }
    return VoiceTrayMenuLabels(
        tooltip = tooltip,
        showWindowLabel = "显示主窗口",
        recordActionLabel = recordActionLabel,
        importMediaLabel = "导入音视频",
        quitLabel = "退出",
    )
}

/**
 * 纯矢量绘制菜单栏声波纹图标：
 * - 空闲态为 5 根圆角对称声波柱；
 * - 录音态在右上角镂空安全边距并叠加高对比高亮状态点（录音中绯红点、暂停态琥珀点）。
 */
internal fun renderVoiceTrayIconImage(
    sizePx: Int = 36,
    status: VoiceTrayRecordingStatus = VoiceTrayRecordingStatus.IDLE,
    darkMenuBar: Boolean = true,
): BufferedImage {
    val size = sizePx.coerceAtLeast(16)
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)

        val barColor = if (darkMenuBar) {
            AwtColor(255, 255, 255, 236)
        } else {
            AwtColor(24, 24, 28, 228)
        }
        g.color = barColor

        val barHeights = floatArrayOf(0.30f, 0.58f, 0.84f, 0.54f, 0.28f)
        val barWidth = (size * 0.105f).coerceAtLeast(1.8f)
        val gap = (size * 0.068f).coerceAtLeast(1.2f)
        val totalWidth = barHeights.size * barWidth + (barHeights.size - 1) * gap
        val startX = (size - totalWidth) / 2f
        val maxBarHeight = size * 0.80f

        barHeights.forEachIndexed { index, ratio ->
            val h = (maxBarHeight * ratio).coerceAtLeast(barWidth)
            val x = startX + index * (barWidth + gap)
            val y = (size - h) / 2f
            g.fill(RoundRectangle2D.Float(x, y, barWidth, h, barWidth, barWidth))
        }

        if (status != VoiceTrayRecordingStatus.IDLE) {
            val dotDiameter = (size * 0.30f).coerceAtLeast(5.0f)
            val dotX = size - dotDiameter - size * 0.06f
            val dotY = size * 0.06f
            val haloPadding = (size * 0.055f).coerceAtLeast(1.0f)

            g.composite = AlphaComposite.Clear
            g.fill(
                Ellipse2D.Float(
                    dotX - haloPadding,
                    dotY - haloPadding,
                    dotDiameter + haloPadding * 2f,
                    dotDiameter + haloPadding * 2f,
                ),
            )
            g.composite = AlphaComposite.SrcOver
            g.color = when (status) {
                VoiceTrayRecordingStatus.PAUSED -> AwtColor(255, 159, 10, 255)
                VoiceTrayRecordingStatus.OPENING,
                VoiceTrayRecordingStatus.RECORDING -> AwtColor(255, 59, 48, 255)
                VoiceTrayRecordingStatus.IDLE -> barColor
            }
            g.fill(Ellipse2D.Float(dotX, dotY, dotDiameter, dotDiameter))
        }
    } finally {
        g.dispose()
    }
    return image
}

/** 绘制开发态 Dock 与窗口矢量应用图标（深邃圆角底板 + 声波纹徽标）。 */
internal fun renderVoiceDesktopAppIconImage(sizePx: Int = 512): BufferedImage {
    val size = sizePx.coerceAtLeast(64)
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)

        val inset = size * 0.08f
        val cardSize = size - inset * 2f
        val corner = cardSize * 0.225f
        g.paint = GradientPaint(
            inset,
            inset,
            AwtColor(28, 32, 42, 255),
            inset,
            inset + cardSize,
            AwtColor(14, 16, 22, 255),
        )
        g.fill(RoundRectangle2D.Float(inset, inset, cardSize, cardSize, corner, corner))

        g.color = AwtColor(255, 255, 255, 28)
        g.draw(RoundRectangle2D.Float(inset + 1f, inset + 1f, cardSize - 2f, cardSize - 2f, corner, corner))

        val barHeights = floatArrayOf(0.26f, 0.52f, 0.78f, 0.48f, 0.24f)
        val barWidth = cardSize * 0.082f
        val gap = cardSize * 0.056f
        val totalWidth = barHeights.size * barWidth + (barHeights.size - 1) * gap
        val startX = (size - totalWidth) / 2f
        val maxHeight = cardSize * 0.64f

        g.paint = GradientPaint(
            0f,
            size * 0.22f,
            AwtColor(124, 184, 255, 255),
            0f,
            size * 0.78f,
            AwtColor(78, 134, 248, 255),
        )
        barHeights.forEachIndexed { index, ratio ->
            val h = maxHeight * ratio
            val x = startX + index * (barWidth + gap)
            val y = (size - h) / 2f
            g.fill(RoundRectangle2D.Float(x, y, barWidth, h, barWidth, barWidth))
        }
    } finally {
        g.dispose()
    }
    return image
}

/**
 * 轻量级原生 [SystemTray] 控制器：
 * 在系统菜单栏驻留声波纹图标与「显示主窗口」「开始/停止录音（带实时时长）」「导入音视频」「退出」四项核心操作。
 */
internal class VoiceDesktopTrayController private constructor(
    private val tray: SystemTray?,
    private val trayIcon: TrayIcon?,
    private val showWindowItem: MenuItem?,
    private val recordActionItem: MenuItem?,
    private val importMediaItem: MenuItem?,
    private val quitItem: MenuItem?,
    private val darkMenuBarProvider: () -> Boolean,
) : Closeable {

    private val closed = AtomicBoolean(false)

    @Volatile
    private var lastLabels: VoiceTrayMenuLabels? = null

    @Volatile
    private var lastIconKey: Pair<VoiceTrayRecordingStatus, Boolean>? = null

    /** 当前系统托盘图标是否已成功挂载至 macOS 菜单栏。 */
    val isInstalled: Boolean
        get() = tray != null && trayIcon != null && !closed.get()

    fun update(snapshot: VoiceTraySnapshot) {
        if (!isInstalled) return
        val labels = formatVoiceTrayMenuLabels(snapshot)
        val darkMenuBar = darkMenuBarProvider()
        val iconKey = snapshot.status to darkMenuBar
        if (labels == lastLabels && iconKey == lastIconKey) return

        runOnAwtEdtAsync {
            if (closed.get() || trayIcon == null) return@runOnAwtEdtAsync
            if (iconKey != lastIconKey) {
                trayIcon.image = buildMultiResTrayImage(snapshot.status, darkMenuBar)
                lastIconKey = iconKey
            }
            if (labels != lastLabels) {
                trayIcon.toolTip = labels.tooltip
                showWindowItem?.label = labels.showWindowLabel
                recordActionItem?.label = labels.recordActionLabel
                importMediaItem?.label = labels.importMediaLabel
                quitItem?.label = labels.quitLabel
                lastLabels = labels
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        val activeTray = tray ?: return
        val activeIcon = trayIcon ?: return
        runOnAwtEdtAsync {
            runCatching { activeTray.remove(activeIcon) }
        }
    }

    companion object {
        fun noop(): VoiceDesktopTrayController = VoiceDesktopTrayController(
            tray = null,
            trayIcon = null,
            showWindowItem = null,
            recordActionItem = null,
            importMediaItem = null,
            quitItem = null,
            darkMenuBarProvider = { true },
        )

        fun install(
            initialSnapshot: VoiceTraySnapshot,
            onShowMainWindow: () -> Unit,
            onToggleRecording: () -> Unit,
            onImportMedia: () -> Unit,
            onQuit: () -> Unit,
            darkMenuBarProvider: () -> Boolean = ::detectMacDarkAppearance,
        ): VoiceDesktopTrayController {
            if (GraphicsEnvironment.isHeadless() || !runCatching { SystemTray.isSupported() }.getOrDefault(false)) {
                return noop()
            }
            var created: VoiceDesktopTrayController? = null
            val installer = {
                created = runCatching {
                    val systemTray = SystemTray.getSystemTray()
                    val darkMenuBar = darkMenuBarProvider()
                    val labels = formatVoiceTrayMenuLabels(initialSnapshot)
                    val popup = PopupMenu()

                    val showItem = MenuItem(labels.showWindowLabel).apply {
                        addActionListener { onShowMainWindow() }
                    }
                    val recordItem = MenuItem(labels.recordActionLabel).apply {
                        addActionListener { onToggleRecording() }
                    }
                    val importItem = MenuItem(labels.importMediaLabel).apply {
                        addActionListener { onImportMedia() }
                    }
                    val quitMenuItem = MenuItem(labels.quitLabel).apply {
                        addActionListener { onQuit() }
                    }

                    popup.add(showItem)
                    popup.add(recordItem)
                    popup.add(importItem)
                    popup.addSeparator()
                    popup.add(quitMenuItem)

                    val icon = TrayIcon(
                        buildMultiResTrayImage(initialSnapshot.status, darkMenuBar),
                        labels.tooltip,
                        popup,
                    ).apply {
                        isImageAutoSize = true
                        addActionListener { onShowMainWindow() }
                    }
                    systemTray.add(icon)

                    VoiceDesktopTrayController(
                        tray = systemTray,
                        trayIcon = icon,
                        showWindowItem = showItem,
                        recordActionItem = recordItem,
                        importMediaItem = importItem,
                        quitItem = quitMenuItem,
                        darkMenuBarProvider = darkMenuBarProvider,
                    ).also { controller ->
                        controller.lastLabels = labels
                        controller.lastIconKey = initialSnapshot.status to darkMenuBar
                    }
                }.getOrNull()
            }
            if (EventQueue.isDispatchThread()) {
                installer()
            } else {
                runCatching { EventQueue.invokeAndWait(installer) }
            }
            return created ?: noop()
        }

        private fun buildMultiResTrayImage(
            status: VoiceTrayRecordingStatus,
            darkMenuBar: Boolean,
        ): BaseMultiResolutionImage = BaseMultiResolutionImage(
            renderVoiceTrayIconImage(sizePx = 18, status = status, darkMenuBar = darkMenuBar),
            renderVoiceTrayIconImage(sizePx = 36, status = status, darkMenuBar = darkMenuBar),
        )

        private fun runOnAwtEdtAsync(action: () -> Unit) {
            if (EventQueue.isDispatchThread()) {
                action()
            } else {
                EventQueue.invokeLater(action)
            }
        }
    }
}

/** 轻量探测并缓存 macOS 系统外观深浅色（每 10 秒刷新一次，避免高频子进程开销）。 */
private object MacAppearanceDetector {
    private const val CACHE_TTL_NANOS = 10_000_000_000L

    @Volatile
    private var cachedDark: Boolean = true

    @Volatile
    private var cachedAtNanos: Long = 0L

    fun isDark(): Boolean {
        val now = System.nanoTime()
        if (cachedAtNanos != 0L && now - cachedAtNanos < CACHE_TTL_NANOS) {
            return cachedDark
        }
        val detected = runCatching {
            if (!System.getProperty("os.name", "").startsWith("Mac")) return@runCatching true
            val process = ProcessBuilder("/usr/bin/defaults", "read", "-g", "AppleInterfaceStyle")
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(400, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching cachedDark
            }
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.exitValue() == 0 && output.contains("Dark", ignoreCase = true)
        }.getOrDefault(true)
        cachedDark = detected
        cachedAtNanos = now
        return detected
    }
}

internal fun detectMacDarkAppearance(): Boolean = MacAppearanceDetector.isDark()
