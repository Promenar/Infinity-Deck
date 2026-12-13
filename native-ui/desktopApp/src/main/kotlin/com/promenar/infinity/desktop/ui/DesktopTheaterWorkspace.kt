package com.promenar.infinity.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.service.DesktopTheaterCharacterCard
import com.promenar.infinity.desktop.service.DesktopTheaterDiceLog
import com.promenar.infinity.desktop.service.DesktopTheaterLoreEntry
import com.promenar.infinity.desktop.service.DesktopTheaterLorebook
import com.promenar.infinity.desktop.service.DesktopTheaterMessage
import com.promenar.infinity.desktop.service.DesktopTheaterParticipant
import com.promenar.infinity.desktop.service.DesktopTheaterPersona
import com.promenar.infinity.desktop.service.DesktopTheaterRelation
import com.promenar.infinity.desktop.service.DesktopTheaterRoomCreateDraft
import com.promenar.infinity.desktop.service.DesktopTheaterRoomDetail
import com.promenar.infinity.desktop.service.DesktopTheaterStateCard
import com.promenar.infinity.desktop.service.DesktopTheaterStateField
import com.promenar.infinity.ui.theme.InfinityPresetColors
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.skia.Image as SkiaImage

private val portraitEmotionSlots = listOf(
    "neutral" to "中性",
    "happy" to "开心",
    "sad" to "悲伤",
    "angry" to "愤怒",
    "surprised" to "惊讶",
    "nervous" to "紧张",
    "serious" to "严肃",
    "default" to "默认",
)

private val moodLabels = mapOf(
    "neutral" to "沉稳",
    "happy" to "欣喜",
    "sad" to "低落",
    "angry" to "愠怒",
    "surprised" to "惊愕",
    "nervous" to "警觉",
    "serious" to "凝重",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DesktopTheaterWorkspace(
    graph: DesktopAppGraph,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    val rooms by graph.theaterService.rooms.collectAsState()
    val characters by graph.theaterService.characters.collectAsState()
    val personas by graph.theaterService.personas.collectAsState()
    val lorebooks by graph.theaterService.lorebooks.collectAsState()
    val detail by graph.theaterService.activeRoomDetail.collectAsState()
    val settings by graph.settingsStore.state.collectAsState()
    val providers by graph.providerStore.state.collectAsState()

    LaunchedEffect(rooms, detail?.id) {
        if (detail == null && rooms.isNotEmpty()) {
            runCatching { graph.theaterService.selectRoom(rooms.first().id) }
        }
    }

    var leftTab by remember { mutableIntStateOf(0) } // 0: 房间, 1: 角色, 2: 设定
    var inspectorTab by remember { mutableIntStateOf(0) } // 0: 状态, 1: 演员, 2: 图谱, 3: 设置
    var stateSubTab by remember { mutableIntStateOf(0) } // 0: 状态, 1: 判定, 2: 存档

    var composerText by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf("PUBLIC") }
    var privateTargetId by remember { mutableStateOf<String?>(null) }
    var expandIntent by remember { mutableStateOf(true) }
    var showChannelMenu by remember { mutableStateOf(false) }
    var showRehearsalMenu by remember { mutableStateOf(false) }

    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showCreateCharacterDialog by remember { mutableStateOf(false) }
    var showCreatePersonaDialog by remember { mutableStateOf(false) }
    var showCreateLorebookDialog by remember { mutableStateOf(false) }
    var showAddFieldDialog by remember { mutableStateOf(false) }
    var showRollDiceDialog by remember { mutableStateOf(false) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var editingRelation by remember { mutableStateOf<Pair<String, String>?>(null) }

    val availableModels = remember(providers) {
        providers.providers.filter { it.enabled }.flatMap { p ->
            p.models.filter { it.enabled }.map { m -> m.id to "${m.displayName} (${p.name})" }
        }
    }

    fun sendPlayerAction(overrideText: String? = null, forceExpand: Boolean = expandIntent) {
        val room = detail ?: return
        val content = (overrideText ?: composerText).trim()
        if (content.isEmpty()) return
        if (overrideText == null) composerText = ""
        scope.launch {
            runCatching {
                graph.theaterService.sendPlayerAction(
                    roomId = room.id,
                    text = content,
                    channel = channel,
                    privateTargetParticipantId = if (channel == "PRIVATE") privateTargetId else null,
                    expandIntent = forceExpand,
                )
            }.onFailure { err ->
                onShowNotice(err.message ?: "发送剧场行动失败")
            }
        }
    }

    Row(Modifier.fillMaxSize()) {
        // 1. 左栏（272dp）：1:1 Android「房间 / 角色 / 设定」三级架构
        Column(
            modifier = Modifier
                .width(272.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest.copy(alpha = if (settings.frostedSidebar) 0.72f else 1f))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DesktopOneLine("剧场", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                DesktopButton(
                    label = "新建",
                    icon = Icons.Rounded.Add,
                    tone = DesktopButtonTone.PRIMARY,
                    compact = true,
                    onClick = {
                        when (leftTab) {
                            0 -> showCreateRoomDialog = true
                            1 -> showCreateCharacterDialog = true
                            else -> showCreatePersonaDialog = true
                        }
                    },
                )
            }

            DesktopSegmented(
                options = listOf("房间 ${rooms.size}", "角色 ${characters.size}", "设定"),
                selectedIndex = leftTab,
                onSelect = { leftTab = it },
                compact = true,
            )

            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (leftTab) {
                    0 -> {
                        if (rooms.isEmpty()) {
                            DesktopCard {
                                DesktopOneLine("暂无剧场房间", fontWeight = FontWeight.Medium)
                                DesktopOneLine("点击右上角「新建」创建房间或试演草稿。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            DesktopListGroup {
                                rooms.forEachIndexed { idx, room ->
                                    val active = room.id == detail?.id
                                    val accent = InfinityPresetColors[idx % InfinityPresetColors.size]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (active) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                                            .semantics { selected = active }
                                            .clickable(role = Role.Button) {
                                                scope.launch { graph.theaterService.selectRoom(room.id) }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        DesktopAvatarMonogram(room.title, accent = accent, size = 34.dp, cornerRadius = 10.dp)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                DesktopOneLine(
                                                    room.title,
                                                    Modifier.weight(1f),
                                                    color = if (active) scheme.primary else scheme.onSurface,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                )
                                                if (room.isGenerating) {
                                                    DesktopBadge("结算中", tone = DesktopBadgeTone.ACCENT)
                                                } else if (room.isDraft) {
                                                    DesktopBadge("草稿", tone = DesktopBadgeTone.NEUTRAL)
                                                }
                                            }
                                            val meta = if (room.isDraft) {
                                                "${room.presentCount} 位在场 · 未开场"
                                            } else {
                                                "${room.presentCount} 位在场 · 第 ${room.turnCount} 回合"
                                            }
                                            DesktopOneLine(meta, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (idx < rooms.lastIndex) DesktopHairline()
                                }
                            }
                        }
                    }

                    1 -> {
                        if (characters.isEmpty()) {
                            DesktopCard {
                                DesktopOneLine("角色库为空", fontWeight = FontWeight.Medium)
                                DesktopOneLine("新建角色卡后即可拉入任意剧场房间。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            DesktopListGroup {
                                characters.forEachIndexed { idx, card ->
                                    val accent = InfinityPresetColors[(idx + 3) % InfinityPresetColors.size]
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        DesktopAvatarMonogram(card.name, accent = accent, size = 32.dp)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            DesktopOneLine(card.name, fontWeight = FontWeight.Medium)
                                            DesktopOneLine(
                                                card.description.ifBlank { card.personality.ifBlank { "未填写简介" } },
                                                color = scheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                        DesktopIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除角色 ${card.name}",
                                            size = 26.dp,
                                            onClick = {
                                                scope.launch {
                                                    graph.theaterService.deleteCharacter(card.id)
                                                    onShowNotice("已删除角色「${card.name}」")
                                                }
                                            },
                                        )
                                    }
                                    if (idx < characters.lastIndex) DesktopHairline()
                                }
                            }
                        }
                    }

                    else -> {
                        DesktopSectionHeader("剧场默认模型")
                        DesktopCard {
                            DesktopOneLine("默认主持模型", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            DesktopMono(settings.theaterDefaultHostModelId ?: "跟随全局默认模型", color = scheme.primary)
                            DesktopHairline()
                            DesktopOneLine("默认聊天模型", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            DesktopMono(settings.theaterDefaultChatModelId ?: "跟随全局默认模型", color = scheme.onSurface)
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            DesktopSectionHeader("玩家人设", "${personas.size}", Modifier.weight(1f))
                            DesktopButton("新增", compact = true, onClick = { showCreatePersonaDialog = true })
                        }
                        if (personas.isEmpty()) {
                            DesktopCard {
                                DesktopOneLine("尚未创建玩家人设", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            DesktopListGroup {
                                personas.forEachIndexed { idx, persona ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            DesktopOneLine(persona.name, fontWeight = FontWeight.Medium)
                                            DesktopOneLine(persona.description.ifBlank { "玩家主角设定" }, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                        }
                                        DesktopIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除人设",
                                            size = 26.dp,
                                            onClick = { scope.launch { graph.theaterService.deletePersona(persona.id) } },
                                        )
                                    }
                                    if (idx < personas.lastIndex) DesktopHairline()
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            DesktopSectionHeader("世界书", "${lorebooks.size}", Modifier.weight(1f))
                            DesktopButton("新增", compact = true, onClick = { showCreateLorebookDialog = true })
                        }
                        if (lorebooks.isEmpty()) {
                            DesktopCard {
                                DesktopOneLine("尚未创建世界书", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            DesktopListGroup {
                                lorebooks.forEachIndexed { idx, book ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            DesktopOneLine(book.name, fontWeight = FontWeight.Medium)
                                            DesktopOneLine("${book.entries.size} 条设定条目", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                        }
                                        DesktopIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除世界书",
                                            size = 26.dp,
                                            onClick = { scope.launch { graph.theaterService.deleteLorebook(book.id) } },
                                        )
                                    }
                                    if (idx < lorebooks.lastIndex) DesktopHairline()
                                }
                            }
                        }
                    }
                }
            }
        }
        DesktopVerticalDivider()

        // 2. 中栏：剧场故事舞台 + 厚实待选按钮 + Android 1:1 三行输入栏（无点阵屏）
        Column(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
            val activeRoom = detail
            // 顶部剧场房间栏
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DesktopOneLine(
                        text = activeRoom?.title ?: "选择或新建剧场房间",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (activeRoom != null) {
                        val branchMsg = activeRoom.timeline.lastOrNull { it.branchCount > 1 }
                        val branchSummary = if (branchMsg != null) {
                            val idx = branchMsg.branchIds.indexOf(branchMsg.id).coerceAtLeast(0) + 1
                            "分支 $idx/${branchMsg.branchCount}"
                        } else "主线"
                        val channelLabel = if (channel == "PRIVATE") "私聊频道" else "公开频道"
                        val hostLabel = activeRoom.hostModelId ?: settings.theaterDefaultHostModelId ?: "默认主持模型"
                        DesktopOneLine(
                            text = "$channelLabel · $branchSummary · 主持人：$hostLabel",
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                if (activeRoom != null) {
                    Box {
                        DesktopButton("试演", compact = true, onClick = { showRehearsalMenu = true })
                        DropdownMenu(expanded = showRehearsalMenu, onDismissRequest = { showRehearsalMenu = false }) {
                            DropdownMenuItem(
                                text = { DesktopOneLine("克隆为新草稿（保留换装）") },
                                onClick = {
                                    showRehearsalMenu = false
                                    scope.launch {
                                        runCatching {
                                            val cloned = graph.theaterService.cloneRoomAsDraft(activeRoom.id, includePortraitOverrides = true)
                                            graph.theaterService.selectRoom(cloned)
                                            onShowNotice("已克隆为新试演草稿")
                                        }.onFailure { onShowNotice(it.message ?: "克隆失败") }
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { DesktopOneLine("重置回开场草稿", color = scheme.error) },
                                onClick = {
                                    showRehearsalMenu = false
                                    scope.launch {
                                        runCatching {
                                            graph.theaterService.resetRoomToDraft(activeRoom.id)
                                            onShowNotice("已重置回开场草稿")
                                        }.onFailure { onShowNotice(it.message ?: "重置失败") }
                                    }
                                },
                            )
                        }
                    }
                    // 导演模式直切按钮（零确认弹窗，不增删角色立绘边框）
                    DesktopButton(
                        label = "导演模式",
                        icon = Icons.Rounded.Shield,
                        tone = if (activeRoom.directorMode) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                        compact = true,
                        onClick = {
                            scope.launch {
                                runCatching { graph.theaterService.setDirectorMode(!activeRoom.directorMode) }
                                    .onFailure { onShowNotice(it.message ?: "切换导演模式失败") }
                            }
                        },
                    )
                }
            }
            DesktopHairline()

            if (activeRoom == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    DesktopCard(Modifier.width(420.dp)) {
                        DesktopOneLine("剧场舞台就绪", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        DesktopReading("保持与 Android 端一致的「房间 / 角色 / 设定」结构，完整支持双向态度矩阵、暗时钟、物品步进、章节软回滚与房间换装。")
                        DesktopButton("新建剧场房间", icon = Icons.Rounded.Add, tone = DesktopButtonTone.PRIMARY, onClick = { showCreateRoomDialog = true })
                    }
                }
            } else {
                // 故事时间轴
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val diceByAnchor = remember(activeRoom.diceLog) {
                        activeRoom.diceLog.groupBy { it.anchorMessageId }
                    }
                    val actorAccents = remember(activeRoom.participants) {
                        activeRoom.participants.filter { it.kind == "CHARACTER" }
                            .mapIndexed { idx, p -> p.id to InfinityPresetColors[(idx + 3) % InfinityPresetColors.size] }
                            .toMap()
                    }

                    activeRoom.timeline.forEach { msg ->
                        TheaterTimelineMessageCard(
                            message = msg,
                            actorAccent = msg.participantId?.let(actorAccents::get),
                            attachedDice = diceByAnchor[msg.id].orEmpty().firstOrNull(),
                            onSwitchNextBranch = {
                                if (msg.branchIds.size > 1) {
                                    val nextIndex = (msg.branchIds.indexOf(msg.id) + 1) % msg.branchIds.size
                                    scope.launch {
                                        runCatching { graph.theaterService.switchBranch(activeRoom.id, msg.branchIds[nextIndex]) }
                                            .onFailure { onShowNotice(it.message ?: "切换分支失败") }
                                    }
                                }
                            },
                        )
                    }

                    if (activeRoom.runningStage != null || activeRoom.streamingText.isNotBlank()) {
                        DesktopCard(Modifier.fillMaxWidth(), borderColor = scheme.primary.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DesktopBadge(activeRoom.runningStage ?: "生成中", tone = DesktopBadgeTone.ACCENT)
                                DesktopOneLine("正在推演剧情与状态板...", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            }
                            if (activeRoom.streamingText.isNotBlank()) {
                                DesktopReading(activeRoom.streamingText)
                            }
                        }
                    }

                    val roomError = activeRoom.errorMessage
                    if (!roomError.isNullOrBlank()) {
                        DesktopCard(Modifier.fillMaxWidth(), borderColor = scheme.error.copy(alpha = 0.45f)) {
                            DesktopOneLine("本轮剧场执行提示", color = scheme.error, fontWeight = FontWeight.SemiBold)
                            DesktopReading(roomError, color = scheme.error)
                        }
                    }
                }

                // 底部行动区：待选动作厚实圆角方按钮 + Android 1:1 三行剧场输入栏（10dp 左侧对齐，无点阵屏）
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (activeRoom.quickChoices.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            activeRoom.quickChoices.take(2).forEach { choice ->
                                val choiceShape = RoundedCornerShape(12.dp)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(choiceShape)
                                        .background(scheme.surfaceContainerLow)
                                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.80f), choiceShape)
                                        .clickable(role = Role.Button) { sendPlayerAction(overrideText = choice, forceExpand = true) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    DesktopOneLine(choice, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    val composerShape = RoundedCornerShape(18.dp)
                    val presentActors = remember(activeRoom.participants) {
                        activeRoom.participants.filter { it.kind == "CHARACTER" && it.present }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(composerShape)
                            .background(scheme.surfaceContainerLow)
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.82f), composerShape)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 第 1 行：旁白 + 在场 NPC 头像按钮 + N 在场
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DesktopButton(
                                label = "旁白",
                                icon = Icons.Rounded.Campaign,
                                tone = DesktopButtonTone.TONAL,
                                compact = true,
                                onClick = {
                                    scope.launch {
                                        runCatching { graph.theaterService.triggerSpeaker(activeRoom.id, null) }
                                            .onFailure { onShowNotice(it.message ?: "触发旁白失败") }
                                    }
                                },
                            )
                            presentActors.take(4).forEachIndexed { idx, actor ->
                                val actorAccent = InfinityPresetColors[(idx + 3) % InfinityPresetColors.size]
                                val btnShape = RoundedCornerShape(10.dp)
                                Row(
                                    modifier = Modifier
                                        .clip(btnShape)
                                        .background(scheme.surfaceContainerHigh)
                                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.80f), btnShape)
                                        .clickable(role = Role.Button) {
                                            scope.launch {
                                                runCatching { graph.theaterService.triggerSpeaker(activeRoom.id, actor.id) }
                                                    .onFailure { onShowNotice(it.message ?: "触发角色发言失败") }
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        Modifier.size(18.dp).clip(CircleShape).background(actorAccent.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DesktopOneLine(actor.name.take(1), color = actorAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                    DesktopOneLine(actor.name, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            DesktopBadge("${presentActors.size} 在场", tone = DesktopBadgeTone.NEUTRAL)
                        }

                        // 第 2 行：输入栏（与上下行左侧 10dp 对齐）
                        Box(Modifier.fillMaxWidth().heightIn(min = 34.dp, max = 96.dp).padding(horizontal = 2.dp)) {
                            if (composerText.isEmpty()) {
                                Text(
                                    text = if (expandIntent) "输入简短行动意图（自动扩写）或直接撰写正文..." else "输入主角正文内容直接推动剧情...",
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.bodyMedium.forInput(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = composerText,
                                onValueChange = { composerText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown && event.key == Key.Enter && !event.isShiftPressed) {
                                            sendPlayerAction()
                                            true
                                        } else false
                                    },
                                textStyle = MaterialTheme.typography.bodyMedium.forInput().copy(color = scheme.onSurface),
                                cursorBrush = SolidColor(scheme.primary),
                                maxLines = 4,
                            )
                        }

                        // 第 3 行：公开/私聊 + 意图扩写 + 右下角圆形发送按钮（保持与智能体会话一致）
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box {
                                val targetName = presentActors.firstOrNull { it.id == privateTargetId }?.name
                                DesktopButton(
                                    label = if (channel == "PUBLIC") "公开" else "私聊·${targetName ?: "选角色"}",
                                    icon = Icons.Rounded.ChatBubbleOutline,
                                    compact = true,
                                    onClick = { showChannelMenu = true },
                                )
                                DropdownMenu(expanded = showChannelMenu, onDismissRequest = { showChannelMenu = false }) {
                                    DropdownMenuItem(
                                        text = { DesktopOneLine("公开频道（在场全员可见）") },
                                        onClick = {
                                            channel = "PUBLIC"
                                            privateTargetId = null
                                            showChannelMenu = false
                                        },
                                    )
                                    presentActors.forEach { actor ->
                                        DropdownMenuItem(
                                            text = { DesktopOneLine("私聊 · ${actor.name}") },
                                            onClick = {
                                                channel = "PRIVATE"
                                                privateTargetId = actor.id
                                                showChannelMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                            DesktopButton(
                                label = "意图扩写",
                                tone = if (expandIntent) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                                compact = true,
                                onClick = { expandIntent = !expandIntent },
                            )
                            Spacer(Modifier.weight(1f))
                            DesktopIconButton(
                                icon = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "发送剧场行动",
                                tone = DesktopButtonTone.PRIMARY,
                                circular = true,
                                size = 34.dp,
                                onClick = { sendPlayerAction() },
                            )
                        }
                    }
                }
            }
        }

        // 3. 右栏（368dp 常驻）：4-Tab 检视器「状态 / 演员 / 图谱 / 设置」
        DesktopVerticalDivider()
        Column(
            modifier = Modifier
                .width(368.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DesktopSegmented(
                options = listOf("状态", "演员", "图谱", "设置"),
                selectedIndex = inspectorTab,
                onSelect = { inspectorTab = it },
            )

            val activeRoom = detail
            if (activeRoom == null) {
                DesktopCard {
                    DesktopOneLine("未选择房间", color = scheme.onSurfaceVariant)
                }
            } else {
                when (inspectorTab) {
                    0 -> TheaterStateInspectorTab(
                        room = activeRoom,
                        subTab = stateSubTab,
                        onSelectSubTab = { stateSubTab = it },
                        onStepInventory = { cardId, fieldKey, index, delta ->
                            scope.launch {
                                runCatching { graph.theaterService.stepInventoryItem(activeRoom.id, cardId, fieldKey, index, delta) }
                                    .onFailure { onShowNotice(it.message ?: "需先开启导演模式才可调整物品数量") }
                            }
                        },
                        onDeleteField = { cardId, fieldId ->
                            scope.launch {
                                runCatching { graph.theaterService.deleteStateField(activeRoom.id, cardId, fieldId) }
                                    .onFailure { onShowNotice(it.message ?: "删除字段失败") }
                            }
                        },
                        onOpenAddField = { showAddFieldDialog = true },
                        onOpenRollDice = { showRollDiceDialog = true },
                        onOpenAddBookmark = { showAddBookmarkDialog = true },
                        onRestoreBookmark = { bookmarkId ->
                            scope.launch {
                                runCatching {
                                    graph.theaterService.restoreBookmark(activeRoom.id, bookmarkId)
                                    onShowNotice("已软回滚至所选章节存档")
                                }.onFailure { onShowNotice(it.message ?: "恢复存档失败") }
                            }
                        },
                        onDeleteBookmark = { bookmarkId ->
                            scope.launch {
                                runCatching { graph.theaterService.deleteBookmark(activeRoom.id, bookmarkId) }
                                    .onFailure { onShowNotice(it.message ?: "删除存档失败") }
                            }
                        },
                    )

                    1 -> TheaterActorsInspectorTab(
                        room = activeRoom,
                        onPickPortrait = { participantId, emotionKey ->
                            val file = DesktopHostDialogs.chooseOpenFile("选择表情立绘（$emotionKey）")
                            if (file != null) {
                                scope.launch {
                                    runCatching {
                                        graph.theaterService.setRoomPortraitOverride(activeRoom.id, participantId, emotionKey, file.absolutePath)
                                        onShowNotice("已更新房间专属立绘槽位：$emotionKey")
                                    }.onFailure { onShowNotice(it.message ?: "更新立绘失败") }
                                }
                            }
                        },
                        onClearPortrait = { participantId, emotionKey ->
                            scope.launch {
                                runCatching {
                                    graph.theaterService.clearRoomPortraitOverride(activeRoom.id, participantId, emotionKey)
                                    onShowNotice("已恢复角色库默认立绘")
                                }.onFailure { onShowNotice(it.message ?: "清除立绘覆盖失败") }
                            }
                        },
                    )

                    2 -> TheaterGraphInspectorTab(
                        room = activeRoom,
                        onEditRelation = { fromId, toId ->
                            if (!activeRoom.directorMode) {
                                onShowNotice("开启右上角「导演模式」即可直接编辑双向关系与态度")
                            } else {
                                editingRelation = fromId to toId
                            }
                        },
                    )

                    else -> TheaterRoomSettingsInspectorTab(
                        room = activeRoom,
                        availableModels = availableModels,
                        onSaveConfig = { hostModel, chatModel, pov, targetChars ->
                            scope.launch {
                                runCatching {
                                    graph.theaterService.updateRoomConfig(activeRoom.id, hostModel, chatModel, pov, targetChars)
                                    onShowNotice("已保存房间模型与扩写配置")
                                }.onFailure { onShowNotice(it.message ?: "保存房间设置失败") }
                            }
                        },
                        onCloneDraft = {
                            scope.launch {
                                runCatching {
                                    val cloned = graph.theaterService.cloneRoomAsDraft(activeRoom.id, includePortraitOverrides = true)
                                    graph.theaterService.selectRoom(cloned)
                                    onShowNotice("已克隆为新草稿房间")
                                }.onFailure { onShowNotice(it.message ?: "克隆失败") }
                            }
                        },
                        onResetDraft = {
                            scope.launch {
                                runCatching {
                                    graph.theaterService.resetRoomToDraft(activeRoom.id)
                                    onShowNotice("已重置回开场草稿")
                                }.onFailure { onShowNotice(it.message ?: "重置失败") }
                            }
                        },
                    )
                }
            }
        }
    }

    // 各类弹窗
    if (showCreateRoomDialog) {
        var title by remember { mutableStateOf("") }
        var opening by remember { mutableStateOf("") }
        var selectedCharIds by remember { mutableStateOf(characters.take(2).map { it.id }.toSet()) }
        var selectedPersonaId by remember { mutableStateOf(personas.firstOrNull()?.id) }
        var director by remember { mutableStateOf(false) }
        DesktopModalDialog(
            title = "新建剧场房间",
            subtitle = "选择角色卡与开场白创建独立剧情房间",
            onDismiss = { showCreateRoomDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showCreateRoomDialog = false })
                DesktopButton(
                    label = "创建房间",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            runCatching {
                                val id = graph.theaterService.createRoom(
                                    DesktopTheaterRoomCreateDraft(
                                        title = title.ifBlank { "未命名剧场房间" },
                                        characterIds = selectedCharIds.toList(),
                                        personaId = selectedPersonaId,
                                        lorebookIds = lorebooks.map { it.id },
                                        opening = opening.ifBlank { "夜色降临，故事在静默中拉开帷幕。" },
                                        directorMode = director,
                                    ),
                                )
                                graph.theaterService.selectRoom(id)
                                showCreateRoomDialog = false
                                onShowNotice("已创建剧场房间")
                            }.onFailure { onShowNotice(it.message ?: "创建房间失败") }
                        }
                    },
                )
            },
        ) {
            DesktopOneLine("房间名称", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            DesktopTextField(title, { title = it }, "例如：极寒纪元 · 老小区 502")
            DesktopOneLine("开场白（旁白）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            DesktopTextField(opening, { opening = it }, "描述故事起点、环境与当前紧张局势...", singleLine = false, minLines = 3)
            if (characters.isNotEmpty()) {
                DesktopOneLine("入场角色卡", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    characters.forEach { card ->
                        val picked = card.id in selectedCharIds
                        DesktopButton(
                            label = card.name,
                            tone = if (picked) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                            compact = true,
                            onClick = {
                                selectedCharIds = if (picked) selectedCharIds - card.id else selectedCharIds + card.id
                            },
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                DesktopOneLine("默认开启导演模式")
                DesktopSwitch(director, { director = it })
            }
        }
    }

    if (showCreateCharacterDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var personality by remember { mutableStateOf("") }
        var secret by remember { mutableStateOf("") }
        DesktopModalDialog(
            title = "新建角色卡",
            onDismiss = { showCreateCharacterDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showCreateCharacterDialog = false })
                DesktopButton(
                    label = "保存角色",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            runCatching {
                                graph.theaterService.upsertCharacter(
                                    DesktopTheaterCharacterCard(
                                        name = name.ifBlank { "新角色" },
                                        description = desc,
                                        personality = personality,
                                        secretNotes = secret,
                                    ),
                                )
                                showCreateCharacterDialog = false
                                onShowNotice("已保存角色卡")
                            }.onFailure { onShowNotice(it.message ?: "保存角色失败") }
                        }
                    },
                )
            },
        ) {
            DesktopTextField(name, { name = it }, "角色姓名")
            DesktopTextField(desc, { desc = it }, "角色背景与外貌描写", singleLine = false, minLines = 2)
            DesktopTextField(personality, { personality = it }, "性格与说话方式")
            DesktopTextField(secret, { secret = it }, "秘密备注（仅主持人与该角色可见）")
        }
    }

    if (showCreatePersonaDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        DesktopModalDialog(
            title = "新建玩家人设",
            onDismiss = { showCreatePersonaDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showCreatePersonaDialog = false })
                DesktopButton(
                    label = "保存人设",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            runCatching {
                                graph.theaterService.upsertPersona(DesktopTheaterPersona(name = name.ifBlank { "主角" }, description = desc))
                                showCreatePersonaDialog = false
                                onShowNotice("已保存玩家人设")
                            }.onFailure { onShowNotice(it.message ?: "保存人设失败") }
                        }
                    },
                )
            },
        ) {
            DesktopTextField(name, { name = it }, "主角姓名（如：陈默）")
            DesktopTextField(desc, { desc = it }, "身份与背景描述", singleLine = false, minLines = 2)
        }
    }

    if (showCreateLorebookDialog) {
        var name by remember { mutableStateOf("") }
        var keys by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        DesktopModalDialog(
            title = "新建世界书",
            onDismiss = { showCreateLorebookDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showCreateLorebookDialog = false })
                DesktopButton(
                    label = "保存世界书",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            runCatching {
                                val entry = DesktopTheaterLoreEntry(
                                    id = "entry-${System.currentTimeMillis()}",
                                    content = body.ifBlank { "世界观核心设定。" },
                                    keys = keys.split(",", "，", " ").map(String::trim).filter(String::isNotBlank),
                                )
                                graph.theaterService.upsertLorebook(DesktopTheaterLorebook(name = name.ifBlank { "新世界书" }, entries = listOf(entry)))
                                showCreateLorebookDialog = false
                                onShowNotice("已保存世界书")
                            }.onFailure { onShowNotice(it.message ?: "保存世界书失败") }
                        }
                    },
                )
            },
        ) {
            DesktopTextField(name, { name = it }, "世界书名称")
            DesktopTextField(keys, { keys = it }, "触发关键词（逗号分隔）")
            DesktopTextField(body, { body = it }, "设定条目正文", singleLine = false, minLines = 3)
        }
    }

    if (showAddFieldDialog && detail != null) {
        val activeRoom = detail!!
        var targetId by remember { mutableStateOf("shared") }
        var key by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        var fieldType by remember { mutableStateOf("clock") }
        var valueText by remember { mutableStateOf("4") }
        var visibility by remember { mutableStateOf("PUBLIC") }
        DesktopModalDialog(
            title = "新增状态字段（导演模式）",
            subtitle = "修改立即持久化，下一轮剧情结算即刻生效",
            onDismiss = { showAddFieldDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showAddFieldDialog = false })
                DesktopButton(
                    label = "添加字段",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            val jsonValue: JsonElement = when (fieldType) {
                                "clock" -> buildJsonObject {
                                    put("current", 0)
                                    put("max", valueText.toIntOrNull()?.coerceIn(2, 12) ?: 6)
                                    put("status", "ACTIVE")
                                }
                                "number" -> JsonPrimitive(valueText.toIntOrNull() ?: 0)
                                "inventory" -> JsonArray(listOf(buildJsonObject { put("name", valueText.ifBlank { "补给品" }); put("qty", 1) }))
                                else -> JsonPrimitive(valueText.ifBlank { "待定" })
                            }
                            runCatching {
                                graph.theaterService.upsertStateField(
                                    roomId = activeRoom.id,
                                    targetId = targetId,
                                    field = DesktopTheaterStateField(
                                        key = key.ifBlank { "field_${System.currentTimeMillis() % 1000}" },
                                        label = label.ifBlank { "新状态字段" },
                                        type = fieldType,
                                        value = jsonValue,
                                        visibility = if (targetId == "shared") "PUBLIC" else visibility,
                                    ),
                                )
                                showAddFieldDialog = false
                                onShowNotice("已添加状态字段")
                            }.onFailure { onShowNotice(it.message ?: "添加状态字段失败") }
                        }
                    },
                )
            },
        ) {
            val targets = listOf("shared" to "世界公共板", "PLAYER" to "主角面板") +
                activeRoom.participants.filter { it.kind == "CHARACTER" }.map { it.id to it.name }
            DesktopOneLine("归属卡片", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                targets.forEach { (id, name) ->
                    DesktopButton(
                        label = name,
                        tone = if (targetId == id) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                        compact = true,
                        onClick = {
                            targetId = id
                            if (id == "shared") visibility = "PUBLIC"
                            else if (id == "PLAYER" && visibility !in setOf("PLAYER_PRIVATE", "GM_ONLY")) visibility = "PLAYER_PRIVATE"
                        },
                    )
                }
            }
            DesktopTextField(label, { label = it }, "显示标题（例如：暗流倒计时）")
            DesktopTextField(key, { key = it }, "字段键名（英文标识，如 dark_tide）")
            DesktopSegmented(
                options = listOf("时钟", "数值", "物品栏", "文本"),
                selectedIndex = listOf("clock", "number", "inventory", "text").indexOf(fieldType).coerceAtLeast(0),
                onSelect = { fieldType = listOf("clock", "number", "inventory", "text")[it] },
                compact = true,
            )
            DesktopTextField(
                value = valueText,
                onValueChange = { valueText = it },
                placeholder = when (fieldType) {
                    "clock" -> "最大段数（如 6）"
                    "number" -> "初始数值（如 100）"
                    "inventory" -> "首个物品名称（如 急救包）"
                    else -> "文本内容"
                },
            )
            if (targetId != "shared") {
                val allowedVis = if (targetId == "PLAYER") listOf("PLAYER_PRIVATE" to "主持+主角", "GM_ONLY" to "仅主持暗格")
                else listOf("ACTOR_PLAYER" to "主持+角色+主角", "ACTOR_SECRET" to "角色私密", "PUBLIC" to "公开", "GM_ONLY" to "仅主持暗格")
                DesktopOneLine("可见权限", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allowedVis.forEach { (vKey, vLabel) ->
                        DesktopButton(
                            label = vLabel,
                            tone = if (visibility == vKey) DesktopButtonTone.TONAL else DesktopButtonTone.SECONDARY,
                            compact = true,
                            onClick = { visibility = vKey },
                        )
                    }
                }
            }
        }
    }

    if (showRollDiceDialog && detail != null) {
        val activeRoom = detail!!
        var expr by remember { mutableStateOf("1d100") }
        var reason by remember { mutableStateOf("察觉检定") }
        var skillText by remember { mutableStateOf("55") }
        var secret by remember { mutableStateOf(false) }
        DesktopModalDialog(
            title = "掷骰判定",
            subtitle = "支持 NdM+K、优势/劣势与 ≤ 技能值检定",
            onDismiss = { showRollDiceDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showRollDiceDialog = false })
                DesktopButton(
                    label = "立即掷骰",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            runCatching {
                                graph.theaterService.rollDice(
                                    roomId = activeRoom.id,
                                    expression = expr.trim(),
                                    reason = reason.trim(),
                                    skillValue = skillText.trim().toIntOrNull(),
                                    secret = secret,
                                )
                                showRollDiceDialog = false
                                onShowNotice("已完成掷骰判定")
                            }.onFailure { onShowNotice(it.message ?: "掷骰失败") }
                        }
                    },
                )
            },
        ) {
            DesktopTextField(expr, { expr = it }, "骰式（如 1d20+3 或 1d100）")
            DesktopTextField(reason, { reason = it }, "检定缘由")
            DesktopTextField(skillText, { skillText = it }, "技能阈值 ≤ N（留空则仅记录点数）")
            if (activeRoom.directorMode) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    DesktopOneLine("暗骰（仅主持人与导演模式可见）")
                    DesktopSwitch(secret, { secret = it })
                }
            }
        }
    }

    if (showAddBookmarkDialog && detail != null) {
        val activeRoom = detail!!
        var title by remember { mutableStateOf("第 ${activeRoom.timeline.size} 节点存档") }
        var note by remember { mutableStateOf("") }
        DesktopModalDialog(
            title = "新建章节存档",
            subtitle = "锚定当前消息分支与状态板快照，后续随时一键软回滚",
            onDismiss = { showAddBookmarkDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showAddBookmarkDialog = false })
                DesktopButton(
                    label = "保存存档",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        val anchor = activeRoom.timeline.lastOrNull()?.id
                        if (anchor != null) {
                            scope.launch {
                                runCatching {
                                    graph.theaterService.createBookmark(activeRoom.id, anchor, title.ifBlank { "章节存档" }, note.ifBlank { null })
                                    showAddBookmarkDialog = false
                                    onShowNotice("已保存章节存档")
                                }.onFailure { onShowNotice(it.message ?: "保存存档失败") }
                            }
                        }
                    },
                )
            },
        ) {
            DesktopTextField(title, { title = it }, "存档名称")
            DesktopTextField(note, { note = it }, "备注（选填）")
        }
    }

    editingRelation?.let { (fromId, toId) ->
        val activeRoom = detail
        if (activeRoom != null) {
            val existing = activeRoom.relations.firstOrNull { it.fromId == fromId && it.toId == toId }
            var relLabel by remember(fromId, toId) { mutableStateOf(existing?.label ?: "同伴") }
            var attitude by remember(fromId, toId) { mutableStateOf((existing?.attitude ?: 20).toFloat()) }
            DesktopModalDialog(
                title = "编辑双向关系",
                subtitle = "${participantName(activeRoom, fromId)} → ${participantName(activeRoom, toId)}",
                onDismiss = { editingRelation = null },
                footer = {
                    DesktopButton("取消", onClick = { editingRelation = null })
                    DesktopButton(
                        label = "更新关系",
                        tone = DesktopButtonTone.PRIMARY,
                        onClick = {
                            scope.launch {
                                runCatching {
                                    graph.theaterService.updateRelation(activeRoom.id, fromId, toId, relLabel.ifBlank { "相识" }, attitude.roundToInt())
                                    editingRelation = null
                                    onShowNotice("已更新角色态度矩阵")
                                }.onFailure { onShowNotice(it.message ?: "更新关系失败") }
                            }
                        },
                    )
                },
            ) {
                DesktopTextField(relLabel, { relLabel = it }, "关系标签（如：信任、警惕、敌对）")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DesktopOneLine("态度分值", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    DesktopMono("${attitude.roundToInt()}", color = scheme.primary)
                }
                DesktopSlider(attitude, { attitude = it }, -100f..100f)
            }
        }
    }
}

@Composable
private fun TheaterTimelineMessageCard(
    message: DesktopTheaterMessage,
    actorAccent: Color?,
    attachedDice: DesktopTheaterDiceLog?,
    onSwitchNextBranch: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isNarration = message.participantId == null && message.authorName.contains("旁白")
    val isPlayer = message.participantId == null && !isNarration

    if (isNarration) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(scheme.surfaceContainerLow.copy(alpha = 0.70f))
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.72f), shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            DesktopReading(
                text = if (message.content.startsWith("旁白")) message.content else "旁白 · ${message.content}",
                color = scheme.onSurfaceVariant,
            )
        }
        return
    }

    if (isPlayer) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .clip(shape)
                    .background(scheme.primaryContainer.copy(alpha = 0.80f))
                    .border(1.dp, scheme.primary.copy(alpha = 0.30f), shape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DesktopOneLine(message.authorName, color = scheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                DesktopReading(message.content, color = scheme.onPrimaryContainer)
            }
        }
        return
    }

    // 角色「卡片映影」气泡：按角色主色保留克制的立绘边框，不因进出导演模式变化
    val accent = actorAccent ?: scheme.primary
    val hasPortraitFrame = message.participantId != null
    val cardBorder = if (hasPortraitFrame) accent.copy(alpha = 0.42f) else scheme.outlineVariant.copy(alpha = 0.72f)
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .border(1.dp, cardBorder, shape)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // 左侧立绘卡片（真实文件优先，无文件时用克制角色映影卡）
        val portraitBitmap = remember(message.portraitPath) { loadLocalImageBitmap(message.portraitPath) }
        val portraitShape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .size(width = 74.dp, height = 102.dp)
                .clip(portraitShape)
                .background(accent.copy(alpha = 0.14f))
                .border(1.dp, accent.copy(alpha = 0.35f), portraitShape),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (portraitBitmap != null) {
                Image(
                    bitmap = portraitBitmap,
                    contentDescription = message.authorName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DesktopOneLine(
                        message.authorName.take(1),
                        color = accent.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            val moodText = moodLabels[message.emotion] ?: "沉稳"
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(scheme.surfaceContainerLowest.copy(alpha = 0.85f))
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                DesktopOneLine(moodText, style = MaterialTheme.typography.labelSmall, color = scheme.onSurface)
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DesktopOneLine(
                    text = message.authorName,
                    modifier = Modifier.weight(1f),
                    color = accent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (attachedDice != null) {
                    val outcome = when (attachedDice.success) {
                        true -> "成功"
                        false -> "失败"
                        null -> "${attachedDice.total ?: "-"}"
                    }
                    DesktopBadge(
                        text = "${attachedDice.reason ?: "检定"} ${attachedDice.expression} · $outcome",
                        tone = when (attachedDice.success) {
                            true -> DesktopBadgeTone.SUCCESS
                            false -> DesktopBadgeTone.DANGER
                            null -> DesktopBadgeTone.NEUTRAL
                        },
                        mono = true,
                    )
                }
                if (message.branchCount > 1) {
                    val currentBranch = message.branchIds.indexOf(message.id).coerceAtLeast(0) + 1
                    DesktopBadge("分支 $currentBranch/${message.branchCount}", mono = true)
                    DesktopButton("切换分支", compact = true, onClick = onSwitchNextBranch)
                }
            }
            DesktopReading(message.content)
        }
    }
}

@Composable
private fun ColumnScope.TheaterStateInspectorTab(
    room: DesktopTheaterRoomDetail,
    subTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onStepInventory: (String, String, Int, Int) -> Unit,
    onDeleteField: (String, String) -> Unit,
    onOpenAddField: () -> Unit,
    onOpenRollDice: () -> Unit,
    onOpenAddBookmark: () -> Unit,
    onRestoreBookmark: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    DesktopSegmented(
        options = listOf("状态", "判定", "存档"),
        selectedIndex = subTab,
        onSelect = onSelectSubTab,
        compact = true,
    )

    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (subTab) {
            0 -> {
                if (room.directorMode) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        DesktopBadge("导演编辑模式已启用", tone = DesktopBadgeTone.ACCENT)
                        DesktopButton("新增字段", icon = Icons.Rounded.Add, tone = DesktopButtonTone.TONAL, compact = true, onClick = onOpenAddField)
                    }
                }
                room.stateCards.forEach { card ->
                    if (card.fields.isNotEmpty() || card.hiddenFieldCount > 0) {
                        StateBoardCardView(
                            card = card,
                            directorMode = room.directorMode,
                            domain = domain,
                            onStepInventory = onStepInventory,
                            onDeleteField = onDeleteField,
                        )
                    }
                }
                if (room.rules.isNotEmpty()) {
                    DesktopCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            DesktopOneLine("自动微规则", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            DesktopBadge("${room.rules.size} 条启用", tone = DesktopBadgeTone.ACCENT)
                        }
                        room.rules.forEach { rule ->
                            val text = (rule as? JsonObject)?.let { obj ->
                                obj["description"]?.jsonPrimitive?.contentOrNull
                                    ?: obj["label"]?.jsonPrimitive?.contentOrNull
                                    ?: obj["id"]?.jsonPrimitive?.contentOrNull
                            } ?: rule.toString()
                            DesktopOneLine(text, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            1 -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    DesktopOneLine("判定与骰子账本", fontWeight = FontWeight.SemiBold)
                    DesktopButton("掷骰", icon = Icons.Rounded.Casino, tone = DesktopButtonTone.PRIMARY, compact = true, onClick = onOpenRollDice)
                }
                if (!room.directorMode && room.hiddenDiceCount > 0) {
                    DesktopBadge("已隐藏 ${room.hiddenDiceCount} 条主持人暗骰", tone = DesktopBadgeTone.WARNING)
                }
                if (room.diceLog.isEmpty()) {
                    DesktopCard(Modifier.fillMaxWidth()) {
                        DesktopOneLine("暂无判定记录", color = scheme.onSurfaceVariant)
                    }
                } else {
                    room.diceLog.forEach { roll ->
                        DesktopCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                DesktopOneLine(roll.reason?.ifBlank { "常规检定" } ?: "常规检定", fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (roll.secret) DesktopBadge("暗骰", tone = DesktopBadgeTone.WARNING)
                                    DesktopBadge(
                                        text = when (roll.success) {
                                            true -> "成功 · ${roll.total ?: "-"}"
                                            false -> "失败 · ${roll.total ?: "-"}"
                                            null -> "结果 ${roll.total ?: "-"}"
                                        },
                                        tone = when (roll.success) {
                                            true -> DesktopBadgeTone.SUCCESS
                                            false -> DesktopBadgeTone.DANGER
                                            null -> DesktopBadgeTone.ACCENT
                                        },
                                        mono = true,
                                    )
                                }
                            }
                            DesktopMono("骰式：${roll.expression}", color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }

            else -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    DesktopOneLine("章节存档与软回滚", fontWeight = FontWeight.SemiBold)
                    DesktopButton("新建存档", icon = Icons.Rounded.BookmarkAdd, tone = DesktopButtonTone.PRIMARY, compact = true, onClick = onOpenAddBookmark)
                }
                if (room.bookmarks.isEmpty()) {
                    DesktopCard(Modifier.fillMaxWidth()) {
                        DesktopOneLine("暂无章节存档", color = scheme.onSurfaceVariant)
                    }
                } else {
                    room.bookmarks.forEach { bm ->
                        DesktopCard(Modifier.fillMaxWidth()) {
                            DesktopOneLine(bm.title, fontWeight = FontWeight.SemiBold)
                            val bmNote = bm.note
                            if (!bmNote.isNullOrBlank()) {
                                DesktopOneLine(bmNote, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DesktopButton("软回滚至此", icon = Icons.Rounded.Restore, tone = DesktopButtonTone.TONAL, compact = true, onClick = { onRestoreBookmark(bm.id) })
                                DesktopButton("删除", tone = DesktopButtonTone.DANGER, compact = true, onClick = { onDeleteBookmark(bm.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StateBoardCardView(
    card: DesktopTheaterStateCard,
    directorMode: Boolean,
    domain: com.promenar.infinity.ui.theme.InfinityDomainColors,
    onStepInventory: (String, String, Int, Int) -> Unit,
    onDeleteField: (String, String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DesktopCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            DesktopOneLine(card.title.ifBlank { if (card.id == "shared") "世界与事件时钟" else "角色状态板" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val scopeLabel = when {
                card.id == "shared" -> "全员可见"
                card.ownerId == "PLAYER" -> "主持+主角"
                else -> "主持+角色+主角"
            }
            DesktopBadge(scopeLabel, tone = DesktopBadgeTone.NEUTRAL)
        }

        card.fields.forEach { field ->
            when (field.type) {
                "clock" -> {
                    val obj = field.value as? JsonObject
                    val current = obj?.get("current")?.jsonPrimitive?.intOrNull ?: 0
                    val max = (obj?.get("max")?.jsonPrimitive?.intOrNull ?: 6).coerceIn(1, 12)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DesktopOneLine(field.label, fontWeight = FontWeight.Medium)
                                if (field.visibility == "GM_ONLY") DesktopBadge("暗时钟", tone = DesktopBadgeTone.WARNING)
                            }
                            DesktopBadge("$current/$max 段", tone = DesktopBadgeTone.WARNING, mono = true)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(max) { seg ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (seg < current) domain.warning else scheme.surfaceContainerHighest),
                                )
                            }
                        }
                    }
                }

                "inventory" -> {
                    val items = (field.value as? JsonArray).orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items.forEachIndexed { idx, element ->
                            val itemObj = element as? JsonObject
                            val itemName = itemObj?.get("name")?.jsonPrimitive?.contentOrNull ?: "未命名物品"
                            val itemNote = itemObj?.get("note")?.jsonPrimitive?.contentOrNull ?: itemObj?.get("desc")?.jsonPrimitive?.contentOrNull
                            val qty = itemObj?.get("qty")?.jsonPrimitive?.intOrNull ?: 0
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    DesktopOneLine(itemName, fontWeight = FontWeight.Medium)
                                    if (!itemNote.isNullOrBlank()) {
                                        DesktopOneLine(itemNote, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                DesktopIconButton(
                                    icon = Icons.Rounded.Remove,
                                    contentDescription = "减少 $itemName",
                                    size = 26.dp,
                                    enabled = qty > 0,
                                    onClick = { onStepInventory(card.id, field.key, idx, -1) },
                                )
                                DesktopMono("$qty", modifier = Modifier.width(24.dp), style = MaterialTheme.typography.bodyMedium)
                                DesktopIconButton(
                                    icon = Icons.Rounded.Add,
                                    contentDescription = "增加 $itemName",
                                    size = 26.dp,
                                    onClick = { onStepInventory(card.id, field.key, idx, 1) },
                                )
                            }
                        }
                    }
                }

                else -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            DesktopOneLine(field.label, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            if (field.visibility == "GM_ONLY") DesktopBadge("仅主持", tone = DesktopBadgeTone.WARNING)
                        }
                        val formatted = (field.value as? JsonPrimitive)?.contentOrNull ?: field.value.toString()
                        val unitSuffix = field.unit?.let { " $it" }.orEmpty()
                        DesktopMono("$formatted$unitSuffix", color = scheme.onSurface)
                        if (directorMode) {
                            Spacer(Modifier.width(6.dp))
                            DesktopIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除字段 ${field.label}",
                                size = 24.dp,
                                onClick = { onDeleteField(card.id, field.id) },
                            )
                        }
                    }
                }
            }
        }
        if (card.hiddenFieldCount > 0 && !directorMode) {
            DesktopOneLine("已折叠 ${card.hiddenFieldCount} 项仅主持/角色私密字段", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun TheaterActorsInspectorTab(
    room: DesktopTheaterRoomDetail,
    onPickPortrait: (String, String) -> Unit,
    onClearPortrait: (String, String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val actors = remember(room.participants) { room.participants.filter { it.kind == "CHARACTER" } }
    var selectedActorId by remember(room.id, actors) { mutableStateOf(actors.firstOrNull()?.id) }
    val selectedActor = actors.firstOrNull { it.id == selectedActorId } ?: actors.firstOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("房间演员表", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (actors.isEmpty()) {
                DesktopOneLine("当前房间暂无 NPC 角色", color = scheme.onSurfaceVariant)
            } else {
                actors.forEachIndexed { idx, actor ->
                    val active = actor.id == selectedActor?.id
                    val accent = InfinityPresetColors[(idx + 3) % InfinityPresetColors.size]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { selectedActorId = actor.id }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DesktopAvatarMonogram(actor.name, accent = accent, size = 28.dp)
                        DesktopOneLine(actor.name, Modifier.weight(1f), fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
                        DesktopBadge(if (actor.present) "在场" else "离场", tone = if (actor.present) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.NEUTRAL)
                    }
                }
            }
        }

        if (selectedActor != null) {
            DesktopCard(Modifier.fillMaxWidth()) {
                DesktopOneLine("房间专属换装（4×2 表情槽位）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                DesktopOneLine(
                    "为「${selectedActor.name}」配置本房间独立立绘，不影响角色库原图。",
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    portraitEmotionSlots.chunked(4).forEach { rowSlots ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowSlots.forEach { (moodKey, moodLabel) ->
                                val overridePath = selectedActor.portraitOverrides[moodKey]
                                val hasOverride = !overridePath.isNullOrBlank()
                                val slotShape = RoundedCornerShape(10.dp)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(slotShape)
                                        .background(if (hasOverride) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh)
                                        .border(1.dp, if (hasOverride) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.72f), slotShape)
                                        .clickable {
                                            if (hasOverride) onClearPortrait(selectedActor.id, moodKey)
                                            else onPickPortrait(selectedActor.id, moodKey)
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.Image, null, Modifier.size(16.dp), tint = if (hasOverride) scheme.primary else scheme.onSurfaceVariant)
                                    DesktopOneLine(moodLabel, style = MaterialTheme.typography.labelSmall, color = if (hasOverride) scheme.primary else scheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TheaterGraphInspectorTab(
    room: DesktopTheaterRoomDetail,
    onEditRelation: (String, String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val entities = remember(room.participants) {
        listOf("PLAYER" to "主角") + room.participants.filter { it.kind == "CHARACTER" }.map { it.id to it.name }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 上半区：双向态度矩阵（N×N）
        DesktopCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                DesktopOneLine("双向态度矩阵", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                DesktopBadge("${room.relations.size} 条关系", tone = DesktopBadgeTone.ACCENT)
            }
            if (entities.size <= 1) {
                DesktopOneLine("添加角色入场后即可展示双向态度矩阵", color = scheme.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.width(52.dp))
                        entities.forEach { (_, name) ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                DesktopOneLine(name.take(3), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                    entities.forEach { (fromId, fromName) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            DesktopOneLine(fromName.take(3), Modifier.width(52.dp), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            entities.forEach { (toId, _) ->
                                if (fromId == toId) {
                                    Box(
                                        Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp)).background(scheme.surfaceContainerHigh.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DesktopMono("—", color = scheme.onSurfaceVariant)
                                    }
                                } else {
                                    val edge = room.relations.firstOrNull { it.fromId == fromId && it.toId == toId }
                                    val score = edge?.attitude
                                    val cellColor = when {
                                        score == null -> scheme.surfaceContainerHigh
                                        score >= 25 -> domain.success.copy(alpha = 0.18f)
                                        score <= -25 -> scheme.error.copy(alpha = 0.18f)
                                        else -> scheme.primary.copy(alpha = 0.14f)
                                    }
                                    val textColor = when {
                                        score == null -> scheme.onSurfaceVariant
                                        score >= 25 -> domain.success
                                        score <= -25 -> scheme.error
                                        else -> scheme.primary
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(cellColor)
                                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.60f), RoundedCornerShape(8.dp))
                                            .clickable { onEditRelation(fromId, toId) },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        DesktopMono(score?.let { if (it > 0) "+$it" else "$it" } ?: "0", color = textColor, style = MaterialTheme.typography.labelSmall)
                                        if (edge != null) {
                                            DesktopOneLine(edge.label.take(3), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = textColor)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 下半区：实体知识图谱摘要
        DesktopCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Hub, null, Modifier.size(16.dp), tint = scheme.primary)
                DesktopOneLine("实体知识图谱", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            DesktopOneLine(room.graphSummary, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            if (room.graphNodes.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    room.graphNodes.take(12).forEach { node -> DesktopBadge(node) }
                }
            }
            room.graphEdges.take(8).forEach { edge ->
                DesktopOneLine(edge, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
            }
        }
    }
}

@Composable
private fun TheaterRoomSettingsInspectorTab(
    room: DesktopTheaterRoomDetail,
    availableModels: List<Pair<String, String>>,
    onSaveConfig: (String?, String?, String, Int) -> Unit,
    onCloneDraft: () -> Unit,
    onResetDraft: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var hostModelId by remember(room.id, room.hostModelId) { mutableStateOf(room.hostModelId) }
    var chatModelId by remember(room.id, room.chatModelId) { mutableStateOf(room.chatModelId) }
    var pov by remember(room.id, room.expandPerspective) { mutableStateOf(room.expandPerspective) }
    var targetChars by remember(room.id, room.expandTargetChars) { mutableStateOf(room.expandTargetChars.toFloat()) }
    var showPovMenu by remember { mutableStateOf(false) }

    val povOptions = listOf(
        "AUTO" to "自动跟随",
        "FIRST_PERSON" to "第一人称",
        "SECOND_PERSON" to "第二人称",
        "THIRD_PERSON" to "第三人称",
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("主角指令扩写与篇幅引导", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                DesktopOneLine("主角扩写人称", style = MaterialTheme.typography.bodySmall)
                Box {
                    DesktopButton(
                        label = povOptions.firstOrNull { it.first == pov }?.second ?: "第三人称",
                        icon = Icons.Rounded.KeyboardArrowDown,
                        compact = true,
                        onClick = { showPovMenu = true },
                    )
                    DropdownMenu(expanded = showPovMenu, onDismissRequest = { showPovMenu = false }) {
                        povOptions.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = { DesktopOneLine(label) },
                                onClick = { pov = key; showPovMenu = false },
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DesktopOneLine("主角扩写期望字数", style = MaterialTheme.typography.bodySmall)
                DesktopMono("约 ${targetChars.roundToInt()} 字", color = scheme.primary)
            }
            DesktopSlider(targetChars, { targetChars = it }, 60f..300f)
            DesktopButton(
                label = "保存房间配置",
                tone = DesktopButtonTone.PRIMARY,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSaveConfig(hostModelId, chatModelId, pov, targetChars.roundToInt()) },
            )
        }

        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("试演与草稿管理", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            DesktopOneLine("克隆当前设定为新草稿，或清空回合恢复至开场状态。", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DesktopButton("克隆草稿", compact = true, onClick = onCloneDraft)
                DesktopButton("重置开场", tone = DesktopButtonTone.DANGER, compact = true, onClick = onResetDraft)
            }
        }
    }
}

private fun participantName(room: DesktopTheaterRoomDetail, id: String): String =
    if (id == "PLAYER") "主角" else room.participants.firstOrNull { it.id == id }?.name ?: id

private fun loadLocalImageBitmap(path: String?): ImageBitmap? {
    if (path.isNullOrBlank()) return null
    val file = File(path)
    if (!file.isFile) return null
    return runCatching { SkiaImage.makeFromEncoded(file.readBytes()).toComposeImageBitmap() }.getOrNull()
}
