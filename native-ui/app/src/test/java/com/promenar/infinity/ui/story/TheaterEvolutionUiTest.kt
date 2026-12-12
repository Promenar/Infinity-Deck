package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.context.StoryDiceLogItem
import com.promenar.infinity.data.story.relation.STORY_RELATION_PLAYER_ID
import com.promenar.infinity.data.story.relation.StoryRelationEdge
import com.promenar.infinity.data.story.state.StoryActorStateCard
import com.promenar.infinity.data.story.state.StoryBoardPartition
import com.promenar.infinity.data.story.state.StoryFieldAcl
import com.promenar.infinity.data.story.state.StoryRuleThresholdBand
import com.promenar.infinity.data.story.state.StoryRuleWeightedTerm
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.state.StoryStateBoardProjector
import com.promenar.infinity.data.story.state.StoryStateFieldRef
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.state.StoryStateViewer
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.state.storyPlayerStateCard
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test

class TheaterEvolutionUiTest {

    @Test
    fun `物品栏解析与编码保留有序条目、数量和备注并生成简洁摘要`() {
        val raw = Json.parseToJsonElement(
            """[{"name":"黄铜钥匙","qty":1,"note":"地下室铁门"},{"name":"止血绷带","qty":2.5,"note":"  "},{"name":"","qty":1}]""",
        )
        val parsed = parseInventoryItems(raw)
        assertThat(parsed).hasSize(2)
        assertThat(parsed[0]).isEqualTo(TheaterInventoryItemUi("黄铜钥匙", 1.0, "地下室铁门"))
        assertThat(parsed[1]).isEqualTo(TheaterInventoryItemUi("止血绷带", 2.5, null))

        val encoded = buildInventoryJson(parsed)
        assertThat(parseInventoryItems(encoded)).isEqualTo(parsed)
        assertThat(formatInventoryCompactSummary(parsed)).isEqualTo("黄铜钥匙 ×1、止血绷带 ×2.5")
    }

    @Test
    fun `事件时钟解析与编码在满格时自动置为触发态`() {
        val activeJson = buildClockJson(
            current = 4.0,
            max = 6.0,
            deadline = "子夜钟声",
            onTrigger = "卫兵封锁全部出口",
        )
        val active = parseClockValue(activeJson)!!
        assertThat(active.status).isEqualTo("ACTIVE")
        assertThat(active.isTriggered).isFalse()
        assertThat(active.ratio).isWithin(0.001f).of(4f / 6f)
        assertThat(formatClockCompactSummary(active)).isEqualTo("4 / 6")

        val fullJson = buildClockJson(
            current = 8.0,
            max = 6.0,
            deadline = "子夜钟声",
            onTrigger = "卫兵封锁全部出口",
        )
        val triggered = parseClockValue(fullJson)!!
        assertThat(triggered.current).isEqualTo(6.0)
        assertThat(triggered.status).isEqualTo("TRIGGERED")
        assertThat(triggered.isTriggered).isTrue()
    }

    @Test
    fun `判定阈值格式化统一输出小于等于符号并正确解析事由与暗骰`() {
        assertThat(formatDiceThreshold(dc = 15, skillValue = null)).isEqualTo("DC 15")
        assertThat(formatDiceThreshold(dc = null, skillValue = 55)).isEqualTo("≤ 55")
        assertThat(formatDiceThreshold(dc = null, skillValue = null)).isNull()

        val roll = StoryDiceRollEntity(
            id = "roll-1",
            sessionId = "room-1",
            anchorMessageId = "msg-1",
            callKey = "call-1",
            actorKind = "CHARACTER",
            participantId = "p-1",
            inputJson = """{"expression":"1d100","skill_value":55,"reason":"潜行绕过哨兵","secret":true}""",
            resultJson = """{"expression":"1d100","total":18,"skillValue":55,"success":true,"critical":"NONE"}""",
            visibleToJson = """["GM"]""",
            createdAt = 1000L,
        )
        val parsed = parseTimelineDiceRoll(roll)
        assertThat(parsed.reason).isEqualTo("潜行绕过哨兵")
        assertThat(parsed.thresholdText).isEqualTo("≤ 55")
        assertThat(parsed.formulaText).isEqualTo("1d100 = 18 ≤ 55")
        assertThat(parsed.isSecret).isTrue()
        assertThat(parsed.success).isTrue()
    }

    @Test
    fun `判定日志筛选器准确按公开、暗骰与极端结果过滤`() {
        val items = listOf(
            StoryDiceLogItem(
                id = "1",
                anchorMessageId = "m1",
                actorSeatId = null,
                actorName = "主角",
                isSecret = false,
                reason = "侦查",
                expression = "1d100",
                total = 5,
                skillValue = 55,
                success = true,
                critical = "SUCCESS",
                createdAt = 3L,
            ),
            StoryDiceLogItem(
                id = "2",
                anchorMessageId = "m2",
                actorSeatId = "gm-1",
                actorName = "主持人",
                isSecret = true,
                reason = "暗中警觉",
                expression = "1d20+2",
                total = 17,
                dc = 14,
                success = true,
                critical = null,
                createdAt = 2L,
            ),
            StoryDiceLogItem(
                id = "3",
                anchorMessageId = "m3",
                actorSeatId = null,
                actorName = "主角",
                isSecret = false,
                reason = "撬锁",
                expression = "1d20",
                total = 1,
                dc = 12,
                success = false,
                critical = "FAILURE",
                createdAt = 1L,
            ),
        )
        assertThat(filterDiceLog(items, TheaterDiceFilter.ALL)).hasSize(3)
        assertThat(filterDiceLog(items, TheaterDiceFilter.PUBLIC).map { it.id }).containsExactly("1", "3")
        assertThat(filterDiceLog(items, TheaterDiceFilter.SECRET).map { it.id }).containsExactly("2")
        assertThat(filterDiceLog(items, TheaterDiceFilter.CRITICAL).map { it.id }).containsExactly("1", "3")
    }

    @Test
    fun `微规则防侧信道可见域校验阻止宽域目标读取窄域来源`() {
        val publicOpt = TheaterRuleFieldOption(
            ref = StoryStateFieldRef(StoryStateTarget.Shared, "alert"),
            ownerLabel = "世界公开",
            fieldLabel = "警戒度",
            fieldType = "clock",
            bucket = TheaterStateFieldBucket.PUBLIC,
            ownerId = null,
        )
        val playerOpt = TheaterRuleFieldOption(
            ref = StoryStateFieldRef(StoryStateTarget.Card("PLAYER"), "san"),
            ownerLabel = "主角状态",
            fieldLabel = "理智值",
            fieldType = "meter",
            bucket = TheaterStateFieldBucket.PLAYER_PRIVATE,
            ownerId = "PLAYER",
        )
        val actorAPlayer = TheaterRuleFieldOption(
            ref = StoryStateFieldRef(StoryStateTarget.Card("actor-a"), "affection"),
            ownerLabel = "苏晚",
            fieldLabel = "好感度",
            fieldType = "number",
            bucket = TheaterStateFieldBucket.ACTOR_PLAYER,
            ownerId = "actor-a",
        )
        val actorASecret = TheaterRuleFieldOption(
            ref = StoryStateFieldRef(StoryStateTarget.Card("actor-a"), "scheme"),
            ownerLabel = "苏晚",
            fieldLabel = "阴谋值",
            fieldType = "number",
            bucket = TheaterStateFieldBucket.ACTOR_SECRET,
            ownerId = "actor-a",
        )
        val actorBSecret = TheaterRuleFieldOption(
            ref = StoryStateFieldRef(StoryStateTarget.Card("actor-b"), "suspicion"),
            ownerLabel = "林默",
            fieldLabel = "怀疑值",
            fieldType = "number",
            bucket = TheaterStateFieldBucket.ACTOR_SECRET,
            ownerId = "actor-b",
        )
        val gmSecret = TheaterRuleFieldOption(
            ref = StoryStateFieldRef(StoryStateTarget.Shared, "doom"),
            ownerLabel = "世界公开",
            fieldLabel = "末日进度",
            fieldType = "clock",
            bucket = TheaterStateFieldBucket.GM_ONLY,
            ownerId = null,
        )

        // PUBLIC 目标只能读取 PUBLIC 来源
        assertThat(canRuleTargetDeriveFromSource(publicOpt, publicOpt)).isTrue()
        assertThat(canRuleTargetDeriveFromSource(publicOpt, playerOpt)).isFalse()
        assertThat(canRuleTargetDeriveFromSource(publicOpt, gmSecret)).isFalse()
        assertThat(canRuleTargetDeriveFromSource(publicOpt, actorASecret)).isFalse()

        // ACTOR_SECRET 目标可读 PUBLIC / 同角色 ACTOR_PLAYER / 同角色 ACTOR_SECRET，不可读它角色或 GM_ONLY
        assertThat(canRuleTargetDeriveFromSource(actorASecret, publicOpt)).isTrue()
        assertThat(canRuleTargetDeriveFromSource(actorASecret, actorAPlayer)).isTrue()
        assertThat(canRuleTargetDeriveFromSource(actorASecret, actorASecret)).isTrue()
        assertThat(canRuleTargetDeriveFromSource(actorASecret, actorBSecret)).isFalse()
        assertThat(canRuleTargetDeriveFromSource(actorASecret, gmSecret)).isFalse()

        // GM_ONLY 目标可以读取全部来源
        assertThat(canRuleTargetDeriveFromSource(gmSecret, publicOpt)).isTrue()
        assertThat(canRuleTargetDeriveFromSource(gmSecret, playerOpt)).isTrue()
        assertThat(canRuleTargetDeriveFromSource(gmSecret, actorASecret)).isTrue()
        assertThat(canRuleTargetDeriveFromSource(gmSecret, gmSecret)).isTrue()
    }

    @Test
    fun `微规则公式摘要与字段收集完整覆盖三种模板`() {
        val envelope = StoryStateBoardEnvelope(
            shared = StoryBoardPartition(
                board = StateBoard(
                    "世界公开",
                    listOf(
                        StateField("alert", "警戒时钟", "clock", buildClockJson(2.0, 6.0, null, null)),
                        StateField("stage", "局势阶段", "text", JsonPrimitive("平静")),
                    ),
                ),
            ),
            cards = listOf(
                storyPlayerStateCard(
                    StateBoard(
                        "主角状态",
                        listOf(StateField("san", "理智", "number", JsonPrimitive(80))),
                    ),
                ),
                StoryActorStateCard(
                    id = "npc-1",
                    ownerId = "npc-1",
                    board = StateBoard("苏晚", listOf(StateField("trust", "信任", "number", JsonPrimitive(60)))),
                    fieldAcl = mapOf("trust" to StoryFieldAcl(StoryVisibility.SECRET, listOf("npc-1", "PLAYER", "GM"))),
                ),
            ),
        )
        val projected = StoryStateBoardProjector.projectForViewer(envelope, StoryStateViewer.Director)
        val options = collectRuleFieldOptions(
            stateBoard = projected,
            participants = listOf(seat("npc-1", "苏晚")),
            sharedTitle = "世界公开",
            playerCardTitle = "主角状态",
            isDirectorView = true,
        )
        assertThat(options).hasSize(4)

        val deltaRule = StoryStateRule.PerPublicTurnDelta(
            id = "r1",
            name = "警戒推进",
            target = StoryStateFieldRef(StoryStateTarget.Shared, "alert"),
            delta = 1.0,
        )
        assertThat(formatMicroRuleFormula(deltaRule, options)).isEqualTo("警戒时钟 +1")

        val thresholdRule = StoryStateRule.ThresholdLabel(
            id = "r2",
            name = "局势分档",
            target = StoryStateFieldRef(StoryStateTarget.Shared, "stage"),
            source = StoryStateFieldRef(StoryStateTarget.Shared, "alert"),
            bands = listOf(
                StoryRuleThresholdBand(maxInclusive = 3.0, label = "平静"),
                StoryRuleThresholdBand(maxInclusive = 6.0, label = "危急"),
            ),
        )
        assertThat(formatMicroRuleFormula(thresholdRule, options)).isEqualTo("警戒时钟 → 局势阶段")

        val linearRule = StoryStateRule.LinearSum(
            id = "r3",
            name = "理智联动",
            target = StoryStateFieldRef(StoryStateTarget.Card("PLAYER"), "san"),
            terms = listOf(
                StoryRuleWeightedTerm(StoryStateFieldRef(StoryStateTarget.Card("npc-1"), "trust"), 0.5),
            ),
            bias = 10.0,
        )
        assertThat(formatMicroRuleFormula(linearRule, options)).isEqualTo("理智 = 0.5×信任 + 10")
    }

    @Test
    fun `角色关系矩阵阈值与双向权限及选项构建准确`() {
        assertThat(shouldUseRelationMatrix(1)).isFalse()
        assertThat(shouldUseRelationMatrix(2)).isTrue()
        assertThat(shouldUseRelationMatrix(6)).isTrue()
        assertThat(shouldUseRelationMatrix(7)).isFalse()

        assertThat(formatAttitudeScore(42)).isEqualTo("+42")
        assertThat(formatAttitudeScore(0)).isEqualTo("0")
        assertThat(formatAttitudeScore(-35)).isEqualTo("-35")

        val playerVisPlayer = allowedRelationVisibilities(STORY_RELATION_PLAYER_ID, isDirectorView = false)
        assertThat(playerVisPlayer).containsExactly(
            StoryStateFieldVisibility.PUBLIC,
            StoryStateFieldVisibility.PLAYER_PRIVATE,
        ).inOrder()
        val npcVisDirector = allowedRelationVisibilities("npc-1", isDirectorView = true)
        assertThat(npcVisDirector).containsExactly(
            StoryStateFieldVisibility.PUBLIC,
            StoryStateFieldVisibility.ACTOR_PLAYER,
            StoryStateFieldVisibility.ACTOR_SECRET,
            StoryStateFieldVisibility.GM_ONLY,
        ).inOrder()

        val edges = listOf(
            StoryRelationEdge(STORY_RELATION_PLAYER_ID, "npc-1", "信任同伴", 72),
            StoryRelationEdge("npc-1", STORY_RELATION_PLAYER_ID, "暗中戒备", -18),
        )
        val (fwd, rev) = resolveRelationPair(edges, STORY_RELATION_PLAYER_ID, "npc-1")
        assertThat(fwd?.label).isEqualTo("信任同伴")
        assertThat(rev?.label).isEqualTo("暗中戒备")

        val actors = storyRelationActorOptions(
            playerDisplayName = "陆沉",
            playerAvatarPath = null,
            participants = listOf(
                seat("gm-1", "主持人", kind = "GM", sortIndex = 0),
                seat("npc-1", "苏晚", sortIndex = 1),
                seat("npc-2", "林默", presence = "ABSENT", sortIndex = 2),
            ),
            playerSubtitle = "主角",
            presentLabel = "在场",
            absentLabel = "退场",
        )
        assertThat(actors.map { it.id }).containsExactly(STORY_RELATION_PLAYER_ID, "npc-1", "npc-2").inOrder()
        assertThat(actors[2].isPresent).isFalse()
    }

    @Test
    fun `房间立绘4x2槽位与灯箱防穿帮严格隔离角色库服装`() {
        val libDefault = StoryPortraitAsset(path = "/lib/default.png")
        val libHappy = StoryPortraitAsset(path = "/lib/happy.png")
        val libAngry = StoryPortraitAsset(path = "/lib/angry.png")
        val libraryManifest = StoryPortraitManifest(
            default = libDefault,
            expressions = mapOf(StoryMood.HAPPY.key to libHappy, StoryMood.ANGRY.key to libAngry),
        )

        val roomDefault = StoryPortraitAsset(path = "/room/suit_default.png")
        val roomSerious = StoryPortraitAsset(path = "/room/suit_serious.png")
        val overrideManifest = StoryPortraitManifest(
            default = roomDefault,
            expressions = mapOf(StoryMood.SERIOUS.key to roomSerious),
        )

        val slots = buildRoomOverrideSlotEntries(overrideManifest)
        assertThat(slots).hasSize(8)
        assertThat(slots[0].mood).isNull()
        assertThat(slots[0].asset).isEqualTo(roomDefault)
        assertThat(slots.count { it.asset != null }).isEqualTo(2)

        // 房间覆盖生效时，灯箱只展示本房换装槽，严禁混入角色库 happy / angry
        val overrideDeck = buildLightboxPortraitDeck(libraryManifest, overrideManifest)
        assertThat(overrideDeck.isRoomOverride).isTrue()
        assertThat(overrideDeck.slots.map { it.asset.path }).containsExactly(
            "/room/suit_default.png",
            "/room/suit_serious.png",
        ).inOrder()
        assertThat(resolveInitialLightboxSlotKey(overrideDeck, StoryMood.HAPPY.key)).isEqualTo(LIGHTBOX_DEFAULT_SLOT_KEY)
        assertThat(resolveInitialLightboxSlotKey(overrideDeck, StoryMood.SERIOUS.key)).isEqualTo(StoryMood.SERIOUS.key)

        // 无房间覆盖时，灯箱回退到角色库全套立绘
        val libDeck = buildLightboxPortraitDeck(libraryManifest, null)
        assertThat(libDeck.isRoomOverride).isFalse()
        assertThat(libDeck.slots.map { it.asset.path }).containsExactly(
            "/lib/default.png",
            "/lib/happy.png",
            "/lib/angry.png",
        ).inOrder()
    }

    private fun seat(
        id: String,
        name: String,
        kind: String = "CHARACTER",
        presence: String = "PRESENT",
        sortIndex: Int = 1,
    ) = SessionParticipantEntity(
        id = id,
        sessionId = "room-1",
        kind = kind,
        displayName = name,
        presence = presence,
        characterSnapshotJson = "{}",
        sortIndex = sortIndex,
        createdAt = 1L,
        updatedAt = 1L,
    )
}
