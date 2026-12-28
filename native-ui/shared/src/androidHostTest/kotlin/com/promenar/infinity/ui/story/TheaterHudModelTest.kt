package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.state.StoryActorStateCard
import com.promenar.infinity.data.story.state.StoryBoardPartition
import com.promenar.infinity.data.story.state.StoryFieldAcl
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.state.StoryStateBoardProjector
import com.promenar.infinity.data.story.state.StoryStateViewer
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.state.storyPlayerStateCard
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

class TheaterHudModelTest {
    @Test
    fun `同名的舞台读数带上分区来源且独立加载显示逻辑`() {
        val shared = TheaterHudMetric("shared:a", "体力", "60%", .6f, "队伍")
        val player = shared.copy(id = "player:a", source = "主角")
        val all = listOf(shared, player)
        assertThat(shared.displayName(all)).isEqualTo("队伍 / 体力")
        assertThat(player.displayName(all)).isEqualTo("主角 / 体力")
        assertThat(shared.displayName(listOf(shared))).isEqualTo("体力")
    }

    @Test
    fun `自动选择先按类型再按共享和主角分区排序并保留分区内原始顺序`() {
        val board = project(
            shared = listOf(
                StateField("z", "时令", "text", JsonPrimitive("初春")),
                StateField("a", "气温", "number", JsonPrimitive(-2.50), "℃"),
                progress("y", "落潮", "clock", 1.5, 4.0),
                progress("b", "水位", "meter", 1.0, 4.0, " m"),
            ),
            cards = listOf(storyPlayerStateCard(StateBoard("旅人", listOf(
                progress("c", "精力", "meter", 2.0, 3.0),
                StateField("b", "银两", "number", JsonPrimitive(0)),
            )))),
        )
        val metrics = theaterHudMetrics(board)
        assertThat(metrics.map { it.text }).containsExactly("1.5/4", "1 m", "67%", "-2.5℃", "0", "初春").inOrder()
        val auto = selectTheaterHud(metrics, null)
        assertThat(auto.map { it.label }).containsExactly("落潮", "水位", "精力").inOrder()
        assertThat(auto.map { it.ratio }).containsExactly(.375f, .25f, 2f / 3f).inOrder()
        assertThat(metrics.last().ratio).isNull()
        assertThat(selectTheaterHud(metrics.takeLast(2), null).map { it.text }).containsExactly("0", "初春").inOrder()
    }

    @Test
    fun `无效值和非读数隐藏且不虚构百分比或零值`() {
        val invalid = listOf(
            StateField("x", "空", "number", JsonNull),
            StateField("y", "非数", "number", JsonPrimitive(Double.NaN)),
            StateField("z", "无穷", "number", JsonPrimitive(Double.POSITIVE_INFINITY)),
            StateField("s", "非数值", "number", JsonPrimitive("15")),
            StateField("t", "文本", "text", JsonPrimitive("一段不适合进入状态栏的叙事")),
            StateField("u", "文本", "text", JsonPrimitive("  ")),
            StateField("v", "文本", "text", JsonPrimitive("甲\n乙")),
            StateField("w", "文本", "text", JsonPrimitive("""{"a":1}""")),
            StateField("n", "文本", "text", JsonPrimitive("NaN")),
            StateField("a", "库存", "inventory", JsonArray(emptyList())),
            StateField("b", "清单", "list", JsonArray(listOf(JsonPrimitive("衣")))),
            StateField("c", "缺失", "meter", buildJsonObject { put("max", 80) }),
            progress("d", "已取消", "clock", 1.0, 4.0, status = "CANCELLED"),
            progress("e", "零上限", "clock", 0.0, 0.0),
            progress("f", "越界", "meter", 5.0, 4.0),
            progress("g", "越界", "clock", -1.0, 4.0),
            progress("h", "异常", "meter", Double.NaN, 4.0),
        )
        assertThat(theaterHudMetrics(project(invalid))).isEmpty()
        assertThat(selectTheaterHud(theaterHudMetrics(project()), null)).isEmpty()
    }

    @Test
    fun `不同视角仅能解析对应投影与当前分支出现的角色字段`() {
        val actor = StoryActorStateCard(
            "card", "actor", board = StateBoard("角色卡", listOf(
                StateField("b", "情绪", "text", JsonPrimitive("安定")),
                StateField("a", "暗线", "number", JsonPrimitive(5)),
            )),
            fieldAcl = mapOf("a" to StoryFieldAcl(StoryVisibility.SECRET, listOf("GM"))),
        )
        val player = project(cards = listOf(actor))
        val director = project(cards = listOf(actor), viewer = StoryStateViewer.DIRECTOR)
        val cast = listOf(participant())
        val metrics = theaterHudMetrics(player, cast)
        assertThat(metrics.single().source).isEqualTo("风铃")
        assertThat(selectTheaterHud(metrics, null)).isEmpty()
        val visible = metrics.single().id
        val secret = theaterHudMetrics(director, cast).single { it.label == "暗线" }.id
        assertThat(selectTheaterHud(metrics, listOf(secret, visible)).map { it.text }).containsExactly("安定")
        assertThat(theaterHudMetrics(player)).isEmpty()
        for (profile in listOf("""{"retired":true}""", """{"notYetJoinedOnBranch":true}""")) {
            val inactive = theaterHudMetrics(player, listOf(participant(profile)))
            assertThat(selectTheaterHud(inactive, listOf(visible))).isEmpty()
        }
    }

    @Test
    fun `相同字段标识跨分区隔离且改名跟随原字段而非同名替代项`() {
        val original = StateField("a", "同名", "number", JsonPrimitive(35))
        val player = storyPlayerStateCard(StateBoard("旅人", listOf(original)))
        val actor = StoryActorStateCard("card", "actor", board = StateBoard("角色", listOf(original)))
        val cast = listOf(participant())
        val metrics = theaterHudMetrics(project(listOf(original), listOf(player, actor)), cast)
        assertThat(metrics.map { it.id }.distinct()).hasSize(3)
        assertThat(metrics.map { it.source }).containsExactly("场景", "旅人", "风铃")
        val id = metrics.first().id
        val newer = original.copy(key = "b", label = "新名", value = JsonPrimitive(9))
        val renamed = project(listOf(newer), sharedIds = mapOf("b" to "a"))
        val chosen = selectTheaterHud(theaterHudMetrics(renamed), listOf(id)).single()
        assertThat(chosen.label).isEqualTo("新名")
        assertThat(chosen.text).isEqualTo("9")
        val replaced = project(listOf(original), listOf(player, actor), sharedIds = mapOf("a" to "new"))
        assertThat(selectTheaterHud(theaterHudMetrics(replaced, cast), listOf(id))).isEmpty()
        val duplicate = project(listOf(original, newer), sharedIds = mapOf("b" to "a"))
        assertThat(selectTheaterHud(theaterHudMetrics(duplicate), listOf(id))).isEmpty()
    }

    @Test
    fun `重复角色卡标识无法确定唯一来源时取消匹配`() {
        val field = StateField("ride", "坐骑", "text", JsonPrimitive("赤兔"))
        val actor = StoryActorStateCard("card", "actor", board = StateBoard("武将", listOf(field)))
        val cast = listOf(participant())
        val initial = theaterHudMetrics(project(cards = listOf(actor)), cast).single()
        val ambiguous = project(cards = listOf(actor, actor))
        assertThat(selectTheaterHud(theaterHudMetrics(ambiguous, cast), listOf(initial.id))).isEmpty()
        val replacement = project(cards = listOf(actor.copy(id = "other")))
        assertThat(selectTheaterHud(theaterHudMetrics(replacement, cast), listOf(initial.id))).isEmpty()
    }

    @Test
    fun `手选仅按前三槽解析且空缺和重复不会触发自动补位`() {
        val metrics = listOf("a", "b", "c").map { TheaterHudMetric(it, it, "1", null) }
        assertThat(selectTheaterHud(metrics, emptyList())).isEmpty()
        assertThat(selectTheaterHud(metrics, listOf("", "", ""))).isEmpty()
        assertThat(selectTheaterHud(metrics, listOf("c", "missing", "c", "b")).map { it.id }).containsExactly("c")
        assertThat(selectTheaterHud(metrics, listOf("b", "", "a")).map { it.id }).containsExactly("b", "a").inOrder()
    }

    @Test
    fun `交换槽位时保留旧项并兼容不完整和重复的存量选择`() {
        val pins = listOf("a", "b", "c")
        assertThat(pinTheaterHud(pins, 0, "c")).containsExactly("c", "b", "a").inOrder()
        assertThat(pinTheaterHud(pins, 1, "")).containsExactly("a", "", "c").inOrder()
        assertThat(pinTheaterHud(listOf("a"), 2, "a")).containsExactly("", "", "a").inOrder()
        assertThat(pinTheaterHud(listOf("a", "b", "b"), 0, "b")).containsExactly("b", "a", "").inOrder()
        assertThat(pinTheaterHud(pins, -1, "b")).isEqualTo(pins)
        assertThat(pinTheaterHud(pins, 3, "a")).isEqualTo(pins)
    }

    private fun project(
        shared: List<StateField> = emptyList(),
        cards: List<StoryActorStateCard> = emptyList(),
        viewer: StoryStateViewer = StoryStateViewer.PLAYER,
        sharedIds: Map<String, String> = emptyMap(),
    ) = StoryStateBoardProjector.projectForViewer(
        StoryStateBoardEnvelope(
            shared = StoryBoardPartition(StateBoard("场景", shared), fieldIds = sharedIds),
            cards = cards,
        ),
        viewer,
        npcSeatIds = setOf("actor"),
    )

    private fun progress(
        key: String,
        label: String,
        type: String,
        current: Double,
        max: Double,
        unit: String? = null,
        status: String? = null,
    ) = StateField(key, label, type, buildJsonObject {
        put("current", current)
        put("max", max)
        if (status != null) put("status", status)
    }, unit)

    private fun participant(profile: String = "{}") = SessionParticipantEntity(
        id = "actor", sessionId = "room", kind = "CHARACTER", displayName = "风铃",
        characterSnapshotJson = profile, sortIndex = 0, createdAt = 0, updatedAt = 0,
    )
}
