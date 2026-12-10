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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 隔离高保真原型：`theater-intent-expansion-v1`
 * 验收范围：
 * 1. 深色 390dp 舞台与输入浮岛：已扩写主角气泡（折叠/展开原指令溯源）+ 正在扩写主角行动流式气泡 + 待选意图胶囊（轻点扩写推进 / 长按填入微调）+ 底栏「指令 / 正文」直切胶囊；
 * 2. 浅色 390dp 混合编辑与队列态：主角气泡双模式内联编辑（切换「改原指令重扩 / 直接改正文」）+ 同步回合双轨托盘（带 `指令`/`正文` 语义角标）+ 正文直发态输入浮岛；
 * 3. 深色 360dp × 1.15x 窄屏大字号设置页：模型与立绘（新增「主持人模型」与「指令扩写模型」）+ 主角扩写人称 4 档芯片与期望字数滑块。
 */

@Composable
private fun IntentProtoHost(
    darkTheme: Boolean,
    content: @Composable (TheaterObsidianPalette) -> Unit,
) {
    InfinityTheme(
        darkTheme = darkTheme,
        preferences = InfinityThemePreferences(
            mode = if (darkTheme) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        ),
    ) {
        val palette = rememberTheaterObsidianPalette()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.canvas)
                .padding(12.dp),
        ) {
            content(palette)
        }
    }
}

@Composable
private fun ProtoExpandedPlayerBubble(
    choiceLabel: String,
    sourceIntent: String,
    expandedProse: String,
    showIntentDetail: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // 折叠/展开原指令溯源轻胶囊
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = scheme.primary.copy(alpha = if (dark) 0.14f else 0.08f),
            border = BorderStroke(0.65.dp, scheme.primary.copy(alpha = if (dark) 0.34f else 0.24f)),
            modifier = Modifier.widthIn(max = 316.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "原指令 · $choiceLabel",
                        style = InfinityTypography.labelSmall,
                        color = scheme.primary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = if (showIntentDetail) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = scheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (showIntentDetail) {
                    Text(
                        text = sourceIntent,
                        style = InfinityTypography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 正式落库的主角剧情正文气泡（沿用 UserMessageBubble 视觉）
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
            color = if (dark) scheme.surfaceContainerHigh else scheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(0.65.dp, palette.hairline),
            modifier = Modifier.widthIn(max = 316.dp),
        ) {
            Text(
                text = expandedProse,
                style = InfinityTypography.bodyMedium.copy(lineHeight = 22.sp),
                color = scheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ProtoStreamingExpansionBubble(
    protagonistName: String,
    streamingText: String,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(end = 4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "正在扩写「$protagonistName」行动…",
                style = InfinityTypography.labelSmall,
                color = scheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
            color = if (dark) scheme.primary.copy(alpha = 0.12f) else scheme.primary.copy(alpha = 0.08f),
            border = BorderStroke(0.9.dp, scheme.primary.copy(alpha = 0.42f)),
            modifier = Modifier.widthIn(max = 316.dp),
        ) {
            Text(
                text = streamingText,
                style = InfinityTypography.bodyMedium.copy(lineHeight = 22.sp),
                color = scheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ProtoComposerChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showArrow: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val fill = when {
        selected -> scheme.primary.copy(alpha = if (dark) 0.20f else 0.12f)
        dark -> InfinityPureWhite.copy(alpha = 0.07f)
        else -> scheme.surfaceContainerHighest.copy(alpha = 0.72f)
    }
    val border = when {
        selected -> scheme.primary.copy(alpha = 0.50f)
        dark -> InfinityPureWhite.copy(alpha = 0.12f)
        else -> scheme.outlineVariant.copy(alpha = 0.55f)
    }
    val tint = if (selected) scheme.primary else scheme.onSurfaceVariant
    Surface(
        shape = CircleShape,
        color = fill,
        border = BorderStroke(0.75.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = InfinityTypography.labelMedium,
                color = if (selected) scheme.primary else scheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
            if (showArrow) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun ProtoComposerIsland(
    intentMode: Boolean,
    placeholder: String,
    queuedCount: Int,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = if (dark) InfinityObsidianGlassTint.copy(alpha = 0.92f) else InfinityPureWhite,
        border = BorderStroke(
            0.9.dp,
            if (intentMode) scheme.primary.copy(alpha = 0.34f) else palette.hairline,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = placeholder,
                style = InfinityTypography.bodyMedium,
                color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProtoComposerChip(
                        icon = Icons.Rounded.Forum,
                        label = "公开",
                        selected = false,
                        showArrow = true,
                    )
                    ProtoComposerChip(
                        icon = if (intentMode) Icons.Rounded.AutoAwesome else Icons.Rounded.EditNote,
                        label = if (intentMode) "指令" else "正文",
                        selected = intentMode,
                        showArrow = false,
                    )
                    ProtoComposerChip(
                        icon = Icons.Rounded.PhotoLibrary,
                        label = "映影",
                        selected = false,
                        showArrow = true,
                    )
                }
                Spacer(Modifier.width(6.dp))
                // 上下文圆环占位
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(2.dp, scheme.primary.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "6%",
                        style = InfinityTypography.labelSmall.copy(fontSize = 9.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.surfaceContainerHighest)
                        .border(0.75.dp, palette.hairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (queuedCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(scheme.inverseSurface)
                                .border(1.2.dp, scheme.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = queuedCount.toString(),
                                style = InfinityTypography.labelSmall.copy(fontSize = 9.5.sp),
                                color = scheme.inverseOnSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "1_Dark_Stage_Intent_Mode_390dp",
    widthDp = 390,
    showBackground = true,
)
@Composable
fun TheaterIntentExpansionStageDarkPreview() {
    IntentProtoHost(darkTheme = true) { palette ->
        val scheme = MaterialTheme.colorScheme
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProtoExpandedPlayerBubble(
                choiceLabel = "试探苏晚明天安排",
                sourceIntent = "借端热水的动作自然开口，旁敲侧击问她明天请假后打算去哪，绝不提末世和随身空间。",
                expandedProse = "你顺手把烧水壶提起来，给苏晚面前的马克杯添了半杯热水，热气顺着瓷壁散开。“明天既然请了假，打算在屋里补觉，还是回趟老家？”你语气放得很平，目光只落在她袖口沾着的一点面粉上。",
                showIntentDetail = true,
                palette = palette,
            )

            ProtoStreamingExpansionBubble(
                protagonistName = "陈默",
                streamingText = "你起身走到玄关，不动声色地把防盗链扣回原位，手指顺着门缝试了试外头灌进来的冷风……",
            )

            // 待选意图胶囊条（保持单行零额外占高；轻点扩写推进，长按填入输入框微调）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("趁机检查窗户密封", "下楼去五金店买发电机", "问苏晚老家囤粮情况").forEach { label ->
                    Surface(
                        shape = CircleShape,
                        color = InfinityObsidianGlassTint.copy(alpha = 0.88f),
                        border = BorderStroke(0.65.dp, InfinityPureWhite.copy(alpha = 0.14f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = label,
                                style = InfinityTypography.labelMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 舞台角色条
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("旁白" to Icons.Rounded.Campaign, "苏晚" to null, "老赵" to null).forEach { (name, icon) ->
                    Surface(
                        shape = CircleShape,
                        color = InfinityObsidianGlassTint.copy(alpha = 0.84f),
                        border = BorderStroke(0.65.dp, palette.hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (icon != null) {
                                Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = name,
                                style = InfinityTypography.labelMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            ProtoComposerIsland(
                intentMode = true,
                placeholder = "输入简短行动意图，或发「继续」顺延剧情…",
                queuedCount = 0,
                palette = palette,
            )
        }
    }
}

@Preview(
    name = "2_Light_InlineEdit_And_SyncQueue_390dp",
    widthDp = 390,
    showBackground = true,
)
@Composable
fun TheaterIntentExpansionEditAndQueueLightPreview() {
    IntentProtoHost(darkTheme = false) { palette ->
        val scheme = MaterialTheme.colorScheme
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 主角消息双模式原位内联编辑卡
            Surface(
                shape = InfinityShapeTokens.ListGroup,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.40f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "编辑主角发言并开启新分支",
                            style = InfinityTypography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfinityFilterChip(
                            selected = true,
                            onClick = {},
                            label = { Text("改原指令重扩", maxLines = 1, softWrap = false) },
                            leadingIcon = {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                        )
                        InfinityFilterChip(
                            selected = false,
                            onClick = {},
                            label = { Text("直接改正文", maxLines = 1, softWrap = false) },
                            leadingIcon = {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                        )
                    }
                    Surface(
                        shape = InfinityShapeTokens.Field,
                        color = scheme.surfaceContainerLowest,
                        border = BorderStroke(0.65.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "顺手把阳台门反锁，同时试探问苏晚明天请假后打算去哪，语气自然别露馅。",
                            style = InfinityTypography.bodyMedium.copy(lineHeight = 21.sp),
                            color = scheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                    Text(
                        text = "提交后将按新指令流式重新扩写主角正文，并从本条开启新分支。",
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        InfinityButton(
                            text = "取消",
                            onClick = {},
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Compact,
                        )
                        InfinityButton(
                            text = "重扩并推进",
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.AutoAwesome,
                        )
                    }
                }
            }

            // 同步队列暂存条（携带 指令 / 正文 模式标记）
            Surface(
                shape = InfinityShapeTokens.Large,
                color = InfinityPureWhite,
                border = BorderStroke(0.75.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "本回合待同步 2 项",
                            style = InfinityTypography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityButton(
                            text = "管理",
                            onClick = {},
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Tune,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ProtoQueuedTrackChip(
                            channelLabel = "公开",
                            modeLabel = "指令",
                            isIntent = true,
                            preview = "检查门锁并提醒苏晚关窗",
                            palette = palette,
                        )
                        ProtoQueuedTrackChip(
                            channelLabel = "私聊·苏晚",
                            modeLabel = "正文",
                            isIntent = false,
                            preview = "“别慌，晚上八点前别开门。”",
                            palette = palette,
                        )
                    }
                }
            }

            ProtoComposerIsland(
                intentMode = false,
                placeholder = "向全场发言（正文模式将原样直发）…",
                queuedCount = 2,
                palette = palette,
            )
        }
    }
}

@Composable
private fun ProtoQueuedTrackChip(
    channelLabel: String,
    modeLabel: String,
    isIntent: Boolean,
    preview: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.65.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (isIntent) scheme.primary.copy(alpha = 0.12f) else scheme.surfaceContainerHighest,
            ) {
                Text(
                    text = "$channelLabel · $modeLabel",
                    style = InfinityTypography.labelSmall.copy(fontSize = 10.5.sp),
                    color = if (isIntent) scheme.primary else scheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            Text(
                text = preview,
                style = InfinityTypography.bodySmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 128.dp),
            )
            Icon(Icons.Rounded.Close, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(
    name = "3_Dark_RoomSettings_Models_And_Intent_360dp_115x",
    widthDp = 360,
    fontScale = 1.15f,
    showBackground = true,
)
@Composable
fun TheaterIntentExpansionSettingsNarrowPreview() {
    IntentProtoHost(darkTheme = true) { _ ->
        val scheme = MaterialTheme.colorScheme
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "模型与立绘",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            BettboxListGroup {
                ProtoSettingSelectRow(
                    icon = Icons.Rounded.SmartToy,
                    title = "房间默认对话模型",
                    subtitle = "角色发言与其余阶段的默认模型",
                    value = "DeepSeek V4.1",
                )
                InfinityGroupDivider()
                ProtoSettingSelectRow(
                    icon = Icons.Rounded.Psychology,
                    title = "主持人模型",
                    subtitle = "幕后调度、暗骰与状态结算逻辑推理",
                    value = "DeepSeek R1",
                    accentValue = true,
                )
                InfinityGroupDivider()
                ProtoSettingSelectRow(
                    icon = Icons.Rounded.Campaign,
                    title = "旁白模型",
                    subtitle = "公开环境描写与剧情推进",
                    value = "跟随房间默认模型",
                )
                InfinityGroupDivider()
                ProtoSettingSelectRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "指令扩写模型",
                    subtitle = "将简短意图扩写为主角剧情正文",
                    value = "跟随房间默认模型",
                )
                InfinityGroupDivider()
                ProtoSettingSelectRow(
                    icon = Icons.Rounded.Wallpaper,
                    title = "角色立绘显示",
                    subtitle = null,
                    value = "卡片映影",
                )
            }

            Text(
                text = "主角指令扩写与篇幅引导",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            BettboxListGroup {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "主角扩写人称",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            "自动跟随" to true,
                            "第一人称「我」" to false,
                            "第二人称「你」" to false,
                            "第三人称「陈默」" to false,
                        ).forEach { (label, selected) ->
                            InfinityFilterChip(
                                selected = selected,
                                onClick = {},
                                label = { Text(label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    Text(
                        text = "自动模式将沿用房间已有开场白与最近正文的叙述人称。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                InfinityGroupDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "主角指令扩写期望字数",
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "约 120 字",
                            style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    InfinitySlider(
                        value = 120f,
                        onValueChange = {},
                        valueRange = 0f..1000f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "不限制",
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "1000 字",
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "软约束篇幅，凝练刻画主角言行与心理，不抢占 NPC 回应与旁白篇幅。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoSettingSelectRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    value: String,
    accentValue: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (accentValue) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                fontWeight = FontWeight.Medium,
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
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = if (accentValue) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp),
        )
    }
}
