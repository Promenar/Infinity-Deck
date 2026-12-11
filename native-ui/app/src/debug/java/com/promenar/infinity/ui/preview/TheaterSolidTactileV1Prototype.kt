package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tune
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
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离高保真原型：`theater-solid-tactile-v1`
 *
 * 验收范围（全面替代薄空心网页椭圆，统一回归 Infinity Deck 厚实黑曜石软方砖体系并清零硬裁切）：
 * 1. 深色展开内屏三栏分栏（760dp 宽，左舞台 372dp + 右检视器 356dp）：
 *    - 气泡顶部一体化内嵌「原指令」槽（与气泡等宽、无左悬突出）+ 降噪无白边「世界书·记忆·图谱」微底行；
 *    - 待执行动作升级为 12dp 实底黑曜石 L2「指令卡片砖」（左置强调竖条 + 36dp 扎实高度）；
 *    - 舞台角色条收进输入浮岛顶部「一体化舞台托槽」（32dp 10dp 软方实底芯片 + 0.5dp 发丝线，杜绝压字穿帮）；
 *    - 窄栏自适应底栏（`融景` 收拢为 36dp 有界图标钮，单行省略占位提示，6 控件零挤压）；
 *    - 右侧状态面板顶栏改用紧凑双态 `InfinitySegmentedControl`（玩家 | 导演）与下方 `InfinityFilterChip` 语言一致；
 *    - 右侧检视器底栏生成态容纳防误触锁屏按钮 `🔒` 时 4 页签零裁切。
 * 2. 浅色外屏 390dp（云白体系）：
 *    - 展开态内嵌「原指令」槽（标题不再重复截断正文，展开即完整展示原指令）；
 *    - 私聊态一体化舞台托槽（主持人/苏晚/老赵 + 右侧「世界结算」10dp 实底软方）；
 *    - 演员卡厚实形态样本（6dp 无描边纯色微染小方标 `NPC` + 去框化模型元信息行）。
 * 3. 深色 360dp × 1.15x 窄屏大字号：
 *    - 自适应内容高度「同步回合编排」底抽屉（消除底部半屏空腹黑洞），卡片通道改用单轨 `InfinitySegmentedControl`；
 *    - 扁平化模型跟随副文（`跟随房间 · Qwen3.8 Flash Next`，消除双层括号）。
 */

@Composable
private fun SolidTactilePrototypeTheme(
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
    name = "1. 深色展开三栏：厚实软方砖舞台 + 一体化托槽 + 生成态检视器",
    widthDp = 760,
    heightDp = 880,
    showBackground = true,
)
@Composable
internal fun TheaterSolidTactileInnerSplitDarkPreview() {
    SolidTactilePrototypeTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        val palette = rememberTheaterObsidianPalette()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 左栏：模拟展开内屏三栏下的窄舞台（~372dp）
            Column(
                modifier = Modifier
                    .weight(1.04f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProtoStageTagHeader("极寒纪元（测试房）", "主持人控场 · 寒潮纪设定集")

                    // 1. 内嵌式「原指令」主角气泡（折叠态，与气泡完全等宽，零左悬突出）
                    ProtoAttachedIntentUserBubble(
                        choiceLabel = "去仓库盘货",
                        sourceIntent = "把苏晚安顿在屋里，立刻去东区仓库看车队、库存与货运单，判断柴油和厢货能否优先上手。",
                        prose = "你把汤杯推到桌里侧，低声说：“你先待屋里，别乱开门。”自己取下棉服和钥匙，顺手拨通老赵电话，先要昨夜交班单与柴油库存。",
                        expanded = false,
                    )

                    // 2. NPC 回复 + 降噪微底检索行（无刺眼白描边椭圆）
                    ProtoNpcReplyWithQuietMeta(
                        initial = "苏",
                        name = "苏晚",
                        accent = MaterialTheme.infinityDomainColors.success,
                        metaText = "世界书 7 · 记忆 1 · 图谱 2",
                        body = "“不是吧哥，你这屋比我还冷——降压供暖，我手机都被推送炸了！”她把关东煮往桌上一搁，“先喝，凉了就腥了。”",
                        time = "11:22",
                    )
                }

                // 底部操作区：厚实指令卡片砖 + 一体化舞台托槽输入浮岛
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // 厚实 12dp 实底指令卡片砖（与下方角色软方砖形成清晰形态区隔）
                    ProtoActionTilesRow(
                        labels = listOf("先喝汤暖身", "去仓库盘货", "找陆蔓谈柴油"),
                    )

                    // 一体化舞台托槽输入浮岛（无透明椭圆浮压正文，窄栏底栏融景自动收拢为图标钮）
                    ProtoDockedDeckComposerIsland(
                        isPrivate = false,
                        compactToolbar = true,
                        placeholder = "输入简短行动意图，或发「继续」顺延…",
                        cast = listOf(
                            ProtoCastItem("苏", "苏晚", MaterialTheme.infinityDomainColors.success, selected = false),
                            ProtoCastItem("老", "老赵", MaterialTheme.infinityDomainColors.info, selected = false),
                        ),
                    )
                }
            }

            // 右栏：模拟展开内屏右侧固定检视器（~356dp，生成态含防误触锁屏按钮零裁切）
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(20.dp),
                color = palette.chrome,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.fillMaxHeight()) {
                    // 状态面板头部：紧凑双态分段切块（玩家 | 导演），彻底替代空心椭圆
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "状态面板",
                            style = InfinityTypography.titleSmall,
                            color = scheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment(value = false, label = "玩家"),
                                InfinitySegment(value = true, label = "导演"),
                            ),
                            selected = false,
                            onSelect = {},
                            compact = true,
                            fillWidth = true,
                            modifier = Modifier.width(124.dp),
                        )
                    }

                    // 筛选芯片行（与上方软方语言完全呼应）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("全部" to true, "世界公开" to false, "主角" to false, "苏晚" to false).forEach { (label, sel) ->
                            InfinityFilterChip(
                                selected = sel,
                                onClick = {},
                                label = { Text(label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 状态卡示例
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.card,
                            border = BorderStroke(0.5.dp, palette.hairline),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(scheme.primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Column {
                                        Text("极寒倒计时", style = InfinityTypography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("全员可见的客观环境", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                                ProtoStateKvRow("倒计时", "T-7 天 06:50")
                                ProtoStateKvRow("地点", "城东老小区 · 602")
                                ProtoStateKvRow("气温", "-2℃（室外）")
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = palette.card,
                            border = BorderStroke(0.5.dp, palette.hairline),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(scheme.primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Column {
                                        Text("主角面板 (陈默)", style = InfinityTypography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("仅主角与主持人可见", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                                ProtoStateKvRow("现金", "86,000")
                                ProtoStateKvRow("随身空间", "0 / 1000 m³")
                                ProtoMeterBar("体力", 100, 100)
                                ProtoMeterBar("食物", 10, 100)
                            }
                        }
                    }

                    // 检视器底栏（生成态同时显示 4 页签 + 🔒 + ↗ + >>，零裁切！）
                    HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                    ProtoInspectorBottomBarGenerating()
                }
            }
        }
    }
}

@Preview(
    name = "2. 浅色外屏 390dp：展开原指令槽 + 私聊一体化托槽 + 演员卡厚实微标",
    widthDp = 390,
    heightDp = 860,
    showBackground = true,
)
@Composable
internal fun TheaterSolidTactileOuterLightPreview() {
    SolidTactilePrototypeTheme(dark = false) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "浅色外屏：展开态原指令（零重复）· 私聊托槽 · 演员卡去椭圆",
                style = InfinityTypography.labelMedium,
                color = scheme.onSurfaceVariant,
            )

            // 1. 展开态内嵌「原指令」槽：标题行仅保留「原指令 · 标签」，正文区展开完整原指令，绝不重复同一句话
            ProtoAttachedIntentUserBubble(
                choiceLabel = "去仓库盘货",
                sourceIntent = "把苏晚安顿在屋里，立刻去东区仓库看车队、库存与货运单，判断柴油和厢货能否优先上手。",
                prose = "你把汤杯推到桌里侧，低声说：“你先待屋里，别乱开门。”自己取下棉服和钥匙，顺手拨通老赵电话，先要昨夜交班单与柴油库存。",
                expanded = true,
            )

            // 2. 演员卡重构样本：6dp 无描边实色微染标 + 去框化模型信息行 + 标准 InfinityButton
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(domain.success.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "苏",
                                style = InfinityTypography.titleSmall,
                                color = domain.success,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "苏晚",
                                    style = InfinityTypography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                )
                                // 6dp 无描边纯色微染方标（取代空心小椭圆）
                                ProtoTonalTag("NPC", domain.success)
                                ProtoTonalTag("在场", scheme.primary)
                            }
                            // 去框化模型元信息行 + 扁平化副文（消除嵌套圆框与双层括号）
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SmartToy,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "跟随房间 · Qwen3.8 Flash Next",
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.DirectionsWalk, null, Modifier.size(15.dp))
                            Text("设为暂离", maxLines = 1, softWrap = false)
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("模型 / 人设", maxLines = 1, softWrap = false)
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.DestructiveSurface,
                            size = InfinityButtonSize.Compact,
                        ) {
                            Text("退场", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // 3. 浅色 390dp 私聊一体化舞台托槽（宽屏完整展示 融景 ▾，内部全软方实底芯片）
            ProtoDockedDeckComposerIsland(
                isPrivate = true,
                compactToolbar = false,
                placeholder = "向苏晚私聊行动意图…",
                cast = listOf(
                    ProtoCastItem("主", "主持人", scheme.tertiary, selected = false),
                    ProtoCastItem("苏", "苏晚", domain.success, selected = true),
                    ProtoCastItem("老", "老赵", domain.info, selected = false),
                ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(
    name = "3. 深色 360dp×1.15x：自适应同步编排抽屉 + 扁平化模型副文",
    widthDp = 360,
    heightDp = 780,
    fontScale = 1.15f,
    showBackground = true,
)
@Composable
internal fun TheaterSolidTactileSyncSheetLargeFontPreview() {
    SolidTactilePrototypeTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        val palette = rememberTheaterObsidianPalette()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. 自适应内容高度同步编排弹层（紧裹 2 条轨道，彻底消除底部半屏空黑洞）
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = palette.chrome,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("同步回合编排", style = InfinityTypography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("同一刻发出，按可见范围隔离", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                        ) {
                            Text("+ 新增", maxLines = 1, softWrap = false)
                        }
                    }

                    // 轨道 #1：单轨分段通道 + 软方收件人与指令开关（告别 8 枚碎椭圆！）
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.card,
                        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                InfinitySegmentedControl(
                                    segments = listOf(
                                        InfinitySegment("PUBLIC", "公开"),
                                        InfinitySegment("PRIVATE", "私聊"),
                                        InfinitySegment("NARRATOR", "旁白"),
                                    ),
                                    selected = "PRIVATE",
                                    onSelect = {},
                                    compact = true,
                                    fillWidth = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(scheme.error.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, null, tint = scheme.error, modifier = Modifier.size(16.dp))
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                InfinityFilterChip(
                                    selected = true,
                                    onClick = {},
                                    leadingIcon = { Icon(Icons.Rounded.Lock, null, Modifier.size(13.dp)) },
                                    label = { Text("苏晚", maxLines = 1, softWrap = false) },
                                )
                                InfinityFilterChip(
                                    selected = false,
                                    onClick = {},
                                    label = { Text("老赵", maxLines = 1, softWrap = false) },
                                )
                                InfinityFilterChip(
                                    selected = true,
                                    onClick = {},
                                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(13.dp)) },
                                    label = { Text("指令扩写", maxLines = 1, softWrap = false) },
                                )
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = scheme.surfaceContainerLowest.copy(alpha = 0.65f),
                                border = BorderStroke(0.5.dp, palette.hairline),
                            ) {
                                Text(
                                    text = "低声提醒苏晚，趁还没停水先把家里容器接满",
                                    style = InfinityTypography.bodySmall,
                                    color = scheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    // 底部双按钮紧贴内容，零空腹黑洞
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.weight(0.9f),
                        ) {
                            Text("清空队列", maxLines = 1, softWrap = false)
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.weight(1.3f),
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, null, Modifier.size(16.dp))
                            Text("同步发送 (2)", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // 2. 扁平化模型副文预览（单层表达，告别「跟随房间（跟随剧场默认（模型））」嵌套括号）
            Text(
                text = "本房通用模型（副文去嵌套括号）",
                style = InfinityTypography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.Medium,
            )
            BettboxListGroup {
                ProtoFlatModelRow(
                    icon = Icons.Rounded.SmartToy,
                    title = "房间聊天模型",
                    subtitle = "跟随剧场默认 · Qwen3.8 Flash Next",
                )
                InfinityGroupDivider()
                ProtoFlatModelRow(
                    icon = Icons.Rounded.Psychology,
                    title = "主持人模型",
                    subtitle = "跟随房间 · Qwen3.8 Flash Next",
                )
                InfinityGroupDivider()
                ProtoFlatModelRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "指令扩写模型",
                    subtitle = "跟随房间 · Qwen3.8 Flash Next",
                )
            }
        }
    }
}

// =================================================================================================
// 原型私有原子件
// =================================================================================================

private data class ProtoCastItem(
    val initial: String,
    val name: String,
    val accent: Color,
    val selected: Boolean,
)

@Composable
private fun ProtoStageTagHeader(title: String, subtitle: String) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = InfinityTypography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProtoAttachedIntentUserBubble(
    choiceLabel: String?,
    sourceIntent: String,
    prose: String,
    expanded: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val bubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    val bubbleBg = if (dark) scheme.surfaceContainerHigh else scheme.primaryContainer.copy(alpha = 0.55f)
    val stripBg = if (dark) scheme.primary.copy(alpha = 0.11f) else scheme.primary.copy(alpha = 0.08f)
    val divider = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f)

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = bubbleShape,
            color = bubbleBg,
            border = BorderStroke(0.5.dp, divider),
        ) {
            Column {
                // 内嵌顶部原指令槽：与气泡严丝合缝等宽，展开时不重复截断文本
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(stripBg)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = if (expanded && choiceLabel == null) {
                                "原指令"
                            } else if (choiceLabel != null) {
                                "原指令 · $choiceLabel"
                            } else {
                                "原指令 · $sourceIntent"
                            },
                            style = InfinityTypography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = scheme.primary.copy(alpha = 0.85f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (expanded) {
                        Text(
                            text = sourceIntent,
                            style = InfinityTypography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = divider)
                Text(
                    text = prose,
                    style = InfinityTypography.bodyMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoNpcReplyWithQuietMeta(
    initial: String,
    name: String,
    accent: Color,
    metaText: String,
    body: String,
    time: String,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(initial, style = InfinityTypography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
            }
            Text(name, style = InfinityTypography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            Spacer(Modifier.weight(1f))
            // 降噪无白边 8dp 微底元数据行（替代刺眼空心白边椭圆）
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (dark) scheme.surfaceContainerHigh.copy(alpha = 0.72f)
                        else scheme.surfaceContainerLow,
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.infinityDomainColors.success))
                Text(metaText, style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
            }
        }
        Text(body, style = InfinityTypography.bodyMedium, color = scheme.onSurface)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(time, style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun ProtoActionTilesRow(labels: List<String>) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val tileFill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val tileBorder = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.55f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEach { label ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tileFill,
                border = BorderStroke(0.75.dp, tileBorder),
            ) {
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .padding(start = 6.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(scheme.primary.copy(alpha = 0.85f)),
                    )
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = label,
                        style = InfinityTypography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoDockedDeckComposerIsland(
    isPrivate: Boolean,
    compactToolbar: Boolean,
    placeholder: String,
    cast: List<ProtoCastItem>,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val palette = rememberTheaterObsidianPalette()
    val islandBg = if (dark) palette.chrome else scheme.surfaceContainerLowest
    val islandBorder = if (isPrivate) {
        BorderStroke(1.2.dp, scheme.primary.copy(alpha = 0.50f))
    } else {
        BorderStroke(1.dp, if (dark) InfinityPureWhite.copy(alpha = 0.13f) else scheme.outlineVariant.copy(alpha = 0.65f))
    }
    val deckHeaderBg = if (dark) InfinityPureWhite.copy(alpha = 0.03f) else scheme.surfaceContainerLow.copy(alpha = 0.72f)
    val softChipFill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val softChipBorder = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.50f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = islandBg,
        border = islandBorder,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 顶部一体化舞台托槽：与输入框共用同一厚实实体底座，永不浮压滚动正文
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(deckHeaderBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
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
                    if (!isPrivate) {
                        // 旁白：厚实 10dp 软方主色微染块
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(InfinityShapeTokens.Chip)
                                .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f))
                                .border(0.75.dp, scheme.primary.copy(alpha = 0.42f), InfinityShapeTokens.Chip)
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.Campaign, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                            Text(
                                text = "旁白",
                                style = InfinityTypography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    cast.forEach { item ->
                        val chipBg = if (item.selected) {
                            scheme.primary.copy(alpha = if (dark) 0.20f else 0.12f)
                        } else {
                            softChipFill
                        }
                        val chipBorder = if (item.selected) {
                            scheme.primary.copy(alpha = 0.48f)
                        } else {
                            softChipBorder
                        }
                        val fg = if (item.selected) scheme.primary else scheme.onSurface
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(InfinityShapeTokens.Chip)
                                .background(chipBg)
                                .border(if (item.selected) 0.75.dp else 0.55.dp, chipBorder, InfinityShapeTokens.Chip)
                                .padding(start = 5.dp, end = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(item.accent.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.initial,
                                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                                    color = item.accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (item.selected && isPrivate) {
                                Icon(Icons.Rounded.Lock, null, tint = fg, modifier = Modifier.size(11.dp))
                            }
                            Text(
                                text = item.name,
                                style = InfinityTypography.labelMedium,
                                fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = fg,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                if (isPrivate) {
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(InfinityShapeTokens.Chip)
                            .background(softChipFill)
                            .border(0.55.dp, softChipBorder, InfinityShapeTokens.Chip)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                        Text("世界结算", style = InfinityTypography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) scheme.surfaceContainerHighest.copy(alpha = 0.75f) else scheme.surfaceContainerHigh)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${cast.size} 在场",
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)

            // 严格单行省略占位提示（杜绝折两行孤字）
            Text(
                text = placeholder,
                style = InfinityTypography.bodyMedium,
                color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )

            // 底部工具栏：窄三栏下 `融景` 自适应收拢为 36dp 图标钮，6 控件零挤压重叠
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProtoToolbarControl(
                    icon = if (isPrivate) Icons.Rounded.Lock else Icons.Rounded.Forum,
                    label = if (isPrivate) "私聊" else "公开",
                    trailingChevron = true,
                    active = isPrivate,
                )
                ProtoToolbarControl(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "指令",
                    trailingChevron = false,
                    active = true,
                )
                if (compactToolbar) {
                    // 窄三栏紧凑图标按钮（保持 36dp 扎实方圆实体边界，彻底消除半字裁切）
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(softChipFill)
                            .border(0.55.dp, softChipBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                } else {
                    ProtoToolbarControl(
                        icon = Icons.Rounded.PhotoLibrary,
                        label = "融景",
                        trailingChevron = true,
                        active = false,
                    )
                }
                Spacer(Modifier.weight(1f))
                // 上下文圆环
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .border(2.dp, scheme.outlineVariant.copy(alpha = 0.55f), CircleShape),
                )
                // +队列 按钮
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(softChipFill)
                        .border(0.55.dp, softChipBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                }
                // 发送主按钮
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ArrowUpward, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ProtoToolbarControl(
    icon: ImageVector,
    label: String,
    trailingChevron: Boolean,
    active: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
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
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(if (active) 0.75.dp else 0.55.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp))
        Text(label, style = InfinityTypography.labelMedium, fontWeight = FontWeight.Medium, color = fg, maxLines = 1, softWrap = false)
        if (trailingChevron) {
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = fg.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ProtoInspectorBottomBarGenerating() {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // 4 个页签在生成态紧凑布局：当前激活页签显示图标+文字（10dp 软方实底），其余 3 页签以 36dp 图标位稳稳落位，零腰斩
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (dark) scheme.surfaceContainerHigh else scheme.primaryContainer.copy(alpha = 0.5f))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Rounded.Dashboard, null, tint = scheme.onSurface, modifier = Modifier.size(17.dp))
            Text("状态", style = InfinityTypography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        listOf(Icons.Rounded.Groups, Icons.Rounded.Hub, Icons.Rounded.Tune).forEach { ic ->
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(ic, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .width(1.dp)
                .height(18.dp)
                .background(scheme.outlineVariant.copy(alpha = 0.45f)),
        )
        // 生成态防误触锁屏 + 加宽 + 收起，全部 34dp 紧排不挤爆设置图标
        listOf(Icons.Rounded.Lock, Icons.Rounded.OpenInFull, Icons.Rounded.KeyboardDoubleArrowRight).forEach { ic ->
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Icon(ic, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun ProtoTonalTag(text: String, accent: Color) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = if (dark) 0.16f else 0.11f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = InfinityTypography.labelSmall.copy(fontSize = 11.sp),
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ProtoStateKvRow(key: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(key, style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
        Text(value, style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurface, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ProtoMeterBar(label: String, current: Int, max: Int) {
    val scheme = MaterialTheme.colorScheme
    val ratio = (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
            Text(
                text = "$current / $max",
                style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(scheme.outlineVariant.copy(alpha = 0.25f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(scheme.primary),
            )
        }
    }
}

@Composable
private fun ProtoFlatModelRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = InfinityTypography.titleSmall, color = scheme.onSurface, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
    }
}
