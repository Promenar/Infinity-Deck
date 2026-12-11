package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Terminal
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ComposerIslandStyle
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.LocalComposerIslandStyle
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离高保真原型：`theater-chrome-polish-v1`
 *
 * 验收范围（4 项精修）：
 * 1. Header 主副标间距收紧：移除剧场多余的 1dp 间距，并在保持主标题 30–32dp / 副行 24dp 触控热区前提下，
 *    将主标题靠下对齐、副行靠上对齐，使视觉空隙从 ~10dp 收紧至精致的 ~3dp（同时呈现剧场 Header 与智能体 Header 对齐对比）。
 * 2. 剧场输入浮岛文字留白收紧：顶槽采用非对称内边距 top 9dp / bottom 7dp（严守顶部 20dp/10dp 同心角），
 *    文本区 top 留白由 16dp 降至 10dp（minHeight 42dp），消除顶槽与输入文字间 29dp 头重脚轻大空带。
 * 3. 剧场生成态移除点阵屏与光点灯带：改用极简纯文字顶条（柔和主色微点 + 单行状态 + 右置等宽计时 + 0.5dp 发丝线），
 *    保留原地检索进度展示避免消息流跳动，同时完全契合文字舞台克制气质。
 * 4. 「主角扩写人称」改单行下拉菜单：替代原 2 行 FlowRow 芯片，标准设置单行（左标题+副文，右紧凑下拉按钮）+
 *    展开态 `InfinityDropdownMenu` 展示 4 项完整文案，立省约 60dp 垂直空间。
 */

private val ProtoTheaterA20Style = ComposerIslandStyle(
    corner = 20.dp,
    sendCorner = null,
    chipCorner = 10.dp,
)

@Composable
private fun ChromePolishTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = dark,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Surface(color = MaterialTheme.colorScheme.background) {
                content()
            }
        }
    }
}

@Preview(
    name = "1. 深色 390dp：Header 紧致对齐 + 紧致文字留白 + 去点阵纯文字生成态",
    widthDp = 390,
    heightDp = 820,
    showBackground = true,
)
@Composable
internal fun TheaterChromePolishStageDarkPreview() {
    ChromePolishTheme(dark = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PolishSectionTitle(
                title = "1. Header 主副标间距对比（保触控热区 · 视觉间隙 ~3dp）",
                subtitle = "上：收紧后剧场 Header · 中：同步收紧智能体 Header · 下：原 10dp 松散对照",
                highlight = true,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProtoHeaderSample(
                    title = "极寒纪元：零下四十度",
                    tight = true,
                    isTheater = true,
                    badge = "剧场 · 新",
                )
                ProtoHeaderSample(
                    title = "Codex CLI",
                    tight = true,
                    isTheater = false,
                    badge = "智能体 · 同步",
                )
                ProtoHeaderSample(
                    title = "极寒纪元：零下四十度",
                    tight = false,
                    isTheater = true,
                    badge = "原剧场 · 对照",
                )
            }

            PolishSectionTitle(
                title = "2. 输入浮岛：顶槽 9/7dp + 文本上距 10dp（对比原 29dp 空带）",
                subtitle = "保留顶部 20dp/10dp 同心外角与右下圆形发送/队列键，上下留白对称",
                highlight = true,
            )
            ProtoTightTheaterComposer(
                isGenerating = false,
                tightTextArea = true,
                statusText = "",
                clockText = "",
            )

            PolishSectionTitle(
                title = "3. 生成态：移除点阵屏与光点灯带，改极简纯文字顶条",
                subtitle = "柔和脉动微点 + 单行阶段状态 + 右置等宽计时 + 0.5dp 发丝线",
                highlight = true,
            )
            ProtoTightTheaterComposer(
                isGenerating = true,
                tightTextArea = true,
                statusText = "正在检索世界书与记忆…",
                clockText = "0:04",
            )
        }
    }
}

@Preview(
    name = "2. 深色 356dp 检视器：主角扩写人称单行下拉设置与展开菜单",
    widthDp = 356,
    heightDp = 790,
    showBackground = true,
)
@Composable
internal fun TheaterChromePolishPovDropdownDarkPreview() {
    ChromePolishTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PolishSectionTitle(
                title = "4. 主角扩写人称：单行下拉菜单（替代原 2 行芯片）",
                subtitle = "与上方模型选择器同语言，单行紧凑展示并支持任意长度主角名",
                highlight = true,
            )

            Text(
                text = "主角指令扩写与篇幅引导",
                style = InfinityTypography.labelLarge,
                color = scheme.primary,
                fontWeight = FontWeight.Medium,
            )

            BettboxListGroup {
                ProtoPovDropdownSettingRow(
                    selectedLabel = "自动跟随",
                    helperText = "沿用开场白与最近正文的叙述人称",
                )
                InfinityGroupDivider()
                ProtoSliderRowSample(
                    title = "主角扩写期望字数",
                    valueText = "约 120 字",
                    progress = 0.12f,
                    description = "软引导篇幅，凝练刻画主角言行",
                )
                InfinityGroupDivider()
                ProtoSliderRowSample(
                    title = "角色发言期望字数上限",
                    valueText = "不限",
                    progress = 0f,
                    description = null,
                )
            }

            PolishSectionTitle(
                title = "下拉菜单展开态（InfinityDropdownMenu）",
                subtitle = "4 项完整人称说明清晰呈现，不占常态卡片高度",
                highlight = false,
            )

            ProtoDropdownMenuCard(
                items = listOf(
                    Triple("自动跟随", "沿用开场白与最近正文人称", true),
                    Triple("第一人称「我」", "以「我」叙述主角动作与心理", false),
                    Triple("第二人称「你」", "以「你」沉浸式叙述主角", false),
                    Triple("第三人称「陈默」", "以主角名叙述，与旁白同体", false),
                ),
            )
        }
    }
}

@Preview(
    name = "3. 浅色云白 360dp × 1.15x：窄屏大字号全套验收",
    widthDp = 360,
    heightDp = 760,
    fontScale = 1.15f,
    showBackground = true,
)
@Composable
internal fun TheaterChromePolishNarrowLightPreview() {
    ChromePolishTheme(dark = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProtoHeaderSample(
                title = "极寒纪元：零下四十度",
                tight = true,
                isTheater = true,
                badge = "浅色 · 360dp",
            )

            BettboxListGroup {
                ProtoPovDropdownSettingRow(
                    selectedLabel = "第三人称「陈默」",
                    helperText = "统一以第三人称「陈默」描写主角",
                )
            }

            ProtoTightTheaterComposer(
                isGenerating = false,
                tightTextArea = true,
                statusText = "",
                clockText = "",
            )

            ProtoTightTheaterComposer(
                isGenerating = true,
                tightTextArea = true,
                statusText = "苏晚 正在回应…",
                clockText = "0:06",
            )
        }
    }
}

@Composable
private fun PolishSectionTitle(
    title: String,
    subtitle: String,
    highlight: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = InfinityTypography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) scheme.primary else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = InfinityTypography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoHeaderSample(
    title: String,
    tight: Boolean,
    isTheater: Boolean,
    badge: String,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val border = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuOpen,
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = if (tight) Arrangement.Top else Arrangement.spacedBy(1.dp),
            ) {
                if (tight) {
                    // 保持 30dp 点击热区，文字贴近底缘（仅留 2dp）让主副标视觉间隙收紧至 ~3dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 30.dp)
                            .padding(bottom = 1.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        InfinityHeaderTitle(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface,
                        )
                    }
                    // 副行保持 24dp 触控热区，内容贴近顶缘（顶部 2dp 内距）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 24.dp)
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ProtoHeaderSubtitleContent(isTheater = isTheater)
                    }
                } else {
                    // 现行对照：32dp 居中 + 1dp 间距 + 24dp 居中 -> ~10dp 视觉空隙
                    InfinityHeaderTitle(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 32.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ProtoHeaderSubtitleContent(isTheater = isTheater)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(scheme.primary.copy(alpha = if (dark) 0.14f else 0.10f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badge,
                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Icon(
                imageVector = Icons.Rounded.SpaceDashboard,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp).size(20.dp),
            )
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ProtoHeaderSubtitleContent(isTheater: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val metaStyle = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum")
    if (isTheater) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
            Text("主持人控场", style = metaStyle, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
        Text(" $InfinityMetaSeparator ", style = metaStyle, color = scheme.outline, maxLines = 1, softWrap = false)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
            Text("寒潮纪设定集", style = metaStyle, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(Icons.Rounded.Terminal, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
            Text("Linux", style = metaStyle, color = scheme.primary, maxLines = 1, softWrap = false)
        }
        Text(" $InfinityMetaSeparator ", style = metaStyle, color = scheme.outline, maxLines = 1, softWrap = false)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(Icons.Rounded.Folder, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
            Text("Personal-Archive", style = metaStyle, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun ProtoTightTheaterComposer(
    isGenerating: Boolean,
    tightTextArea: Boolean,
    statusText: String,
    clockText: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val chipShape = InfinityShapeTokens.Chip
    val deckHeaderBg = if (dark) InfinityPureWhite.copy(alpha = 0.03f) else scheme.surfaceContainerLow.copy(alpha = 0.72f)
    val deckDivider = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f)
    val neutralFill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val neutralBorder = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.50f)

    // 原型演示收紧后的文字行布局：直接用 20dp 外壳 + 10dp top / 8dp bottom（min 42dp）还原正式效果
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ProtoTheaterA20Style.corner),
        color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (isGenerating) 1.dp else 0.95.dp,
            color = scheme.primary.copy(alpha = if (isGenerating) 0.45f else 0.34f),
        ),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isGenerating) {
                // 极简纯文字生成顶条：无点阵波形、无光点灯带，柔和微点 + 单行状态 + 右置等宽计时
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(deckHeaderBg)
                        .heightIn(min = 38.dp)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                    )
                    Text(
                        text = statusText,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (clockText.isNotBlank()) {
                        Text(
                            text = clockText,
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = deckDivider)
            } else {
                // 舞台托槽：顶部保持 9dp 同心留白，底部收紧至 7dp 靠近分割线
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(deckHeaderBg)
                        .padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(chipShape)
                                .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f))
                                .border(0.75.dp, scheme.primary.copy(alpha = 0.42f), chipShape)
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                            Text("旁白", style = InfinityTypography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                        ProtoCompactActorChip("苏", "苏晚", domain.success, neutralFill, neutralBorder)
                        ProtoCompactActorChip("老", "老赵", domain.info, neutralFill, neutralBorder)
                    }
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(chipShape)
                            .background(if (dark) scheme.surfaceContainerHighest.copy(alpha = 0.75f) else scheme.surfaceContainerHigh)
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "2 在场",
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = deckDivider)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (tightTextArea) 42.dp else 48.dp)
                        .padding(
                            start = 8.dp,
                            end = 8.dp,
                            top = if (tightTextArea) 10.dp else 16.dp,
                            bottom = 8.dp,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "输入简短行动意图，或发「继续」顺延剧情…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ProtoToolPill(Icons.Rounded.Forum, "公开", active = false, chevron = true)
                        ProtoToolPill(Icons.Rounded.AutoAwesome, "指令", active = true, chevron = false)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(chipShape)
                                .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f))
                                .border(0.75.dp, scheme.primary.copy(alpha = 0.42f), chipShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }

                    Box(Modifier.height(34.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                        ContextCircularIndicator(progress = 0.24f, color = scheme.primary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow)
                            .border(0.65.dp, neutralBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.50f),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    CompositionLocalProvider(LocalComposerIslandStyle provides ProtoTheaterA20Style) {
                        GenerationStatusButton(
                            status = if (isGenerating) GenerationStatus.RECEIVING else GenerationStatus.IDLE,
                            onSend = {},
                            onStop = {},
                            onDismissError = {},
                            enabled = isGenerating,
                            isModelSelected = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoCompactActorChip(
    initial: String,
    name: String,
    accent: Color,
    fill: Color,
    border: Color,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = InfinityShapeTokens.Chip
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(fill)
            .border(0.55.dp, border, shape)
            .padding(start = 5.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (dark) 0.34f else 0.20f))
                .border(0.5.dp, accent.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = InfinityTypography.labelSmall.copy(fontSize = 10.sp, lineHeight = 10.sp),
                color = if (dark) InfinityPureWhite else accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(text = name, style = InfinityTypography.labelMedium, color = scheme.onSurface, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ProtoToolPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    chevron: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = InfinityShapeTokens.Chip
    val bg = when {
        active -> scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f)
        dark -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLow
    }
    val border = when {
        active -> scheme.primary.copy(alpha = 0.42f)
        dark -> InfinityPureWhite.copy(alpha = 0.10f)
        else -> scheme.outlineVariant.copy(alpha = 0.50f)
    }
    val fg = if (active) scheme.primary else scheme.onSurface
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .border(if (active) 0.75.dp else 0.55.dp, border, shape)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(label, style = InfinityTypography.labelMedium, color = fg, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
        if (chevron) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = fg.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ProtoPovDropdownSettingRow(
    selectedLabel: String,
    helperText: String,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val chipShape = InfinityShapeTokens.Chip
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "主角扩写人称",
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(chipShape)
                    .background(if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow)
                    .border(
                        0.65.dp,
                        if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.55f),
                        chipShape,
                    )
                    .padding(start = 10.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = selectedLabel,
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Text(
            text = helperText,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProtoSliderRowSample(
    title: String,
    valueText: String,
    progress: Float,
    description: String?,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(valueText, style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"), color = scheme.primary, maxLines = 1, softWrap = false)
        }
        InfinitySlider(
            value = progress,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
        )
        if (!description.isNullOrBlank()) {
            Text(description, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProtoDropdownMenuCard(
    items: List<Triple<String, String, Boolean>>,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest,
        border = BorderStroke(0.75.dp, if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.55f)),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            items.forEachIndexed { idx, (label, desc, selected) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) scheme.primary.copy(alpha = if (dark) 0.14f else 0.08f) else Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = label,
                            style = InfinityTypography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) scheme.primary else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = desc,
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = if (dark) InfinityPureWhite.copy(alpha = 0.06f) else scheme.outlineVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}
