@file:OptIn(ExperimentalLayoutApi::class)

package com.promenar.infinity.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.nativebridge.MacSeatbeltTier
import com.promenar.infinity.desktop.terminal.DesktopTerminalBuffer
import com.promenar.infinity.desktop.terminal.DesktopTerminalCanvas
import com.promenar.infinity.desktop.terminal.DesktopTerminalController
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.abs
import kotlin.math.sin

internal val chatSessions = listOf("设计桌面工作台", "会话备份校验", "剧场资料索引")
internal val theaterScenes = listOf("第一幕  ／  渡口来信", "第二幕  ／  灯塔停摆", "支线  ／  黑潮航道")

@Composable
internal fun ChatPrototype(state: DesktopPrototypeState, fixedTime: Float?) {
    val scheme = MaterialTheme.colorScheme
    val title = chatSessions[state.chatSession]
    val request = when (state.chatSession) {
        1 -> "把本地备份的目录和完整性检查结果整理成一份交付清单。"
        2 -> "梳理剧场的角色资料、世界书和状态板，标出需要确认的部分。"
        else -> "梳理桌面端的会话、文件与终端入口，整理一份可复查的工作区方案。"
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 29.dp, vertical = 23.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PanelHeading(title, "主会话 / 本地设计工作区", Modifier.weight(1f))
            StatusDot("本地环境就绪")
        }
        Hairline()
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 29.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Panel(Modifier.widthIn(max = 454.dp), tint = scheme.primary.copy(alpha = .10f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel("你", Modifier.weight(1f))
                        Mono("10:42")
                    }
                    Reading(request)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(36.dp).clip(InfinityShapeTokens.Chip).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp), tint = scheme.onPrimaryContainer)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    OneLine("Infinity", style = MaterialTheme.typography.titleSmall)
                    OneLine("工作区助手", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }

            Reading("我会从本地工作区建立索引，再把当前会话相关的文件、执行记录和下一步整理到同一视图。")
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.FolderOpen, null, Modifier.size(19.dp), tint = scheme.primary)
                    OneLine("扫描工作区", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    StatusDot("已完成")
                    Mono("320 ms", color = scheme.onSurfaceVariant)
                }
                Hairline()
                MetadataRow("范围", "workspace / design")
                MetadataRow("索引结果", "3 个目录，12 个文件")
            }
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                OneLine("整理结果", style = MaterialTheme.typography.titleMedium)
                Reading("设计稿和变更记录已经归入当前会话。右侧终端样例展示了目录检查输出，便于在同一窗口复核。")
                ArtifactRow("workspace-review.md", "文档", "2.4 KB")
                ArtifactRow("render-outline.json", "结构", "6.8 KB")
            }
        }
        ComposerGlow(Modifier.fillMaxWidth().padding(horizontal = 6.dp), fixedTime) {
            Column(
                Modifier.fillMaxWidth().clip(InfinityShapeTokens.XLarge)
                    .background(scheme.surfaceContainerLow)
                    .border(1.dp, scheme.outlineVariant.copy(alpha = .92f), InfinityShapeTokens.XLarge)
                    .padding(horizontal = 17.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OneLine("继续描述你想在工作区中完成的任务", color = scheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(Icons.Rounded.FolderOpen, null, Modifier.size(17.dp), tint = scheme.onSurfaceVariant)
                    OneLine("本地工作区", color = scheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    StatusDot("整理中", scheme.primary)
                }
            }
        }
    }
}

@Composable
internal fun TerminalInspector(
    state: DesktopPrototypeState,
    onStateChange: (DesktopPrototypeState) -> Unit,
    terminal: DesktopTerminalController?,
    error: String?,
    interactive: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalDesktopReduceMotion.current
    val promptTitle = terminal?.title?.collectAsState()?.value.orEmpty()
    val sample = remember {
        DesktopTerminalBuffer(39, 26).apply {
            feed(
                "\u001b]2;workspace\u0007" +
                    "\u001b[1;36m∞ workspace\u001b[0m\r\n" +
                    "\u001b[90mApple Silicon  /  zsh\u001b[0m\r\n\r\n" +
                    "\u001b[38;5;75m>\u001b[0m pwd\r\n~/Workspaces/design\r\n\r\n" +
                    "\u001b[38;5;75m>\u001b[0m ls -1\r\n" +
                    "\u001b[34mbriefs/\r\nprototypes/\r\nnotes/\u001b[0m\r\n\r\n" +
                    "\u001b[38;5;75m>\u001b[0m cat notes/status.txt\r\n" +
                    "\u001b[32m已完成目录检查\u001b[0m\r\n" +
                    "12 files indexed\r\n\r\n\u001b[38;5;75m>\u001b[0m ",
            )
        }.snapshot()
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Rounded.Terminal, null, Modifier.size(19.dp), tint = scheme.primary)
            val title = if (state.liveTerminal && promptTitle.isNotBlank()) promptTitle else "工作区终端"
            OneLine(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (!interactive) StatusDot("样例", scheme.primary)
        }
        if (interactive) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DesktopAction("终端样例", active = !state.liveTerminal) { onStateChange(state.copy(liveTerminal = false)) }
                DesktopAction("实时终端", active = state.liveTerminal) { onStateChange(state.copy(liveTerminal = true)) }
            }
        }
        AnimatedContent(
            targetState = state.liveTerminal && interactive,
            modifier = Modifier.weight(1f).fillMaxWidth().clip(InfinityShapeTokens.Medium)
                .border(1.dp, scheme.outlineVariant.copy(alpha = .72f), InfinityShapeTokens.Medium),
            transitionSpec = {
                if (reduce) EnterTransition.None togetherWith ExitTransition.None
                else fadeIn(tween(145)) togetherWith fadeOut(tween(105))
            },
            label = "终端标签",
        ) { live ->
            when {
                !live -> DesktopTerminalCanvas(sample, Modifier.fillMaxSize())
                terminal != null -> DesktopTerminalCanvas(terminal, Modifier.fillMaxSize())
                else -> Box(Modifier.fillMaxSize().background(scheme.surface).padding(16.dp)) {
                    if (error == null) SectionLabel("正在打开本地终端") else Reading(error)
                }
            }
        }

        if (state.liveTerminal && interactive) {
            val exit = terminal?.exitCode?.collectAsState()?.value
            val outputError = terminal?.failure?.collectAsState()?.value
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OneLine(
                    when {
                        exit != null -> "终端已退出"
                        error != null || outputError != null -> "终端连接中断"
                        terminal != null -> tierLabel(state.terminalTier)
                        else -> "本地 shell"
                    },
                    modifier = Modifier.weight(1f),
                    color = scheme.onSurfaceVariant,
                )
                if (exit != null) Mono("exit $exit")
                AnimatedVisibility(
                    visible = exit != null || error != null || outputError != null,
                    enter = if (reduce) EnterTransition.None else fadeIn(tween(145)),
                    exit = if (reduce) ExitTransition.None else fadeOut(tween(105)),
                ) {
                    DesktopAction("重新打开", Icons.Rounded.Refresh, iconOnly = true) {
                        onStateChange(state.copy(terminalGeneration = state.terminalGeneration + 1))
                    }
                }
            }
        } else {
            MetadataRow("会话", "zsh / 只读")
        }
    }
}

@Composable
internal fun TheaterStagePrototype(state: DesktopPrototypeState) {
    val scheme = MaterialTheme.colorScheme
    PageColumn {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PanelHeading("北境来信", "剧场 / 暮潮剧本", Modifier.weight(1f))
            StatusDot("导演模式", scheme.primary)
        }
        Box(
            Modifier.fillMaxWidth().height(208.dp).clip(InfinityShapeTokens.XLarge)
                .border(1.dp, scheme.outlineVariant, InfinityShapeTokens.XLarge),
        ) {
            StageBackdrop(Modifier.fillMaxSize())
            Column(
                Modifier.align(Alignment.BottomStart).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OneLine(theaterScenes[state.theaterScene], style = MaterialTheme.typography.headlineMedium)
                OneLine("潮汐码头 / 暴雨前夜", color = scheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Badge("岚", scheme.primaryContainer, scheme.onPrimaryContainer)
            Badge("叶", scheme.secondaryContainer, scheme.onSecondaryContainer)
            Badge("澄", scheme.tertiaryContainer, scheme.onTertiaryContainer)
            OneLine("3 位角色在场", Modifier.weight(1f), scheme.onSurfaceVariant)
            Mono("回合 08")
        }
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OneLine("主持人", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Mono("21:06")
            }
            Reading("最后一班渡轮已经靠岸。岚把带着盐渍的信递给叶，信封上的灯塔印章仍未干透。")
        }
        Panel(Modifier.fillMaxWidth(), tint = scheme.surfaceContainerLow) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OneLine("岚", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Mono("21:07")
            }
            Reading("有人动过封蜡。我先检查岸边的足迹，再决定要不要回灯塔。")
            Hairline()
            MetadataRow("观察检定", "d20 ≤ 12 / 掷出 08")
        }
    }
}

@Composable
private fun StageBackdrop(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surfaceContainerHigh, scheme.surface)))
        drawCircle(scheme.tertiary.copy(alpha = .44f), size.height * .10f, Offset(size.width * .75f, size.height * .27f))
        val shoreline = Path().apply {
            moveTo(0f, size.height * .58f)
            lineTo(size.width * .32f, size.height * .28f)
            lineTo(size.width * .53f, size.height * .63f)
            lineTo(size.width * .78f, size.height * .48f)
            lineTo(size.width, size.height * .68f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(shoreline, scheme.surface.copy(alpha = .85f))
        val towerX = size.width * .78f
        drawRect(scheme.surface, Offset(towerX, size.height * .26f), Size(10.dp.toPx(), size.height * .28f))
        drawRect(scheme.primary, Offset(towerX - 3.dp.toPx(), size.height * .26f), Size(16.dp.toPx(), 3.dp.toPx()))
        for (line in 0..5) {
            val y = size.height * (.55f + line * .055f)
            val x = size.width * (.45f + line * .035f)
            drawLine(scheme.primary.copy(alpha = .23f - line * .025f), Offset(x, y), Offset(size.width, y), 1.dp.toPx())
        }
        drawRect(Brush.verticalGradient(listOf(scheme.surface.copy(alpha = 0f), scheme.surface.copy(alpha = .82f)), size.height * .44f))
    }
}

@Composable
internal fun TheaterInspectorPrototype(state: DesktopPrototypeState, update: (DesktopPrototypeState) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OneLine("剧场检视器", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TheaterDetail.entries.forEach { detail ->
                DesktopAction(detail.label, active = detail == state.theaterDetail) { update(state.copy(theaterDetail = detail)) }
            }
        }
        Hairline()
        when (state.theaterDetail) {
            TheaterDetail.STATE -> {
                Panel(Modifier.fillMaxWidth()) {
                    OneLine("物品栏", style = MaterialTheme.typography.titleSmall)
                    MetadataRow("带盐渍的信", "×1")
                    MetadataRow("煤油灯", "×2")
                }
                Panel(Modifier.fillMaxWidth()) {
                    OneLine("事件时钟", style = MaterialTheme.typography.titleSmall)
                    MetadataRow("渡口封锁", "03 / 06")
                    Segments(6, 3)
                }
                Panel(Modifier.fillMaxWidth()) {
                    OneLine("自动微规则", style = MaterialTheme.typography.titleSmall)
                    MetadataRow("公开回合后推进潮位", "+1 / 回合")
                    MetadataRow("潮位 ≥ 04", "警戒")
                    MetadataRow("信任汇总", "2 个来源")
                }
            }
            TheaterDetail.DICE -> Panel(Modifier.fillMaxWidth()) {
                OneLine("判定日志", style = MaterialTheme.typography.titleSmall)
                MetadataRow("检查岸边足迹", "08 ≤ 12")
                MetadataRow("辨认封蜡印章", "14 > 10")
                MetadataRow("暗骰", "1 次")
            }
            TheaterDetail.BOOKMARKS -> Panel(Modifier.fillMaxWidth()) {
                OneLine("章节存档点", style = MaterialTheme.typography.titleSmall)
                MetadataRow("渡轮抵岸前", "回合 06")
                MetadataRow("信件交接后", "回合 08")
                Reading("读档从选中时点展开，原分支、状态板和关系快照随存档保留。")
            }
            TheaterDetail.RELATIONS -> Panel(Modifier.fillMaxWidth()) {
                OneLine("双向关系", style = MaterialTheme.typography.titleSmall)
                MetadataRow("岚 → 叶 / 相信", "+3")
                MetadataRow("叶 → 岚 / 警惕", "−1")
                MetadataRow("澄 → 岚 / 熟悉", "+1")
                Hairline()
                MetadataRow("实体图谱", "3 人 / 2 地点")
            }
            TheaterDetail.PORTRAITS -> Panel(Modifier.fillMaxWidth()) {
                OneLine("房间情绪立绘", style = MaterialTheme.typography.titleSmall)
                listOf(listOf("默认", "喜悦", "恼怒", "悲伤"), listOf("惊讶", "恐惧", "认真", "疲惫")).forEach { slots ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        slots.forEachIndexed { index, mood ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    Modifier.fillMaxWidth().height(45.dp).clip(InfinityShapeTokens.Small)
                                        .background(if (index % 2 == 0) scheme.primaryContainer else scheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.PersonOutline, null, Modifier.size(20.dp), tint = scheme.primary)
                                }
                                OneLine(mood, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            TheaterDetail.REHEARSAL -> Panel(Modifier.fillMaxWidth()) {
                OneLine("草稿试演", style = MaterialTheme.typography.titleSmall)
                MetadataRow("原分支", "渡口来信")
                MetadataRow("克隆结果", "新草稿")
                MetadataRow("回到开场草稿", "需确认")
                Reading("试演可以采用当前房间立绘。重置回开场前会确认目标房间。")
            }
            TheaterDetail.CONTRACT -> Panel(Modifier.fillMaxWidth()) {
                OneLine("导演能力", style = MaterialTheme.typography.titleSmall)
                MetadataRow("工具能力发现", "7 项")
                MetadataRow("参数检查", "按动作")
                MetadataRow("敏感操作", "逐次审批")
                Reading("能力清单随当前房间视角展示。角色权限、私有状态与公开摘要按可见域处理。")
            }
        }
    }
}

@Composable
internal fun RecordingPrototype(state: DesktopPrototypeState, update: (DesktopPrototypeState) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val voices = listOf("林夕", "陈野", "周宁")
    PageColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PanelHeading("离线录音与听写", "录音和转写保存在本机", Modifier.weight(1f))
            StatusDot(if (state.recording) "录音预览中" else "本地模型就绪", if (state.recording) scheme.error else MaterialTheme.infinityDomainColors.success)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Panel(Modifier.weight(1.65f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OneLine("设计评审 / 上午场", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    DesktopAction(
                        if (state.recording) "暂停预览" else "开始预览",
                        if (state.recording) Icons.Rounded.Pause else Icons.Rounded.MicNone,
                        active = state.recording,
                    ) { update(state.copy(recording = !state.recording)) }
                }
                Mono(if (state.recording) "00:04:18" else "00:04:12", style = MaterialTheme.typography.headlineMedium)
                Waveform(Modifier.fillMaxWidth().height(110.dp), state.recording)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("00:00", "01:00", "02:00", "03:00", "04:00").forEach { Mono(it, color = scheme.onSurfaceVariant) }
                }
                Hairline()
                MetadataRow("录音来源", "MacBook 麦克风")
                MetadataRow("转写模式", "离线 / 普通话")
                MetadataRow("声纹识别", "3 位说话人")
            }
            Panel(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.GraphicEq, null, Modifier.size(18.dp), tint = scheme.primary)
                    OneLine("声纹库", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Mono("03")
                }
                voices.forEachIndexed { index, name ->
                    DesktopAction(
                        name, Icons.Rounded.PersonOutline, modifier = Modifier.fillMaxWidth(),
                        active = state.voiceIndex == index, trailing = "0${index + 1}",
                    ) { update(state.copy(voiceIndex = index)) }
                }
                Hairline()
                MetadataRow("当前声纹", voices[state.voiceIndex])
                MetadataRow("片段", "12 段")
                MetadataRow("总时长", "00:38")
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            OneLine("听写结果", style = MaterialTheme.typography.titleMedium)
            TranscriptLine("00:00:06", "林夕", "先看窗口层次，左侧固定工作区，中间保持阅读宽度。")
            Hairline()
            TranscriptLine("00:00:18", "陈野", "剧场的时间线和状态板适合并排，判定和存档留在同一侧。")
            Hairline()
            TranscriptLine("00:00:32", "周宁", "录音结束后把声音和转写一起保存在本机。")
        }
    }
}

@Composable
private fun Waveform(modifier: Modifier, active: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier.clip(InfinityShapeTokens.Medium).background(scheme.surfaceContainerLow)) {
        drawLine(scheme.outlineVariant, Offset(0f, center.y), Offset(size.width, center.y))
        val count = 132
        val step = size.width / (count + 2)
        val progress = if (active) .88f else .74f
        for (i in 1..count) {
            val t = i / count.toFloat()
            val envelope = abs(sin(t * 17.7f) * sin(t * 5.9f)) * .9f + .1f
            val texture = abs(sin(i * 3.47f) * sin(i * .61f)) * .75f + .25f
            val peak = (envelope * texture * .87f + .06f) * size.height / 2
            val x = (i + 1) * step
            val ink = if (t < progress) scheme.primary else scheme.outline
            drawLine(ink, Offset(x, center.y - peak), Offset(x, center.y + peak), 1.35.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun TranscriptLine(time: String, voice: String, text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Mono(time, Modifier.width(78.dp), scheme.primary)
        OneLine(voice, Modifier.width(43.dp), style = MaterialTheme.typography.labelLarge)
        Reading(text, Modifier.weight(1f))
    }
}

@Composable
internal fun SyncPrototype(state: DesktopPrototypeState, update: (DesktopPrototypeState) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    PageColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PanelHeading("内网多端直连", "在同一网络上的设备之间传输选定的数据", Modifier.weight(1f))
            StatusDot("配对预览", scheme.primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DesktopAction("作为发送端", Icons.Rounded.ArrowUpward, active = !state.syncReceive) {
                update(state.copy(syncReceive = false))
            }
            DesktopAction("作为接收端", Icons.Rounded.ArrowDownward, active = state.syncReceive) {
                update(state.copy(syncReceive = true))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Panel(Modifier.weight(1f)) {
                OneLine(if (state.syncReceive) "接收端配对" else "从另一台设备扫码", style = MaterialTheme.typography.titleMedium)
                if (state.syncReceive) {
                    Box(
                        Modifier.fillMaxWidth().height(218.dp).clip(InfinityShapeTokens.Medium)
                            .background(scheme.surfaceContainerLow),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Sync, null, Modifier.size(35.dp), tint = scheme.primary)
                            Reading("在发送端生成二维码或配对码")
                        }
                    }
                } else {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PairingQr()
                    }
                }
                Hairline()
                SectionLabel("配对核对码")
                Mono("418  629", color = scheme.primary, style = MaterialTheme.typography.headlineMedium)
                MetadataRow("接收设备", "等待确认")
                MetadataRow("配对状态", "本地预览")
            }
            Panel(Modifier.weight(1.3f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OneLine("选择数据层", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Mono("${state.syncLayers.size} / 5")
                }
                SyncLayer.entries.forEach { layer ->
                    val checked = layer in state.syncLayers
                    DesktopAction(
                        layer.label, if (checked) Icons.Rounded.Check else Icons.Rounded.FolderOpen,
                        modifier = Modifier.fillMaxWidth(), active = checked, trailing = layer.size,
                    ) {
                        update(state.copy(syncLayers = if (checked) state.syncLayers - layer else state.syncLayers + layer))
                    }
                }
                Hairline()
                MetadataRow("离线互导", ".idbk v3")
                MetadataRow("接收校验", "按层核对完整性")
            }
        }
    }
}

@Composable
private fun PairingQr() {
    val matrix = remember { desktopPrototypePairingMatrix() }
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val ink = if (dark) scheme.background else scheme.onSurface
    val paper = if (dark) scheme.onSurface else scheme.surfaceContainerLowest
    Canvas(
        Modifier.size(218.dp).clip(InfinityShapeTokens.Medium)
            .background(paper).semantics { contentDescription = "配对二维码样例" },
    ) {
        val side = (size.minDimension / matrix.size).toInt().toFloat()
        val padding = (size.width - side * matrix.size) / 2
        for (y in matrix.indices) for (x in matrix[y].indices) {
            if (matrix[y][x]) drawRect(ink, Offset(padding + x * side, padding + y * side), Size(side, side))
        }
    }
}

@Composable
internal fun SettingsPrototype(state: DesktopPrototypeState, update: (DesktopPrototypeState) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    PageColumn {
        PanelHeading("设置", "管理桌面外观和本地执行环境")
        Panel(Modifier.fillMaxWidth()) {
            OneLine("外观", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DesktopAction("深色", active = state.dark) { update(state.copy(dark = true)) }
                DesktopAction("浅色", active = !state.dark) { update(state.copy(dark = false)) }
            }
            Hairline()
            MetadataRow("主色", "冰蓝 / 柔和")
            MetadataRow("排版", "系统界面字体 / JetBrains Mono NL")
        }
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Icon(Icons.Rounded.Security, null, Modifier.size(19.dp), tint = scheme.primary)
                OneLine("终端执行权限", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Mono("Seatbelt", color = scheme.onSurfaceVariant)
            }
            MacSeatbeltTier.entries.forEach { tier ->
                val suffix = when (tier) {
                    MacSeatbeltTier.READ_ONLY -> "查看工作区文件"
                    MacSeatbeltTier.WORKSPACE_WRITE -> "允许改动工作区"
                    MacSeatbeltTier.UNRESTRICTED_HOST -> "使用宿主权限"
                }
                val selected = tier == state.terminalTier
                DesktopAction(
                    tierLabel(tier), if (selected) Icons.Rounded.Check else Icons.Rounded.Security,
                    modifier = Modifier.fillMaxWidth(), active = selected, trailing = suffix,
                ) { update(state.copy(terminalTier = tier, liveTerminal = false)) }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            OneLine("关于 Infinity Deck", style = MaterialTheme.typography.titleMedium)
            MetadataRow("桌面版本", "0.117.0")
            MetadataRow("平台", "Apple Silicon / macOS 13+")
        }
    }
}

internal fun tierLabel(tier: MacSeatbeltTier): String = when (tier) {
    MacSeatbeltTier.READ_ONLY -> "只读"
    MacSeatbeltTier.WORKSPACE_WRITE -> "工作区可写"
    MacSeatbeltTier.UNRESTRICTED_HOST -> "完全访问"
}

@Composable
private fun Reading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium.forReading())
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OneLine(label, Modifier.weight(1f), MaterialTheme.colorScheme.onSurfaceVariant)
        Mono(value)
    }
}

@Composable
private fun ArtifactRow(title: String, kind: String, size: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(InfinityShapeTokens.Chip).background(scheme.surfaceContainerLow).padding(11.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Description, null, Modifier.size(17.dp), tint = scheme.primary)
        Mono(title, Modifier.weight(1f))
        SectionLabel(kind)
        Mono(size, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun Badge(mark: String, background: androidx.compose.ui.graphics.Color, ink: androidx.compose.ui.graphics.Color) {
    Box(Modifier.size(34.dp).clip(InfinityShapeTokens.Chip).background(background), contentAlignment = Alignment.Center) {
        OneLine(mark, color = ink, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Segments(count: Int, filled: Int) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { index ->
            Box(
                Modifier.weight(1f).height(5.dp).clip(InfinityShapeTokens.Capsule)
                    .background(if (index < filled) scheme.primary else scheme.outlineVariant),
            )
        }
    }
}
