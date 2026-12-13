package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryStageInstructionsTest {
    @Test fun `幕后结算同时指引打包和独立调用并列出有效席位`() {
        val gm = seat("主持", kind = "GM")
        val actor = seat("苏晚").copy(presence = "ABSENT")
        val retired = seat("已退场角色").copy(characterSnapshotJson = """{"retired":true}""")
        val ctx = StoryToolContext(gm, listOf(gm, actor, retired), null, hostStage = StoryHostStage.SETTLEMENT)
        val instruction = hostInstruction(StoryHostStage.SETTLEMENT, ctx)
        for (fragment in listOf("submit_host_settlement", "空 actions", "narration_cue", "同一个响应",
            "state_update", "set_actor_presence", "propose_player_choices", "shared", "PLAYER",
            "\"participant_id\":\"${actor.id}\"", "\"name\":\"苏晚\"")) {
            assertTrue(fragment, fragment in instruction)
        }
        assertFalse(retired.id in instruction)
        assertFalse("propose_player_choices" in hostInstruction(StoryHostStage.SETTLEMENT,
            ctx.copy(quickChoicesEnabled = false)))
    }

    @Test fun `普通角色在公开私聊重说和顺延时统一使用舞台叙事体`() {
        val actor = SessionParticipantEntity(
            id = "演员标识", sessionId = "房间标识", kind = "CHARACTER", displayName = "苏晚",
            characterSnapshotJson = "{}", sortIndex = 0, createdAt = 0, updatedAt = 0,
        )
        val config = StoryRoomConfig()
        val audience = listOf("陈默", "苏晚")
        val stages = mapOf(
            "公开" to actorInstruction(actor, null, reroll = false, config),
            "私聊" to actorInstruction(actor, audience, reroll = false, config),
            "公开重说" to actorInstruction(actor, null, reroll = true, config),
            "私聊重说" to actorInstruction(actor, audience, reroll = true, config),
            "顺延" to actorInstruction(actor, null, reroll = false, config, continuation = true),
        )
        val contract = listOf(
            "引号内的台词保持角色自然口吻",
            "引号外的动作、神态、体态和心理统一用第三人称",
            "以「${actor.displayName}」或「他」「她」指代自身",
            "台词外禁止使用第一人称「我」",
        )
        val missing = stages.flatMap { (stage, instruction) ->
            contract.filterNot { it in instruction }.map { "$stage 缺少 $it" }
        }
        assertEquals(emptyList<String>(), missing)
    }

    @Test fun `主持人戏外私聊排除普通角色的舞台叙事体契约`() {
        val host = SessionParticipantEntity(
            id = "主持人标识", sessionId = "房间标识", kind = "GM", displayName = "主持人",
            characterSnapshotJson = "{}", sortIndex = 0, createdAt = 0, updatedAt = 0,
        )
        val instruction = actorInstruction(host, listOf("陈默"), reroll = false, StoryRoomConfig())

        assertTrue("以戏外导演身份直接开始回应正文" in instruction)
        for (clause in listOf("引号内", "引号外", "第三人称", "第一人称")) {
            assertFalse("主持人戏外私聊包含 $clause", clause in instruction)
        }
    }

    @Test fun `旁白优先推进新变化并仅在自动篇幅时给出温和范围`() {
        val automatic = narratorInstruction(StoryRoomConfig(narratorWordTarget = 0))
        val fixed = narratorInstruction(StoryRoomConfig(narratorWordTarget = 360))
        for (instruction in listOf(automatic, fixed)) {
            assertTrue("紧邻上一轮旁白" in instruction)
            assertTrue("环境意象、物品细节与固定句式" in instruction)
            assertTrue("时间推移、动作后果与场景变化" in instruction)
        }
        assertTrue("2～3 个短段" in automatic)
        assertTrue("180～280 字" in automatic)
        assertTrue("约 360 字" in fixed)
        assertFalse("180～280 字" in fixed)
    }

    @Test fun `私聊受众与正文契约写入角色主持人和旁白指令`() {
        val actor = SessionParticipantEntity(
            id = "演员标识", sessionId = "房间标识", kind = "CHARACTER", displayName = "苏晚",
            characterSnapshotJson = "{}", sortIndex = 0, createdAt = 0, updatedAt = 0,
        )
        val config = StoryRoomConfig()
        val audience = listOf("陈默", "苏晚")
        val privateStages = listOf(
            actorInstruction(actor, audience, false, config),
            actorInstruction(actor.copy(kind = "GM"), audience, false, config),
            narratorInstruction(config, audience),
        )
        for (instruction in privateStages) {
            assertTrue(instruction.contains("私聊受众为陈默、苏晚"))
            assertTrue(instruction.contains("直接") && instruction.contains("禁止在正文开头"))
            assertTrue(instruction.contains("频道标签") && instruction.contains("署名"))
            assertFalse(instruction.contains(actor.id))
        }
        for (instruction in listOf(actorInstruction(actor, null, false, config), narratorInstruction(config))) {
            assertTrue(instruction.contains("公开") && instruction.contains("禁止在正文开头"))
            assertFalse(instruction.contains("私聊受众为"))
        }
    }

    @Test fun `流式缓冲每个半截标签并剥离多重前缀`() {
        val prefix = " \n [私聊：陈默、苏晚] 【私聊:苏晚】 [苏晚]: 【苏晚】： "
        for (end in 1..prefix.length) {
            val partial = prefix.take(end)
            assertEquals(partial, "", cleanStorySpeech(partial, "苏晚", streaming = true).cleanedText)
        }
        val output = prefix + "她轻轻敲了敲门。"
        val expected = StorySpeechText("她轻轻敲了敲门。", stripped = false)
        assertEquals(expected, cleanStorySpeech(output, "苏晚", streaming = true))
        assertEquals(expected, cleanStorySpeech(output, "苏晚"))
        assertEquals("门开了。", cleanStorySpeech("【私聊：陈默】[旁白]: 门开了。", "旁白").cleanedText)
        assertEquals("[苏晚", cleanStorySpeech("[苏晚", "苏晚").cleanedText)
    }

    @Test fun `方括号叙事引号正文链接与其他角色台词保持原样`() {
        val bodies = listOf(
            "【随身空间】已激活", "【系统提示】", "“【私聊：陈默】是什么意思？”",
            "“[私聊：陈默、苏晚] 是什么意思？”", "她低声问：[私聊：陈默、苏晚] 是什么意思？",
            "苏晚：“知道了。”\n[苏晚]: 她指着纸上的署名。", "[陈默]: “知道了。”",
            "[苏晚]低声说：“慢一点。”", "[私聊：规则](https://example.com)",
            "【私聊：这是一整句叙述。】她抬头。", "【私聊：${"长".repeat(97)}】她抬头。",
        )
        for (body in bodies) {
            assertEquals(body, cleanStorySpeech(body, "苏晚").cleanedText)
            assertEquals(body, cleanStorySpeech(body, "苏晚", streaming = true).cleanedText)
        }
    }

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
