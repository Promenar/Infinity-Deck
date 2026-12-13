package com.promenar.infinity.data.story.context

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryStateProjectionTest : StoryTestRoom() {
    @Test fun `Room 状态版本按实际出站受众只投影已授权时钟`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft(
            "剧场", listOf(actor("甲"), actor("乙"), actor("主持", gm = true)),
            opening = "公开开场", perspective = StoryPerspective.DIRECTOR,
        ))
        val id = room.sessionId
        val seats = db.storyRoomDao().getParticipants(id)
        val first = seats.first { it.displayName == "甲" }.id
        val other = seats.first { it.displayName == "乙" }.id
        val shared = StoryBoardPartition(StateBoard("世界进度", listOf(
            clock("storm", "暴风雨", deadline = "今晚\n午夜", effect = "潮水\u2028上涨\u2029封路"),
            clock("later", "未到期", status = "ACTIVE"),
            clock("cancel", "已取消", status = "CANCELLED"),
        )))
        val dark = StoryActorStateCard(
            "dark-card", first, StoryVisibility.SECRET, listOf("GM"),
            StateBoard("封存暗面", listOf(clock("dark", "暗钟标签", deadline = "暗面时限", effect = "暗面结果"))),
        )
        val actorCard = StoryActorStateCard(first, first, board = StateBoard("甲的档案", listOf(
            clock("private", "私钟标签", deadline = "私钟时限", effect = "私钟内容"),
            clock("whisper", "共知时钟", effect = "共知内容"),
        )), fieldAcl = mapOf(
            "private" to StoryFieldAcl(StoryVisibility.SECRET, listOf(first, "GM")),
            "whisper" to StoryFieldAcl(StoryVisibility.SECRET, listOf(first, "PLAYER", "GM")),
        ))
        val player = storyPlayerStateCard(StateBoard("主角时钟", listOf(clock("player", "主角私钟"))))
        val head = message(id, "状态已记下", room.activeHeadMessageId, author = "NARRATOR")
        db.storyArtifactDao().insertStateVersion(StoryStateBoardVersionEntity(
            "clock-fixture", id, head.id, "MANUAL",
            Json.encodeToString(StoryStateBoardEnvelope(shared = shared, cards = listOf(dark, actorCard, player))), 2,
        ))

        val access = StoryAccessPolicy(db)
        val projection = StoryStateProjection(db)
        val gm = StoryReader.Gm
        val playerReader = StoryReader.Player
        val director = StoryReader.Director
        val firstReader = StoryReader.Character(first)
        val otherReader = StoryReader.Character(other)
        suspend fun format(
            reader: StoryReader, audience: List<String>? = null, publicOnly: Boolean = false,
            hostSettlement: Boolean = false, ownActorSecrets: Boolean = false, playerIntentExpansion: Boolean = false,
            speaker: StoryReader = reader,
        ) = projection.format(
            access.openScope(id, reader, speaker, audience), publicOnly = publicOnly, hostSettlement = hostSettlement,
            ownActorSecrets = ownActorSecrets, playerIntentExpansion = playerIntentExpansion,
        )

        val darkTerms = listOf("封存暗面", "暗钟标签", "暗面时限", "暗面结果")
        val privateTerms = listOf("私钟标签", "私钟时限", "私钟内容")
        for (output in listOf(
            format(gm, hostSettlement = true, publicOnly = true),
            format(gm), format(director, speaker = playerReader), format(firstReader), format(otherReader), format(playerReader),
            format(playerReader, playerIntentExpansion = true, publicOnly = true),
        )) {
            val reminder = output.substringAfter("【已到期时钟】", "")
            assertTrue(output, "世界进度" in reminder && "暴风雨" in reminder && "4/4" in reminder)
            assertTrue(reminder, "今晚 午夜" in reminder && "潮水 上涨 封路" in reminder)
            assertFalse(reminder, "未到期" in reminder || "已取消" in reminder || "主角私钟" in output)
            for (term in darkTerms + privateTerms) assertFalse(output, term in output)
        }
        val settlement = format(gm, hostSettlement = true)
        for (term in darkTerms) {
            assertTrue(settlement, term in settlement.substringBefore("【已到期时钟】"))
            assertTrue(settlement, term in settlement.substringAfter("【已到期时钟】"))
        }
        val intent = format(playerReader, playerIntentExpansion = true)
        assertTrue(intent, "主角私钟" in intent.substringAfter("【已到期时钟】"))
        for (term in darkTerms + privateTerms) assertFalse(intent, term in intent)
        val own = format(firstReader, ownActorSecrets = true)
        for (term in privateTerms) assertTrue(own, term in own.substringAfter("【已到期时钟】"))
        assertTrue(own, "共知时钟" in own.substringAfter("【已到期时钟】"))
        val whisper = format(firstReader, audience = listOf(first, "PLAYER"))
        assertTrue(whisper, "共知时钟" in whisper.substringAfter("【已到期时钟】"))
        for (output in listOf(whisper, format(otherReader, ownActorSecrets = true), format(otherReader, listOf(other, "PLAYER")))) {
            for (term in darkTerms + privateTerms) assertFalse(output, term in output)
        }
    }

    @Test fun `没有已到期时钟时格式和原提示词一致`() = runBlocking<Unit> {
        val room = room()
        val scope = StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        val board = StoryStateBoardEnvelope(shared = StoryBoardPartition(StateBoard("计时", listOf(
            clock("active", "等待", status = "ACTIVE"),
            clock("cancel", "取消", status = "CANCELLED"),
        ))))
        val expected = StoryStateBoardProjector.formatForPrompt(
            StoryStateBoardProjector.projectForViewer(board, StoryStateViewer.DIRECTOR), toolsAvailable = false,
        )
        assertEquals(expected, StoryStateProjection(db).format(scope, boardOverride = board))
    }

    private fun clock(
        key: String, label: String, status: String = "TRIGGERED", deadline: String? = null, effect: String? = null,
    ) = StateField(key, label, "clock", buildJsonObject {
        put("current", if (status == "ACTIVE") 1 else 4)
        put("max", 4)
        put("status", status)
        deadline?.let { put("deadline", it) }
        effect?.let { put("on_trigger", it) }
    })
}
