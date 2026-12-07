package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.chat.ComposerIslandLights
import com.promenar.infinity.ui.chat.ComposerIslandSurface
import com.promenar.infinity.ui.chat.LocalComposerGlow
import com.promenar.infinity.ui.chat.composerIslandGlow
import com.promenar.infinity.ui.chat.composerIslandMaterial
import com.promenar.infinity.ui.chat.rememberComposerGlowState
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.GenerationIndicatorStyle
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles

/**
 * 原型版本：theater-chat-unified-v2
 * 评审范围（遵循视觉宪法 v1.4 与外观统一收口）：
 * 1. 「设置 → 外观 → 界面特效」新增扁平分段切换标签页（「智能体会话」|「剧场会话」）：
 *    智能体会话完整保留既有 6 项特效；剧场会话提供复用实时预览的「浮岛光效」与「状态指示器」（均支持「跟随智能体会话」首项）；
 * 2. 外屏深色 360dp：共享历史游标窗口顶部哨兵（可点/自动扩窗态 + 加载中态）与剧场复用对话流式/单活动点动效（LocalGenerationMotion + 外观剧场独立样式）；
 * 3. 外屏浅色 360dp / 1.3x 极端大字号压力验收：外观页双标签切换、剧场浮岛光效预览卡片与共享顶部历史窗口胶囊。
 */

@Composable
private fun ProtoHistoryWindowPill(
    label: String,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = scheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.72f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (loading) Icons.Rounded.Sync else Icons.Rounded.History,
                    contentDescription = null,
                    tint = if (loading) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (loading) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ProtoRadioRowCard(
    title: String,
    subtitle: String?,
    selected: Boolean,
    preview: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = if (selected) scheme.primary.copy(alpha = 0.10f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.75.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.75f),
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            preview?.invoke()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoIndicatorPreviewStrip(style: GenerationIndicatorStyle) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(scheme.surface.copy(alpha = 0.55f))
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            GenerationDots(dotSize = 11.dp, gap = 9.dp, lift = 7.dp, style = style)
        }
        Box(modifier = Modifier.size(width = 64.dp, height = 34.dp), contentAlignment = Alignment.Center) {
            GenerationDots(style = style)
        }
    }
}

@Composable
private fun ProtoComposerGlowMiniPreview(
    style: ComposerGlowStyle,
    placeholder: String = "输入角色行动或对白…",
) {
    val styles = LocalInfinityMotionStyles.current.copy(composer = style, runDockScope = false)
    CompositionLocalProvider(LocalInfinityMotionStyles provides styles) {
        val glow = rememberComposerGlowState(generating = true, error = false)
        val material = composerIslandMaterial()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .composerIslandGlow(glow, material.topHighlight),
                shape = RoundedCornerShape(18.dp),
                color = material.container,
                border = material.border,
            ) {
                CompositionLocalProvider(LocalComposerGlow provides glow) {
                    Box(modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        ComposerIslandSurface(glow, Modifier.matchParentSize())
                        ComposerIslandLights(glow, style, Modifier.matchParentSize())
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Stop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "01 外观设置 界面特效双标签与剧场指示器浮层 深中",
    widthDp = 960,
    heightDp = 820,
    locale = "zh-rCN",
)
@Composable
fun TheaterChatProto_01_InnerSetupAndMotionPicker() {
    val activeMotion = GenerationMotion.Ambient
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK)) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            LocalGenerationMotion provides activeMotion,
        ) {
            val scheme = MaterialTheme.colorScheme
            val palette = rememberTheaterObsidianPalette()
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background),
            ) {
                // 左列：设置 → 外观 → 界面特效（上方对照「剧场会话」已选态，下方对照「智能体会话」已选态）
                Column(
                    modifier = Modifier
                        .width(430.dp)
                        .fillMaxHeight()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(22.dp))
                        Text(
                            text = "外观",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // 形态 A：当前切换到「剧场会话」标签
                    InfinitySettingsSection(
                        title = "界面特效",
                        footer = "剧场会话未单独指定时自动跟随智能体会话；浮岛材质与全局光效浸润由两类会话共享，配置统一纳入加密备份。",
                        bottomSpacing = 0.dp,
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            InfinitySegmentedControl(
                                segments = listOf(
                                    InfinitySegment("agent", "智能体会话"),
                                    InfinitySegment("theater", "剧场会话"),
                                ),
                                selected = "theater",
                                onSelect = {},
                                modifier = Modifier.fillMaxWidth(),
                                fillWidth = true,
                            )
                        }
                        InfinityValueRow(
                            title = "浮岛光效",
                            value = "跟随智能体会话",
                            onClick = {},
                        )
                        InfinityValueRow(
                            title = "状态指示器",
                            value = "8 字光带",
                            onClick = {},
                        )
                    }

                    // 形态 B（对照预览）：切回「智能体会话」标签
                    InfinitySettingsSection(
                        title = "界面特效（切回「智能体会话」态）",
                        bottomSpacing = 0.dp,
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            InfinitySegmentedControl(
                                segments = listOf(
                                    InfinitySegment("agent", "智能体会话"),
                                    InfinitySegment("theater", "剧场会话"),
                                ),
                                selected = "agent",
                                onSelect = {},
                                modifier = Modifier.fillMaxWidth(),
                                fillWidth = true,
                            )
                        }
                        InfinityValueRow(title = "浮岛光效", value = "仅材质光", onClick = {})
                        InfinityValueRow(title = "浮岛材质", value = "熏黑透视玻璃", onClick = {})
                        InfinityValueRow(title = "状态指示器", value = "点阵矩阵", onClick = {})
                        InfinityValueRow(title = "空会话动画", value = "灯珠变形", onClick = {})
                    }
                }

                VerticalDivider(thickness = 0.75.dp, color = palette.hairline)

                // 右列：点开剧场会话「状态指示器」后的实时预览选择浮层
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(scheme.scrim.copy(alpha = 0.35f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surfaceContainerHigh,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(18.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "剧场状态指示器",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "预览阶段：流式输出",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            ProtoRadioRowCard(
                                title = "跟随智能体会话",
                                subtitle = "当前智能体会话：点阵矩阵",
                                selected = false,
                            )
                            ProtoRadioRowCard(
                                title = "8 字光带",
                                subtitle = "两个光头沿 ∞ 反向追逐",
                                selected = true,
                                preview = { ProtoIndicatorPreviewStrip(GenerationIndicatorStyle.INFINITY_LINE) },
                            )
                            ProtoRadioRowCard(
                                title = "三点波浪",
                                subtitle = null,
                                selected = false,
                                preview = { ProtoIndicatorPreviewStrip(GenerationIndicatorStyle.WAVE) },
                            )
                            ProtoRadioRowCard(
                                title = "点阵矩阵",
                                subtitle = null,
                                selected = false,
                                preview = { ProtoIndicatorPreviewStrip(GenerationIndicatorStyle.MATRIX) },
                            )
                            ProtoRadioRowCard(
                                title = "8 字灯珠",
                                subtitle = null,
                                selected = false,
                                preview = { ProtoIndicatorPreviewStrip(GenerationIndicatorStyle.INFINITY_LED) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "02 外屏 剧场分页窗口与对话流式复用 深中360",
    widthDp = 360,
    heightDp = 820,
    locale = "zh-rCN",
)
@Composable
fun TheaterChatProto_02_OuterRoomFlowAndWindowDark() {
    val activeMotion = GenerationMotion.Ambient
    val theaterStyles = InfinityMotionStyles(
        composer = ComposerGlowStyle.AURORA,
        indicator = GenerationIndicatorStyle.INFINITY_LINE,
    )
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK)) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            LocalInfinityMotionStyles provides theaterStyles,
            LocalGenerationMotion provides activeMotion,
        ) {
            val scheme = MaterialTheme.colorScheme
            val palette = rememberTheaterObsidianPalette()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.canvas),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "雾港第七夜",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "第 2 幕 · 仅加载最新 60 / 202 条",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProtoHistoryWindowPill(label = "加载更早剧情 · 还有 142 条", loading = false)
                    ProtoHistoryWindowPill(label = "正在加载更早历史…", loading = true)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                            color = palette.selectedBubble,
                            border = BorderStroke(0.85.dp, scheme.primary.copy(alpha = 0.50f)),
                        ) {
                            Text(
                                text = "我压低黄铜灯，沿着湿滑的石阶往下走，仔细听黑暗里的潮声。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(scheme.tertiary.copy(alpha = 0.20f))
                                .border(0.75.dp, scheme.tertiary.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "雾",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.tertiary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "雾之主",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.tertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "正在讲述 · 0:06",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "阶梯尽头传来铁链拖过栈桥的低响。昏黄的灯光只照亮了三步之外——潮水已经漫过第三级石阶，而那盏本该熄灭的旧灯塔，此刻竟在雾后缓缓亮起。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GenerationDots(dotSize = 6.dp, gap = 5.dp, lift = 4.dp, style = GenerationIndicatorStyle.INFINITY_LINE)
                            }
                        }
                    }
                }

                ProtoComposerGlowMiniPreview(style = ComposerGlowStyle.AURORA)
            }
        }
    }
}

@Preview(
    name = "03 浅色大字 外观双标签与剧场浮岛光效 浅英360 1.3x",
    widthDp = 360,
    heightDp = 820,
    locale = "en",
    fontScale = 1.3f,
)
@Composable
fun TheaterChatProto_03_LightScaleAndComposerGlow() {
    val activeMotion = GenerationMotion.Ambient
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.LIGHT)) {
        val currentDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(currentDensity.density, fontScale = 1.3f),
            LocalGenerationMotion provides activeMotion,
        ) {
            val scheme = MaterialTheme.colorScheme
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background)
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProtoHistoryWindowPill(label = "Load earlier · 142 more", loading = false)
                ProtoHistoryWindowPill(label = "Loading earlier history…", loading = true)

                InfinitySettingsSection(
                    title = "Visual effects",
                    bottomSpacing = 0.dp,
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment("agent", "Agent chat"),
                                InfinitySegment("theater", "Theater"),
                            ),
                            selected = "theater",
                            onSelect = {},
                            modifier = Modifier.fillMaxWidth(),
                                fillWidth = true,
                        )
                    }
                    InfinityValueRow(
                        title = "Composer glow",
                        value = "Aurora",
                        onClick = {},
                    )
                    InfinityValueRow(
                        title = "Status indicator",
                        value = "Follow agent",
                        onClick = {},
                    )
                }

                Text(
                    text = "Theater composer glow",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ProtoRadioRowCard(
                    title = "Follow agent chat",
                    subtitle = "Current agent style: Material only",
                    selected = false,
                )
                ProtoRadioRowCard(
                    title = "Aurora",
                    subtitle = "Ambient light ribbon around composer",
                    selected = true,
                    preview = { ProtoComposerGlowMiniPreview(ComposerGlowStyle.AURORA, "Write action or dialogue…") },
                )
                ProtoRadioRowCard(
                    title = "Breathe",
                    subtitle = null,
                    selected = false,
                    preview = { ProtoComposerGlowMiniPreview(ComposerGlowStyle.BREATHE, "Write action or dialogue…") },
                )
            }
        }
    }
}
