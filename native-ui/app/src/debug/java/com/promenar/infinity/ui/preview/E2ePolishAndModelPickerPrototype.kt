package com.promenar.infinity.ui.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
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
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.ModelCapabilityBadge
import com.promenar.infinity.ui.common.ModelCapabilityBadges
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityObsidianMenuSelected
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 原型版本：e2e-polish-model-picker-v1
 * 涵盖：全站模型选择器统一为提供商模型管理行样式、剧场模型选择器对齐、
 * 剧场正文复用对话 MarkdownText 与真实分支序号、剧场角色/世界书严格等高与单行防截断标签、
 * 以及状态面板「添加字段」弹窗全中文化。
 */
private data class ProtoModelRowData(
    val displayName: String,
    val remoteModelId: String,
    val providerName: String,
    val typeLabel: String,
    val isReasoning: Boolean,
    val isSpeech: Boolean = false,
    val contextLabel: String?,
    val capabilities: List<ModelCapabilityBadge>,
    val selected: Boolean = false,
)

private val ProtoSampleModels = listOf(
    ProtoModelRowData(
        displayName = "DeepSeek V4.1 Flash 1017",
        remoteModelId = "deepseek-v4.1-flash",
        providerName = "NEWAPI",
        typeLabel = "推理",
        isReasoning = true,
        contextLabel = "1M",
        capabilities = listOf(
            ModelCapabilityBadge(Icons.Rounded.Build, "工具"),
            ModelCapabilityBadge(Icons.Rounded.Visibility, "视觉"),
            ModelCapabilityBadge(Icons.Rounded.DataObject, "结构化"),
            ModelCapabilityBadge(Icons.Rounded.Cached, "缓存"),
        ),
        selected = true,
    ),
    ProtoModelRowData(
        displayName = "Claude Haiku 5.5",
        remoteModelId = "claude-haiku-5-5",
        providerName = "OpenRouter",
        typeLabel = "推理",
        isReasoning = true,
        contextLabel = "1M",
        capabilities = listOf(
            ModelCapabilityBadge(Icons.Rounded.Build, "工具"),
            ModelCapabilityBadge(Icons.Rounded.Visibility, "视觉"),
            ModelCapabilityBadge(Icons.Rounded.Language, "联网"),
            ModelCapabilityBadge(Icons.Rounded.DataObject, "结构化"),
            ModelCapabilityBadge(Icons.Rounded.Cached, "缓存"),
            ModelCapabilityBadge(Icons.Rounded.Mic, "音频"),
        ),
    ),
    ProtoModelRowData(
        displayName = "Gemini 4 Argon",
        remoteModelId = "gemini-4-argon",
        providerName = "Gemini",
        typeLabel = "推理",
        isReasoning = true,
        contextLabel = "1M",
        capabilities = listOf(
            ModelCapabilityBadge(Icons.Rounded.Build, "工具"),
            ModelCapabilityBadge(Icons.Rounded.Visibility, "视觉"),
            ModelCapabilityBadge(Icons.Rounded.Language, "联网"),
            ModelCapabilityBadge(Icons.Rounded.Mic, "音频"),
            ModelCapabilityBadge(Icons.Rounded.Videocam, "视频"),
            ModelCapabilityBadge(Icons.Rounded.DataObject, "结构化"),
            ModelCapabilityBadge(Icons.Rounded.Cached, "缓存"),
            ModelCapabilityBadge(Icons.Rounded.AutoAwesome, "多模态"),
        ),
    ),
    ProtoModelRowData(
        displayName = "Gemini Decision 1",
        remoteModelId = "gemini-decision-1",
        providerName = "Gemini",
        typeLabel = "通用",
        isReasoning = false,
        contextLabel = "256K",
        capabilities = listOf(
            ModelCapabilityBadge(Icons.Rounded.Visibility, "视觉"),
            ModelCapabilityBadge(Icons.Rounded.Mic, "音频"),
            ModelCapabilityBadge(Icons.Rounded.Videocam, "视频"),
        ),
    ),
    ProtoModelRowData(
        displayName = "Beam Free",
        remoteModelId = "beam-free",
        providerName = "OpenRouter",
        typeLabel = "推理",
        isReasoning = true,
        contextLabel = "1M",
        capabilities = listOf(
            ModelCapabilityBadge(Icons.Rounded.Build, "工具"),
            ModelCapabilityBadge(Icons.Rounded.DataObject, "结构化"),
        ),
    ),
)

@Composable
private fun ProtoUnifiedModelRow(
    item: ProtoModelRowData,
    showProviderInIdLine: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val (typeBg, typeFg) = when {
        item.isReasoning -> scheme.primaryContainer.copy(alpha = 0.65f) to scheme.onPrimaryContainer
        item.isSpeech -> scheme.tertiaryContainer.copy(alpha = 0.72f) to scheme.onTertiaryContainer
        else -> scheme.secondaryContainer.copy(alpha = 0.80f) to scheme.onSecondaryContainer
    }
    val subtitleLine = if (showProviderInIdLine && item.providerName.isNotBlank()) {
        "${item.remoteModelId} · ${item.providerName}"
    } else {
        item.remoteModelId
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (item.selected) scheme.primary.copy(alpha = 0.11f) else Color.Transparent)
            .padding(start = 14.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModelBrandTile(
            modelId = item.remoteModelId,
            secondarySource = item.displayName,
            size = 38.dp,
            shape = RoundedCornerShape(11.dp),
            fallbackIcon = Icons.Rounded.Psychology,
            withHairlineBorder = true,
        )
        Spacer(Modifier.width(12.dp))
        // 严格三行固定结构，确保全列表行高 100% 一致
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = if (item.selected) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitleLine,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ModelCapabilityBadges(
                typeLabel = item.typeLabel,
                capabilities = item.capabilities,
                contextLabel = item.contextLabel,
                capabilitiesDescription = "",
                typeContainerColor = typeBg,
                typeContentColor = typeFg,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            if (item.selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已选中",
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * 单行严格防裁切徽章行：按真实像素宽度逐一摆放，放不下时以「+N」干净收尾，永不把汉字切半，也绝不折出难看的半空第二行。
 */
@Composable
private fun ProtoSingleLineBadgeRow(
    badges: List<String>,
    accent: Color,
    modifier: Modifier = Modifier,
    spacing: Dp = 5.dp,
) {
    if (badges.isEmpty()) return
    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val maxW = constraints.maxWidth
        val gapPx = spacing.roundToPx()
        val loose = Constraints(minWidth = 0, maxWidth = maxW, minHeight = 0, maxHeight = constraints.maxHeight)

        val badgePlaceables = badges.mapIndexed { idx, label ->
            subcompose("badge_$idx") { ProtoCompactBadge(label, accent) }.first().measure(loose)
        }

        // 先尝试全部放下
        var total = 0
        var fitAll = true
        for (i in badgePlaceables.indices) {
            val need = if (i == 0) badgePlaceables[i].width else gapPx + badgePlaceables[i].width
            if (total + need <= maxW) {
                total += need
            } else {
                fitAll = false
                break
            }
        }

        if (fitAll) {
            val h = badgePlaceables.maxOfOrNull { it.height } ?: 0
            layout(maxW, h) {
                var x = 0
                badgePlaceables.forEachIndexed { idx, p ->
                    if (idx > 0) x += gapPx
                    p.placeRelative(x, (h - p.height) / 2)
                    x += p.width
                }
            }
        } else {
            // 寻找最多能放下 k 个 + "+remaining" 的最大 k
            var chosenCount = 0
            var overflowPlaceable = subcompose("overflow_all") {
                ProtoCompactBadge("+${badges.size}", accent)
            }.first().measure(loose)

            for (k in badges.size - 1 downTo 1) {
                val rem = badges.size - k
                val ov = subcompose("overflow_$k") { ProtoCompactBadge("+$rem", accent) }.first().measure(loose)
                var w = 0
                for (i in 0 until k) {
                    w += if (i == 0) badgePlaceables[i].width else gapPx + badgePlaceables[i].width
                }
                if (w + gapPx + ov.width <= maxW) {
                    chosenCount = k
                    overflowPlaceable = ov
                    break
                }
            }
            val visible = badgePlaceables.take(chosenCount)
            val h = (visible + overflowPlaceable).maxOfOrNull { it.height } ?: 0
            layout(maxW, h) {
                var x = 0
                visible.forEachIndexed { idx, p ->
                    if (idx > 0) x += gapPx
                    p.placeRelative(x, (h - p.height) / 2)
                    x += p.width
                }
                if (visible.isNotEmpty()) x += gapPx
                overflowPlaceable.placeRelative(x, (h - overflowPlaceable.height) / 2)
            }
        }
    }
}

@Composable
private fun ProtoCompactBadge(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.30f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = accent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Preview(name = "1_全站模型选择器统一样式_390dp", widthDp = 390, heightDp = 760, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun Preview1_UnifiedModelPicker_Outer() {
    InfinityTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            shape = InfinityShapeTokens.XLarge,
            color = scheme.surfaceContainer,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "选择模型",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                InfinitySearchBar(
                    value = "",
                    onValueChange = {},
                    placeholder = "搜索模型名称、ID 或提供商…",
                )
                BettboxListGroup {
                    ProtoSampleModels.forEachIndexed { idx, model ->
                        ProtoUnifiedModelRow(item = model)
                        if (idx < ProtoSampleModels.lastIndex) {
                            InfinityGroupDivider(startInset = 14.dp + 38.dp + 12.dp)
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "2_剧场模型选择器对齐样式_480dp", widthDp = 480, heightDp = 640, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun Preview2_TheaterModelPicker_Wide() {
    InfinityTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                shape = InfinityShapeTokens.XLarge,
                color = scheme.surfaceContainer,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "默认聊天模型",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    BettboxListGroup {
                        // 首行保留“跟随默认”选项
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(scheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "跟随系统聊天模型",
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "自动使用全局默认对话模型",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        InfinityGroupDivider(startInset = 14.dp + 38.dp + 12.dp)
                        ProtoSampleModels.take(4).forEachIndexed { idx, model ->
                            ProtoUnifiedModelRow(item = model)
                            if (idx < 3) {
                                InfinityGroupDivider(startInset = 14.dp + 38.dp + 12.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "3_剧场正文复用MarkdownText与真实分支切换_440dp", widthDp = 440, heightDp = 680, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun Preview3_TheaterMessage_MarkdownAndBranch() {
    InfinityTheme(darkTheme = true) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            val domain = MaterialTheme.infinityDomainColors
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 旁白卡：升级复用 MarkdownText，支持斜体/强调与清晰段落
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = Color(0xFF111217),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 3.dp).size(15.dp),
                        )
                        MarkdownText(
                            markdown = "一阵温热的海风短暂推开浓雾，**灯塔光束**扫过木栈桥，黄铜灯重新泛起暖金光泽。",
                            fontSize = 14,
                            overrideColor = scheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 角色气泡：取消 compactSpacing=true，与日常对话 MarkdownText 同款段落呼吸感与排版
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = Color(0xFF0A0B0F),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(scheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("林", style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "林雾",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.primary,
                                )
                                ProtoCompactBadge("开心", scheme.primary)
                                ProtoCompactBadge("私聊回复", domain.warning)
                            }
                            MarkdownText(
                                markdown = "灯焰重新鼓胀，金色的暖光把翻滚的浓雾推开半步。她垂下眼睫，极浅地弯了一下唇角。\n\n> “……不用谢。跟紧我，栈桥的木头在变轻，别踩空。”\n\n她把黄铜提灯往沈砚身侧倾斜了半寸，指尖稳稳扣住提梁。",
                                fontSize = 15,
                                compactSpacing = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            // 操作行：朗读 + 重说 + 真实左右分支切换「‹ 2 / 2 ›」
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                InfinityIconButton(
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = "朗读",
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, modifier = Modifier.size(16.dp))
                                }
                                InfinityIconButton(
                                    onClick = {},
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = "重说",
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                }
                                // 真实多分支切换胶囊（支持 2/2、3/3 顺序遍历）
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF13151C),
                                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.ChevronLeft,
                                            contentDescription = "上一版本",
                                            tint = scheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "2 / 2",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = "下一版本",
                                            tint = scheme.onSurfaceVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "4_剧场列表严格等高与单行防切字标签_304dp", widthDp = 304, heightDp = 640, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun Preview4_TheaterHub_FixedHeightRows() {
    InfinityTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "角色库（严格等高 + 单行防裁切 +N）",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            BettboxListGroup {
                // 行 1：5 个标签，自动精准收尾为「已配立绘」「1 组差分」「+3」，零切字、零第二行
                ProtoCharacterRow(
                    initial = "林",
                    name = "林雾",
                    hasSecret = true,
                    summary = "雾港灯塔守塔人，二十七岁，话少，手很稳。",
                    badges = listOf("已配立绘", "1 组差分", "守塔人", "克制", "雾港"),
                    selected = true,
                )
                InfinityGroupDivider(startInset = 68.dp)
                // 行 2：与行 1 完全等高
                ProtoCharacterRow(
                    initial = "雾",
                    name = "雾之主",
                    hasSecret = true,
                    summary = "本剧场的游戏主持人，掌控氛围与暗骰。",
                    badges = listOf("GM", "主持人", "雾港"),
                    selected = false,
                )
            }

            Text(
                text = "世界书（严格三行等高，简介与统计分离）",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            BettboxListGroup {
                ProtoLorebookRow(
                    name = "雾港秘闻",
                    description = "雾港的地方志与本剧场的核心设定集：记录灯塔、黄铜灯与潮汐钟的来历，以及第七夜规矩。",
                    meta = "3 词条 · 扫描深度 4 · 已绑定 1 房",
                    selected = true,
                    semanticEnabled = false,
                )
                InfinityGroupDivider(startInset = 44.dp)
                ProtoLorebookRow(
                    name = "旧海港档案",
                    description = "港口海关与失踪案索引。",
                    meta = "12 词条 · 扫描深度 6 · 未绑定",
                    selected = false,
                    semanticEnabled = true,
                )
            }
        }
    }
}

@Composable
private fun ProtoCharacterRow(
    initial: String,
    name: String,
    hasSecret: Boolean,
    summary: String,
    badges: List<String>,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) scheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primaryContainer else scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(initial, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) scheme.primary else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasSecret) {
                    Icon(Icons.Rounded.Lock, null, tint = domain.warning, modifier = Modifier.size(13.dp))
                }
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ProtoSingleLineBadgeRow(
                badges = badges,
                accent = scheme.onSurfaceVariant,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProtoLorebookRow(
    name: String,
    description: String,
    meta: String,
    selected: Boolean,
    semanticEnabled: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) scheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.MenuBook,
            contentDescription = null,
            tint = if (semanticEnabled) domain.success else scheme.primary,
            modifier = Modifier.size(20.dp),
        )
        // 严格三行固定：标题 1 行 + 简介 1 行省略 + 统计元信息 1 行，全列表行高严格一致
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Preview(name = "5_状态面板添加字段全中文化_440dp", widthDp = 440, heightDp = 560, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun Preview5_StateBoard_LocalizedAddField() {
    InfinityTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = InfinityShapeTokens.XLarge,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "添加状态字段",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "归属卡片",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfinityFilterChip(selected = true, onClick = {}, label = { Text("公共场景") })
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("雾之主") })
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("林雾") })
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "字段类型",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("文本") })
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("数值") })
                        InfinityFilterChip(selected = true, onClick = {}, label = { Text("进度条") })
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("清单") })
                    }
                }
                InfinityTextField(
                    value = "雾浓度",
                    onValueChange = {},
                    label = { Text("字段名称") },
                    placeholder = { Text("例如：雾浓度、生命值、携带线索") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    InfinityTextField(
                        value = "8",
                        onValueChange = {},
                        label = { Text("当前值") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityTextField(
                        value = "10",
                        onValueChange = {},
                        label = { Text("上限") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "仅导演可见",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "开启后在玩家视角下自动遮蔽该字段",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinitySwitch(checked = false, onCheckedChange = {})
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityButton(
                        text = "取消",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = "保存",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Preview(name = "6_剧场复用对话浮岛与黑曜石菜单_440dp", widthDp = 440, heightDp = 760, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun Preview6_TheaterComposerIsland_AndMenus() {
    InfinityTheme(darkTheme = true) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            val domain = MaterialTheme.infinityDomainColors
            val glow = rememberComposerGlowState(generating = false, error = false)
            val material = composerIslandMaterial()
            val motionStyle = LocalInfinityMotionStyles.current.composer

            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // 顶部精简栏 + 标准黑曜石 InfinityDropdownMenu（替代旧三点居中弹窗）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityIconButton(
                            onClick = {},
                            modifier = Modifier.focusProperties { canFocus = false },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "收起侧栏（统一对话/资料/剧场图标）",
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuOpen, null, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "雾港第七夜",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                ProtoCompactBadge("雾港秘闻", domain.success)
                                Text("GM 控场", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            }
                        }
                        InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "清屏赏绘") {
                            Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(20.dp))
                        }
                        InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "检查器") {
                            Icon(Icons.AutoMirrored.Rounded.ViewSidebar, null, modifier = Modifier.size(20.dp))
                        }
                        InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "更多") {
                            Icon(Icons.Rounded.MoreVert, null, modifier = Modifier.size(20.dp))
                        }
                    }

                    // 左：全站顶栏图标统一示意（对话/资料库/剧场均为无边框 Ghost + MenuOpen）；右：三点黑曜石菜单
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Surface(
                            modifier = Modifier.width(196.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF0E1016),
                            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.10f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    "顶栏按钮全站统一（无边框）",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuOpen, null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                                    Text("对话 / 资料 / 剧场（收起）", style = MaterialTheme.typography.labelSmall, color = scheme.onSurface)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Menu, null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                                    Text("对话 / 资料 / 剧场（展开）", style = MaterialTheme.typography.labelSmall, color = scheme.onSurface)
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.width(206.dp).obsidianTopGlint(Color.White.copy(alpha = 0.24f), cornerRadius = 16.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = InfinityObsidianMenuContainer,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    "房间操作",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                                ProtoObsidianMenuRow(Icons.Rounded.Tune, "房间设置")
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    color = Color.White.copy(alpha = 0.10f),
                                )
                                ProtoObsidianMenuRow(Icons.Rounded.Delete, "删除房间", tint = scheme.error)
                            }
                        }
                    }
                }

                // 展示挂在浮岛「立绘样式」胶囊上方的标准黑曜石下拉菜单（4 样式一触切换）
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        Surface(
                            modifier = Modifier.width(236.dp).obsidianTopGlint(Color.White.copy(alpha = 0.24f), cornerRadius = 16.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = InfinityObsidianMenuContainer,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    "立绘样式",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                                ProtoObsidianMenuRow(Icons.Rounded.Wallpaper, "融景沉浸", selected = false)
                                ProtoObsidianMenuRow(Icons.Rounded.PhotoLibrary, "卡片映影", selected = true)
                                ProtoObsidianMenuRow(Icons.Rounded.Portrait, "流内立绘卡", selected = false)
                                ProtoObsidianMenuRow(Icons.Rounded.HideImage, "关闭立绘", selected = false)
                            }
                        }
                    }

                    // 复用智能体对话同源浮岛（ComposerIslandSurface + Glow + 顶部点名坞 + 底部功能胶囊行）
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .composerIslandGlow(glow, material.topHighlight),
                        shape = RoundedCornerShape(24.dp),
                        color = material.container,
                        border = material.border,
                        tonalElevation = 0.dp,
                    ) {
                        CompositionLocalProvider(LocalComposerGlow provides glow) {
                            Box {
                                ComposerIslandSurface(glow, Modifier.matchParentSize())
                                ComposerIslandLights(glow, motionStyle, Modifier.matchParentSize())
                                Column {
                                    // 浮岛顶部停靠条：点名角色 + 实时在场状态（替代原先漂浮在外的松散点名行）
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text("点名", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                        ProtoMiniActorPill("GM", scheme.tertiary)
                                        ProtoMiniActorPill("林雾", scheme.primary)
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            "2 位在场",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                                    // 主输入区
                                    Text(
                                        text = "向全场发言，或按住点名角色接戏…",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.60f),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    )

                                    // 底部集成工具栏（与智能体对话浮岛完全同构：模式 / 视角 / 立绘样式 / 圆形发送钮）
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ProtoIslandToolPill(Icons.Rounded.Forum, "公开", selected = true, showArrow = true)
                                        ProtoIslandToolPill(Icons.Rounded.VisibilityOff, "玩家", selected = false, showArrow = false)
                                        ProtoIslandToolPill(Icons.Rounded.PhotoLibrary, "映影", selected = true, showArrow = true)
                                        Spacer(Modifier.weight(1f))
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(scheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "发送",
                                                tint = scheme.onPrimary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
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
private fun ProtoObsidianMenuRow(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    tint: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val fg = tint ?: if (selected) scheme.primary else scheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) InfinityObsidianMenuSelected else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ProtoMiniActorPill(name: String, accent: Color) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ProtoIslandToolPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showArrow: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val fg = if (selected) scheme.primary else scheme.onSurfaceVariant
    Surface(
        shape = CircleShape,
        color = if (selected) scheme.primary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(0.75.dp, if (selected) scheme.primary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
            if (showArrow) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = fg.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Preview(name = "7_新立绘样式_卡片映影_智能裁切消息背景_440dp", widthDp = 440, heightDp = 660, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun Preview7_CardBackdrop_PortraitMode() {
    InfinityTheme(darkTheme = true) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "卡片映影模式：立绘智能偏上取景铺底 + 左侧文字高对比渐变遮罩",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )

                // 卡片 1：林雾（冷青雾港氛围 + 右侧暖灯立绘映影）
                ProtoCardBackdropBubble(
                    actorName = "林雾",
                    badgeText = "开心",
                    accent = scheme.primary,
                    backdropColors = listOf(Color(0xFF1A3A4A), Color(0xFF0E2230), Color(0xFF2E4D58)),
                    lanternGlow = Color(0xFFFFB95F),
                    markdown = "她垂下眼睫，极浅地弯了一下唇角，像是海面上转瞬即逝的微光。\n\n> “……不用谢。跟紧我，栈桥的木头在变轻，别踩空。”\n\n她将黄铜提灯往沈砚身侧倾斜半寸，暖光在湿润的木板上拉出一道清晰的界线。",
                )

                // 卡片 2：第二位角色（展示多角色群像下每条气泡独立呈现对应角色映影）
                ProtoCardBackdropBubble(
                    actorName = "陆沉舟",
                    badgeText = "严肃",
                    accent = Color(0xFFC084FC),
                    backdropColors = listOf(Color(0xFF2B1C3D), Color(0xFF191226), Color(0xFF3E264F)),
                    lanternGlow = Color(0xFF818CF8),
                    markdown = "旧海关钟楼的铁门在他身后缓缓合拢，他抬手按住帽檐，目光落在沾满盐霜的航海日志上。\n\n“第七夜的潮汐钟从不无故鸣响——沈记者，你手里的那页剪报，最好别让外人看见。”",
                )
            }
        }
    }
}

@Composable
private fun ProtoCardBackdropBubble(
    actorName: String,
    badgeText: String,
    accent: Color,
    backdropColors: List<Color>,
    lanternGlow: Color,
    markdown: String,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = Color(0xFF0A0B0F),
        border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // 背景层：真实实现中此处渲染角色当前情绪立绘（智能偏上/偏右对齐，支持静态图/动图/视频封面）
            Canvas(modifier = Modifier.matchParentSize()) {
                // 氛围底色渐变（右侧更亮，模拟真实半身立绘在右半区呼吸）
                drawRect(
                    brush = Brush.linearGradient(
                        colors = backdropColors,
                        start = Offset(size.width * 0.20f, 0f),
                        end = Offset(size.width, size.height * 0.9f),
                    ),
                )
                // 右侧主体光晕（模拟提灯/月光打在角色脸侧与发丝边缘）
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(lanternGlow.copy(alpha = 0.68f), lanternGlow.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.84f, size.height * 0.44f),
                        radius = size.height * 0.62f,
                    ),
                )
                // 角色长发/风衣大轮廓 + 受光边缘轮廓（偏上取景落位：头肩位于卡面上半区，永不裁切头部）
                val hairBack = Path().apply {
                    moveTo(size.width * 0.72f, size.height * 0.10f)
                    quadraticTo(size.width * 0.86f, size.height * 0.04f, size.width * 0.94f, size.height * 0.24f)
                    lineTo(size.width * 0.97f, size.height * 0.72f)
                    lineTo(size.width * 0.67f, size.height * 0.68f)
                    close()
                }
                drawPath(hairBack, color = Color(0xFF15202D).copy(alpha = 0.86f))
                // 面部高光剪影与颈部
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF3DEC9).copy(alpha = 0.88f), Color(0xFFC59F86).copy(alpha = 0.62f)),
                        center = Offset(size.width * 0.82f, size.height * 0.27f),
                        radius = size.height * 0.15f,
                    ),
                    radius = size.height * 0.145f,
                    center = Offset(size.width * 0.82f, size.height * 0.27f),
                )
                // 受光发丝与领口肩线
                val coat = Path().apply {
                    moveTo(size.width * 0.60f, size.height)
                    quadraticTo(size.width * 0.74f, size.height * 0.46f, size.width * 0.82f, size.height * 0.43f)
                    quadraticTo(size.width * 0.92f, size.height * 0.45f, size.width * 1.02f, size.height)
                    close()
                }
                drawPath(
                    coat,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF1A2535).copy(alpha = 0.92f), lanternGlow.copy(alpha = 0.34f)),
                        start = Offset(size.width * 0.65f, size.height * 0.50f),
                        end = Offset(size.width * 0.98f, size.height * 0.65f),
                    ),
                )
                // 暖光/冷月边缘轮廓高光（增强立绘立体层次）
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(lanternGlow.copy(alpha = 0.78f), Color.Transparent),
                        center = Offset(size.width * 0.91f, size.height * 0.60f),
                        radius = size.height * 0.24f,
                    ),
                )
                // 左侧高对比黑曜石阅读渐变遮罩 + 底部微压暗，保证文字 WCAG AA 清晰度同时右侧 35% 清晰呈现立绘神态
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color(0xFF08090D).copy(alpha = 0.92f),
                        0.46f to Color(0xFF08090D).copy(alpha = 0.82f),
                        0.72f to Color(0xFF08090D).copy(alpha = 0.44f),
                        1.0f to Color(0xFF08090D).copy(alpha = 0.16f),
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFF08090D).copy(alpha = 0.16f),
                        0.76f to Color.Transparent,
                        1.0f to Color(0xFF08090D).copy(alpha = 0.56f),
                    ),
                )
            }

            // 前景层：清爽角色头像/姓名 + 对话同款 MarkdownText 正文 + 操作条
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.25f))
                            .border(0.8.dp, accent.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(actorName.take(1), style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = actorName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                    ProtoCompactBadge(badgeText, accent)
                }

                MarkdownText(
                    markdown = markdown,
                    fontSize = 15,
                    compactSpacing = false,
                    modifier = Modifier.fillMaxWidth().padding(end = 18.dp),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "朗读") {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, modifier = Modifier.size(16.dp))
                    }
                    InfinityIconButton(onClick = {}, modifier = Modifier.focusProperties { canFocus = false }, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact, contentDescription = "重说") {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
