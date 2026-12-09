package com.promenar.infinity.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ChatComposerToolChip
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.UserMessageBubble
import com.promenar.infinity.ui.chat.components.RunDockLabel
import com.promenar.infinity.ui.chat.components.RunDockRow
import com.promenar.infinity.ui.chat.components.RunDockTone
import com.promenar.infinity.ui.chat.components.RunDockUiState
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles

/**
 * 剧场实时生成态精简原型（theater-live-status-v1）：
 * 消除时间线「主持人 ••• 主持人正在调度… · 0:06」重复主语与双计时器冗余：
 * 1) 唯一计时器收口于底部 RunDockRow（含点阵波形与细灯带），时间线不再重复计时；
 * 2) 幕后静默阶段（调度 / 结算 / 压缩）时间线仅展示与智能体 LiveStatusRow 同款的柔灰微行「[•••] 调度中」；
 * 3) 上台发言阶段（角色 / 旁白 / 私聊主持人）等待首字仅呈现「[头像/图标] 名称 [•••]」，流式正文出现后顶部回归纯标题行 + 尾部静默点阵。
 */
@Composable
private fun ProtoLiveHostTheme(
    dark: Boolean,
    phase: GenerationMotionPhase,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = dark,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        val motion = rememberGenerationMotion(phase = phase, retry = null, outputTokens = 0f)
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            LocalInfinityMotionStyles provides InfinityMotionStyles(surface = ComposerSurfaceStyle.FROSTED),
            LocalGenerationMotion provides motion,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ProtoLiveStageScaffold(
    runDockTitle: String,
    body: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = scheme.onSurface, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                InfinityHeaderTitle(
                    text = "全球游戏化：我的职业是唯一隐藏",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text("主持人控场", style = InfinityTypography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text(InfinityMetaSeparator, style = InfinityTypography.labelMedium, color = scheme.outline, maxLines = 1, softWrap = false)
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text("降临日设定集", style = InfinityTypography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
            }
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SpaceDashboard, null, tint = scheme.onSurface, modifier = Modifier.size(21.dp))
            }
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MoreVert, null, tint = scheme.onSurface, modifier = Modifier.size(21.dp))
            }
        }

        // 时间线区
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            UserMessageBubble(
                message = Message(
                    id = "u1",
                    role = MessageRole.USER,
                    content = "洞察扫描门外的情况",
                    createdAt = 0L,
                ),
                fontSize = 15,
            )
            body()
        }

        // 悬浮输入岛 + 唯一计时器 RunDockRow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 10.dp),
        ) {
            ChatComposerIslandShell(
                text = "",
                placeholder = "向全场发言…",
                onTextChange = {},
                canSubmit = false,
                onSubmit = {},
                isGenerating = true,
                runDockVisible = true,
                runDockSessionKey = "proto-live",
                runDock = {
                    RunDockRow(
                        state = RunDockUiState(
                            tone = RunDockTone.RUNNING,
                            label = RunDockLabel.Step(runDockTitle),
                        ),
                        onOpen = {},
                        startedAt = null,
                    )
                },
            ) { material ->
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ChatComposerToolChip(
                        icon = Icons.Rounded.Forum,
                        label = "公开",
                        containerColor = material.chip,
                        selected = false,
                        showArrow = true,
                        onClick = {},
                    )
                    ChatComposerToolChip(
                        icon = Icons.Rounded.Portrait,
                        label = "映影",
                        containerColor = material.chip,
                        selected = true,
                        showArrow = true,
                        onClick = {},
                    )
                }
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .widthIn(min = 40.dp)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ContextCircularIndicator(
                        progress = 0.04f,
                        color = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(2.dp))
                GenerationStatusButton(
                    status = GenerationStatus.RECEIVING,
                    onSend = {},
                    onStop = {},
                    onDismissError = {},
                    enabled = true,
                    isModelSelected = true,
                )
            }
        }
    }
}

/** 幕后静默微行（调度 / 结算 / 压缩）：1:1 对齐智能体 LiveStatusRow 柔灰极简排版，无重复主语与双计时器。 */
@Composable
private fun ProtoBackstageQuietRow(label: String) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GenerationDots()
        Text(
            text = label,
            style = InfinityTypography.labelMedium,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(
    name = "LiveStatus_01_HostPlanningDark",
    widthDp = 360,
    heightDp = 640,
    showBackground = true,
    locale = "zh-rCN",
)
@Composable
internal fun LiveStatus_01_HostPlanningDark() {
    ProtoLiveHostTheme(dark = true, phase = GenerationMotionPhase.WAIT) {
        ProtoLiveStageScaffold(runDockTitle = "主持人调度中") {
            ProtoBackstageQuietRow(label = "调度中")
        }
    }
}

@Preview(
    name = "LiveStatus_02_ActorWaitingAndSettlementDark",
    widthDp = 360,
    heightDp = 640,
    showBackground = true,
    locale = "zh-rCN",
)
@Composable
internal fun LiveStatus_02_ActorWaitingAndSettlementDark() {
    ProtoLiveHostTheme(dark = true, phase = GenerationMotionPhase.WAIT) {
        val scheme = MaterialTheme.colorScheme
        ProtoLiveStageScaffold(runDockTitle = "唐棠 发言中") {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                // 上台角色等待首字：仅头像 + 名称 + 静默点阵，无冗余动词与双计时
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TheaterActorAvatar(
                        name = "唐棠",
                        avatarPath = null,
                        avatarColor = "#C99A4E",
                        seed = "tangtang",
                        isGm = false,
                        size = 26.dp,
                        highlighted = true,
                    )
                    Text(
                        text = "唐棠",
                        style = InfinityTypography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFD6A85A),
                        maxLines = 1,
                        softWrap = false,
                    )
                    GenerationDots()
                }

                // 角色工具检定态示意（极简 3 字柔灰标注）
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TheaterActorAvatar(
                        name = "系统",
                        avatarPath = null,
                        avatarColor = "#5A9B7E",
                        seed = "system",
                        isGm = false,
                        size = 26.dp,
                        highlighted = true,
                    )
                    Text(
                        text = "系统",
                        style = InfinityTypography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6AB090),
                        maxLines = 1,
                        softWrap = false,
                    )
                    GenerationDots()
                    Text(
                        text = "检定中",
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // 幕后状态结算态示意
                ProtoBackstageQuietRow(label = "结算状态")
            }
        }
    }
}

@Preview(
    name = "LiveStatus_03_NarratorStreamingLight",
    widthDp = 360,
    heightDp = 640,
    showBackground = true,
    locale = "zh-rCN",
)
@Composable
internal fun LiveStatus_03_NarratorStreamingLight() {
    ProtoLiveHostTheme(dark = false, phase = GenerationMotionPhase.STREAM) {
        val scheme = MaterialTheme.colorScheme
        val ruleColor = scheme.outlineVariant.copy(alpha = 0.65f)
        ProtoLiveStageScaffold(runDockTitle = "旁白推进中") {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.matchParentSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(vertical = 3.dp)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(ruleColor, CircleShape),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "旁白",
                            style = InfinityTypography.labelMedium,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        text = "门板后的暗绿荧光在洞察视野里迅速分解出一条半透明轮廓——三楼走廊尽头，一只贴墙匍匐的腐蚀拟态体正缓缓扭过头。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    GenerationDots()
                }
            }
        }
    }
}
