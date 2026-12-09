package com.promenar.infinity.data.story.orchestration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryStageInstructionsTest {
    @Test fun `状态卡下的子标题和嵌套围栏都属于状态卡`() {
        val cases = listOf(
            "门开了。\n\n## 状态卡\n### 基础属性\n- 生命值：10\n",
            "门开了。\n\n【状态卡】\n````text\n```\n\n生命值剩余十点。\n````\n",
            "门开了。\n\n## 状态卡\n### 基础属性\n\n生命值剩余十点。\n",
            "门开了。\n\n【状态卡】\n````text\n    ````\n生命值剩余十点。\n````\n",
        )
        for (text in cases) {
            assertEquals(StorySpeechText("门开了。", stripped = true), stripStoryPanelBlocks(text))
            assertEquals("门开了。", stripStoryPanelBlocks(text, streaming = true).cleanedText)
        }
        val nextSection = cases[2] + "\n## 正文\n她走进门厅。"
        assertEquals("门开了。\n\n## 正文\n她走进门厅。", stripStoryPanelBlocks(nextSection).cleanedText)
    }

    @Test fun `保留句内标签引用和空行后的对白`() {
        for (mention in listOf(
            "她把写着【状态卡】的纸递给我。", "她说：“别急！【状态卡】还在包里。”",
            "她犹豫着念出……【状态卡】三个字。", "她说：“别急！\n【状态卡】还在包里。”",
        )) {
            assertEquals(StorySpeechText(mention, stripped = false), stripStoryPanelBlocks(mention))
        }
        for (dialogue in listOf("她低声说：“快走。”", "林岚：“快走。”", "林岚：“快走”")) {
            val text = "门开了。\n\n【状态卡】\n生命值：10\n\n$dialogue"
            assertEquals("门开了。\n\n$dialogue", stripStoryPanelBlocks(text).cleanedText)
        }
    }

    @Test fun `独立面板标题和同行尾部区块剥离并恢复叙事`() {
        for (marker in listOf("### 数值面板", "### 状态面板", "### 状态卡", "[状态卡]")) {
            val text = "门开了。\n\n$marker\n| 生命值 | 10 |\n\n她走进门厅。\n\n "
            assertEquals("门开了。\n\n她走进门厅。", stripStoryPanelBlocks(text).cleanedText)
        }
        assertEquals("门开了。", stripStoryPanelBlocks("门开了。【状态卡】生命值：10").cleanedText)
    }

    @Test fun `预览等待确认半截标题和标记`() {
        for (pending in listOf("### 数值", "###状态", "#状态卡", "【状态", "[状态")) {
            assertEquals("门开了。", stripStoryPanelBlocks("门开了。\n\n$pending", streaming = true).cleanedText)
        }
        assertTrue(stripStoryPanelBlocks("#状态卡").stripped)
        assertFalse(stripStoryPanelBlocks("### 状态卡片的渊源").stripped)
    }
}
