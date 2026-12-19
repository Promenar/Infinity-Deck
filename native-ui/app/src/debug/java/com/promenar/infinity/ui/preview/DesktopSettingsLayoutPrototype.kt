package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 桌面端设置界面「零分叉共享骨架」自适应布局原型（v1.0）：
 * 仅通过升级 3 个跨端共享结构原语（SettingsTwoPane、InfinitySettingsPageLayout、UserSettingsHomeScreen）
 * 与桌面端微密度令牌，即可让全部 40+ 个共享设置子页自动摆脱宽屏拉伸感，移动端保持 0 像素回归：
 * - 方案 A（推荐）：左侧 256dp 紧凑原生侧栏 + 右侧 780dp 居中阅读柱（与「对话」页 812dp 居中轴线同构）+ 顶栏同轴对齐；
 * - 方案 B（备选）：左侧 256dp 紧凑原生侧栏 + 右侧 780dp 贴左阅读柱（44dp 左呼吸距，最短横向视距）。
 */

private enum class SettingsDetailAlignment { CENTERED, START_ALIGNED }

@Composable
private fun DesktopSettingsProtoTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
        content = content,
    )
}

@Preview(
    name = "方案A（推荐）· 居中780dp阅读柱 + 紧凑原生侧栏 · 深色",
    widthDp = 1440,
    heightDp = 880,
    showBackground = true,
)
@Composable
fun DesktopSettingsPlanACenteredDarkPreview() {
    DesktopSettingsProtoTheme(dark = true) {
        DesktopSettingsWindowFrame(
            alignment = SettingsDetailAlignment.CENTERED,
            pageTitle = "本地模型",
            bannerHint = "方案 A（推荐）· 左 256dp 紧凑侧栏 + 右 780dp 居中阅读柱（顶栏同轴对齐，与对话页同构）",
            selectedSidebarKey = "local_models",
        ) {
            ProtoLocalModelsBody()
        }
    }
}

@Preview(
    name = "方案A（推荐）· 居中780dp阅读柱 + 紧凑原生侧栏 · 浅色",
    widthDp = 1440,
    heightDp = 880,
    showBackground = true,
)
@Composable
fun DesktopSettingsPlanACenteredLightPreview() {
    DesktopSettingsProtoTheme(dark = false) {
        DesktopSettingsWindowFrame(
            alignment = SettingsDetailAlignment.CENTERED,
            pageTitle = "本地模型",
            bannerHint = "方案 A（推荐）· 浅色模式 · 左 256dp 紧凑侧栏 + 右 780dp 居中阅读柱",
            selectedSidebarKey = "local_models",
        ) {
            ProtoLocalModelsBody()
        }
    }
}

@Preview(
    name = "方案B（备选）· 贴左780dp阅读柱 + 紧凑原生侧栏 · 深色",
    widthDp = 1440,
    heightDp = 880,
    showBackground = true,
)
@Composable
fun DesktopSettingsPlanBStartDarkPreview() {
    DesktopSettingsProtoTheme(dark = true) {
        DesktopSettingsWindowFrame(
            alignment = SettingsDetailAlignment.START_ALIGNED,
            pageTitle = "本地模型",
            bannerHint = "方案 B（备选）· 左 256dp 紧凑侧栏 + 右 780dp 靠左锚定（44dp 左呼吸距，最短视距）",
            selectedSidebarKey = "local_models",
        ) {
            ProtoLocalModelsBody()
        }
    }
}

@Preview(
    name = "方案A · 二级编辑页（顶栏返回与操作按钮严格同轴对齐）· 深色",
    widthDp = 1440,
    heightDp = 880,
    showBackground = true,
)
@Composable
fun DesktopSettingsPlanASubpageDarkPreview() {
    DesktopSettingsProtoTheme(dark = true) {
        DesktopSettingsWindowFrame(
            alignment = SettingsDetailAlignment.CENTERED,
            pageTitle = "编辑模型",
            showBack = true,
            topBarAction = {
                InfinityPillButton(
                    text = "测试",
                    onClick = {},
                    icon = Icons.Rounded.Bolt,
                    tone = InfinityPillTone.NEUTRAL,
                )
            },
            bannerHint = "方案 A 二级页示意 · 顶栏「← 编辑模型」与右侧「测试」按钮严格对齐下方 780dp 卡片左右缘",
            selectedSidebarKey = "local_models",
        ) {
            ProtoModelEditorBody()
        }
    }
}

@Composable
private fun DesktopSettingsWindowFrame(
    alignment: SettingsDetailAlignment,
    pageTitle: String,
    bannerHint: String,
    selectedSidebarKey: String,
    showBack: Boolean = false,
    topBarAction: (@Composable () -> Unit)? = null,
    detailContent: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val maxReadingWidth = 780.dp
    Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // 1. 现有已确认的 macOS 左侧导航轨（64dp，保持 1:1 真实上下文）
            ProtoCompactNavRail()
            VerticalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

            // 2. 优化后的双栏紧凑设置目录侧栏（256dp，与移动端共用 UserSettingsHomeScreen 同一份结构）
            ProtoCompactSettingsSidebar(selectedKey = selectedSidebarKey)
            VerticalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

            // 3. 右侧共享内容区（InfinitySettingsPageLayout 自动约束阅读柱，全宽毛玻璃顶栏 + 同轴标题操作 + 全宽可滚区）
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // 全宽毛玻璃顶栏，内部标题与操作按同一轴线对齐正文
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(scheme.background.copy(alpha = 0.94f)),
                    contentAlignment = if (alignment == SettingsDetailAlignment.CENTERED) {
                        Alignment.Center
                    } else {
                        Alignment.CenterStart
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .then(
                                if (alignment == SettingsDetailAlignment.CENTERED) {
                                    Modifier.widthIn(max = maxReadingWidth).fillMaxWidth().padding(horizontal = 24.dp)
                                } else {
                                    Modifier.padding(start = 44.dp, end = 24.dp).widthIn(max = maxReadingWidth).fillMaxWidth()
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = pageTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (topBarAction != null) {
                            topBarAction()
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.35f))

                // 全宽滚动容器（鼠标在任意留白区滚轮均可滚动，滚动条贴右缘），内部按方案 A / B 约束 780dp 阅读柱
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = if (alignment == SettingsDetailAlignment.CENTERED) {
                        Alignment.TopCenter
                    } else {
                        Alignment.TopStart
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .then(
                                if (alignment == SettingsDetailAlignment.CENTERED) {
                                    Modifier.widthIn(max = maxReadingWidth).fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp)
                                } else {
                                    Modifier.padding(start = 44.dp, end = 24.dp, top = 20.dp, bottom = 24.dp).widthIn(max = maxReadingWidth).fillMaxWidth()
                                },
                            ),
                    ) {
                        // 原型说明条（仅原型审阅可见，正式实现不包含）
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = scheme.primary.copy(alpha = 0.10f),
                            border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        ) {
                            Text(
                                text = bannerHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                        detailContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoCompactNavRail() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .width(64.dp)
            .fillMaxHeight()
            .background(scheme.surfaceContainerLowest),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // macOS 红黄绿交通灯占位
        Row(
            modifier = Modifier.padding(top = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFF5F57)))
            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFEBC2E)))
            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF28C840)))
        }
        ProtoRailNavItem(Icons.Rounded.ChatBubbleOutline, "对话", selected = false)
        ProtoRailNavItem(Icons.Rounded.TheaterComedy, "剧场", selected = false)
        ProtoRailNavItem(Icons.Rounded.FolderOpen, "资料", selected = false)
        ProtoRailNavItem(Icons.Rounded.MicNone, "录音", selected = false)
        Spacer(Modifier.weight(1f))
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            thickness = 0.5.dp,
            color = scheme.outlineVariant.copy(alpha = 0.45f),
        )
        Box(modifier = Modifier.padding(bottom = 6.dp)) {
            ProtoRailBottomIcon(Icons.Rounded.Sync, selected = false)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(domain.success),
            )
        }
        ProtoRailBottomIcon(Icons.Rounded.Contrast, selected = false, modifier = Modifier.padding(bottom = 6.dp))
        ProtoRailBottomIcon(Icons.Rounded.Settings, selected = true, modifier = Modifier.padding(bottom = 14.dp))
    }
}

@Composable
private fun ProtoRailNavItem(icon: ImageVector, label: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .padding(vertical = 4.dp)
            .size(width = 48.dp, height = 46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) scheme.secondaryContainer else Color.Transparent),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProtoRailBottomIcon(icon: ImageVector, selected: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp),
        )
    }
}

/**
 * 紧凑原生双栏设置目录（256dp）：
 * 由同一份 UserSettingsHomeScreen 经 LocalSettingsMasterPaneCompact 驱动——
 * 1) 顶部 170dp 巨型字标自动收束为 48dp 横排身份/品牌条，立省 120dp 纵向空间；
 * 2) 取消大灰盒套盒与多余 > 箭头，改用 34dp 平面胶囊导航行 + 尾部实时轻量值/计数；
 * 3) 一屏完整露出 6 大核心分组，无需反复滚动。
 */
@Composable
private fun ProtoCompactSettingsSidebar(selectedKey: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(256.dp)
            .fillMaxHeight()
            .background(scheme.surfaceContainerLowest.copy(alpha = 0.65f))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        // 顶部精简标题 + 紧凑横排身份/品牌条（原 170dp -> 48dp）
        Text(
            text = "设置",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = scheme.onBackground,
            modifier = Modifier.padding(start = 10.dp, top = 4.dp, bottom = 10.dp),
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = scheme.surfaceContainerLow,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INFINITY",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = "个人资料与品牌外观",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        ProtoSidebarGroupLabel("通用")
        ProtoSidebarItem(Icons.Rounded.Language, "语言", trailing = "中文", selected = false)
        ProtoSidebarItem(Icons.Rounded.Palette, "外观", selected = false)

        ProtoSidebarGroupLabel("模型")
        ProtoSidebarItem(Icons.Rounded.Storage, "提供商管理", selected = selectedKey == "providers")
        ProtoSidebarItem(Icons.Rounded.SmartToy, "默认模型", selected = false)
        ProtoSidebarItem(Icons.Rounded.Hub, "ComfyUI", selected = false)
        ProtoSidebarItem(Icons.Rounded.Memory, "本地模型", trailing = "2 启用", selected = selectedKey == "local_models")

        ProtoSidebarGroupLabel("智能体运行")
        ProtoSidebarItem(Icons.Rounded.Loop, "执行轮次与预算", selected = false)
        ProtoSidebarItem(Icons.Rounded.Build, "内置工具", selected = false)
        ProtoSidebarItem(Icons.Rounded.AutoAwesome, "技能包", selected = false)
        ProtoSidebarItem(Icons.Rounded.Hub, "MCP 服务器", trailing = "1", selected = false)

        ProtoSidebarGroupLabel("知识库与录音")
        ProtoSidebarItem(Icons.Rounded.MicNone, "录音听写", selected = false)
        ProtoSidebarItem(Icons.Rounded.Psychology, "知识库检索", selected = false)
        ProtoSidebarItem(Icons.Rounded.AccountTree, "知识图谱", selected = false)
        ProtoSidebarItem(Icons.Rounded.Bookmarks, "长期记忆", selected = false)

        ProtoSidebarGroupLabel("执行环境")
        ProtoSidebarItem(Icons.Rounded.Terminal, "SSH 主机", trailing = "2", selected = false)
        ProtoSidebarItem(Icons.Rounded.Shield, "本地执行安全", selected = false)
        ProtoSidebarItem(Icons.Rounded.WorkHistory, "后台任务", selected = false)

        ProtoSidebarGroupLabel("数据与关于")
        ProtoSidebarItem(Icons.Rounded.Key, "密钥链", trailing = "3", selected = false)
        ProtoSidebarItem(Icons.Rounded.Toll, "用量统计", selected = false)
        ProtoSidebarItem(Icons.Rounded.QrCode2, "跨设备同步", selected = false)
        ProtoSidebarItem(Icons.Rounded.Backup, "备份与恢复", selected = false)
        ProtoSidebarItem(Icons.Rounded.Info, "关于", trailing = "1.137.0", selected = false)
    }
}

@Composable
private fun ProtoSidebarGroupLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 4.dp),
    )
}

@Composable
private fun ProtoSidebarItem(
    icon: ImageVector,
    title: String,
    trailing: String? = null,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFamily = InfinityMonospace,
                ),
                color = if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
            )
        }
    }
}

/** 桌面精密微密度设置分组（由共享 BettboxListGroup / InfinitySettingsSection 自动响应：14dp 圆角 + 0.5dp 微描边）。 */
@Composable
private fun ProtoDesktopCardGroup(
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = scheme.surfaceContainerLow,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.28f)),
        ) {
            Column(content = content)
        }
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
            )
        }
    }
}

@Composable
private fun ProtoDesktopSectionHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 2.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) trailing()
    }
}

@Composable
private fun ProtoDesktopRow(
    leading: @Composable () -> Unit,
    title: @Composable () -> Unit,
    subtitle: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    minHeight: Dp = 56.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .let { if (minHeight > 0.dp) it else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leading()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            title()
            if (subtitle != null) subtitle()
        }
        if (trailing != null) trailing()
    }
}

@Composable
private fun ProtoSoftTag(text: String, highlighted: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (highlighted) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
            color = if (highlighted) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

/** 复刻用户截图中的真实「本地模型」页面内容，直观看对比效果。 */
@Composable
private fun ColumnScope.ProtoLocalModelsBody() {
    val scheme = MaterialTheme.colorScheme
    ProtoDesktopCardGroup(
        footer = "开启本地推理后，已启用的本地对话模型可在对话与剧场中按需自动载入，无需常驻内存。",
    ) {
        ProtoDesktopRow(
            leading = { Icon(Icons.Rounded.Memory, null, Modifier.size(19.dp), scheme.onSurfaceVariant) },
            title = { Text("本地推理", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp)) },
            subtitle = {
                Text(
                    "Apple Silicon Metal GPU（Apple M5 Max，48 GB 统一内存）",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                )
            },
            trailing = { InfinitySwitch(checked = true, onCheckedChange = {}) },
        )
        InfinityGroupDivider()
        ProtoDesktopRow(
            leading = { Icon(Icons.Rounded.Refresh, null, Modifier.size(19.dp), scheme.onSurfaceVariant) },
            title = { Text("启动时自动加载模型", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp)) },
            subtitle = {
                Text(
                    "仅在手动加载或按需使用时载入",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                )
            },
            trailing = { InfinitySwitch(checked = false, onCheckedChange = {}) },
        )
    }

    ProtoDesktopSectionHeader(
        title = "本机模型",
        trailing = {
            InfinityPillButton(
                text = "导入 GGUF",
                onClick = {},
                icon = Icons.Rounded.Add,
                tone = InfinityPillTone.NEUTRAL,
            )
        },
    )
    ProtoDesktopCardGroup(
        footer = "支持导入单文件或多分片 GGUF；点进模型可调整显示名称、分类、上下文与思考方式。",
    ) {
        ProtoInstalledModelRow(
            modelId = "gemma-4-26b",
            name = "Gemma-4-26B-A4B 中文RP去审查",
            hasVision = true,
            meta = listOf("推理", "16.80 GB", "Q4_K_M", "128K"),
            enabled = true,
        )
        InfinityGroupDivider()
        ProtoInstalledModelRow(
            modelId = "bge-reranker",
            name = "bge-reranker-v2-m3",
            hasVision = false,
            meta = listOf("重排", "438.4 MB", "Q4_K_M", "8K"),
            enabled = false,
        )
        InfinityGroupDivider()
        ProtoInstalledModelRow(
            modelId = "bge-small",
            name = "bge-small-zh-v1.5",
            hasVision = false,
            meta = listOf("向量", "47.9 MB", "F16", "512"),
            enabled = false,
        )
        InfinityGroupDivider()
        ProtoInstalledModelRow(
            modelId = "qwen3.5-0.8b",
            name = "Qwen3.5-0.8B",
            hasVision = true,
            meta = listOf("推理", "532.5 MB", "Q4_K_M", "32K"),
            enabled = true,
        )
    }

    ProtoDesktopSectionHeader(
        title = "推荐下载",
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("目录热更新", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp), scheme.onSurfaceVariant)
            }
        },
    )
    Row(
        modifier = Modifier.padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部") })
        InfinityFilterChip(selected = false, onClick = {}, label = { Text("对话") })
        InfinityFilterChip(selected = false, onClick = {}, label = { Text("向量") })
        InfinityFilterChip(selected = false, onClick = {}, label = { Text("重排") })
    }
    ProtoDesktopCardGroup {
        ProtoCatalogModelRow(
            modelId = "qwen3.5-9b",
            name = "Qwen3.5-9B",
            badge = "推荐",
            badgeHighlighted = true,
            meta = listOf("对话 · 推理 · 视觉", "5.68 GB", "视觉 918.2 MB", "Q4_K_M", "16G+"),
        )
        InfinityGroupDivider()
        ProtoCatalogModelRow(
            modelId = "gemma-4-26b",
            name = "Gemma-4-26B-A4B",
            badge = "MoE",
            badgeHighlighted = false,
            meta = listOf("对话 · 推理 · 视觉", "16.95 GB", "视觉 1.19 GB", "UD-Q4_K_M", "24G+"),
        )
        InfinityGroupDivider()
        ProtoCatalogModelRow(
            modelId = "qwen3.6-35b",
            name = "Qwen3.6-35B-A3B",
            badge = "旗舰",
            badgeHighlighted = true,
            meta = listOf("对话 · 推理 · 视觉", "22.13 GB", "视觉 899.3 MB", "UD-Q4_K_M", "32G+"),
        )
        InfinityGroupDivider()
        ProtoCatalogModelRow(
            modelId = "qwen4-35b",
            name = "Qwen4-35B-A3B RP 去审查",
            badge = "去审查",
            badgeHighlighted = false,
            meta = listOf("对话 · 推理 · 视觉", "31.17 GB", "视觉 899.3 MB", "IQ4_XS", "36G+"),
        )
    }
}

@Composable
private fun ProtoInstalledModelRow(
    modelId: String,
    name: String,
    hasVision: Boolean,
    meta: List<String>,
    enabled: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    ProtoDesktopRow(
        leading = { ModelBrandTile(modelId = modelId, size = 34.dp, secondarySource = name) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasVision) ProtoSoftTag("视觉")
            }
        },
        subtitle = {
            InfinityMetaLine(
                segments = meta,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        },
        trailing = { InfinitySwitch(checked = enabled, onCheckedChange = {}) },
    )
}

@Composable
private fun ProtoCatalogModelRow(
    modelId: String,
    name: String,
    badge: String,
    badgeHighlighted: Boolean,
    meta: List<String>,
) {
    val scheme = MaterialTheme.colorScheme
    ProtoDesktopRow(
        leading = { ModelBrandTile(modelId = modelId, size = 34.dp, secondarySource = name) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ProtoSoftTag(badge, highlighted = badgeHighlighted)
            }
        },
        subtitle = {
            InfinityMetaLine(
                segments = meta,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        },
        trailing = {
            InfinityButton(
                text = "下载",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
            )
        },
    )
}

/** 二级页「编辑模型」在 780dp 居中阅读柱中的呈现效果。 */
@Composable
private fun ColumnScope.ProtoModelEditorBody() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    ProtoDesktopCardGroup {
        ProtoDesktopRow(
            leading = { ModelBrandTile(modelId = "gemma-4-26b", size = 38.dp, secondarySource = "Gemma-4-26B-A4B") },
            title = {
                Text(
                    "Gemma-4-26B-A4B 中文RP去审查",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                )
            },
            subtitle = {
                Text(
                    "gemma-4-26b-a4b-zh-rp-uncensored-q4_k_m",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                    color = scheme.onSurfaceVariant,
                )
            },
            trailing = { InfinitySwitch(checked = true, onCheckedChange = {}) },
        )
        InfinityGroupDivider()
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("显示名称", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(3.dp))
            Text("Gemma-4-26B-A4B 中文RP去审查", style = MaterialTheme.typography.bodyMedium)
        }
    }

    ProtoDesktopSectionHeader("本地文件与录音")
    ProtoDesktopCardGroup {
        ProtoDesktopRow(
            leading = { Icon(Icons.Rounded.Storage, null, Modifier.size(19.dp), scheme.onSurfaceVariant) },
            title = { Text("GGUF 文件信息", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp)) },
            subtitle = {
                InfinityMetaLine(
                    segments = listOf("gemma4", "Q4_K_M", "16.80 GB"),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                )
            },
        )
        InfinityGroupDivider()
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(Icons.Rounded.Visibility, null, Modifier.size(19.dp), domain.success)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("视觉编码器（mmproj）", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp))
                        Surface(shape = RoundedCornerShape(999.dp), color = domain.success.copy(alpha = 0.16f)) {
                            Text(
                                "已就绪",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = domain.success,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    InfinityMetaLine(
                        segments = listOf("gemma-4-26B-A4B-it-mmproj-F16-c099eb4.gguf", "1.19 GB"),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.padding(start = 33.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = "更换 .gguf",
                    onClick = {},
                    icon = Icons.Rounded.SwapHoriz,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                )
                InfinityButton(
                    text = "解绑并移除",
                    onClick = {},
                    icon = Icons.Rounded.DeleteOutline,
                    variant = InfinityButtonVariant.DestructiveSurface,
                    size = InfinityButtonSize.Compact,
                )
            }
        }
        InfinityGroupDivider()
        ProtoDesktopRow(
            leading = { Icon(Icons.Rounded.PushPin, null, Modifier.size(19.dp), scheme.onSurfaceVariant) },
            title = { Text("设为录音整理默认模型", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp)) },
            subtitle = {
                Text(
                    "离线录音整理将优先按需载入此模型",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                )
            },
            trailing = { InfinitySwitch(checked = false, onCheckedChange = {}) },
        )
    }

    ProtoDesktopSectionHeader("规格")
    ProtoDesktopCardGroup(footer = "点按数值可手动覆盖规格库。") {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("上下文窗口", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text("128K", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                Text("131,072", style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace), color = scheme.onSurfaceVariant)
            }
            VerticalDivider(modifier = Modifier.height(52.dp), thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.4f))
            Column(modifier = Modifier.weight(1f)) {
                Text("输出上限", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text("8K", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                Text("8,192", style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace), color = scheme.onSurfaceVariant)
            }
        }
    }
}
