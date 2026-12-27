package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID
import com.promenar.infinity.data.story.state.StoryActorStateCard
import com.promenar.infinity.data.story.state.StoryBoardPartition
import com.promenar.infinity.data.story.state.StoryFieldAcl
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.state.StoryStateBoardProjector
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.state.StoryStateViewer
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.state.storyPlayerStateCard
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

class TheaterStateBoardUiMappingTest {

    @Test
    fun `玩家视角与导演视角对三层状态面板字段分类一致且无误隐藏`() {
        val npcId = "11111111-1111-1111-1111-111111111111"
        val gmId = "22222222-2222-2222-2222-222222222222"
        val envelope = StoryStateBoardEnvelope(
            shared = StoryBoardPartition(
                board = StateBoard(
                    "世界公开",
                    listOf(
                        StateField("time", "当前时间", "text", JsonPrimitive("周三 08:15")),
                        StateField("gm_note", "暗线进度", "text", JsonPrimitive("寒潮将至")),
                    ),
                ),
                fieldAcl = mapOf("gm_note" to StoryFieldAcl(StoryVisibility.SECRET, listOf("GM"))),
            ),
            cards = listOf(
                storyPlayerStateCard(
                    StateBoard(
                        "主角状态",
                        listOf(
                            StateField(
                                "space",
                                "随身空间",
                                "meter",
                                buildJsonObject {
                                    put("current", 128)
                                    put("max", 1000)
                                },
                                unit = " m³",
                            ),
                            StateField("risk", "空间暴露风险", "number", JsonPrimitive(4)),
                        ),
                    ),
                ).copy(
                    fieldAcl = mapOf(
                        "space" to StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER", "GM")),
                        "risk" to StoryFieldAcl(StoryVisibility.SECRET, listOf("GM")),
                    ),
                ),
                StoryActorStateCard(
                    id = npcId,
                    ownerId = npcId,
                    board = StateBoard(
                        "苏晚",
                        listOf(
                            StateField("affection", "好感度", "number", JsonPrimitive(68)),
                            StateField("look", "外在表现", "text", JsonPrimitive("拎着关东煮")),
                            StateField(
                                "bag",
                                "随身物品",
                                "list",
                                JsonArray(listOf(JsonPrimitive("旧钥匙串"), JsonPrimitive("备忘录"))),
                            ),
                            StateField("trust", "信任度", "number", JsonPrimitive(62)),
                        ),
                    ),
                    fieldAcl = mapOf(
                        "affection" to StoryFieldAcl(StoryVisibility.SECRET, listOf(npcId, "PLAYER", "GM")),
                        "bag" to StoryFieldAcl(StoryVisibility.SECRET, listOf(npcId, "GM")),
                        "trust" to StoryFieldAcl(StoryVisibility.SECRET, listOf("GM")),
                    ),
                ),
                StoryActorStateCard(id = gmId, ownerId = gmId, board = StateBoard("主持人", emptyList())),
            ),
        )

        // 玩家视角：隐藏空主持人卡，主角卡展示 PLAYER_PRIVATE 字段且隐藏 GM_ONLY 计数，NPC 卡仅展示外在公开
        val playerProjected = StoryStateBoardProjector.projectForViewer(
            envelope, StoryStateViewer.PLAYER, gmSeatIds = setOf(gmId), npcSeatIds = setOf(npcId),
        )
        assertThat(playerProjected.cards.map { it.ownerId }).containsExactly(STORY_PLAYER_OWNER_ID, npcId).inOrder()
        val playerCard = playerProjected.cards.first { it.ownerId == STORY_PLAYER_OWNER_ID }
        assertThat(playerCard.partition.fields).hasSize(1)
        assertThat(playerCard.partition.hiddenFieldCount).isEqualTo(1)
        assertThat(classifyProjectedStateField(playerCard.partition.fields.single(), STORY_PLAYER_OWNER_ID, isDirectorView = false))
            .isEqualTo(TheaterStateFieldBucket.PLAYER_PRIVATE)
        assertThat(formatStateFieldCompactSummary(playerCard.partition.fields.single())).isEqualTo("128 / 1000 m³")

        val playerNpc = playerProjected.cards.first { it.ownerId == npcId }
        assertThat(playerNpc.partition.fields.map { it.key }).containsExactly("affection", "look").inOrder()
        assertThat(playerNpc.partition.hiddenFieldCount).isEqualTo(2)
        val playerNpcBuckets = playerNpc.partition.fields.associate {
            it.key to classifyProjectedStateField(it, npcId, isDirectorView = false)
        }
        assertThat(playerNpcBuckets).containsExactly(
            "affection", TheaterStateFieldBucket.ACTOR_PLAYER,
            "look", TheaterStateFieldBucket.PUBLIC,
        )

        // 导演视角：准确区分外在公开、仅角色与主持、仅主角与主持、仅主持人
        val directorProjected = StoryStateBoardProjector.projectForViewer(
            envelope, StoryStateViewer.DIRECTOR, gmSeatIds = setOf(gmId), npcSeatIds = setOf(npcId),
        )
        val dirPlayer = directorProjected.cards.first { it.ownerId == STORY_PLAYER_OWNER_ID }
        val dirPlayerBuckets = dirPlayer.partition.fields.associate {
            it.key to classifyProjectedStateField(it, STORY_PLAYER_OWNER_ID, isDirectorView = true)
        }
        assertThat(dirPlayerBuckets).containsExactly(
            "space", TheaterStateFieldBucket.PLAYER_PRIVATE,
            "risk", TheaterStateFieldBucket.GM_ONLY,
        )

        val dirNpc = directorProjected.cards.first { it.ownerId == npcId }
        val dirNpcBuckets = dirNpc.partition.fields.associate {
            it.key to classifyProjectedStateField(it, npcId, isDirectorView = true)
        }
        assertThat(dirNpcBuckets).containsExactly(
            "affection", TheaterStateFieldBucket.ACTOR_PLAYER,
            "look", TheaterStateFieldBucket.PUBLIC,
            "bag", TheaterStateFieldBucket.ACTOR_SECRET,
            "trust", TheaterStateFieldBucket.GM_ONLY,
        )
        assertThat(formatStateFieldCompactSummary(dirNpc.partition.fields.first { it.key == "bag" }))
            .isEqualTo("旧钥匙串、备忘录")
    }

    @Test
    fun `新增字段默认可见域与扩大至公开警示判断准确`() {
        assertThat(defaultManualFieldVisibility(StoryStateTarget.Shared))
            .isEqualTo(StoryStateFieldVisibility.PUBLIC)
        assertThat(defaultManualFieldVisibility(StoryStateTarget.Card(STORY_PLAYER_CARD_ID)))
            .isEqualTo(StoryStateFieldVisibility.PLAYER_PRIVATE)
        assertThat(defaultManualFieldVisibility(StoryStateTarget.Card("npc-1")))
            .isEqualTo(StoryStateFieldVisibility.ACTOR_PLAYER)

        assertThat(isWideningToPublic(TheaterStateFieldBucket.PUBLIC, StoryStateFieldVisibility.PUBLIC)).isFalse()
        assertThat(isWideningToPublic(TheaterStateFieldBucket.PLAYER_PRIVATE, StoryStateFieldVisibility.GM_ONLY)).isFalse()
        assertThat(isWideningToPublic(TheaterStateFieldBucket.PLAYER_PRIVATE, StoryStateFieldVisibility.PUBLIC)).isTrue()
        assertThat(isWideningToPublic(TheaterStateFieldBucket.ACTOR_PLAYER, StoryStateFieldVisibility.PUBLIC)).isTrue()
        assertThat(isWideningToPublic(TheaterStateFieldBucket.ACTOR_SECRET, StoryStateFieldVisibility.PUBLIC)).isTrue()
        assertThat(isWideningToPublic(TheaterStateFieldBucket.GM_ONLY, StoryStateFieldVisibility.PUBLIC)).isTrue()
    }

    @Test
    fun `各分区合法可见域与编辑态快捷切换循环准确`() {
        assertThat(allowedFieldVisibilities(StoryStateTarget.Shared))
            .containsExactly(StoryStateFieldVisibility.PUBLIC)
        assertThat(nextQuickFieldVisibility(StoryStateTarget.Shared, StoryStateFieldVisibility.PUBLIC))
            .isNull()

        val playerTarget = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
        assertThat(allowedFieldVisibilities(playerTarget)).containsExactly(
            StoryStateFieldVisibility.PLAYER_PRIVATE,
            StoryStateFieldVisibility.GM_ONLY,
        ).inOrder()
        assertThat(nextQuickFieldVisibility(playerTarget, StoryStateFieldVisibility.PLAYER_PRIVATE))
            .isEqualTo(StoryStateFieldVisibility.GM_ONLY)
        assertThat(nextQuickFieldVisibility(playerTarget, StoryStateFieldVisibility.GM_ONLY))
            .isEqualTo(StoryStateFieldVisibility.PLAYER_PRIVATE)

        val npcTarget = StoryStateTarget.Card("npc-1")
        assertThat(allowedFieldVisibilities(npcTarget)).containsExactly(
            StoryStateFieldVisibility.ACTOR_PLAYER,
            StoryStateFieldVisibility.ACTOR_SECRET,
            StoryStateFieldVisibility.PUBLIC,
            StoryStateFieldVisibility.GM_ONLY,
        ).inOrder()
        assertThat(nextQuickFieldVisibility(npcTarget, StoryStateFieldVisibility.ACTOR_PLAYER))
            .isEqualTo(StoryStateFieldVisibility.ACTOR_SECRET)
        assertThat(nextQuickFieldVisibility(npcTarget, StoryStateFieldVisibility.ACTOR_SECRET))
            .isEqualTo(StoryStateFieldVisibility.PUBLIC)
        assertThat(nextQuickFieldVisibility(npcTarget, StoryStateFieldVisibility.PUBLIC))
            .isEqualTo(StoryStateFieldVisibility.GM_ONLY)
        assertThat(nextQuickFieldVisibility(npcTarget, StoryStateFieldVisibility.GM_ONLY))
            .isEqualTo(StoryStateFieldVisibility.ACTOR_PLAYER)
    }

    @Test
    fun `分支或章节回溯后未来角色和已退场角色不会残留到状态面板卡片与筛选标签`() {
        val moriId = "actor-mori"
        val kaelId = "actor-kael-future"
        val retiredId = "actor-retired"
        val archivedEmptyId = "actor-archived-empty"
        val archivedWithDataId = "actor-archived-data"
        val gmId = "actor-gm"

        val envelope = StoryStateBoardEnvelope(
            shared = StoryBoardPartition(
                board = StateBoard("世界公开", listOf(StateField("depth", "深度", "number", JsonPrimitive(3200)))),
            ),
            cards = listOf(
                storyPlayerStateCard(StateBoard("主角状态", listOf(StateField("o2", "氧气", "number", JsonPrimitive(92))))),
                StoryActorStateCard(moriId, moriId, board = StateBoard("Mori", emptyList())),
                StoryActorStateCard(kaelId, kaelId, board = StateBoard("Dr-Kael", emptyList())),
                StoryActorStateCard(retiredId, retiredId, board = StateBoard("已移除角色", listOf(StateField("hp", "生命", "number", JsonPrimitive(10))))),
                StoryActorStateCard(archivedEmptyId, archivedEmptyId, board = StateBoard("空归档角色", emptyList())),
                StoryActorStateCard(
                    archivedWithDataId,
                    archivedWithDataId,
                    board = StateBoard("带数据归档角色", listOf(StateField("clue", "线索", "text", JsonPrimitive("密信")))),
                ),
                StoryActorStateCard(gmId, gmId, board = StateBoard("主持人", emptyList())),
            ),
        )
        val projected = StoryStateBoardProjector.projectForViewer(envelope, StoryStateViewer.DIRECTOR)

        // 1) 传入原始参与者（含 notYetJoinedOnBranch 与 retired）：自动剔除未来分支角色 Dr-Kael、已移除角色与空归档/空主持人卡
        val rawParticipants = listOf(
            participant(gmId, "主持人", kind = "GM"),
            participant(moriId, "Mori"),
            participant(kaelId, "Dr-Kael", snapshotJson = """{"notYetJoinedOnBranch":true}"""),
            participant(retiredId, "已移除角色", snapshotJson = """{"retired":true}"""),
            participant(archivedEmptyId, "空归档角色", snapshotJson = """{"archived":true}"""),
            participant(archivedWithDataId, "带数据归档角色", snapshotJson = """{"archived":true}"""),
        )
        val visibleFromRaw = visibleBranchActorStateCards(projected.cards, rawParticipants)
        assertThat(visibleFromRaw.map { it.ownerId }).containsExactly(moriId, archivedWithDataId).inOrder()

        // 2) 传入检视器已过滤后的 activeCast（Dr-Kael 已不在参与者列表，但 stateBoard.cards 仍带其残留卡）：同样彻底过滤
        val activeCast = listOf(
            participant(gmId, "主持人", kind = "GM"),
            participant(moriId, "Mori"),
            participant(archivedEmptyId, "空归档角色", snapshotJson = """{"archived":true}"""),
            participant(archivedWithDataId, "带数据归档角色", snapshotJson = """{"archived":true}"""),
        )
        val visibleFromActiveCast = visibleBranchActorStateCards(projected.cards, activeCast)
        assertThat(visibleFromActiveCast.map { it.ownerId }).containsExactly(moriId, archivedWithDataId).inOrder()

        // 3) 微规则字段收集同步与当前分支可见角色对齐，不泄露未来/已退场角色字段
        val ruleOptions = collectRuleFieldOptions(
            stateBoard = projected,
            participants = rawParticipants,
            sharedTitle = "世界公开",
            playerCardTitle = "主角状态",
            isDirectorView = true,
        )
        assertThat(ruleOptions.map { it.ownerId }).containsExactly(null, STORY_PLAYER_OWNER_ID, archivedWithDataId).inOrder()
    }

    @Test
    fun `选中被回溯隐藏的角色筛选标签后立即回落至全部`() {
        val moriId = "actor-mori"
        val kaelId = "actor-kael-future"
        val envelope = StoryStateBoardEnvelope(
            cards = listOf(
                storyPlayerStateCard(StateBoard("主角状态", emptyList())),
                StoryActorStateCard(moriId, moriId, board = StateBoard("Mori", emptyList())),
                StoryActorStateCard(kaelId, kaelId, board = StateBoard("Dr-Kael", emptyList())),
            ),
        )
        val projected = StoryStateBoardProjector.projectForViewer(envelope, StoryStateViewer.PLAYER)
        val afterRollbackCast = listOf(
            participant(moriId, "Mori"),
            participant(kaelId, "Dr-Kael", snapshotJson = """{"notYetJoinedOnBranch":true}"""),
        )
        val visibleActors = visibleBranchActorStateCards(projected.cards, afterRollbackCast)
        assertThat(visibleActors.map { it.ownerId }).containsExactly(moriId)

        // 先前停留在 Dr-Kael 标签上，读档回溯后立即回落至 ALL
        assertThat(resolveStateBoardFilter(kaelId, hasPlayerCard = true, visibleActorCards = visibleActors))
            .isEqualTo("ALL")
        // 仍可见的常规标签保持不变
        assertThat(resolveStateBoardFilter(moriId, hasPlayerCard = true, visibleActorCards = visibleActors))
            .isEqualTo(moriId)
        assertThat(resolveStateBoardFilter("SCENE", hasPlayerCard = true, visibleActorCards = visibleActors))
            .isEqualTo("SCENE")
        assertThat(resolveStateBoardFilter(STORY_PLAYER_CARD_ID, hasPlayerCard = true, visibleActorCards = visibleActors))
            .isEqualTo(STORY_PLAYER_CARD_ID)
        // 无主角卡（导演模式）时主角卡筛选同样回落至 ALL
        assertThat(resolveStateBoardFilter(STORY_PLAYER_CARD_ID, hasPlayerCard = false, visibleActorCards = visibleActors))
            .isEqualTo("ALL")
    }

    private fun participant(
        id: String,
        name: String,
        kind: String = "CHARACTER",
        snapshotJson: String = "{}",
    ) = SessionParticipantEntity(
        id = id,
        sessionId = "room-1",
        kind = kind,
        displayName = name,
        presence = "PRESENT",
        characterSnapshotJson = snapshotJson,
        sortIndex = 1,
        createdAt = 1L,
        updatedAt = 1L,
    )
}
