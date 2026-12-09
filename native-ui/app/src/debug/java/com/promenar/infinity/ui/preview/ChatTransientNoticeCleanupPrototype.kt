package com.promenar.infinity.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ChatComposerToolChip
import com.promenar.infinity.ui.chat.ChatViewModel
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.chat.ContextCompactionFeedback
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.UserMessageBubble
import com.promenar.infinity.ui.chat.components.RunDockLabel
import com.promenar.infinity.ui.chat.components.RunDockRow
import com.promenar.infinity.ui.chat.components.RunDockTone
import com.promenar.infinity.ui.chat.components.RunDockUiState
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityMarqueeLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.computeNoticeHorizontalPlacement
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离无状态视觉原型（chat-transient-notice-cleanup-v2）：
 * 收口会话页被钉在底部的漏网提示卡片，统一为「一次性反馈走顶部悬浮胶囊，历史记录严守所属轮次」：
 * 1) 胶囊主副文案统一走单行跑马灯（InfinityMarqueeLine），绝不折成双行；带动作按钮时（如「重试」）按钮固定贴靠胶囊右侧；
 * 2) 保密输入回执 & 历史失效保密输出卡：删除 lastIndex 兜底与组尾孤儿渲染，提交/取消/过期瞬间由顶部胶囊短暂提示；
 * 3) 上下文压缩终态（isNoOp / 失败 / 无锚点完成）与异步交互提交确认、未选模型提示、残余 Toast 及外置目录一次性结果统一接入顶部胶囊。
 */
@Composable
private fun ProtoNoticeCleanupTheme(
    dark: Boolean,
    phase: GenerationMotionPhase? = GenerationMotionPhase.WAIT,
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

/** 像素级对齐 InfinityNoticeHost 正式熏黑微光 / 冷白磨砂顶部悬浮通知胶囊（含副标题与可选动作胶囊）。 */
@Composable
private fun ProtoInfinityNoticeCapsule(
    severity: InfinityNoticeSeverity,
    message: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = when (severity) {
        InfinityNoticeSeverity.SUCCESS -> domain.success
        InfinityNoticeSeverity.INFO -> scheme.primary
        InfinityNoticeSeverity.WARNING -> domain.warning
        InfinityNoticeSeverity.ERROR -> domain.ragError
    }
    val icon: ImageVector = when (severity) {
        InfinityNoticeSeverity.SUCCESS -> Icons.Rounded.CheckCircle
        InfinityNoticeSeverity.INFO -> Icons.Rounded.Info
        InfinityNoticeSeverity.WARNING -> Icons.Rounded.WarningAmber
        InfinityNoticeSeverity.ERROR -> Icons.Rounded.ErrorOutline
    }
    val containerColor = if (dark) InfinityObsidianGlassTint else InfinityPureWhite
    val borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.58f)
    val topHighlight = if (dark) InfinityPureWhite.copy(alpha = 0.14f) else InfinityPureWhite.copy(alpha = 0.92f)
    val shape = InfinityShapeTokens.XLarge

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 12.dp,
    ) {
        Box(Modifier.clip(shape)) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val hiPx = 18.dp.toPx().coerceAtMost(size.height)
                        val hiBrush = Brush.verticalGradient(
                            0f to topHighlight,
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = hiPx,
                        )
                        val center = Offset(26.dp.toPx().coerceAtMost(size.width * 0.25f), size.height / 2f)
                        val radius = maxOf(size.height * 2.2f, 110.dp.toPx())
                        val glowBrush = Brush.radialGradient(
                            0f to accent.copy(alpha = if (dark) 0.20f else 0.11f),
                            0.58f to accent.copy(alpha = if (dark) 0.06f else 0.03f),
                            1f to Color.Transparent,
                            center = center,
                            radius = radius,
                        )
                        onDrawBehind {
                            drawRect(brush = glowBrush)
                            drawRect(brush = hiBrush, size = Size(size.width, hiPx))
                        }
                    },
            )
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .padding(
                        start = 10.dp,
                        end = if (actionLabel != null) 8.dp else 16.dp,
                        top = 7.dp,
                        bottom = 7.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (dark) 0.18f else 0.12f))
                        .border(0.5.dp, accent.copy(alpha = if (dark) 0.30f else 0.24f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Column(
                    modifier = Modifier.weight(1f, fill = actionLabel != null),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    InfinityMarqueeLine(
                        fadeWidth = 18.dp,
                        velocity = 36.dp,
                        initialDelayMillis = 650L,
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    subtitle?.let { sub ->
                        InfinityMarqueeLine(
                            fadeWidth = 16.dp,
                            velocity = 36.dp,
                            initialDelayMillis = 650L,
                        ) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                actionLabel?.let { label ->
                    Surface(
                        shape = CircleShape,
                        color = scheme.onSurface.copy(alpha = if (dark) 0.10f else 0.07f),
                        border = BorderStroke(0.5.dp, borderColor),
                        modifier = Modifier.heightIn(min = 30.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = accent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoAnchoredTopNoticeOverlay(
    severity: InfinityNoticeSeverity,
    message: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    topOffset: Dp = 68.dp,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val placement = computeNoticeHorizontalPlacement(
            maxWidth = maxWidth,
            startInset = 0.dp,
            rawEndInset = 0.dp,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topOffset, start = 16.dp, end = 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            ProtoInfinityNoticeCapsule(
                severity = severity,
                message = message,
                subtitle = subtitle,
                actionLabel = actionLabel,
                modifier = Modifier.widthIn(max = placement.maxCapsuleWidth),
            )
        }
    }
}

@Composable
private fun ProtoChatTopBar(title: String = "Codex CLI") {
    val scheme = MaterialTheme.colorScheme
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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Terminal, null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                Text("Linux", style = InfinityTypography.labelMedium, color = scheme.primary, maxLines = 1, softWrap = false)
                Text(InfinityMetaSeparator, style = InfinityTypography.labelMedium, color = scheme.outline, maxLines = 1, softWrap = false)
                Icon(Icons.Rounded.Folder, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                Text(
                    "Personal-Archive",
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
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
}

@Composable
private fun ProtoChatComposer(
    isGenerating: Boolean,
    runDockTitle: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 10.dp),
    ) {
        ChatComposerIslandShell(
            text = "",
            placeholder = if (isGenerating) "写下一条，发送后排队" else "给 Codex CLI 发消息",
            onTextChange = {},
            canSubmit = false,
            onSubmit = {},
            isGenerating = isGenerating,
            runDockVisible = isGenerating && runDockTitle != null,
            runDockSessionKey = "proto-notice-cleanup",
            runDock = {
                RunDockRow(
                    state = RunDockUiState(
                        tone = RunDockTone.RUNNING,
                        label = RunDockLabel.Step(runDockTitle.orEmpty()),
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
                Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Shield, null, tint = domain.warning, modifier = Modifier.size(18.dp))
                }
                ChatComposerToolChip(
                    icon = Icons.Rounded.Terminal,
                    label = "DeepSeek V4.1",
                    containerColor = material.chip,
                    selected = false,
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
                    progress = 0.28f,
                    color = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(2.dp))
            GenerationStatusButton(
                status = if (isGenerating) GenerationStatus.RECEIVING else GenerationStatus.IDLE,
                onSend = {},
                onStop = {},
                onDismissError = {},
                enabled = true,
                isModelSelected = true,
            )
        }
    }
}

@Composable
private fun ProtoCleanBottomChatScene(
    dark: Boolean,
    noticeSeverity: InfinityNoticeSeverity,
    noticeMessage: String,
    noticeSubtitle: String?,
    noticeAction: String? = null,
    extraBottomInline: (@Composable () -> Unit)? = null,
) {
    ProtoNoticeCleanupTheme(dark = dark) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                ProtoChatTopBar()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = "本次改用脚本排版 SVG 再渲染：中文字形由 Noto Sans CJK 提供，断行按中文按字、英文按词分别处理，并避免标点出现在行首。",
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "本轮产物",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = InfinityShapeTokens.Field,
                        color = if (dark) Color(0xFF141519) else scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.25f else 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(InfinityShapeTokens.Small)
                                    .background(domain.warning.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Image, null, tint = domain.warning, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "HLG 在 Agent 工作环境中的位置（长图）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "图片 · v1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    UserMessageBubble(
                        message = Message(
                            id = "u-clean",
                            role = MessageRole.USER,
                            content = "帮我找找记录有关末世小说设定的仓库里有没有",
                            createdAt = 0L,
                        ),
                        fontSize = 15,
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GenerationDots()
                        Text(
                            text = "等待模型响应 0:06",
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }

                    extraBottomInline?.let {
                        Spacer(Modifier.height(14.dp))
                        it()
                    }

                    // 24dp 干净留白直抵输入浮岛：不再有历史保密回执卡 / 压缩终态卡 / 异步进度卡钉在底部
                    Spacer(Modifier.height(24.dp))
                }

                ProtoChatComposer(isGenerating = true, runDockTitle = "执行中 6/6 · 0:06")
            }

            ProtoAnchoredTopNoticeOverlay(
                severity = noticeSeverity,
                message = noticeMessage,
                subtitle = noticeSubtitle,
                actionLabel = noticeAction,
            )
        }
    }
}

@Preview(
    name = "01 暗黑主会话：底部净空 + 保密回执走顶部胶囊",
    widthDp = 411,
    heightDp = 891,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
fun ChatNoticeCleanup_01_SecretReceiptCapsuleDark() {
    ProtoCleanBottomChatScene(
        dark = true,
        noticeSeverity = InfinityNoticeSeverity.SUCCESS,
        noticeMessage = "已保存到 后台任务 后台解密 ID 文档 的终端",
        noticeSubtitle = "值未进入对话",
    )
}

@Preview(
    name = "02 暗黑全场景：压缩失败带重试胶囊 + 其余迁移状态总览",
    widthDp = 411,
    heightDp = 891,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
fun ChatNoticeCleanup_02_CompactionAndAsyncCapsulesDark() {
    ProtoNoticeCleanupTheme(dark = true, phase = GenerationMotionPhase.WAIT) {
        val scheme = MaterialTheme.colorScheme
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                ProtoChatTopBar(title = "会话提示胶囊收口总览")

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 86.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "其余迁入顶部悬浮胶囊的一次性反馈（零高度侵入 · 自动消失）",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )

                    ProtoInfinityNoticeCapsule(
                        severity = InfinityNoticeSeverity.INFO,
                        message = "仅保留最近 6 轮对话，暂无需压缩",
                        modifier = Modifier.widthIn(max = 380.dp),
                    )
                    ProtoInfinityNoticeCapsule(
                        severity = InfinityNoticeSeverity.SUCCESS,
                        message = "已提交保密信息 · 本步后送达",
                        subtitle = "后台任务 后台解密 ID 文档 的终端",
                        modifier = Modifier.widthIn(max = 380.dp),
                    )
                    ProtoInfinityNoticeCapsule(
                        severity = InfinityNoticeSeverity.INFO,
                        message = "请先选择模型",
                        modifier = Modifier.widthIn(max = 380.dp),
                    )
                    ProtoInfinityNoticeCapsule(
                        severity = InfinityNoticeSeverity.SUCCESS,
                        message = "已导入快照",
                        modifier = Modifier.widthIn(max = 380.dp),
                    )

                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))
                    Spacer(Modifier.height(2.dp))

                    Text(
                        text = "唯一保留在列表底部的压缩进行中微行（完成后立即退场）",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )

                    ContextCompactionFeedback(
                        state = ChatViewModel.CompressionState(
                            isCompressing = true,
                            detail = "正在压缩上下文…",
                        ),
                        onDismiss = {},
                    )
                }

                ProtoChatComposer(isGenerating = false)
            }

            // 顶部锚定态：压缩失败胶囊附带「重试」动作按钮
            ProtoAnchoredTopNoticeOverlay(
                severity = InfinityNoticeSeverity.ERROR,
                message = "上下文压缩失败",
                subtitle = "请求超时，请稍后重试",
                actionLabel = "重试",
            )
        }
    }
}

@Preview(
    name = "03 浅色窄屏 1.15x 字号：长文案与重试胶囊换行检验",
    widthDp = 360,
    heightDp = 780,
    fontScale = 1.15f,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    showBackground = true,
)
@Composable
fun ChatNoticeCleanup_03_NarrowLargeFontLight() {
    ProtoCleanBottomChatScene(
        dark = false,
        noticeSeverity = InfinityNoticeSeverity.SUCCESS,
        noticeMessage = "已保存到 后台任务 后台解密 ID 文档 的终端",
        noticeSubtitle = "值未进入对话",
        extraBottomInline = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "浅色窄屏 1.15x 带动作胶囊校验",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProtoInfinityNoticeCapsule(
                    severity = InfinityNoticeSeverity.ERROR,
                    message = "上下文压缩失败",
                    subtitle = "请求超时，请稍后重试",
                    actionLabel = "重试",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}
