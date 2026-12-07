package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityFieldRow
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.InfinityTypographicFootnote
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 原型版本：line-wrap-constitution-v1
 * 评审范围：
 * 1. 截图原问题（ProviderApiSourceSection BuiltInProxyStatusRow）修改前/后对比，含外层呼吸留白（4dp -> 10dp）与单行 T1 渐隐跑马灯；
 * 2. ProxyStatusCard、McpServerRow（subtitleSegments 真单行横滑）与终端运行中命令条的修改前/后对比；
 * 3. 视觉宪法 v1.4 四档边界全览（T1 强焦点自动跑马灯 / T2 高密度静态渐隐横滑 / T3 单行静态禁跑马灯 / T4 多行白名单）；
 * 4. 浅色云白主题与 360dp / 1.3x 英文大字号极端压力对照。
 */

private const val SampleProxyNode = "[anytls] 洛杉矶-搬瓦工-AnyTLS | AI | CN2GIA"
private const val SampleProxyNodeEn = "[anytls] LosAngeles-BandwagonHost-AnyTLS | AI | CN2GIA"
private const val SampleMcpUrl = "https://mcp.context7.internal/v2/streamable-http/workspace-gateway"
private const val SampleCmd = "ffmpeg -y -loglevel error -i /home/session/media/gen-2021-8470f2.jpg keeper_main.png && ls -lh"
private const val SampleLongPath = "/data/user/0/com.promenar.infinity/files/sessions/2026-12-07/media/keeper_main_portrait.png"

@Composable
private fun LineProtoThemeWrap(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        ),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            content()
        }
    }
}

@Composable
private fun LineProtoFrame(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, InfinityShapeTokens.Large)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), InfinityShapeTokens.Large)
            .padding(14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        content()
    }
}

@Composable
private fun TierSectionBadge(
    tier: String,
    label: String,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(0.5.dp, accent.copy(alpha = 0.45f)),
        ) {
            Text(
                text = tier,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFamily = InfinityMonospace),
                color = accent,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProtoSingleLineFadeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
) {
    InfinityScrollingLine(modifier = modifier.fillMaxWidth(), alignEnd = alignEnd) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ProtoSingleLineSegments(
    segments: List<String>,
    style: TextStyle = MaterialTheme.typography.bodySmall,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    InfinityScrollingLine(modifier = modifier.fillMaxWidth()) {
        InfinityMetaLine(
            segments = segments,
            style = style,
            color = color,
            maxLines = 1,
        )
    }
}

/** 复现截图中的现状（外层 4.dp + maxLines = 2 折行顶边）。 */
@Composable
private fun ProtoProxyStatusRowBefore() {
    val colors = MaterialTheme.infinityDomainColors
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.padding(start = InfinitySpacing.RowHorizontal, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(8.dp).background(colors.signalOn, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("内置代理运行中", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                Text(
                    text = "当前出口 $SampleProxyNode",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityPillButton(
                text = "设置",
                onClick = {},
                compact = true,
                tone = InfinityPillTone.NEUTRAL,
            )
        }
    }
}

/** 修复后的 BuiltInProxyStatusRow（运行态 T1 单行渐隐跑马灯 / 未启用态 T4 多行警示，均含 10.dp 上下留白）。 */
@Composable
private fun ProtoProxyStatusRowAfter(
    running: Boolean,
    title: String = if (running) "内置代理运行中" else "内置代理未启用",
    detail: String = if (running) "当前出口 $SampleProxyNode" else "启用前，指向此提供商的请求将不会回退直连",
    actionText: String = if (running) "设置" else "启用",
) {
    val colors = MaterialTheme.infinityDomainColors
    val scheme = MaterialTheme.colorScheme
    val dotColor = if (running) colors.signalOn else colors.signalPending
    Box(Modifier.padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(8.dp).background(dotColor, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ProtoSingleLineFadeText(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                )
                if (running) {
                    ProtoSingleLineFadeText(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.warning,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            InfinityPillButton(
                text = actionText,
                onClick = {},
                compact = true,
                tone = if (running) InfinityPillTone.NEUTRAL else InfinityPillTone.PRIMARY,
            )
        }
    }
}

@Composable
private fun ProtoProviderApiSourceCard(after: Boolean) {
    InfinitySettingsGroup(bottomSpacing = InfinitySpacing.Medium) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment("public", "公网", leading = { Icon(Icons.Rounded.Language, null, Modifier.size(18.dp)) }),
                InfinitySegment("tailnet", "Tailscale 内网", leading = { Icon(Icons.Rounded.Lan, null, Modifier.size(18.dp)) }),
            ),
            selected = "public",
            onSelect = {},
            fillWidth = true,
            contentPadding = PaddingValues(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small),
        )
        InfinityGroupDivider()
        SettingsToggle(
            title = "经内置代理连接",
            description = "仅此提供商的请求经内置代理",
            checked = true,
            onCheckedChange = {},
            icon = Icons.Rounded.Public,
        )
        InfinityGroupDivider()
        if (after) {
            ProtoProxyStatusRowAfter(running = true)
            InfinityGroupDivider()
            ProtoProxyStatusRowAfter(running = false)
        } else {
            ProtoProxyStatusRowBefore()
        }
        InfinityGroupDivider()
        InfinityFieldRow(
            label = "Base URL",
            value = "https://generativelanguage.googleapis.com/v1beta",
            onValueChange = {},
            monospace = true,
            singleLine = true,
        )
    }
}

@Composable
private fun ProtoMcpRow(after: Boolean) {
    InfinitySettingsGroup(bottomSpacing = InfinitySpacing.Medium) {
        InfinitySettingsRowLayout(
            icon = Icons.Rounded.Hub,
            title = "Context7 文档网关",
            singleLineTitle = after,
            subtitleSegments = if (after) null else listOf("已连接", SampleMcpUrl),
            subtitleMaxLines = if (after) 1 else 2,
            subtitleContent = if (after) {
                {
                    ProtoSingleLineSegments(segments = listOf("已连接", SampleMcpUrl))
                }
            } else {
                null
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Sync,
                        contentDescription = "同步",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Delete,
                        contentDescription = "删除",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    InfinitySwitch(checked = true, onCheckedChange = {})
                }
            },
        )
    }
}

@Composable
private fun ProtoProxyStatusCard(after: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Surface(
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainer,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(9.dp).background(domain.signalOn, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("内置代理运行中", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "自动回退",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                if (after) {
                    ProtoSingleLineSegments(
                        segments = listOf("当前出口", SampleProxyNode, "42 ms"),
                    )
                } else {
                    InfinityMetaLine(
                        segments = listOf("当前出口", SampleProxyNode, "42 ms"),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoTerminalBanner(after: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Small,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Terminal, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
            if (after) {
                ProtoSingleLineFadeText(
                    text = SampleCmd,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text(
                    text = SampleCmd,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(name = "01 截图原问题与高频折行点：修改前 vs 修改后（深色）", widthDp = 880, heightDp = 1040, locale = "zh-rCN")
@Composable
fun SingleLineProto_01_ProxyAndStatusCompareDark() {
    LineProtoThemeWrap(dark = true) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LineProtoFrame(
                title = "现状（修改前 · 真实问题复现）",
                subtitle = "动态长标识折成两行、4dp 容器余量坍塌贴顶分割线、多段 URL 自折三行",
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "1. 提供商页 BuiltInProxyStatusRow（截图原位置）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoProviderApiSourceCard(after = false)

                Text(
                    text = "2. 代理管理页状态卡（ProxyStatusCard）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoProxyStatusCard(after = false)
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "3. MCP 服务行（InfinityMetaLine 单段自折行）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoMcpRow(after = false)

                Text(
                    text = "4. 终端运行中命令状态条（双行撑跳高度）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoTerminalBanner(after = false)
            }

            LineProtoFrame(
                title = "新版（视觉宪法 v1.4 · T1 + T2 收口后）",
                subtitle = "单行渐隐 + 10dp 上下留白；运行态 T1 跑马灯（1.5s 停顿 / 30dp/s），警示态保留 T4",
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "1. 提供商页 BuiltInProxyStatusRow（运行态 T1 + 未启用态 T4）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoProviderApiSourceCard(after = true)

                Text(
                    text = "2. 代理管理页状态卡（T1 单行跑马灯 + 右缘渐隐）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoProxyStatusCard(after = true)
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "3. MCP 服务行（T2 静态渐隐横滑 · 锁定 64dp 行高）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoMcpRow(after = true)

                Text(
                    text = "4. 终端运行中命令状态条（T1 单行跑马灯 · 零跳动）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ProtoTerminalBanner(after = true)
            }
        }
    }
}

@Preview(name = "02 视觉宪法 v1.4 四档边界全览（深色）", widthDp = 880, heightDp = 1080, locale = "zh-rCN")
@Composable
fun SingleLineProto_02_FourTierConstitutionDark() {
    LineProtoThemeWrap(dark = true) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LineProtoFrame(
                title = "T1 自动跑马灯 & T2 静态渐隐横滑",
                subtitle = "高焦点动态状态走 T1；密集列表与并列元数据一律走 T2（防满屏齐滚）",
                modifier = Modifier.weight(1f),
            ) {
                TierSectionBadge("T1", "单行自动跑马灯（同屏 ≤ 2 处 · 减弱动画降级 T2）", scheme.primary)
                InfinitySettingsGroup(bottomSpacing = InfinitySpacing.Medium) {
                    ProtoProxyStatusRowAfter(running = true)
                    InfinityGroupDivider()
                    Box(Modifier.padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(Modifier.size(8.dp).background(domain.success, CircleShape))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("已连接 Tailscale 内网", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                ProtoSingleLineSegments(
                                    segments = listOf("oppo-find-n5", "home-studio-mesh.tail84f2a.ts.net"),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                )
                            }
                            InfinityPillButton("设置", onClick = {}, compact = true, tone = InfinityPillTone.NEUTRAL)
                        }
                    }
                }

                TierSectionBadge("T2", "单行静态渐隐横滑（不自动滚 · 手指按需横滑）", domain.success)
                InfinitySettingsGroup(bottomSpacing = InfinitySpacing.Medium) {
                    InfinitySettingsRowLayout(
                        icon = Icons.Rounded.Speed,
                        title = SampleProxyNode,
                        singleLineTitle = true,
                        subtitleContent = {
                            ProtoSingleLineSegments(segments = listOf("AnyTLS", "hk-bgp-cn2.example.net:443", "38 ms"))
                        },
                    )
                    InfinityGroupDivider()
                    InfinitySettingsRowLayout(
                        icon = Icons.Rounded.Description,
                        title = "雾港第七夜跑团剧场设定集_完整版_v3.md",
                        singleLineTitle = true,
                        subtitleContent = {
                            ProtoSingleLineSegments(segments = listOf("已索引 148 片段", "2.4 MB", "更新于 12 分钟前"))
                        },
                    )
                    InfinityGroupDivider()
                    InfinitySettingsRowLayout(
                        icon = Icons.Rounded.Folder,
                        title = "保存目录（alignEnd = true 优先露出尾段）",
                        singleLineTitle = true,
                        subtitleContent = {
                            ProtoSingleLineFadeText(
                                text = SampleLongPath,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurfaceVariant,
                                alignEnd = true,
                            )
                        },
                    )
                }

                Text(
                    text = "横向胶囊条（InfinityTagScrollRow 右缘渐隐，禁止硬裁半个胶囊）",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                InfinityTagScrollRow(spacing = 6.dp) {
                    listOf("全部角色", "雾之主", "林雾", "港口灯塔守望者", "旧港档案局", "雾港第七夜").forEachIndexed { idx, tag ->
                        Surface(
                            shape = CircleShape,
                            color = if (idx == 0) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
                            border = BorderStroke(
                                0.5.dp,
                                if (idx == 0) scheme.primary.copy(alpha = 0.5f) else scheme.outlineVariant.copy(alpha = 0.6f),
                            ),
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (idx == 0) scheme.primary else scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            LineProtoFrame(
                title = "T3 单行静态（禁跑马灯） & T4 多行白名单",
                subtitle = "输入框靠原生光标横移；警示、脚注、指纹核验与批量编辑器保留自然多行",
                modifier = Modifier.weight(1f),
            ) {
                TierSectionBadge("T3", "单行静态（严禁跑马灯 · 光标 / tnum / 中间省略）", domain.warning)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfinityTextField(
                        value = "https://dav.nas-home.tail84f2a.ts.net:5006/backups/infinity-deck",
                        onValueChange = {},
                        label = { Text("WebDAV 服务器地址（singleLine = true）") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Surface(
                        shape = InfinityShapeTokens.Small,
                        color = scheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "生成统计（单行 tnum 防抖）",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "128,450 tok  42.6/s",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = InfinityMonospace,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Surface(
                        shape = InfinityShapeTokens.Small,
                        color = scheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Folder, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Text(
                                text = SampleLongPath,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                TierSectionBadge("T4", "多行白名单（警示 / 脚注 / 安全指纹 / 批量编辑）", scheme.tertiary)
                InfinitySettingsGroup(bottomSpacing = InfinitySpacing.Small) {
                    ProtoProxyStatusRowAfter(running = false)
                    InfinityGroupDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.VpnKey, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("SSH 主机公钥指纹（安全核验 · 禁止省略）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            Text(
                                text = "SHA256:9xK2mP7vQ4rT8nW1bL5cY3fH6jD0sA2eU9iO4pZ7qX8",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurface,
                            )
                        }
                    }
                }
                InfinityTypographicFootnote(
                    text = "分组脚注说明允许自然折行，向用户解释规则边界；不套外框卡片，保持 12dp 左右呼吸留白。",
                )
                Spacer(Modifier.height(6.dp))
                InfinityTextField(
                    value = "anytls://node-la-cn2.example.net:443#LA-CN2\nvless://node-jp-iij.example.net:443#JP-IIJ",
                    onValueChange = {},
                    label = { Text("批量节点导入（多行编辑器白名单）") },
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Preview(name = "03 浅色主题与 360dp 1.3x 英文大字号压力验收", widthDp = 860, heightDp = 960, locale = "zh-rCN")
@Composable
fun SingleLineProto_03_LightAndNarrowFontScale() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14181F))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.weight(1.1f)) {
            LineProtoThemeWrap(dark = false) {
                LineProtoFrame(
                    title = "浅色主题验收（云白底板）",
                    subtitle = "核对浅色下 DstIn 右缘渐隐自然度、10dp 分割线呼吸留白与单值框边界",
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ProtoProviderApiSourceCard(after = true)
                    ProtoMcpRow(after = true)
                    InfinitySettingsSection(title = "T3 单值输入框（聚焦无跑马灯）", bottomSpacing = InfinitySpacing.Small) {
                        Box(Modifier.padding(12.dp)) {
                            InfinityTextField(
                                value = "https://mcp.context7.internal/v2/streamable-http",
                                onValueChange = {},
                                label = { Text("MCP 服务地址") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.width(360.dp)) {
            LineProtoThemeWrap(dark = true) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                    LineProtoFrame(
                        title = "360dp · EN · 1.3x",
                        subtitle = "Narrow screen & large font stress check",
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        InfinitySettingsGroup(bottomSpacing = InfinitySpacing.Medium) {
                            ProtoProxyStatusRowAfter(
                                running = true,
                                title = "Built-in proxy active",
                                detail = "Exit: $SampleProxyNodeEn",
                                actionText = "Settings",
                            )
                            InfinityGroupDivider()
                            ProtoProxyStatusRowAfter(
                                running = false,
                                title = "Built-in proxy disabled",
                                detail = "Requests will not fall back to direct connection until enabled.",
                                actionText = "Enable",
                            )
                            InfinityGroupDivider()
                            InfinitySettingsRowLayout(
                                icon = Icons.Rounded.Hub,
                                title = "Context7 Documentation Gateway",
                                singleLineTitle = true,
                                subtitleContent = {
                                    ProtoSingleLineSegments(segments = listOf("Connected", SampleMcpUrl))
                                },
                            )
                            InfinityGroupDivider()
                            InfinitySettingsRowLayout(
                                icon = Icons.Rounded.Folder,
                                title = "Target path",
                                singleLineTitle = true,
                                subtitleContent = {
                                    ProtoSingleLineFadeText(
                                        text = SampleLongPath,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        alignEnd = true,
                                    )
                                },
                            )
                        }
                        ProtoTerminalBanner(after = true)
                    }
                }
            }
        }
    }
}
