package com.promenar.infinity.ui.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateBoardSnapshot
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.context.StoryDiceLogItem
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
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
import com.promenar.infinity.ui.chat.components.StateBoardContent
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Composable
private fun TheaterEvolutionPreviewFrame(
    dark: Boolean,
    content: @Composable (TheaterObsidianPalette) -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val palette = rememberTheaterObsidianPalette()
            Surface(
                color = palette.chrome,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxSize(),
            ) {
                content(palette)
            }
        }
    }
}

private fun previewSeat(
    id: String,
    name: String,
    kind: String = "CHARACTER",
    presence: String = "PRESENT",
    sortIndex: Int = 1,
) = SessionParticipantEntity(
    id = id,
    sessionId = "preview-room",
    kind = kind,
    displayName = name,
    presence = presence,
    characterSnapshotJson = "{}",
    sortIndex = sortIndex,
    createdAt = 1_765_000_000_000L,
    updatedAt = 1_765_000_000_000L,
)

private fun previewParticipants(): List<SessionParticipantEntity> = listOf(
    previewSeat("gm-1", "主持人", kind = "GM", sortIndex = 0),
    previewSeat("npc-suwan", "苏晚", sortIndex = 1),
    previewSeat("npc-linmo", "林默", sortIndex = 2),
    previewSeat("npc-shenyan", "沈砚", sortIndex = 3),
    previewSeat("npc-qiaozhi", "乔治", presence = "ABSENT", sortIndex = 4),
)

private fun previewStateEnvelope(): StoryStateBoardEnvelope {
    val rules = listOf(
        StoryStateRule.PerPublicTurnDelta(
            id = "rule-1",
            name = "午夜警戒推进",
            target = StoryStateFieldRef(StoryStateTarget.Shared, "guard_clock"),
            delta = 1.0,
            enabled = true,
        ),
        StoryStateRule.ThresholdLabel(
            id = "rule-2",
            name = "钟楼危局分档",
            target = StoryStateFieldRef(StoryStateTarget.Shared, "tension_stage"),
            source = StoryStateFieldRef(StoryStateTarget.Shared, "guard_clock"),
            bands = listOf(
                StoryRuleThresholdBand(maxInclusive = 2.0, label = "潜行安稳"),
                StoryRuleThresholdBand(maxInclusive = 4.0, label = "巡逻加密"),
                StoryRuleThresholdBand(maxInclusive = 6.0, label = "全面戒严"),
            ),
            enabled = true,
        ),
        StoryStateRule.LinearSum(
            id = "rule-3",
            name = "信任综合评估",
            target = StoryStateFieldRef(StoryStateTarget.Card("npc-suwan"), "trust_index"),
            terms = listOf(
                StoryRuleWeightedTerm(StoryStateFieldRef(StoryStateTarget.Card("npc-suwan"), "affection"), 0.8),
            ),
            bias = 10.0,
            enabled = false,
        ),
    )

    return StoryStateBoardEnvelope(
        shared = StoryBoardPartition(
            board = StateBoard(
                "世界公开",
                listOf(
                    StateField(
                        key = "guard_clock",
                        label = "守卫巡逻警戒",
                        type = "clock",
                        value = buildClockJson(
                            current = 4.0,
                            max = 6.0,
                            status = "ACTIVE",
                            deadline = "子夜钟响前",
                            onTrigger = "铁门封锁并拉响警报",
                        ),
                    ),
                    StateField(
                        key = "ritual_clock",
                        label = "密室倒计时",
                        type = "clock",
                        value = buildClockJson(
                            current = 4.0,
                            max = 4.0,
                            status = "TRIGGERED",
                            deadline = "钟摆停止",
                            onTrigger = "地下室暗门自动反锁",
                        ),
                    ),
                    StateField(
                        key = "gm_conspiracy",
                        label = "幕后黑手进度",
                        type = "clock",
                        value = buildClockJson(
                            current = 3.0,
                            max = 5.0,
                            status = "ACTIVE",
                            deadline = "第三幕结束",
                            onTrigger = "内鬼销毁账本",
                        ),
                    ),
                    StateField(
                        key = "tension_stage",
                        label = "当前局势",
                        type = "text",
                        value = JsonPrimitive("巡逻加密"),
                    ),
                ),
            ),
            fieldAcl = mapOf(
                "gm_conspiracy" to StoryFieldAcl(StoryVisibility.SECRET, listOf("GM")),
            ),
        ),
        cards = listOf(
            storyPlayerStateCard(
                StateBoard(
                    "主角状态",
                    listOf(
                        StateField(
                            key = "san",
                            label = "理智值",
                            type = "meter",
                            value = buildJsonObject {
                                put("current", 68)
                                put("max", 100)
                            },
                        ),
                        StateField(
                            key = "bag",
                            label = "随身物品栏",
                            type = "inventory",
                            value = buildInventoryJson(
                                listOf(
                                    TheaterInventoryItemUi("黄铜钥匙", 1.0, "刻有钟楼徽记"),
                                    TheaterInventoryItemUi("止血绷带", 3.0, "急救包余量"),
                                    TheaterInventoryItemUi("焦黑日记残页", 2.0, "缺第 4 与第 7 页"),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
            StoryActorStateCard(
                id = "npc-suwan",
                ownerId = "npc-suwan",
                board = StateBoard(
                    "苏晚",
                    listOf(
                        StateField("affection", "好感度", "number", JsonPrimitive(64)),
                        StateField("trust_index", "信任指数", "number", JsonPrimitive(61)),
                        StateField(
                            key = "suwan_bag",
                            label = "随身携物",
                            type = "inventory",
                            value = buildInventoryJson(
                                listOf(TheaterInventoryItemUi("加密怀表", 1.0, "藏有微型底片")),
                            ),
                        ),
                    ),
                ),
                fieldAcl = mapOf(
                    "affection" to StoryFieldAcl(StoryVisibility.SECRET, listOf("npc-suwan", "PLAYER", "GM")),
                    "trust_index" to StoryFieldAcl(StoryVisibility.SECRET, listOf("npc-suwan", "GM")),
                    "suwan_bag" to StoryFieldAcl(StoryVisibility.SECRET, listOf("npc-suwan", "GM")),
                ),
            ),
        ),
        rules = rules,
    )
}

private fun previewDiceLogItems(): List<StoryDiceLogItem> = listOf(
    StoryDiceLogItem(
        id = "d1",
        anchorMessageId = "m-10",
        actorSeatId = null,
        actorName = "陆沉",
        isSecret = false,
        reason = "潜行绕过钟楼侧廊哨兵",
        expression = "1d100",
        total = 18,
        skillValue = 55,
        success = true,
        critical = null,
        createdAt = 1_765_003_600_000L,
    ),
    StoryDiceLogItem(
        id = "d2",
        anchorMessageId = "m-11",
        actorSeatId = "gm-1",
        actorName = "主持人",
        isSecret = true,
        reason = "暗中判定内鬼是否察觉脚步",
        expression = "1d20+3",
        total = 19,
        dc = 15,
        success = true,
        critical = null,
        createdAt = 1_765_003_540_000L,
    ),
    StoryDiceLogItem(
        id = "d3",
        anchorMessageId = "m-09",
        actorSeatId = "npc-suwan",
        actorName = "苏晚",
        isSecret = false,
        reason = "破译密室铜锁机关",
        expression = "1d100",
        total = 3,
        skillValue = 65,
        success = true,
        critical = "SUCCESS",
        createdAt = 1_765_003_420_000L,
    ),
    StoryDiceLogItem(
        id = "d4",
        anchorMessageId = "m-08",
        actorSeatId = null,
        actorName = "陆沉",
        isSecret = false,
        reason = "强行推开锈蚀通风口",
        expression = "1d20",
        total = 1,
        dc = 14,
        success = false,
        critical = "FAILURE",
        createdAt = 1_765_003_300_000L,
    ),
)

private fun previewBookmarks(): List<StoryChapterBookmarkItem> = listOf(
    StoryChapterBookmarkItem(
        id = "bm-1",
        anchorMessageId = "m-12",
        title = "第二幕：钟楼地下室开启前",
        note = "苏晚尚未交出怀表，守卫警戒 4/6",
        createdBy = "USER",
        messagePreview = "铁锁发出沉闷的咔嗒声，楼梯下方隐约透出煤油灯的昏黄微光……",
        actLabel = "第二幕",
        createdAt = 1_765_003_600_000L,
        isOnActiveBranch = true,
        isCurrentHead = true,
    ),
    StoryChapterBookmarkItem(
        id = "bm-2",
        anchorMessageId = "m-06",
        title = "第一幕：茶馆暗号试探",
        note = "保留公开摊牌前的温和路线",
        createdBy = "USER",
        messagePreview = "林默把茶杯推过半寸，目光停在你的袖口徽记上。",
        actLabel = "第一幕",
        createdAt = 1_765_001_200_000L,
        isOnActiveBranch = true,
        isCurrentHead = false,
    ),
    StoryChapterBookmarkItem(
        id = "bm-3",
        anchorMessageId = "m-09-alt",
        title = "支线：直接向林默亮明身份",
        note = "另一条激进试演分支",
        createdBy = "AGENT",
        messagePreview = "会议室骤然安静下来，窗外雨声敲打着玻璃。",
        actLabel = "第二幕",
        createdAt = 1_765_002_100_000L,
        isOnActiveBranch = false,
        isCurrentHead = false,
    ),
)

private fun previewRelationActors(count: Int): List<TheaterRelationActorOption> {
    val pool = listOf(
        TheaterRelationActorOption(STORY_RELATION_PLAYER_ID, "陆沉", "主角", isPresent = true),
        TheaterRelationActorOption("npc-suwan", "苏晚", "在场", isPresent = true),
        TheaterRelationActorOption("npc-linmo", "林默", "在场", isPresent = true),
        TheaterRelationActorOption("npc-shenyan", "沈砚", "在场", isPresent = true),
        TheaterRelationActorOption("npc-qiaozhi", "乔治", "退场", isPresent = false),
        TheaterRelationActorOption("npc-helen", "海伦", "在场", isPresent = true),
        TheaterRelationActorOption("npc-chen", "陈医生", "在场", isPresent = true),
        TheaterRelationActorOption("npc-wei", "魏探长", "退场", isPresent = false),
    )
    return pool.take(count)
}

private fun previewRelationEdges(): List<StoryRelationEdge> = listOf(
    StoryRelationEdge(STORY_RELATION_PLAYER_ID, "npc-suwan", "默契搭档", 72, "曾共度雨夜伏击", StoryStateFieldVisibility.PUBLIC),
    StoryRelationEdge("npc-suwan", STORY_RELATION_PLAYER_ID, "有所保留", 48, "尚未告知怀表底片真相", StoryStateFieldVisibility.ACTOR_SECRET),
    StoryRelationEdge(STORY_RELATION_PLAYER_ID, "npc-linmo", "试探合作", 15, "暂借茶馆作掩护", StoryStateFieldVisibility.PUBLIC),
    StoryRelationEdge("npc-linmo", STORY_RELATION_PLAYER_ID, "深度戒备", -42, "怀疑其与失踪账本有关", StoryStateFieldVisibility.GM_ONLY),
    StoryRelationEdge("npc-suwan", "npc-shenyan", "旧日师徒", 64, null, StoryStateFieldVisibility.PUBLIC),
    StoryRelationEdge("npc-shenyan", "npc-linmo", "公开敌对", -68, "三年前审讯积怨", StoryStateFieldVisibility.PUBLIC),
)

// ============================================================================================
// 1. #1 物品栏 + #2 事件时钟 + #5 轻量微规则（状态板主页）
// ============================================================================================

@Preview(name = "演化-状态板 深411", widthDp = 411, heightDp = 920, locale = "zh-rCN")
@Composable
fun TheaterEvolutionStateBoardDark411Preview() = TheaterEvolutionStateBoardPreviewBody(dark = true)

@Preview(name = "演化-状态板 浅411", widthDp = 411, heightDp = 920, locale = "zh-rCN")
@Composable
fun TheaterEvolutionStateBoardLight411Preview() = TheaterEvolutionStateBoardPreviewBody(dark = false)

@Preview(name = "演化-状态板 窄360", widthDp = 360, heightDp = 920, locale = "zh-rCN")
@Composable
fun TheaterEvolutionStateBoardNarrow360Preview() = TheaterEvolutionStateBoardPreviewBody(dark = true)

@Composable
private fun TheaterEvolutionStateBoardPreviewBody(dark: Boolean) = TheaterEvolutionPreviewFrame(dark = dark) { palette ->
    val envelope = previewStateEnvelope()
    val projected = StoryStateBoardProjector.projectForViewer(envelope, StoryStateViewer.DIRECTOR)
    TheaterStateInspectorHub(
        stateBoard = projected,
        rules = projected.rules,
        diceLog = previewDiceLogItems(),
        hiddenDiceCount = 0,
        bookmarks = previewBookmarks(),
        canCreateBookmark = true,
        participants = previewParticipants(),
        playerDisplayName = "陆沉",
        isDirectorView = true,
        isSpoilerLocked = false,
        palette = palette,
        onTogglePerspective = {},
        onAddManualStateField = { _, _, _, _, _, _, _, _, _ -> },
        onUpdateManualStateField = { _, _, _, _, _, _, _, _, _, _ -> },
        onDeleteManualStateField = { _, _ -> },
        onReorderOrMoveManualStateField = { _, _, _, _, _, _ -> },
        onUpdateStateFieldVisibility = { _, _, _, _ -> },
        onNarrowNpcPublicFields = { _, _ -> },
        onUpsertStateRule = {},
        onRemoveStateRule = {},
        onRequestCreateBookmark = {},
        onRequestEditBookmark = {},
        onRequestRestoreBookmark = {},
        initialSubTab = TheaterStateSubTab.BOARD,
        modifier = Modifier.fillMaxSize(),
    )
}

// ============================================================================================
// 2. #1 物品栏编辑器 + #5 微规则编辑器（含防侧信道可见域提醒）
// ============================================================================================

@Preview(name = "演化-编辑弹层 深411", widthDp = 411, heightDp = 920, locale = "zh-rCN")
@Composable
fun TheaterEvolutionEditorsDark411Preview() = TheaterEvolutionEditorsPreviewBody(dark = true)

@Preview(name = "演化-编辑弹层 浅411", widthDp = 411, heightDp = 920, locale = "zh-rCN")
@Composable
fun TheaterEvolutionEditorsLight411Preview() = TheaterEvolutionEditorsPreviewBody(dark = false)

@Composable
private fun TheaterEvolutionEditorsPreviewBody(dark: Boolean) = TheaterEvolutionPreviewFrame(dark = dark) { palette ->
    val envelope = previewStateEnvelope()
    val projected = StoryStateBoardProjector.projectForViewer(envelope, StoryStateViewer.DIRECTOR)
    val options = collectRuleFieldOptions(
        stateBoard = projected,
        participants = previewParticipants(),
        sharedTitle = "世界公开",
        playerCardTitle = "主角状态",
        isDirectorView = true,
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TheaterInventoryEditorCard(
            fieldLabel = "随身物品栏",
            visibilityLabel = "主角私有",
            initialItems = listOf(
                TheaterInventoryItemUi("黄铜钥匙", 1.0, "刻有钟楼徽记"),
                TheaterInventoryItemUi("止血绷带", 3.0, "急救包余量"),
            ),
            palette = palette,
            onCancel = {},
            onSave = {},
        )
        TheaterMicroRuleEditorCard(
            existingRule = projected.rules.getOrNull(1),
            fieldOptions = options,
            palette = palette,
            onCancel = {},
            onSave = {},
            onRequestDelete = {},
        )
    }
}

// ============================================================================================
// 3. #4 判定日志子页 + 时间线 ≤ 55 微条 + 玩家态暗骰脱敏条
// ============================================================================================

@Preview(name = "演化-判定日志 深411", widthDp = 411, heightDp = 860, locale = "zh-rCN")
@Composable
fun TheaterEvolutionDiceLogDark411Preview() = TheaterEvolutionDiceLogPreviewBody(dark = true, isDirector = true)

@Preview(name = "演化-判定日志 浅411", widthDp = 411, heightDp = 860, locale = "zh-rCN")
@Composable
fun TheaterEvolutionDiceLogLight411Preview() = TheaterEvolutionDiceLogPreviewBody(dark = false, isDirector = true)

@Preview(name = "演化-判定玩家态 窄360", widthDp = 360, heightDp = 820, locale = "zh-rCN")
@Composable
fun TheaterEvolutionDiceLogPlayerNarrow360Preview() = TheaterEvolutionDiceLogPreviewBody(dark = true, isDirector = false)

@Composable
private fun TheaterEvolutionDiceLogPreviewBody(dark: Boolean, isDirector: Boolean) =
    TheaterEvolutionPreviewFrame(dark = dark) { palette ->
        val envelope = previewStateEnvelope()
        val projected = StoryStateBoardProjector.projectForViewer(
            envelope,
            if (isDirector) StoryStateViewer.DIRECTOR else StoryStateViewer.PLAYER,
        )
        val diceLog = if (isDirector) previewDiceLogItems() else previewDiceLogItems().filterNot { it.isSecret }
        val sampleTimelineRoll = StoryDiceRollEntity(
            id = "roll-preview",
            sessionId = "preview-room",
            anchorMessageId = "m-10",
            callKey = "c-1",
            actorKind = "PLAYER",
            participantId = null,
            inputJson = """{"expression":"1d100","skill_value":55,"reason":"潜行绕过钟楼侧廊哨兵"}""",
            resultJson = """{"expression":"1d100","total":18,"skillValue":55,"success":true}""",
            visibleToJson = null,
            createdAt = 1_765_003_600_000L,
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.card)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                TheaterStageDiceLine(roll = sampleTimelineRoll)
            }
            HorizontalDivider(color = palette.hairline)
            TheaterStateInspectorHub(
                stateBoard = projected,
                rules = projected.rules,
                diceLog = diceLog,
                hiddenDiceCount = if (isDirector) 0 else 2,
                bookmarks = previewBookmarks(),
                canCreateBookmark = true,
                participants = previewParticipants(),
                playerDisplayName = "陆沉",
                isDirectorView = isDirector,
                isSpoilerLocked = false,
                palette = palette,
                onTogglePerspective = {},
                onAddManualStateField = { _, _, _, _, _, _, _, _, _ -> },
                onUpdateManualStateField = { _, _, _, _, _, _, _, _, _, _ -> },
                onDeleteManualStateField = { _, _ -> },
                onReorderOrMoveManualStateField = { _, _, _, _, _, _ -> },
                onUpdateStateFieldVisibility = { _, _, _, _ -> },
                onNarrowNpcPublicFields = { _, _ -> },
                onUpsertStateRule = {},
                onRemoveStateRule = {},
                onRequestCreateBookmark = {},
                onRequestEditBookmark = {},
                onRequestRestoreBookmark = {},
                initialSubTab = TheaterStateSubTab.DICE,
                modifier = Modifier.weight(1f),
            )
        }
    }

// ============================================================================================
// 4. #7 章节存档点子页
// ============================================================================================

@Preview(name = "演化-章节存档 深411", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun TheaterEvolutionBookmarksDark411Preview() = TheaterEvolutionBookmarksPreviewBody(dark = true)

@Preview(name = "演化-章节存档 浅411", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun TheaterEvolutionBookmarksLight411Preview() = TheaterEvolutionBookmarksPreviewBody(dark = false)

@Preview(name = "演化-章节存档 窄360", widthDp = 360, heightDp = 820, locale = "zh-rCN")
@Composable
fun TheaterEvolutionBookmarksNarrow360Preview() = TheaterEvolutionBookmarksPreviewBody(dark = true)

@Composable
private fun TheaterEvolutionBookmarksPreviewBody(dark: Boolean) = TheaterEvolutionPreviewFrame(dark = dark) { palette ->
    val envelope = previewStateEnvelope()
    val projected = StoryStateBoardProjector.projectForViewer(envelope, StoryStateViewer.DIRECTOR)
    TheaterStateInspectorHub(
        stateBoard = projected,
        rules = projected.rules,
        diceLog = previewDiceLogItems(),
        hiddenDiceCount = 0,
        bookmarks = previewBookmarks(),
        canCreateBookmark = true,
        participants = previewParticipants(),
        playerDisplayName = "陆沉",
        isDirectorView = true,
        isSpoilerLocked = false,
        palette = palette,
        onTogglePerspective = {},
        onAddManualStateField = { _, _, _, _, _, _, _, _, _ -> },
        onUpdateManualStateField = { _, _, _, _, _, _, _, _, _, _ -> },
        onDeleteManualStateField = { _, _ -> },
        onReorderOrMoveManualStateField = { _, _, _, _, _, _ -> },
        onUpdateStateFieldVisibility = { _, _, _, _ -> },
        onNarrowNpcPublicFields = { _, _ -> },
        onUpsertStateRule = {},
        onRemoveStateRule = {},
        onRequestCreateBookmark = {},
        onRequestEditBookmark = {},
        onRequestRestoreBookmark = {},
        initialSubTab = TheaterStateSubTab.BOOKMARKS,
        modifier = Modifier.fillMaxSize(),
    )
}

// ============================================================================================
// 5. #3 双向角色关系：≤6 矩阵 + 详情卡 / >6 按角色筛选列表
// ============================================================================================

@Preview(name = "演化-关系矩阵 深411", widthDp = 411, heightDp = 860, locale = "zh-rCN")
@Composable
fun TheaterEvolutionRelationsMatrixDark411Preview() = TheaterEvolutionRelationsPreviewBody(dark = true, actorCount = 5)

@Preview(name = "演化-关系矩阵 浅411", widthDp = 411, heightDp = 860, locale = "zh-rCN")
@Composable
fun TheaterEvolutionRelationsMatrixLight411Preview() = TheaterEvolutionRelationsPreviewBody(dark = false, actorCount = 5)

@Preview(name = "演化-关系矩阵 窄360", widthDp = 360, heightDp = 860, locale = "zh-rCN")
@Composable
fun TheaterEvolutionRelationsMatrixNarrow360Preview() = TheaterEvolutionRelationsPreviewBody(dark = true, actorCount = 5)

@Preview(name = "演化-关系8人列表 深411", widthDp = 411, heightDp = 860, locale = "zh-rCN")
@Composable
fun TheaterEvolutionRelationsList8ActorsDark411Preview() = TheaterEvolutionRelationsPreviewBody(dark = true, actorCount = 8)

@Preview(name = "演化-关系8人列表 窄360", widthDp = 360, heightDp = 860, locale = "zh-rCN")
@Composable
fun TheaterEvolutionRelationsList8ActorsNarrow360Preview() = TheaterEvolutionRelationsPreviewBody(dark = true, actorCount = 8)

@Composable
private fun TheaterEvolutionRelationsPreviewBody(dark: Boolean, actorCount: Int) =
    TheaterEvolutionPreviewFrame(dark = dark) { palette ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            TheaterRelationsSection(
                actors = previewRelationActors(actorCount),
                edges = previewRelationEdges(),
                isDirectorView = true,
                isSpoilerLocked = false,
                palette = palette,
                onRequestEditPair = { _, _ -> },
                initialSelectedPair = 0 to 1,
            )
        }
    }

// ============================================================================================
// 6. #6 房间立绘多情绪 4×2 覆写网格
// ============================================================================================

@Preview(name = "演化-立绘换装槽 深411", widthDp = 411, heightDp = 760, locale = "zh-rCN")
@Composable
fun TheaterEvolutionPortraitOverrideDark411Preview() = TheaterEvolutionPortraitPreviewBody(dark = true)

@Preview(name = "演化-立绘换装槽 浅411", widthDp = 411, heightDp = 760, locale = "zh-rCN")
@Composable
fun TheaterEvolutionPortraitOverrideLight411Preview() = TheaterEvolutionPortraitPreviewBody(dark = false)

@Preview(name = "演化-立绘换装槽 窄360", widthDp = 360, heightDp = 760, locale = "zh-rCN")
@Composable
fun TheaterEvolutionPortraitOverrideNarrow360Preview() = TheaterEvolutionPortraitPreviewBody(dark = true)

@Composable
private fun TheaterEvolutionPortraitPreviewBody(dark: Boolean) = TheaterEvolutionPreviewFrame(dark = dark) { palette ->
    val overrideManifest = StoryPortraitManifest(
        default = StoryPortraitAsset(path = "/preview/room_default.png"),
        expressions = mapOf(
            StoryMood.HAPPY.key to StoryPortraitAsset(path = "/preview/room_happy.png"),
            StoryMood.SERIOUS.key to StoryPortraitAsset(path = "/preview/room_serious.png"),
        ),
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TheaterRoomPortraitOverrideCard(
            overrideManifest = overrideManifest,
            overrideLabel = "雨夜晚宴黑风衣",
            hasAnyPreviewAsset = true,
            busy = false,
            palette = palette,
            onLabelChange = {},
            onPickSlot = {},
            onClearSlot = {},
            onRestoreLibrary = {},
            onBatchImport = {},
            onOpenLightbox = {},
        )
        TheaterRoomPortraitOverrideCard(
            overrideManifest = null,
            overrideLabel = "",
            hasAnyPreviewAsset = false,
            busy = false,
            palette = palette,
            onLabelChange = {},
            onPickSlot = {},
            onClearSlot = {},
            onRestoreLibrary = {},
            onBatchImport = {},
            onOpenLightbox = {},
        )
    }
}

// ============================================================================================
// 7. 普通会话状态板（inventory + clock 兼容展示）
// ============================================================================================

@Preview(name = "演化-普通会话状态板 深411", widthDp = 411, heightDp = 760, locale = "zh-rCN")
@Composable
fun TheaterEvolutionOrdinaryStateBoardDark411Preview() = TheaterEvolutionOrdinaryBoardPreviewBody(dark = true)

@Preview(name = "演化-普通会话状态板 浅411", widthDp = 411, heightDp = 760, locale = "zh-rCN")
@Composable
fun TheaterEvolutionOrdinaryStateBoardLight411Preview() = TheaterEvolutionOrdinaryBoardPreviewBody(dark = false)

@Composable
private fun TheaterEvolutionOrdinaryBoardPreviewBody(dark: Boolean) = TheaterEvolutionPreviewFrame(dark = dark) { _ ->
    val board = StateBoard(
        title = "调查笔记本",
        fields = listOf(
            StateField(
                key = "hp",
                label = "体力",
                type = "meter",
                value = buildJsonObject {
                    put("current", 72)
                    put("max", 100)
                },
            ),
            StateField(
                key = "clue_count",
                label = "已获线索",
                type = "number",
                value = JsonPrimitive(5),
                unit = "条",
                updatedAt = 1_765_003_600_000L,
            ),
            StateField(
                key = "alarm",
                label = "巡逻警戒时钟",
                type = "clock",
                value = buildClockJson(
                    current = 4.0,
                    max = 6.0,
                    status = "ACTIVE",
                    deadline = "午夜换班前",
                    onTrigger = "封锁塔楼东翼",
                ),
                updatedAt = 1_765_003_600_000L,
            ),
            StateField(
                key = "bag",
                label = "随身道具",
                type = "inventory",
                value = buildInventoryJson(
                    listOf(
                        TheaterInventoryItemUi("黄铜钥匙", 1.0, "地下室铁门"),
                        TheaterInventoryItemUi("急救绷带", 3.0, null),
                    ),
                ),
                updatedAt = 1_765_003_600_000L,
            ),
        ),
    )
    StateBoardContent(
        snapshot = StateBoardSnapshot(revision = 4L, board = board),
        isGenerating = false,
        onEdit = { _, _ -> null },
        onRemove = { null },
        modifier = Modifier.fillMaxSize(),
    )
}
