package com.promenar.infinity.data.story.context

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryTurnContextBuilderTest : StoryTestRoom() {
    @Test fun `角色自述按顺序注入灵魂字段且旁白和主持仅得到公开外在摘要`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("青羽").copy(
            appearance = "蓝斗篷", speechStyle = "轻声短句", mannerisms = "转笔", boundaries = "拒绝毁约",
            secretNotes = "隐藏身份",
        ), actor("主持", gm = true)))
        val seat = db.storyRoomDao().getParticipants(room.sessionId).first { it.kind == "CHARACTER" }
        val speaker = StoryReader.Character(seat.id)
        val access = StoryAccessPolicy(db)
        val builder = StoryTurnContextBuilder(db)
        suspend fun prompt(reader: StoryReader): String =
            builder.build(access.openScope(room.sessionId, StoryReader.Player, reader), StoryContextOptions(query = "开场"))
                .messages.joinToString("\n") { it.content }
        val own = prompt(speaker)
        val labels = listOf("外貌形象", "语言风格与口癖", "行为习惯与小动作", "行动原则与底线")
        assertTrue(labels.all { it in own })
        val positions = labels.map { own.indexOf(it) }
        assertEquals(positions.sorted(), positions)
        for (reader in listOf(StoryReader.Player, StoryReader.Gm)) {
            val public = prompt(reader)
            assertTrue("蓝斗篷" in public && "转笔" in public)
            assertFalse(listOf("隐藏身份", "轻声短句", "拒绝毁约").any { it in public })
        }
    }

    @Test fun `旧检索记忆按来源发言者清洗并计入正文用量`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("苏晚"), actor("陈默")))
        val id = room.sessionId
        val (su, chen) = db.storyRoomDao().getParticipants(id)
        val audience = listOf("PLAYER", su.id, chen.id)
        val row = message(id, " 【私聊：陈默、苏晚】 [陈默]：钟楼", room.activeHeadMessageId, "CHARACTER", chen.id, audience)
        val speaker = StoryReader.Character(su.id)
        val access = StoryAccessPolicy(db)
        val scope = access.openScope(id, StoryReader.Player, speaker, audience)
        val retrieval = StoryRetrievalService(db)
        retrieval.storeMemory(scope, "旧记忆", listOf(row.id), row.content)
        retrieval.storeMemory(scope, "正文引用", listOf(row.id), "“[私聊：陈默、苏晚]”写在钟楼门上。")
        val builder = StoryTurnContextBuilder(db)
        val options = StoryContextOptions(query = "钟楼")
        val context = builder.build(scope, options)
        val expected = setOf("钟楼", "“[私聊：陈默、苏晚]”写在钟楼门上。")
        assertEquals(expected, context.memory.map { it.text }.toSet())
        val injected = context.usageParts.single { it.id == "rag_history" }.content
        assertEquals(expected, injected.lines().drop(1).toSet())
        assertFalse(context.messages.any { "[陈默]：" in it.content || "【私聊：" in it.content })
        val public = builder.build(access.openScope(id, StoryReader.Player, speaker), options)
        assertEquals(emptyList<String>(), public.memory.map { it.text })
        assertFalse(public.messages.any { "钟楼" in it.content })
    }
}
