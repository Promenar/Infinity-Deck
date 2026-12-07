package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ComposerIslandLights
import com.promenar.infinity.ui.chat.ComposerIslandSurface
import com.promenar.infinity.ui.chat.LocalComposerGlow
import com.promenar.infinity.ui.chat.composerIslandGlow
import com.promenar.infinity.ui.chat.composerIslandMaterial
import com.promenar.infinity.ui.chat.rememberComposerGlowState
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 原型版本：theater-phase-b-proto-v1
 * 涵盖剧场 Phase B 全量新增界面与交互契约：
 * 1) 房间「设置」页签：外部资料库与原著挂载（只读）、独立总开关与外部图谱开关、章节切入点与防剧透策略、缺失来源温和降级提示；
 * 2) 关闭态严格隐藏：关闭外部资料开关时保留配置但不触发检索、历史与当前回执隐藏外部指示器；玩家锁定态呈现只读防剧透锁；
 * 3) 穿书 What-If 实时演播室：顶栏幕次与只读资料微标、消息内联检索回执新增「外部资料」与仅导演可见的「原著惯性（幕后）」行、快捷行动胶囊；
 * 4) 宽屏「从资料库 / 小说开局」一体化流程：选作品合集 → 选切入章节与防剧透策略 → 纯本地零等待截取已登场原著角色（支持扮演原著角色或原创穿书）→ 一键进入改写剧场；
 * 5) 「挂载资料库来源（只读）」紧凑黑曜石弹窗：作品/知识合集与文档分页、索引就绪微标、固定等高行与只读零孤儿声明。
 */
private val PhaseBCanvas = Color(0xFF050608)
private val PhaseBChrome = Color(0xFF0A0C10)
private val PhaseBCard = Color(0xFF101319)
private val PhaseBChip = Color(0xFF171B23)
private val PhaseBHairline = Color(0xFF232936)

@Composable
private fun PhaseBPrototypeShell(content: @Composable () -> Unit) {
    InfinityTheme(darkTheme = true) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = PhaseBCanvas,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun PhaseBDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun PhaseBMicroBadge(
    text: String,
    accent: Color,
    icon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.65.dp, accent.copy(alpha = 0.34f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PhaseBSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        InfinitySwitch(
            checked = checked,
            onCheckedChange = {},
            enabled = enabled,
        )
    }
}

@Preview(name = "1. 设置页-外部资料库与原著挂载", widthDp = 390, heightDp = 1020)
@Composable
fun PhaseBFrame1_RoomSettingsExternalMounts() {
    PhaseBPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PhaseBCanvas)
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "上下文预算与记忆引擎",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment("COMPACT", "精简 4K"),
                    InfinitySegment("AUTO", "自适应 16K"),
                    InfinitySegment("DEEP", "深度 40K"),
                ),
                selected = "AUTO",
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
            Text(
                text = "当前模型窗口 1.0M · 世界书 16,000（语义 4,000）· 外部资料 2,400；超预算按优先级裁剪不丢包。",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "外部资料库与原著挂载",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                PhaseBMicroBadge(text = "只读不写库", accent = domain.success, icon = Icons.Rounded.Shield)
            }

            BettboxListGroup {
                PhaseBSwitchRow(
                    title = "启用外部资料只读参考",
                    subtitle = "默认关闭；开启后从已挂载的资料库合集或文档按切入点检索参考",
                    checked = true,
                )
                InfinityGroupDivider()
                PhaseBSwitchRow(
                    title = "外部知识图谱参考",
                    subtitle = "默认关闭；额外查询原著合集截至切入点的人物与关系时间线",
                    checked = true,
                )
            }

            // 挂载的作品合集（含章节切入点与防剧透策略）
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = PhaseBCard,
                border = BorderStroke(0.75.dp, PhaseBHairline),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "雾港编年史",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                PhaseBMicroBadge(text = "作品合集", accent = scheme.primary)
                            }
                            InfinityMetaLine(
                                segments = listOf("36 篇", "向量就绪", "142 实体"),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "移除挂载",
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }

                    HorizontalDivider(color = PhaseBHairline)

                    // 切入点行
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = domain.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "截止至：第 12 章 · 雾港来信",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "包含所选整章；第 13–36 章按下方策略隔离",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                        ) {
                            Text("切入点")
                        }
                    }

                    // 防剧透策略
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "后续章节防剧透策略",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment("STRICT", "严格截断"),
                                InfinitySegment("GM_INERTIA", "GM 幕后惯性"),
                            ),
                            selected = "STRICT",
                            onSelect = {},
                            fillWidth = true,
                            compact = true,
                        )
                    }
                }
            }

            // 显式挂载文档（含正常与失效降级示例）
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Description,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "世界观年表与阵营考据.md",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            PhaseBDot(domain.success)
                            Text(
                                text = "独立文档 · 向量与词法就绪",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    InfinityIconButton(
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = "移除文档",
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = domain.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "原著番外补遗.md",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "原文档已移出资料库，本回合自动跳过",
                            style = MaterialTheme.typography.labelSmall,
                            color = domain.warning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinityIconButton(
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = "清理失效挂载",
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }

            InfinityButton(
                onClick = {},
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Standard,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("挂载资料库合集或文档")
            }

            Text(
                text = "当前分支已改写的剧情、状态板与剧场记忆永远优先于外部只读资料；删除本房不会影响资料库任何原文与图谱。",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "2. 关闭隐藏指示器与玩家锁只读态", widthDp = 390, heightDp = 760)
@Composable
fun PhaseBFrame2_ExternalOffAndCleanHiding() {
    PhaseBPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PhaseBCanvas)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "状态 A · 外部资料总开关关闭（零检索且隐藏全部指示器）",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            BettboxListGroup {
                PhaseBSwitchRow(
                    title = "启用外部资料只读参考",
                    subtitle = "已保留 2 处挂载配置；关闭期间停止检索并隐藏所有外部资料指示器",
                    checked = false,
                )
            }

            // 关闭态下的消息内联回执：完全隐藏「资料」项
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PhaseBCard,
                border = BorderStroke(0.75.dp, PhaseBHairline),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "消息内联检索回执（关闭外部资料时）",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PhaseBChip,
                        border = BorderStroke(0.7.dp, PhaseBHairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PhaseBDot(domain.success)
                            InfinityMetaLine(
                                segments = listOf("世界书 3", "记忆 1"),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                            Icon(
                                Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = "已自动隐藏「资料」计数与外部图谱状态，包含历史消息回执。",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = PhaseBHairline)

            Text(
                text = "状态 B · 玩家视角防剧透已锁定（只读保护，不泄露策略与后续章）",
                style = MaterialTheme.typography.labelMedium,
                color = domain.warning,
                fontWeight = FontWeight.SemiBold,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = domain.warning.copy(alpha = 0.08f),
                border = BorderStroke(0.8.dp, domain.warning.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = domain.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "外部资料与切入点已锁定为只读",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "当前房间启用了玩家防剧透锁：不可修改挂载范围、切入章节或剧透策略，仅按既定公开切入点提供参考。",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "雾港编年史",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "已按既定切入点只读挂载",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    PhaseBMicroBadge(text = "只读已锁", accent = domain.warning, icon = Icons.Rounded.Lock)
                }
            }
        }
    }
}

@Preview(name = "3. 演播室-穿书 What-If 极简内联回执与快捷行动", widthDp = 412, heightDp = 880)
@Composable
fun PhaseBFrame3_LiveWhatIfTraceAndChat() {
    PhaseBPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        val glowState = rememberComposerGlowState(generating = false, error = false)
        val islandMaterial = composerIslandMaterial()
        val motionStyle = LocalInfinityMotionStyles.current.composer

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PhaseBCanvas),
        ) {
            // 顶栏（无边框沉浸 Ghost 按钮）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(PhaseBChrome)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "展开剧场列表",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "雾港编年史 · 改写线",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        PhaseBMicroBadge(text = "第12章切入", accent = scheme.primary)
                        PhaseBMicroBadge(text = "资料 1", accent = domain.success, icon = Icons.Rounded.LibraryBooks)
                        Text(
                            text = "GM 控场",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "检视器",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ViewSidebar, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "更多",
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            HorizontalDivider(color = PhaseBHairline)

            // 对话正文区
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF6B5CE7)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "雾之主",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                            PhaseBMicroBadge(text = "GM", accent = Color(0xFFA78BFA))
                        }

                        // 极简可折叠内联检索回执（展开态）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = PhaseBChip,
                                border = BorderStroke(0.7.dp, PhaseBHairline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    PhaseBDot(domain.success)
                                    InfinityMetaLine(
                                        segments = listOf("世界书 2", "记忆 3", "资料 4"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurface,
                                    )
                                    Icon(
                                        Icons.Rounded.ExpandLess,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = PhaseBCard,
                                border = BorderStroke(0.7.dp, PhaseBHairline),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    PhaseBTraceDetailRow(
                                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                                        label = "世界书",
                                        value = "命中 2 条（410 / 16,000）",
                                        accent = scheme.primary,
                                    )
                                    PhaseBTraceDetailRow(
                                        icon = Icons.Rounded.Memory,
                                        label = "剧场记忆",
                                        value = "向量召回 3 条当前分支回合",
                                        accent = scheme.primary,
                                    )
                                    PhaseBTraceDetailRow(
                                        icon = Icons.Rounded.LibraryBooks,
                                        label = "外部资料",
                                        value = "只读命中 3 片段 + 1 图谱（截止第 12 章）",
                                        accent = domain.success,
                                    )
                                    PhaseBTraceDetailRow(
                                        icon = Icons.Rounded.Lock,
                                        label = "原著惯性",
                                        value = "仅导演可见 · 幕后参考 2 条后续线索",
                                        accent = domain.warning,
                                    )
                                }
                            }
                        }

                        MarkdownText(
                            markdown = "潮汐钟声在石阶尽头突然沉了半拍。原著里守塔老人本该在今夜独自封死塔门，但因为你提前截住了周明派来的渡船，老人的黄铜钥匙此刻正稳稳握在你掌心。\n\n林雾收起淋湿的航海图，抬头望向被改写的灯塔微光：“既然船没到港，今夜的名单便少了一个名字。接下来，你要带我去旧海关，还是先撬开塔底的暗门？”",
                            fontSize = 15,
                            compactSpacing = false,
                        )
                    }
                }
            }

            // 快捷行动胶囊条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityFilterChip(
                    selected = false,
                    onClick = {},
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                    },
                    label = { Text("用黄铜钥匙先撬开塔底暗门", maxLines = 1) },
                )
                InfinityFilterChip(
                    selected = false,
                    onClick = {},
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                    },
                    label = { Text("趁浓雾未散折返旧海关查名册", maxLines = 1) },
                )
            }

            // 复用对话悬浮输入岛
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .composerIslandGlow(glowState, islandMaterial.topHighlight),
                shape = RoundedCornerShape(20.dp),
                color = islandMaterial.container,
                border = islandMaterial.border,
                tonalElevation = 0.dp,
            ) {
                CompositionLocalProvider(LocalComposerGlow provides glowState) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        ComposerIslandSurface(glowState, Modifier.matchParentSize())
                        ComposerIslandLights(glowState, motionStyle, Modifier.matchParentSize())
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "输入你的行动或改写抉择…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PhaseBMicroBadge(text = "公开", accent = scheme.onSurfaceVariant, icon = Icons.Rounded.Forum)
                                PhaseBMicroBadge(text = "导演", accent = scheme.primary, icon = Icons.Rounded.Visibility)
                                PhaseBMicroBadge(text = "映影", accent = scheme.primary, icon = Icons.Rounded.PhotoLibrary)
                                Spacer(modifier = Modifier.weight(1f))
                                InfinityIconButton(
                                    onClick = {},
                                    variant = InfinityIconButtonVariant.Primary,
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = "发送",
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseBTraceDetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = accent,
            modifier = Modifier.width(56.dp),
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (accent == MaterialTheme.infinityDomainColors.warning) accent else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(name = "4. 宽屏-从小说与资料库开局（穿书 What-If）", widthDp = 840, heightDp = 900)
@Composable
fun PhaseBFrame4_NovelWhatIfWizard() {
    PhaseBPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PhaseBCanvas),
        ) {
            // 64dp 标准页头
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(PhaseBChrome)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "返回",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "从小说 / 资料库开局",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "只读挂载原著并设定切入章节，零改动资料库原文与图谱",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                PhaseBMicroBadge(text = "本地零等待提取", accent = domain.success, icon = Icons.Rounded.AutoAwesome)
            }
            HorizontalDivider(color = PhaseBHairline)

            // 居中限宽 640dp 表单正文
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 步骤 1：选择原著作品合集
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "1. 选择原著作品合集",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        BettboxListGroup {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(scheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "雾港编年史",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                    )
                                    InfinityMetaLine(
                                        segments = listOf("36 篇已排序", "向量就绪", "142 人物实体"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                                InfinityButton(
                                    onClick = {},
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                ) {
                                    Text("更换合集")
                                }
                            }
                        }
                    }

                    // 步骤 2：剧情切入点与防剧透边界
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "2. 选择切入章节与防剧透策略",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = PhaseBCard,
                            border = BorderStroke(0.75.dp, PhaseBHairline),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.BookmarkBorder,
                                        contentDescription = null,
                                        tint = domain.warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "截止至：第 12 章 · 雾港来信",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onSurface,
                                        )
                                        Text(
                                            text = "包含第 12 章全文；你将从第 13 章节点切入并改写后续走向",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                    InfinityButton(
                                        onClick = {},
                                        variant = InfinityButtonVariant.Surface,
                                        size = InfinityButtonSize.Compact,
                                    ) {
                                        Text("选择章节")
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(15.dp))
                                    }
                                }
                                InfinitySegmentedControl(
                                    segments = listOf(
                                        InfinitySegment("STRICT", "严格截断（全员无剧透）"),
                                        InfinitySegment("GM_INERTIA", "GM 幕后参考原著惯性"),
                                    ),
                                    selected = "STRICT",
                                    onSelect = {},
                                    fillWidth = true,
                                    compact = true,
                                )
                            }
                        }
                    }

                    // 步骤 3：身份与登场角色（单行横向滚动芯片 + 定高勾选行）
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "3. 选择你的身份与同场原著角色",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "仅展示第 1–12 章已登场人物",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }

                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment("CANON_CHAR", "扮演原著角色"),
                                InfinitySegment("ORIGINAL", "原创穿书身份"),
                            ),
                            selected = "CANON_CHAR",
                            onSelect = {},
                            fillWidth = true,
                            compact = true,
                        )

                        // 单行横向芯片：扮演目标
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("林雾" to true, "沈砚" to false, "守塔老人" to false, "周明" to false, "陆沉" to false)
                                .forEach { (name, selected) ->
                                    InfinityFilterChip(
                                        selected = selected,
                                        onClick = {},
                                        leadingIcon = {
                                            Icon(
                                                if (selected) Icons.Rounded.Check else Icons.Rounded.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        },
                                        label = { Text(name, maxLines = 1) },
                                    )
                                }
                        }

                        Text(
                            text = "已自动选为同场演员（附带原著主持 GM）",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        BettboxListGroup {
                            PhaseBCastPickRow("雾之主（GM 主持人）", "按原著世界观与当前分支动态控场", checked = true, locked = true)
                            InfinityGroupDivider()
                            PhaseBCastPickRow("沈砚", "截至第 12 章已登场 · 调查记者", checked = true)
                            InfinityGroupDivider()
                            PhaseBCastPickRow("守塔老人", "截至第 12 章已登场 · 灯塔旧守夜人", checked = true)
                            InfinityGroupDivider()
                            PhaseBCastPickRow("镇长周明", "截至第 12 章已登场 · 雾港行政官", checked = false)
                        }
                    }
                }
            }

            // 底部固定操作栏
            HorizontalDivider(color = PhaseBHairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PhaseBChrome)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "房间将自动启用只读挂载与分支隔离，随时可在房间设置调整。",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                InfinityButton(
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                ) {
                    Text("取消")
                }
                InfinityButton(
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("创建并进入剧场")
                }
            }
        }
    }
}

@Composable
private fun PhaseBCastPickRow(
    name: String,
    subtitle: String,
    checked: Boolean,
    locked: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            if (locked) Icons.Rounded.SmartToy else Icons.Rounded.Person,
            contentDescription = null,
            tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (locked) {
            PhaseBMicroBadge(text = "默认席位", accent = scheme.primary)
        } else {
            InfinitySwitch(checked = checked, onCheckedChange = {})
        }
    }
}

@Preview(name = "5. 挂载资料库来源弹窗（只读）", widthDp = 412, heightDp = 760)
@Composable
fun PhaseBFrame5_MountSourcePickerDialog() {
    PhaseBPrototypeShell {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PhaseBCanvas.copy(alpha = 0.92f))
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .obsidianTopGlint(color = scheme.onSurface.copy(alpha = 0.14f), cornerRadius = 24.dp),
                shape = RoundedCornerShape(24.dp),
                color = PhaseBChrome,
                border = BorderStroke(0.9.dp, PhaseBHairline),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 固定顶栏
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "挂载资料库来源（只读）",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "可多选作品合集、知识合集、文件夹或单篇文档",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "关闭",
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = PhaseBHairline)

                    // 列表正文
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment("COLLECTIONS", "作品与知识合集"),
                                InfinitySegment("FILES", "文件夹与文档"),
                            ),
                            selected = "COLLECTIONS",
                            onSelect = {},
                            fillWidth = true,
                            compact = true,
                        )

                        BettboxListGroup {
                            PhaseBMountCandidateRow(
                                icon = Icons.Rounded.AutoStories,
                                title = "雾港编年史",
                                badgeText = "作品",
                                badgeAccent = scheme.primary,
                                metaSegments = listOf("36 篇", "向量就绪", "142 实体"),
                                selected = true,
                                dotColor = domain.success,
                            )
                            InfinityGroupDivider()
                            PhaseBMountCandidateRow(
                                icon = Icons.Rounded.LibraryBooks,
                                title = "通用设定与规则库",
                                badgeText = "通用",
                                badgeAccent = domain.success,
                                metaSegments = listOf("14 篇", "向量就绪", "48 实体"),
                                selected = false,
                                dotColor = domain.success,
                            )
                            InfinityGroupDivider()
                            PhaseBMountCandidateRow(
                                icon = Icons.Rounded.Folder,
                                title = "克苏鲁跑团速查表",
                                badgeText = "作品",
                                badgeAccent = scheme.primary,
                                metaSegments = listOf("9 篇", "仅词法可用"),
                                selected = false,
                                dotColor = domain.warning,
                            )
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = PhaseBCard,
                            border = BorderStroke(0.7.dp, PhaseBHairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = domain.success,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "仅只读参考；删除本剧场房间不会修改或删除任何资料库文件与图谱。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // 固定底栏
                    HorizontalDivider(color = PhaseBHairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("取消")
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("确认挂载（1）")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseBMountCandidateRow(
    icon: ImageVector,
    title: String,
    badgeText: String,
    badgeAccent: Color,
    metaSegments: List<String>,
    selected: Boolean,
    dotColor: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(badgeAccent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = badgeAccent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                PhaseBMicroBadge(text = badgeText, accent = badgeAccent)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PhaseBDot(dotColor)
                InfinityMetaLine(
                    segments = metaSegments,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
