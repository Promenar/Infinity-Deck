package com.promenar.infinity.data.story.context

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryTurnContextBuilderTest : StoryTestRoom() {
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
