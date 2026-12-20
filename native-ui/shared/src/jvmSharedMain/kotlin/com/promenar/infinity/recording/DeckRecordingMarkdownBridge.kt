package com.promenar.infinity.recording

import com.promenar.infinity.ui.common.MarkdownText

/**
 * Deck 宿主录音整理稿富排版桥接：
 * 在 Deck 运行态与截图测试中将 [RecordingSummaryMarkdownRegistry] 挂载至完整 [MarkdownText]，
 * 保留 32 类富媒体块渲染与墨迹行高裁切，确保既有页面与截图基线零像素漂移。
 */
object DeckRecordingMarkdownBridge {
    private val renderer = RecordingSummaryMarkdownRenderer { markdown, _, _, modifier ->
        MarkdownText(
            markdown = markdown,
            fontSize = 15,
            compactSpacing = false,
            modifier = modifier,
        )
    }

    init {
        RecordingSummaryMarkdownRegistry.install(renderer)
    }

    fun install() {
        RecordingSummaryMarkdownRegistry.install(renderer)
    }
}
