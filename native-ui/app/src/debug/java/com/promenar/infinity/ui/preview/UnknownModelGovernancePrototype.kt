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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScatterPlot
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFieldRow
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.ModelCapabilityBadge
import com.promenar.infinity.ui.common.ProvideGroupedPress
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 未知模型分类与启用门禁高保真原型（v2）：
 * 1. 模型列表：废除“通用”改称“未知”，主行模型名后紧跟“无法调用”警示微标（长名自动省略保标签不溢出）；
 *    副行保持纯净“[? 未知] + 已获取元数据”，不夹杂提示语；右侧替换为紧凑扁平“手动调整”按钮；
 * 2. 筛选条：补齐带琥珀状态点的“未知 N”动态筛选项；
 * 3. 编辑页：身份卡下方紧接未识别提示条与首屏直达“模型类型”高亮区块，未分类锁定启用开关，选定后自动启用并平滑收起提示。
 */
private data class ProtoModelRowItem(
    val id: String,
    val name: String,
    val remoteId: String,
    val typeKey: String,
    val typeLabel: String,
    val contextLabel: String?,
    val enabled: Boolean,
    val badges: List<ModelCapabilityBadge>,
)

private data class ProtoFilterChipItem(
    val key: String,
    val label: String,
    val isUnknown: Boolean = false,
)

private data class ProtoTypeChipSpec(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

private val ProtoTypeChipSpecs = listOf(
    ProtoTypeChipSpec("chat", "对话", Icons.Rounded.ChatBubbleOutline),
    ProtoTypeChipSpec("reasoning", "推理", Icons.Rounded.Psychology),
    ProtoTypeChipSpec("image", "图像", Icons.Rounded.Image),
    ProtoTypeChipSpec("video", "视频", Icons.Rounded.Movie),
    ProtoTypeChipSpec("speech", "语音", Icons.Rounded.RecordVoiceOver),
    ProtoTypeChipSpec("music", "音乐", Icons.Rounded.MusicNote),
    ProtoTypeChipSpec("realtime", "实时", Icons.Rounded.GraphicEq),
    ProtoTypeChipSpec("embedding", "嵌入", Icons.Rounded.ScatterPlot),
    ProtoTypeChipSpec("rerank", "重排", Icons.AutoMirrored.Rounded.Sort),
)

private val ProtoSampleModels = listOf(
    ProtoModelRowItem(
        id = "google::gemini-3.8-pro",
        name = "Gemini 3.8 Pro",
        remoteId = "gemini-3.8-pro",
        typeKey = "reasoning",
        typeLabel = "推理",
        contextLabel = "1M",
        enabled = true,
        badges = listOf(
            ModelCapabilityBadge(Icons.Rounded.Build, "工具调用"),
            ModelCapabilityBadge(Icons.Rounded.Visibility, "视觉"),
            ModelCapabilityBadge(Icons.Rounded.Language, "联网"),
            ModelCapabilityBadge(Icons.Rounded.DataObject, "结构化输出"),
        ),
    ),
    ProtoModelRowItem(
        id = "google::gemini-3.9-pro-exp",
        name = "Gemini 3.9 Pro Experimental Preview",
        remoteId = "gemini-3.9-pro-exp-1219",
        typeKey = "unknown",
        typeLabel = "未知",
        contextLabel = "1M",
        enabled = false,
        badges = emptyList(),
    ),
    ProtoModelRowItem(
        id = "google::custom-enterprise-v2",
        name = "custom-v2",
        remoteId = "custom-v2",
        typeKey = "unknown",
        typeLabel = "未知",
        contextLabel = null,
        enabled = false,
        badges = emptyList(),
    ),
    ProtoModelRowItem(
        id = "google::gemini-3.5-flash",
        name = "Gemini 3.5 Flash",
        remoteId = "gemini-3.5-flash",
        typeKey = "chat",
        typeLabel = "对话",
        contextLabel = "1M",
        enabled = true,
        badges = listOf(
            ModelCapabilityBadge(Icons.Rounded.Build, "工具调用"),
            ModelCapabilityBadge(Icons.Rounded.Visibility, "视觉"),
        ),
    ),
    ProtoModelRowItem(
        id = "google::nano-banana-2",
        name = "Nano Banana 2",
        remoteId = "gemini-3.1-flash-image-preview",
        typeKey = "image",
        typeLabel = "图像",
        contextLabel = null,
        enabled = true,
        badges = emptyList(),
    ),
    ProtoModelRowItem(
        id = "google::gemini-embedding-001",
        name = "Gemini Embedding 001",
        remoteId = "gemini-embedding-001",
        typeKey = "embedding",
        typeLabel = "嵌入",
        contextLabel = "2K",
        enabled = false,
        badges = emptyList(),
    ),
)

private val ProtoFilters = listOf(
    ProtoFilterChipItem("all", "全部 6"),
    ProtoFilterChipItem("enabled", "已启用 3"),
    ProtoFilterChipItem("unknown", "未知 2", isUnknown = true),
    ProtoFilterChipItem("reasoning", "推理 1"),
    ProtoFilterChipItem("chat", "对话 1"),
    ProtoFilterChipItem("image", "图像 1"),
    ProtoFilterChipItem("embedding", "嵌入 1"),
)

@Composable
private fun UnknownModelProtoTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            content = content,
        )
    }
}

@Composable
private fun ProtoProviderModelsListScreen(
    selectedFilterKey: String = "all",
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val visibleModels = if (selectedFilterKey == "unknown") {
        ProtoSampleModels.filter { it.typeKey == "unknown" }
    } else {
        ProtoSampleModels
    }

    InfinitySettingsPageLayout(
        title = "Google Gemini",
        onBack = {},
        titleLeading = {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(InfinityShapeTokens.Small)
                    .background(scheme.primaryContainer.copy(alpha = 0.45f))
                    .border(0.5.dp, scheme.primary.copy(alpha = 0.25f), InfinityShapeTokens.Small),
                contentAlignment = Alignment.Center,
            ) {
                ModelBrandIcon(
                    modelId = "gemini-3.8-pro",
                    modifier = Modifier.size(16.dp),
                    contentDescription = null,
                    fallbackTint = scheme.primary,
                )
            }
        },
        actions = {
            InfinityIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "添加模型",
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                modifier = Modifier.size(48.dp),
            )
            InfinityIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "更多选项",
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                modifier = Modifier.size(48.dp),
            )
        },
    ) { contentPadding ->
        val layoutDirection = LocalLayoutDirection.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    top = contentPadding.calculateTopPadding(),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                ),
        ) {
            InfinitySearchBar(
                value = "",
                onValueChange = {},
                placeholder = "搜索模型名称或 ID",
                borderless = true,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "已启用 3 / 6 · 规格库 12-18",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "刚刚同步",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                InfinityButton(
                    onClick = {},
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 44.dp),
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "同步",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProtoFilters.forEach { option ->
                    val isSelected = option.key == selectedFilterKey
                    InfinityFilterChip(
                        selected = isSelected,
                        onClick = {},
                        accentOverride = if (option.isUnknown) domain.warning else null,
                        leadingIcon = if (option.isUnknown) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(domain.warning),
                                )
                            }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (option.isUnknown && !isSelected) domain.warning else LocalContentColor.current,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        shape = CircleShape,
                        showSelectedCheck = false,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = contentPadding.calculateBottomPadding()),
            ) {
                item("models-group") {
                    ProvideGroupedPress {
                        BettboxListGroup(Modifier.fillMaxWidth()) {
                            visibleModels.forEachIndexed { index, item ->
                                ProtoProviderModelRow(item = item)
                                if (index < visibleModels.lastIndex) {
                                    InfinityGroupDivider(startInset = 14.dp + 38.dp + 12.dp)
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
private fun ProtoProviderModelRow(item: ProtoModelRowItem) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isUnknown = item.typeKey == "unknown"
    val showRemoteId = !item.name.equals(item.remoteId, ignoreCase = true)
    val density = LocalDensity.current
    val threeLineMinHeight = 22.dp + with(density) { 20.sp.toDp() + 18.sp.toDp() } + 26.dp

    val (typeBg, typeFg) = when (item.typeKey) {
        "reasoning" -> scheme.primaryContainer.copy(alpha = 0.65f) to scheme.onPrimaryContainer
        "unknown" -> domain.warning.copy(alpha = 0.14f) to domain.warning
        else -> scheme.secondaryContainer.copy(alpha = 0.80f) to scheme.onSecondaryContainer
    }
    val rowTint = if (isUnknown) domain.warning.copy(alpha = 0.045f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowTint)
            .heightIn(min = threeLineMinHeight)
            .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModelBrandTile(
            modelId = item.remoteId,
            size = 38.dp,
            shape = RoundedCornerShape(11.dp),
            fallbackIcon = if (isUnknown) Icons.AutoMirrored.Rounded.HelpOutline else Icons.Rounded.ChatBubbleOutline,
            withHairlineBorder = true,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isUnknown) {
                    Text(
                        text = "无法调用",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = domain.warning,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(domain.warning.copy(alpha = 0.14f))
                            .border(0.6.dp, domain.warning.copy(alpha = 0.34f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    )
                }
            }
            if (showRemoteId) {
                Text(
                    text = item.remoteId,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(typeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (isUnknown) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = typeFg,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    Text(
                        text = item.typeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = typeFg,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (!item.contextLabel.isNullOrBlank()) {
                    Text(
                        text = item.contextLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InfinityMonospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (!isUnknown && item.badges.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item.badges.forEach { badge ->
                            Icon(
                                imageVector = badge.icon,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant.copy(alpha = 0.74f),
                                modifier = Modifier.size(13.5.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (isUnknown) {
            InfinityButton(
                onClick = {},
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
                accentOverride = domain.warning,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "手动调整",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = LocalContentColor.current,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            InfinitySwitch(
                checked = item.enabled,
                onCheckedChange = {},
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProtoModelEditorScreen(
    selectedType: String,
    enabled: Boolean,
    autoEnablePrompt: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isUnknown = selectedType == "unknown"

    InfinitySettingsPageLayout(
        title = "编辑模型",
        headerFrosted = true,
        header = {
            TopAppBar(
                title = {
                    InfinityHeaderTitle(
                        text = "编辑模型",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    InfinityBackButton(onClick = {})
                },
                actions = {
                    InfinityButton(
                        onClick = {},
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "测速",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    titleContentColor = scheme.onBackground,
                    navigationIconContentColor = scheme.onSurfaceVariant,
                ),
            )
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item("identity") {
                InfinitySettingsGroup(
                    typographicFooter = true,
                    bottomSpacing = if (isUnknown) 12.dp else InfinitySpacing.SectionGap,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModelBrandTile(
                            modelId = "gemini-3.9-pro-exp-1219",
                            size = 44.dp,
                            shape = RoundedCornerShape(13.dp),
                            fallbackIcon = if (isUnknown) Icons.AutoMirrored.Rounded.HelpOutline else Icons.Rounded.Psychology,
                            withHairlineBorder = true,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Gemini 3.9 Pro Exp",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "gemini-3.9-pro-exp-1219",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "复制 ID",
                                    tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        InfinitySwitch(
                            checked = enabled,
                            onCheckedChange = if (isUnknown && !enabled) null else { {} },
                            enabled = !isUnknown || enabled,
                        )
                    }
                    InfinityGroupDivider(startInset = 16.dp)
                    InfinityFieldRow(
                        label = "显示名称",
                        value = "Gemini 3.9 Pro Exp",
                        onValueChange = {},
                    )
                    InfinityGroupDivider(startInset = 16.dp)
                    InfinityFieldRow(
                        label = "模型 ID",
                        value = "gemini-3.9-pro-exp-1219",
                        onValueChange = {},
                        monospace = true,
                    )
                }
            }

            if (isUnknown) {
                item("unknown-notice") {
                    InfinityStatusStrip(
                        kind = InfinityStatusKind.Warning,
                        message = if (autoEnablePrompt) {
                            "该模型未识别（可能较新或非标准命名），当前无法调用且不会出现在模型选择器中。请先选择下方分类（选定后自动启用）并核对规格。"
                        } else {
                            "该模型未识别（可能较新或非标准命名），当前无法调用且不会出现在模型选择器中。请手动设置分类与规格信息。"
                        },
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }

            item("type") {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.SectionGap)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 0.dp)
                            .padding(bottom = InfinitySpacing.SectionHeaderBottom),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "模型类型",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        if (isUnknown) {
                            Text(
                                text = "待指定",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = domain.warning,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Surface(
                        shape = InfinityShapeTokens.ListGroup,
                        color = scheme.surfaceContainerLow,
                        border = if (isUnknown) {
                            BorderStroke(1.dp, domain.warning.copy(alpha = 0.42f))
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            ProtoTypeChipSpecs.forEach { spec ->
                                val isSelected = selectedType == spec.key
                                InfinityFilterChip(
                                    selected = isSelected,
                                    onClick = {},
                                    label = {
                                        Text(
                                            text = spec.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            ),
                                            color = LocalContentColor.current,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = null,
                                            tint = LocalContentColor.current,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    },
                                    showSelectedCheck = false,
                                )
                            }
                        }
                    }
                }
            }

            item("specs") {
                InfinitySettingsSection(
                    title = "规格",
                    footer = "点击上下文或最大输出可手动调整。",
                    typographicFooter = true,
                ) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        ProtoSpecCell(
                            label = "上下文窗口",
                            shortValue = "1M",
                            exactValue = "1,048,576",
                            sourceTag = "提供商",
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier
                                .width(0.5.dp)
                                .fillMaxHeight()
                                .background(scheme.outlineVariant.copy(alpha = 0.55f)),
                        )
                        ProtoSpecCell(
                            label = "最大输出",
                            shortValue = if (isUnknown) "未知" else "64K",
                            exactValue = if (isUnknown) null else "65,536",
                            sourceTag = if (isUnknown) null else "手动",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item("capabilities") {
                InfinitySettingsSection(
                    title = "能力",
                    trailingHeader = if (isUnknown) "点击配置" else "已选 2 项",
                    typographicFooter = true,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isUnknown) {
                            Text(
                                text = "未标记额外能力，点此核对视觉与工具调用",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    Icons.Rounded.Build to "工具调用",
                                    Icons.Rounded.Visibility to "视觉",
                                ).forEach { (icon, label) ->
                                    Surface(
                                        shape = InfinityShapeTokens.Small,
                                        color = scheme.surfaceContainerHighest.copy(alpha = 0.65f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = scheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoSpecCell(
    label: String,
    shortValue: String,
    exactValue: String?,
    sourceTag: String?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                tint = scheme.primary.copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = shortValue,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.SemiBold),
                color = if (shortValue == "未知") scheme.onSurfaceVariant else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            if (sourceTag != null) {
                Text(
                    text = sourceTag,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = scheme.onSecondaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(scheme.secondaryContainer.copy(alpha = 0.75f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        if (exactValue != null) {
            Text(
                text = exactValue,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Preview(name = "1. 模型列表·深色（含未知模型与手动调整门禁）", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun UnknownModelListDarkPreview() {
    UnknownModelProtoTheme(dark = true) {
        ProtoProviderModelsListScreen(selectedFilterKey = "all")
    }
}

@Preview(name = "2. 模型列表·浅色对照", widthDp = 411, heightDp = 820, locale = "zh-rCN")
@Composable
fun UnknownModelListLightPreview() {
    UnknownModelProtoTheme(dark = false) {
        ProtoProviderModelsListScreen(selectedFilterKey = "all")
    }
}

@Preview(name = "3. 点手动调整进入编辑页·深色（未识别警示与首屏定型）", widthDp = 411, heightDp = 880, locale = "zh-rCN")
@Composable
fun UnknownModelEditorDarkPreview() {
    UnknownModelProtoTheme(dark = true) {
        ProtoModelEditorScreen(selectedType = "unknown", enabled = false, autoEnablePrompt = true)
    }
}

@Preview(name = "4. 选定分类后终态·浅色（自动启用与提示收起）", widthDp = 411, heightDp = 880, locale = "zh-rCN")
@Composable
fun UnknownModelEditorResolvedLightPreview() {
    UnknownModelProtoTheme(dark = false) {
        ProtoModelEditorScreen(selectedType = "reasoning", enabled = true, autoEnablePrompt = false)
    }
}

@Preview(name = "5. 窄屏大字号校验·360dp 1.3x 深色", widthDp = 360, heightDp = 820, fontScale = 1.3f, locale = "zh-rCN")
@Composable
fun UnknownModelCompactFontScalePreview() {
    UnknownModelProtoTheme(dark = true) {
        ProtoProviderModelsListScreen(selectedFilterKey = "all")
    }
}

@Preview(name = "6. 桌面宽栏对照·760dp 筛选未知模型", widthDp = 760, heightDp = 760, locale = "zh-rCN")
@Composable
fun UnknownModelDesktopWidePreview() {
    UnknownModelProtoTheme(dark = true) {
        ProtoProviderModelsListScreen(selectedFilterKey = "unknown")
    }
}
