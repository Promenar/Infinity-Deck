package com.promenar.infinity.recording

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RecordingHotwordFormatterTest {
    private val formatter: RecordingHotwordFormatter = DefaultRecordingHotwordFormatter
    private val vocabulary = "会议纪要助手语音增强录中文年月".toSet()
    private val phrases = listOf(
        "会议纪要",
        "Infinity Deck",
        "会议纪要AI助手",
        "GTCRN语音增强",
        "iPhone 录音",
        "中文 ABC 中文",
        "2026年12月",
    ).mapIndexed { index, text -> RecordingHotword("word-$index", text) }

    @Test
    fun `BPE 为 CJK 字符加空格并保留拉丁词与数字片段`() {
        assertEquals(
            listOf(
                "会 议 纪 要", "Infinity Deck", "会 议 纪 要 AI 助 手", "GTCRN 语 音 增 强",
                "iPhone 录 音", "中 文 ABC 中 文", "2026 年 12 月",
            ),
            formatter.format(phrases, vocabulary, RecordingTokenizerKind.BPE_CJK_SPACED),
        )
    }

    @Test
    fun `BBPE 保留中英混排短语`() {
        assertEquals(
            phrases.map { it.text },
            formatter.format(phrases, vocabulary, RecordingTokenizerKind.BBPE_RAW),
        )
    }

    @Test
    fun `CHAR 按非空白字符切分整个短语`() {
        assertEquals(
            listOf(
                "会 议 纪 要", "I n f i n i t y D e c k", "会 议 纪 要 A I 助 手",
                "G T C R N 语 音 增 强", "i P h o n e 录 音", "中 文 A B C 中 文", "2 0 2 6 年 1 2 月",
            ),
            formatter.format(phrases, vocabulary, RecordingTokenizerKind.CHAR),
        )
    }

    @Test
    fun `规范化首尾连续空白和识别器分隔符并去除空词`() {
        val entries = listOf(
            RecordingHotword("mixed", " \t会议纪要 / AI\r\n助手  "),
            RecordingHotword("latin", "  Infinity\t  Deck  "),
            RecordingHotword("empty", " /\r\n\t "),
        )
        assertEquals(
            listOf("会 议 纪 要 AI 助 手", "Infinity Deck"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.BPE_CJK_SPACED),
        )
        assertEquals(
            listOf("会议纪要 AI 助手", "Infinity Deck"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.BBPE_RAW),
        )
        assertEquals(
            listOf("会 议 纪 要 A I 助 手", "I n f i n i t y D e c k"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.CHAR),
        )
    }

    @Test
    fun `BBPE 与 CHAR 处理全角和不换行空格`() {
        val entries = listOf(RecordingHotword("unicode-space", "\u3000中文\u00a0\u3000ABC\u3000"))
        assertEquals(
            listOf("中文 ABC"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.BBPE_RAW),
        )
        assertEquals(
            listOf("中 文 A B C"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.CHAR),
        )
    }

    @Test
    fun `各格式优先使用读法并过滤写法或读法含词表外汉字的条目且按结果去重`() {
        val entries = listOf(
            RecordingHotword("valid", "会议纪要", "AI助手"),
            RecordingHotword("duplicate", "  AI助手  "),
            RecordingHotword("unknown-text", "蔺", "Unknown"),
            RecordingHotword("unknown-spoken", "录音", "蔺"),
            RecordingHotword("latin", "Infinity Deck", "  "),
        )
        assertEquals(
            listOf("AI 助 手", "Infinity Deck"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.BPE_CJK_SPACED),
        )
        assertEquals(
            listOf("AI助手", "Infinity Deck"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.BBPE_RAW),
        )
        assertEquals(
            listOf("A I 助 手", "I n f i n i t y D e c k"),
            formatter.format(entries, vocabulary, RecordingTokenizerKind.CHAR),
        )
    }

    @Test
    fun `默认格式与既有识别器入口契约一致`() {
        val entries = phrases + listOf(
            RecordingHotword("spoken", "Infinity Deck", "AI助手"),
            RecordingHotword("duplicate", "  会议纪要  "),
            RecordingHotword("unknown", "蔺"),
            RecordingHotword("empty", "/\n"),
        )
        val expected = formatter.format(entries, vocabulary, RecordingTokenizerKind.BPE_CJK_SPACED)
        assertEquals(expected, formatter.format(entries, vocabulary))
        assertEquals(expected, recordingRecognizerHotwords(entries, vocabulary))
    }
}
