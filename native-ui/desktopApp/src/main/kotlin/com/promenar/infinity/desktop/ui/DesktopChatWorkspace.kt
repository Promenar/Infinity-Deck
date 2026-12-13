package com.promenar.infinity.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Web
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.service.DesktopChatGenerationState
import com.promenar.infinity.desktop.service.DesktopChatMessageItem
import com.promenar.infinity.desktop.service.DesktopChatSessionSummary
import com.promenar.infinity.desktop.service.DesktopPendingApproval
import com.promenar.infinity.desktop.service.DesktopWorkspaceEntry
import com.promenar.infinity.desktop.service.MacSeatbeltTier
import com.promenar.infinity.desktop.terminal.DesktopTerminalBuffer
import com.promenar.infinity.desktop.terminal.DesktopTerminalCanvas
import com.promenar.infinity.desktop.terminal.DesktopTerminalController
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPresetColors
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

internal data class DesktopChatVerificationOverlay(
    val generation: DesktopChatGenerationState? = null,
    val pendingApproval: DesktopPendingApproval? = null,
    val terminalLines: List<String>? = null,
)

@Composable
internal fun DesktopChatWorkspace(
    graph: DesktopAppGraph,
    inspectorVisible: Boolean,
    onToggleInspector: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onShowNotice: (String) -> Unit,
    terminal: DesktopTerminalController?,
    terminalError: String?,
    onStartOrRestartTerminal: (MacSeatbeltTier) -> Unit,
    interactiveTerminal: Boolean,
    fixedTime: Float? = null,
    verificationOverlay: DesktopChatVerificationOverlay? = null,
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val reduce = LocalDesktopReduceMotion.current

    val sessions by graph.chatService.sessions.collectAsState()
    val activeSessionId by graph.chatService.activeSessionId.collectAsState()
    val settings by graph.settingsStore.state.collectAsState()
    val providers by graph.providerStore.state.collectAsState()
    val liveGeneration by graph.chatService.generationState.collectAsState()
    val liveApproval by graph.chatService.pendingApproval.collectAsState()

    val effectiveGeneration = verificationOverlay?.generation ?: liveGeneration
    val effectiveApproval = verificationOverlay?.pendingApproval ?: liveApproval

    val activeSession = remember(sessions, activeSessionId) {
        sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()
    }
    LaunchedEffect(activeSession?.id, activeSessionId) {
        if (activeSessionId == null && activeSession != null) {
            graph.chatService.selectSession(activeSession.id)
        }
    }

    val messagesFlow = remember(activeSession?.id) {
        activeSession?.id?.let(graph.chatService::observeMessages) ?: flowOf(emptyList())
    }
    val messages by messagesFlow.collectAsState(emptyList())

    var sidebarVisible by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var draftText by remember { mutableStateOf("") }
    var selectedTier by remember(settings.defaultSeatbeltTier) { mutableStateOf(settings.defaultSeatbeltTier) }
    var inspectorTab by remember { mutableIntStateOf(0) }
    var showNewSessionDialog by remember { mutableStateOf(false) }
    var showTierMenu by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showSessionMenu by remember { mutableStateOf(false) }

    val availableModels = remember(providers) {
        providers.providers.filter { it.enabled }.flatMap { p ->
            p.models.filter { it.enabled }.map { m -> Triple(m.id, m.displayName, p.name) }
        }
    }
    val activeModelLabel = remember(activeSession?.modelId, providers.defaultModelId, availableModels) {
        val id = activeSession?.modelId ?: providers.defaultModelId
        availableModels.firstOrNull { it.first == id }?.second ?: id ?: "未配置模型"
    }

    val filteredSessions = remember(sessions, searchQuery) {
        if (searchQuery.isBlank()) sessions
        else sessions.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.agentName.contains(searchQuery, ignoreCase = true) ||
                it.workspacePath.orEmpty().contains(searchQuery, ignoreCase = true)
        }
    }
    val pinnedSessions = remember(filteredSessions) { filteredSessions.filter { it.pinned } }
    val recentSessions = remember(filteredSessions) { filteredSessions.filterNot { it.pinned } }

    fun sendDraft() {
        val session = activeSession ?: return
        val content = draftText.trim()
        if (content.isEmpty()) return
        draftText = ""
        scope.launch {
            runCatching {
                graph.chatService.sendMessage(session.id, content, selectedTier)
            }.onFailure { err ->
                onShowNotice(err.message ?: "发送消息失败，请先在设置中配置模型与密钥")
            }
        }
    }

    Row(Modifier.fillMaxSize()) {
        // 左侧会话列表栏（272dp 可折叠）
        AnimatedVisibility(
            visible = sidebarVisible,
            enter = if (reduce) EnterTransition.None else expandHorizontally(tween(180)) + fadeIn(tween(150)),
            exit = if (reduce) ExitTransition.None else shrinkHorizontally(tween(160)) + fadeOut(tween(120)),
        ) {
            Row(Modifier.width(272.dp).fillMaxHeight()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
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
                        DesktopOneLine("对话", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        DesktopButton(
                            label = "新对话",
                            icon = Icons.Rounded.Add,
                            tone = DesktopButtonTone.PRIMARY,
                            compact = true,
                            onClick = { showNewSessionDialog = true },
                        )
                    }

                    DesktopTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "搜索会话、文件与知识库",
                        leadingIcon = Icons.Rounded.Search,
                    )

                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (pinnedSessions.isNotEmpty()) {
                            DesktopSectionHeader("置顶", "${pinnedSessions.size}")
                            DesktopListGroup {
                                pinnedSessions.forEachIndexed { idx, item ->
                                    ChatSessionRow(
                                        session = item,
                                        selected = item.id == activeSession?.id,
                                        accentIndex = idx,
                                        onClick = { graph.chatService.selectSession(item.id) },
                                    )
                                    if (idx < pinnedSessions.lastIndex) DesktopHairline()
                                }
                            }
                        }

                        DesktopSectionHeader("最近", "${recentSessions.size}")
                        if (recentSessions.isEmpty() && pinnedSessions.isEmpty()) {
                            DesktopCard {
                                DesktopOneLine("暂无会话", fontWeight = FontWeight.Medium)
                                DesktopOneLine(
                                    "点击右上角「新对话」创建本地工作区会话。",
                                    color = scheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        } else if (recentSessions.isNotEmpty()) {
                            DesktopListGroup {
                                recentSessions.forEachIndexed { idx, item ->
                                    ChatSessionRow(
                                        session = item,
                                        selected = item.id == activeSession?.id,
                                        accentIndex = idx + pinnedSessions.size + 2,
                                        onClick = { graph.chatService.selectSession(item.id) },
                                    )
                                    if (idx < recentSessions.lastIndex) DesktopHairline()
                                }
                            }
                        }
                    }
                }
                DesktopVerticalDivider()
            }
        }

        // 中栏阅读舞台与浮岛输入栏
        Column(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
            // 顶部会话栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DesktopIconButton(
                    icon = Icons.AutoMirrored.Rounded.ViewSidebar,
                    contentDescription = if (sidebarVisible) "收起会话列表" else "展开会话列表",
                    active = sidebarVisible,
                    onClick = { sidebarVisible = !sidebarVisible },
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DesktopOneLine(
                        text = activeSession?.title ?: "未选择会话",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DesktopBadge(
                            text = seatbeltTierLabel(selectedTier),
                            tone = if (selectedTier == MacSeatbeltTier.UNRESTRICTED_HOST) DesktopBadgeTone.WARNING else DesktopBadgeTone.ACCENT,
                        )
                        DesktopMono(
                            text = abbreviateHomePath(activeSession?.workspacePath ?: settings.workspaceRootPath),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                if (activeSession != null) {
                    DesktopIconButton(
                        icon = Icons.Rounded.PushPin,
                        contentDescription = if (activeSession.pinned) "取消置顶" else "置顶会话",
                        active = activeSession.pinned,
                        onClick = {
                            scope.launch { graph.chatService.togglePin(activeSession.id) }
                        },
                    )
                    Box {
                        DesktopIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "管理当前会话",
                            tone = DesktopButtonTone.SECONDARY,
                            onClick = { showSessionMenu = true },
                        )
                        DropdownMenu(expanded = showSessionMenu, onDismissRequest = { showSessionMenu = false }) {
                            DropdownMenuItem(
                                text = { DesktopOneLine("重新生成上一条回复") },
                                onClick = {
                                    showSessionMenu = false
                                    scope.launch {
                                        runCatching { graph.chatService.regenerateLast(activeSession.id) }
                                            .onFailure { onShowNotice(it.message ?: "无法重新生成") }
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { DesktopOneLine("删除当前会话", color = scheme.error) },
                                onClick = {
                                    showSessionMenu = false
                                    scope.launch {
                                        graph.chatService.deleteSession(activeSession.id)
                                        onShowNotice("已删除会话「${activeSession.title}」")
                                    }
                                },
                            )
                        }
                    }
                }
                DesktopButton(
                    label = if (inspectorVisible) "收起检视器" else "展开检视器",
                    compact = true,
                    onClick = onToggleInspector,
                )
            }
            DesktopHairline()

            // 消息流区域
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 780.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (activeSession == null) {
                        DesktopCard {
                            DesktopOneLine("准备开始桌面端工作", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            DesktopReading("新建会话后即可绑定本机工作区目录、调用 Seatbelt 沙箱终端并在右侧检视器中实时预览文件与 PTY 输出。")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DesktopButton("新建会话", icon = Icons.Rounded.Add, tone = DesktopButtonTone.PRIMARY, onClick = { showNewSessionDialog = true })
                                DesktopButton("命令面板 ⌘K", onClick = onOpenCommandPalette)
                            }
                        }
                    } else if (messages.isEmpty()) {
                        DesktopCard {
                            DesktopOneLine("工作区已就绪", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            DesktopReading("当前工作区：${abbreviateHomePath(activeSession.workspacePath ?: settings.workspaceRootPath)}。所有写入与宿主命令执行均需经由下方审批卡确认。")
                        }
                    } else {
                        val toolOutputs = remember(messages) {
                            messages.filter { it.role == "tool" }.associateBy { it.toolCalls.firstOrNull()?.id ?: it.id }
                        }
                        val visibleMessages = remember(messages) { messages.filter { it.role != "tool" } }
                        visibleMessages.forEach { msg ->
                            ChatMessageBlock(
                                message = msg,
                                allMessages = messages,
                                selectedTier = selectedTier,
                                domain = domain,
                            )
                        }
                    }

                    // 流式生成中的思考、工具卡与正文
                    val isThisSessionGenerating = effectiveGeneration.sessionId != null &&
                        (effectiveGeneration.sessionId == activeSession?.id || verificationOverlay?.generation != null) &&
                        effectiveGeneration.stage in setOf("GENERATING", "TOOL")
                    if (isThisSessionGenerating && (effectiveGeneration.text.isNotBlank() || effectiveGeneration.thinking.isNotBlank() || effectiveGeneration.toolCalls.isNotEmpty())) {
                        if (effectiveGeneration.thinking.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = scheme.primary)
                                DesktopOneLine(
                                    effectiveGeneration.thinking,
                                    color = scheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        effectiveGeneration.toolCalls.forEach { card ->
                            ChatToolExecutionCard(
                                title = "宿主终端执行 · ${seatbeltTierLabel(selectedTier)}",
                                statusBadge = if (card.status == "COMPLETED") "完成 · ${card.elapsedMs}ms" else "执行中",
                                badgeTone = if (card.status == "COMPLETED") DesktopBadgeTone.SUCCESS else DesktopBadgeTone.ACCENT,
                                body = card.output ?: card.arguments,
                            )
                        }
                        if (effectiveGeneration.text.isNotBlank()) {
                            DesktopMarkdownContent(effectiveGeneration.text)
                        }
                    }

                    // 交互式 Seatbelt 审批卡
                    val approval = effectiveApproval?.takeIf {
                        activeSession == null || it.sessionId == activeSession.id || verificationOverlay?.pendingApproval != null
                    }
                    if (approval != null) {
                        SeatbeltApprovalCard(
                            approval = approval,
                            onDeny = { graph.chatService.deny(approval.id) },
                            onAllowTenMin = { graph.chatService.approveForTenMinutes(approval.id) },
                            onApproveOnce = { graph.chatService.approveOnce(approval.id) },
                        )
                    }
                }
            }

            // 底部熏黑流光环浮岛输入栏（与 Android 共享同一份 AGSL/SkSL 源码）
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val isGenerating = activeSession?.isGenerating == true ||
                    (effectiveGeneration.stage in setOf("GENERATING", "TOOL"))
                DesktopComposerHalo(
                    modifier = Modifier.widthIn(max = 796.dp).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
                    generating = isGenerating,
                    error = effectiveGeneration.stage == "ERROR",
                    fixedTime = fixedTime,
                ) {
                    val islandShape = RoundedCornerShape(22.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(islandShape)
                            .background(scheme.surfaceContainerLow.copy(alpha = if (domain.isDark) 0.94f else 0.97f))
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.85f), islandShape)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isGenerating) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(scheme.primary))
                                    val stepText = if (effectiveGeneration.step > 0) {
                                        "步骤 ${effectiveGeneration.step} · ${if (effectiveGeneration.stage == "TOOL") "执行沙箱工具" else "生成回复"}"
                                    } else {
                                        "生成中"
                                    }
                                    DesktopOneLine(stepText, color = scheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                                    val elapsed = formatDurationClock(effectiveGeneration.elapsedMs)
                                    val tps = if (effectiveGeneration.tokensPerSecond > 0.1) " · ${effectiveGeneration.tokensPerSecond.toInt()} tok/s" else ""
                                    DesktopMono("$elapsed$tps", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                }
                                DesktopLedMatrixScope(active = true, fixedTime = fixedTime)
                            }
                        }

                        Box(Modifier.fillMaxWidth().heightIn(min = 38.dp, max = 120.dp)) {
                            if (draftText.isEmpty()) {
                                Text(
                                    text = "输入消息、/ 调用技能，或 ⌘V 粘贴截图与代码...",
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.bodyMedium.forInput(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = draftText,
                                onValueChange = { draftText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown && event.key == Key.Enter && !event.isShiftPressed) {
                                            sendDraft()
                                            true
                                        } else false
                                    },
                                textStyle = MaterialTheme.typography.bodyMedium.forInput().copy(color = scheme.onSurface),
                                cursorBrush = SolidColor(scheme.primary),
                                maxLines = 5,
                            )
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DesktopButton(
                                label = "附件",
                                icon = Icons.Rounded.AttachFile,
                                compact = true,
                                onClick = {
                                    val file = DesktopHostDialogs.chooseOpenFile("选择工作区参考文件")
                                    if (file != null) {
                                        draftText = if (draftText.isBlank()) "请阅读文件：${file.name}" else "$draftText\n[附件: ${file.name}]"
                                    }
                                },
                            )
                            Box {
                                DesktopButton(
                                    label = seatbeltTierShort(selectedTier),
                                    icon = Icons.Rounded.Security,
                                    tone = DesktopButtonTone.TONAL,
                                    compact = true,
                                    onClick = { showTierMenu = true },
                                )
                                DropdownMenu(expanded = showTierMenu, onDismissRequest = { showTierMenu = false }) {
                                    MacSeatbeltTier.entries.forEach { tier ->
                                        DropdownMenuItem(
                                            text = { DesktopOneLine(seatbeltTierLabel(tier)) },
                                            onClick = {
                                                selectedTier = tier
                                                showTierMenu = false
                                                scope.launch { graph.settingsStore.setDefaultSeatbeltTier(tier) }
                                            },
                                        )
                                    }
                                }
                            }
                            Box {
                                DesktopButton(
                                    label = activeModelLabel,
                                    icon = Icons.Rounded.AutoAwesome,
                                    compact = true,
                                    onClick = { showModelMenu = true },
                                )
                                DropdownMenu(expanded = showModelMenu, onDismissRequest = { showModelMenu = false }) {
                                    if (availableModels.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { DesktopOneLine("请先在「设置 → 提供商」添加模型") },
                                            onClick = { showModelMenu = false },
                                        )
                                    } else {
                                        availableModels.forEach { (id, name, providerName) ->
                                            DropdownMenuItem(
                                                text = { DesktopOneLine("$name · $providerName") },
                                                onClick = {
                                                    showModelMenu = false
                                                    activeSession?.let { s ->
                                                        scope.launch {
                                                            runCatching { graph.chatService.updateSessionModel(s.id, id) }
                                                                .onFailure { onShowNotice(it.message ?: "切换模型失败") }
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (activeSession?.isGenerating == true) {
                                DesktopIconButton(
                                    icon = Icons.Rounded.Stop,
                                    contentDescription = "停止生成",
                                    tone = DesktopButtonTone.DANGER,
                                    circular = true,
                                    size = 34.dp,
                                    onClick = {
                                        scope.launch { graph.chatService.stopGeneration(activeSession.id) }
                                    },
                                )
                            } else {
                                DesktopIconButton(
                                    icon = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "发送消息",
                                    tone = DesktopButtonTone.PRIMARY,
                                    circular = true,
                                    size = 34.dp,
                                    enabled = activeSession != null,
                                    onClick = ::sendDraft,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 右栏可折叠检视器（360dp：终端 / 预览 / 文件 / 任务）
        AnimatedVisibility(
            visible = inspectorVisible,
            enter = if (reduce) EnterTransition.None else expandHorizontally(tween(180)) + fadeIn(tween(150)),
            exit = if (reduce) ExitTransition.None else shrinkHorizontally(tween(160)) + fadeOut(tween(120)),
        ) {
            Row(Modifier.width(364.dp).fillMaxHeight()) {
                DesktopVerticalDivider()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(scheme.surfaceContainerLowest)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DesktopSegmented(
                        options = listOf("终端", "预览", "文件", "任务"),
                        selectedIndex = inspectorTab,
                        onSelect = { inspectorTab = it },
                    )

                    when (inspectorTab) {
                        0 -> ChatTerminalInspectorPane(
                            tier = selectedTier,
                            terminal = terminal,
                            terminalError = terminalError,
                            interactive = interactiveTerminal,
                            previewLines = verificationOverlay?.terminalLines,
                            onStartOrRestart = { onStartOrRestartTerminal(selectedTier) },
                        )
                        1 -> ChatPreviewInspectorPane(
                            workspacePath = activeSession?.workspacePath ?: settings.workspaceRootPath,
                            graph = graph,
                        )
                        2 -> ChatFilesInspectorPane(
                            workspacePath = activeSession?.workspacePath ?: settings.workspaceRootPath,
                            graph = graph,
                            onShowNotice = onShowNotice,
                        )
                        else -> ChatTasksInspectorPane(
                            session = activeSession,
                            generation = effectiveGeneration,
                            messagesCount = messages.size,
                        )
                    }
                }
            }
        }
    }

    if (showNewSessionDialog) {
        var titleInput by remember { mutableStateOf("") }
        var agentInput by remember { mutableStateOf("架构师助手") }
        var workspaceInput by remember { mutableStateOf(settings.workspaceRootPath) }
        DesktopModalDialog(
            title = "新建本地工作区会话",
            subtitle = "绑定本机目录后将在所选 Seatbelt 隔离档位下执行命令与文件读写",
            onDismiss = { showNewSessionDialog = false },
            footer = {
                DesktopButton("取消", onClick = { showNewSessionDialog = false })
                DesktopButton(
                    label = "创建会话",
                    tone = DesktopButtonTone.PRIMARY,
                    onClick = {
                        scope.launch {
                            val workspaceDir = workspaceInput.trim().takeIf { it.isNotBlank() && File(it).isDirectory }
                            runCatching {
                                graph.chatService.createSession(
                                    title = titleInput.ifBlank { "新对话" },
                                    agentName = agentInput.ifBlank { "助手" },
                                    workspacePath = workspaceDir,
                                )
                            }.onSuccess {
                                showNewSessionDialog = false
                                onShowNotice("已创建新会话")
                            }.onFailure { err ->
                                onShowNotice(err.message ?: "创建会话失败")
                            }
                        }
                    },
                )
            },
        ) {
            DesktopOneLine("会话标题", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            DesktopTextField(titleInput, { titleInput = it }, "例如：macOS 架构与着色器移植")
            DesktopOneLine("智能体名称", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            DesktopTextField(agentInput, { agentInput = it }, "助手")
            DesktopOneLine("工作区目录（留空则自动创建独立工作区）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            DesktopTextField(workspaceInput, { workspaceInput = it }, settings.workspaceRootPath)
        }
    }
}

@Composable
private fun ChatSessionRow(
    session: DesktopChatSessionSummary,
    selected: Boolean,
    accentIndex: Int,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = InfinityPresetColors[accentIndex % InfinityPresetColors.size]
    val bg = if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DesktopAvatarMonogram(
            name = session.agentName.ifBlank { session.title },
            accent = accent,
            size = 34.dp,
            cornerRadius = 10.dp,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DesktopOneLine(
                    text = session.title,
                    modifier = Modifier.weight(1f),
                    color = if (selected) scheme.primary else scheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
                if (session.isGenerating) {
                    DesktopBadge("生成中", tone = DesktopBadgeTone.ACCENT)
                } else {
                    DesktopMono(
                        formatShortTime(session.updatedAt),
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            val wsPath = session.workspacePath
            val sub = buildString {
                if (session.agentName.isNotBlank()) append(session.agentName)
                if (!wsPath.isNullOrBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(abbreviateHomePath(wsPath))
                } else {
                    if (isNotEmpty()) append(" · ")
                    append("${session.messageCount} 条消息")
                }
            }
            DesktopOneLine(
                text = sub,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun ChatMessageBlock(
    message: DesktopChatMessageItem,
    allMessages: List<DesktopChatMessageItem>,
    selectedTier: MacSeatbeltTier,
    domain: com.promenar.infinity.ui.theme.InfinityDomainColors,
) {
    val scheme = MaterialTheme.colorScheme
    if (message.role == "user") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            val shape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .clip(shape)
                    .background(scheme.primaryContainer.copy(alpha = if (domain.isDark) 0.72f else 0.90f))
                    .border(1.dp, scheme.primary.copy(alpha = 0.28f), shape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                DesktopReading(message.content, color = scheme.onPrimaryContainer)
            }
        }
        return
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val reasoningText = message.reasoning
        if (!reasoningText.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = scheme.primary)
                DesktopOneLine(
                    text = reasoningText,
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        message.toolCalls.forEach { call ->
            val toolMsg = allMessages.firstOrNull { it.role == "tool" && it.content.isNotBlank() }
            ChatToolExecutionCard(
                title = "宿主终端执行 · ${seatbeltTierLabel(selectedTier)}",
                statusBadge = "退出码 0",
                badgeTone = DesktopBadgeTone.SUCCESS,
                body = toolMsg?.content ?: call.arguments,
            )
        }
        if (message.content.isNotBlank()) {
            DesktopMarkdownContent(message.content)
        }
        val errText = message.errorMessage
        if (!errText.isNullOrBlank()) {
            DesktopBadge(errText, tone = DesktopBadgeTone.DANGER)
        }
    }
}

@Composable
private fun ChatToolExecutionCard(
    title: String,
    statusBadge: String,
    badgeTone: DesktopBadgeTone,
    body: String,
) {
    val scheme = MaterialTheme.colorScheme
    DesktopCard(
        modifier = Modifier.fillMaxWidth(),
        tint = scheme.surfaceContainerLow,
        cornerRadius = 14.dp,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Terminal, null, Modifier.size(15.dp), tint = scheme.primary)
                DesktopOneLine(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            }
            DesktopBadge(statusBadge, tone = badgeTone, mono = true)
        }
        val codeShape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(codeShape)
                .background(scheme.surfaceContainerLowest)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.65f), codeShape)
                .padding(12.dp),
        ) {
            Text(
                text = body.trim(),
                color = scheme.onSurface.copy(alpha = 0.90f),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = InfinityMonospace,
                    lineHeight = 19.sp,
                ),
            )
        }
    }
}

@Composable
private fun SeatbeltApprovalCard(
    approval: DesktopPendingApproval,
    onDeny: () -> Unit,
    onAllowTenMin: () -> Unit,
    onApproveOnce: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    DesktopCard(
        modifier = Modifier.fillMaxWidth(),
        tint = domain.warning.copy(alpha = 0.06f),
        borderColor = domain.warning.copy(alpha = 0.48f),
        cornerRadius = 16.dp,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Security, null, Modifier.size(16.dp), tint = domain.warning)
                DesktopOneLine(
                    "需要审批 · 宿主命令执行",
                    color = domain.warning,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            DesktopBadge(seatbeltTierShort(approval.tier), tone = DesktopBadgeTone.WARNING)
        }
        val cmdShape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cmdShape)
                .background(scheme.surfaceContainerLowest)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.68f), cmdShape)
                .padding(12.dp),
        ) {
            Text(
                text = approval.arguments,
                color = scheme.onSurface,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace, lineHeight = 19.sp),
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DesktopButton("拒绝", tone = DesktopButtonTone.DANGER, compact = true, onClick = onDeny)
            DesktopButton("允许同类 10 分钟", tone = DesktopButtonTone.SECONDARY, compact = true, onClick = onAllowTenMin)
            DesktopButton("批准执行", tone = DesktopButtonTone.PRIMARY, compact = true, onClick = onApproveOnce)
        }
    }
}

@Composable
private fun DesktopMarkdownContent(markdown: String) {
    val scheme = MaterialTheme.colorScheme
    Markdown(
        content = markdown,
        modifier = Modifier.fillMaxWidth(),
        colors = markdownColor(
            text = scheme.onSurface,
            codeBackground = scheme.surfaceContainerHigh,
            inlineCodeBackground = scheme.surfaceContainerHigh,
            dividerColor = scheme.outlineVariant,
        ),
        typography = markdownTypography(
            text = MaterialTheme.typography.bodyMedium.forReading(),
            code = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
            inlineCode = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
        ),
    )
}

@Composable
private fun ChatTerminalInspectorPane(
    tier: MacSeatbeltTier,
    terminal: DesktopTerminalController?,
    terminalError: String?,
    interactive: Boolean,
    previewLines: List<String>?,
    onStartOrRestart: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isAlive = terminal?.isAlive?.collectAsState()?.value == true
    val previewBuffer = remember(previewLines) {
        DesktopTerminalBuffer(columns = 40, rows = 14).apply {
            val lines = previewLines ?: listOf(
                "\u001B[38;5;214mpromenar@mac ~/Codex/Nexara (main)\u001B[0m",
                "\$ ls -lh build/macosNative/",
                "libmacchrome.dylib   64K  arm64",
                "libwkbridge.dylib    78K  arm64",
                "libmacpty.dylib      36K  arm64",
                "\$ cat ~/.ssh/id_ed25519",
                "\u001B[38;5;203m~/.ssh/id_ed25519: EPERM (Seatbelt)\u001B[0m",
                "promenar@mac ~/Codex/Nexara \$ ",
            )
            feed(lines.joinToString("\r\n"))
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DesktopCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DesktopMono("zsh · ${seatbeltTierLabel(tier)}", color = scheme.onSurfaceVariant)
                DesktopBadge(
                    text = when {
                        isAlive -> "PTY 存活"
                        previewLines != null -> "PTY 存活"
                        terminalError != null -> "启动异常"
                        else -> "待启动"
                    },
                    tone = if (isAlive || previewLines != null) DesktopBadgeTone.SUCCESS else DesktopBadgeTone.NEUTRAL,
                )
            }
            if (terminalError != null) {
                DesktopOneLine(terminalError, color = scheme.error, style = MaterialTheme.typography.labelSmall)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainerLowest)
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(6.dp),
            ) {
                if (terminal != null) {
                    DesktopTerminalCanvas(
                        controller = terminal,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val snapshot = remember(previewBuffer) { previewBuffer.snapshot() }
                    DesktopTerminalCanvas(
                        snapshot = snapshot,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("Compose 自绘终端参数", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            DesktopReading("JetBrains Mono NL · 13sp · 5,000 行环形回滚 · ANSI 256 / TrueColor")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DesktopButton(
                    label = "发送 Ctrl+C",
                    compact = true,
                    enabled = isAlive,
                    onClick = { terminal?.sendInput(byteArrayOf(3)) },
                )
                DesktopButton(
                    label = "清屏",
                    compact = true,
                    enabled = isAlive,
                    onClick = { terminal?.sendText("\u000C") },
                )
                DesktopButton(
                    label = if (terminal == null) "启动终端" else "重启",
                    icon = Icons.Rounded.Refresh,
                    compact = true,
                    onClick = onStartOrRestart,
                )
            }
        }
    }
}

@Composable
private fun ChatPreviewInspectorPane(
    workspacePath: String,
    graph: DesktopAppGraph,
) {
    val scheme = MaterialTheme.colorScheme
    var selectedRelPath by remember(workspacePath) { mutableStateOf<String?>(null) }
    var htmlCandidates by remember(workspacePath) { mutableStateOf<List<DesktopWorkspaceEntry>>(emptyList()) }
    var filePreview by remember(workspacePath) { mutableStateOf("") }

    LaunchedEffect(workspacePath) {
        val entries = runCatching { graph.chatService.listWorkspaceDirectory(workspacePath) }.getOrDefault(emptyList())
        htmlCandidates = entries.filter { !it.isDirectory && (it.name.endsWith(".md") || it.name.endsWith(".html") || it.name.endsWith(".txt")) }
        val first = htmlCandidates.firstOrNull()
        selectedRelPath = first?.relativePath
        if (first != null) {
            filePreview = runCatching { graph.chatService.readWorkspaceFilePreview(workspacePath, first.relativePath, 16_384) }.getOrDefault("")
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DesktopCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Web, null, Modifier.size(16.dp), tint = scheme.primary)
                    DesktopOneLine("WKWebView 原生离屏与文档预览", fontWeight = FontWeight.SemiBold)
                }
                DesktopBadge("WkBridge arm64", tone = DesktopBadgeTone.SUCCESS)
            }
            DesktopOneLine(
                selectedRelPath ?: "工作区内未发现可预览文档，可在「文件」页签打开任意源码文件。",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            if (filePreview.isNotBlank()) {
                DesktopHairline()
                DesktopMarkdownContent(filePreview.take(4000))
            }
        }
    }
}

@Composable
private fun ChatFilesInspectorPane(
    workspacePath: String,
    graph: DesktopAppGraph,
    onShowNotice: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var currentRel by remember(workspacePath) { mutableStateOf("") }
    var entries by remember(workspacePath, currentRel) { mutableStateOf<List<DesktopWorkspaceEntry>>(emptyList()) }
    var previewName by remember(workspacePath) { mutableStateOf<String?>(null) }
    var previewContent by remember(workspacePath) { mutableStateOf("") }

    LaunchedEffect(workspacePath, currentRel) {
        entries = runCatching { graph.chatService.listWorkspaceDirectory(workspacePath, currentRel) }.getOrDefault(emptyList())
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (currentRel.isNotBlank()) {
                DesktopIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回上级目录",
                    size = 28.dp,
                    onClick = {
                        currentRel = currentRel.substringBeforeLast('/', "")
                    },
                )
            }
            DesktopMono(
                text = if (currentRel.isBlank()) abbreviateHomePath(workspacePath) else currentRel,
                modifier = Modifier.weight(1f),
                color = scheme.onSurfaceVariant,
            )
            DesktopIconButton(
                icon = Icons.Rounded.FolderOpen,
                contentDescription = "在 Finder 中打开工作区",
                size = 28.dp,
                onClick = {
                    if (!DesktopHostDialogs.openInFinder(File(workspacePath))) {
                        onShowNotice("当前环境不支持调用 Finder")
                    }
                },
            )
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (entries.isEmpty()) {
                DesktopCard {
                    DesktopOneLine("当前目录为空", color = scheme.onSurfaceVariant)
                }
            } else {
                DesktopListGroup {
                    entries.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (entry.isDirectory) {
                                        currentRel = entry.relativePath
                                    } else {
                                        previewName = entry.name
                                        scope.launch {
                                            previewContent = runCatching {
                                                graph.chatService.readWorkspaceFilePreview(workspacePath, entry.relativePath)
                                            }.getOrElse { it.message ?: "无法读取文件" }
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (entry.isDirectory) scheme.primary else scheme.onSurfaceVariant,
                            )
                            DesktopOneLine(entry.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            if (!entry.isDirectory) {
                                DesktopMono(formatBytesHuman(entry.sizeBytes), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (idx < entries.lastIndex) DesktopHairline()
                    }
                }
            }

            if (previewName != null) {
                DesktopCard(Modifier.fillMaxWidth()) {
                    DesktopOneLine("预览：$previewName", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = previewContent.take(2500),
                        color = scheme.onSurface.copy(alpha = 0.90f),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace, lineHeight = 17.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatTasksInspectorPane(
    session: DesktopChatSessionSummary?,
    generation: DesktopChatGenerationState,
    messagesCount: Int,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DesktopCard(Modifier.fillMaxWidth()) {
            DesktopOneLine("会话运行态", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            DesktopMono("阶段：${generation.stage}", color = scheme.primary)
            DesktopOneLine("消息数：$messagesCount · 智能体：${session?.agentName ?: "未选择"}", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        if (generation.toolCalls.isEmpty()) {
            DesktopCard(Modifier.fillMaxWidth()) {
                DesktopOneLine("暂无工具执行记录", color = scheme.onSurfaceVariant)
            }
        } else {
            generation.toolCalls.forEach { card ->
                DesktopCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        DesktopMono(card.name, color = scheme.primary)
                        DesktopBadge(card.status, tone = if (card.status == "COMPLETED") DesktopBadgeTone.SUCCESS else DesktopBadgeTone.ACCENT)
                    }
                    DesktopMono(card.arguments, color = scheme.onSurfaceVariant, maxLines = 2)
                }
            }
        }
    }
}

internal fun seatbeltTierLabel(tier: MacSeatbeltTier): String = when (tier) {
    MacSeatbeltTier.READ_ONLY -> "Seatbelt 只读沙盒"
    MacSeatbeltTier.WORKSPACE_WRITE -> "Seatbelt 工作区可写"
    MacSeatbeltTier.UNRESTRICTED_HOST -> "完全宿主访问"
}

internal fun seatbeltTierShort(tier: MacSeatbeltTier): String = when (tier) {
    MacSeatbeltTier.READ_ONLY -> "只读"
    MacSeatbeltTier.WORKSPACE_WRITE -> "工作区"
    MacSeatbeltTier.UNRESTRICTED_HOST -> "完全宿主"
}

internal fun abbreviateHomePath(path: String): String {
    val home = System.getProperty("user.home").orEmpty()
    return if (home.isNotBlank() && path.startsWith(home)) "~${path.removePrefix(home)}" else path
}
