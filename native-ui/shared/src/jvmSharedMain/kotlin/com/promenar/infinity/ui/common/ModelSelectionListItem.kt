package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScatterPlot
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.model_editor_list_separator
import com.promenar.infinity.resources.provider_models_capabilities_description
import com.promenar.infinity.resources.provider_models_capability_audio_input
import com.promenar.infinity.resources.provider_models_capability_audio_output
import com.promenar.infinity.resources.provider_models_capability_computer_use
import com.promenar.infinity.resources.provider_models_capability_internet
import com.promenar.infinity.resources.provider_models_capability_prompt_caching
import com.promenar.infinity.resources.provider_models_capability_structured_output
import com.promenar.infinity.resources.provider_models_capability_tools
import com.promenar.infinity.resources.provider_models_capability_video
import com.promenar.infinity.resources.provider_models_capability_vision
import com.promenar.infinity.resources.provider_models_context_description
import com.promenar.infinity.resources.provider_models_type_chat
import com.promenar.infinity.resources.provider_models_type_embedding
import com.promenar.infinity.resources.provider_models_type_image
import com.promenar.infinity.resources.provider_models_type_music
import com.promenar.infinity.resources.provider_models_type_realtime
import com.promenar.infinity.resources.provider_models_type_reasoning
import com.promenar.infinity.resources.provider_models_type_rerank
import com.promenar.infinity.resources.provider_models_type_speech
import com.promenar.infinity.resources.provider_models_type_unknown
import com.promenar.infinity.resources.provider_models_type_video
import com.promenar.infinity.ui.common.network.ModelNetworkLight
import com.promenar.infinity.ui.common.network.ModelNetworkLightBadge
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val ModelSelectionTileSize = 38.dp
private val ModelSelectionTileShape = RoundedCornerShape(11.dp)
private val ModelSelectionDividerInset = 14.dp + ModelSelectionTileSize + 12.dp

private data class SelectionCapabilityIconSpec(
    val capability: ModelCapability,
    val labelRes: StringResource,
    val icon: ImageVector,
)

/** 与提供商模型管理页完全一致的能力图标顺序与映射。 */
private val SelectionCapabilityIconSpecs = listOf(
    SelectionCapabilityIconSpec(ModelCapability.TOOL_CALLING, Res.string.provider_models_capability_tools, Icons.Rounded.Build),
    SelectionCapabilityIconSpec(ModelCapability.VISION_INPUT, Res.string.provider_models_capability_vision, Icons.Rounded.Visibility),
    SelectionCapabilityIconSpec(ModelCapability.WEB_ACCESS, Res.string.provider_models_capability_internet, Icons.Rounded.Language),
    SelectionCapabilityIconSpec(ModelCapability.AUDIO_INPUT, Res.string.provider_models_capability_audio_input, Icons.Rounded.Mic),
    SelectionCapabilityIconSpec(ModelCapability.AUDIO_OUTPUT, Res.string.provider_models_capability_audio_output, Icons.AutoMirrored.Rounded.VolumeUp),
    SelectionCapabilityIconSpec(ModelCapability.VIDEO_INPUT, Res.string.provider_models_capability_video, Icons.Rounded.Videocam),
    SelectionCapabilityIconSpec(ModelCapability.STRUCTURED_OUTPUT, Res.string.provider_models_capability_structured_output, Icons.Rounded.DataObject),
    SelectionCapabilityIconSpec(ModelCapability.PROMPT_CACHING, Res.string.provider_models_capability_prompt_caching, Icons.Rounded.Cached),
    SelectionCapabilityIconSpec(ModelCapability.COMPUTER_USE, Res.string.provider_models_capability_computer_use, Icons.Rounded.Laptop),
)

private fun ModelSelectionUiModel.normalizedTypeKey(): String = when (workload) {
    ModelWorkload.EMBEDDING -> "embedding"
    ModelWorkload.RERANK -> "rerank"
    ModelWorkload.IMAGE_GENERATION -> "image"
    ModelWorkload.VIDEO -> "video"
    ModelWorkload.SPEECH -> "speech"
    ModelWorkload.MUSIC -> "music"
    ModelWorkload.REALTIME -> "realtime"
    ModelWorkload.GENERATIVE_TEXT ->
        if (capabilityStates[ModelCapability.REASONING] == SupportState.SUPPORTED) "reasoning" else "chat"
    ModelWorkload.UNKNOWN ->
        if (capabilityStates[ModelCapability.REASONING] == SupportState.SUPPORTED) "reasoning" else "unknown"
}

private fun modelSelectionTypeLabelRes(typeKey: String): StringResource = when (typeKey) {
    "chat" -> Res.string.provider_models_type_chat
    "reasoning" -> Res.string.provider_models_type_reasoning
    "image" -> Res.string.provider_models_type_image
    "video" -> Res.string.provider_models_type_video
    "speech" -> Res.string.provider_models_type_speech
    "music" -> Res.string.provider_models_type_music
    "realtime" -> Res.string.provider_models_type_realtime
    "embedding" -> Res.string.provider_models_type_embedding
    "rerank" -> Res.string.provider_models_type_rerank
    else -> Res.string.provider_models_type_unknown
}

private fun modelSelectionTypeIcon(typeKey: String): ImageVector = when (typeKey) {
    "chat" -> Icons.Rounded.ChatBubbleOutline
    "reasoning" -> Icons.Rounded.Psychology
    "image" -> Icons.Rounded.Image
    "video" -> Icons.Rounded.Movie
    "speech" -> Icons.Rounded.RecordVoiceOver
    "music" -> Icons.Rounded.MusicNote
    "realtime" -> Icons.Rounded.GraphicEq
    "embedding" -> Icons.Rounded.ScatterPlot
    "rerank" -> Icons.AutoMirrored.Rounded.Sort
    else -> Icons.Rounded.AutoAwesome
}

internal fun formatModelSelectionContextShort(tokens: Int?): String? {
    if (tokens == null || tokens <= 0) return null
    if (tokens < 1000) return tokens.toString()
    val base = if (tokens % 1000 != 0 && tokens % 1024 == 0) 1024.0 else 1000.0
    val kilo = tokens / base
    fun trim(v: Double): String {
        val rounded = kotlin.math.round(v * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
    }
    return if (kilo >= 1000.0) "${trim(kilo / base)}M" else "${trim(kilo)}K"
}

/**
 * 全站统一模型选择行：对齐提供商模型管理行视觉结构。
 * 左侧 38dp 品牌图标方格（可选网络信号小灯），中央严格三行定高（模型名 / 等宽 ID · 提供商 /
 * 彩色类型徽章 + 等宽上下文窗 + 能力图标串与 +N），右侧固定勾选槽。
 */
@Composable
fun ModelSelectionListItem(
    model: ModelSelectionUiModel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 品牌图标右下角显示该模型所走网络（公网或 Tailscale 内网）的小灯。 */
    networkLight: ModelNetworkLight? = null,
    /** 在连续列表分组中的位置；非空时使用 BettboxListGroup 外观与内缩分割线。 */
    groupIndex: Int? = null,
    groupSize: Int = 1,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val typeKey = model.normalizedTypeKey()
    val typeLabel = stringResource(modelSelectionTypeLabelRes(typeKey))
    val (typeBg, typeFg) = when (typeKey) {
        "reasoning" -> scheme.primaryContainer.copy(alpha = 0.65f) to scheme.onPrimaryContainer
        "speech", "realtime" -> scheme.tertiaryContainer.copy(alpha = 0.72f) to scheme.onTertiaryContainer
        else -> scheme.secondaryContainer.copy(alpha = 0.80f) to scheme.onSecondaryContainer
    }
    val badges = SelectionCapabilityIconSpecs
        .filter { model.capabilityStates[it.capability] == SupportState.SUPPORTED }
        .map { ModelCapabilityBadge(icon = it.icon, label = stringResource(it.labelRes)) }
    val capabilitiesDescription = if (badges.isEmpty()) {
        ""
    } else {
        stringResource(
            Res.string.provider_models_capabilities_description,
            badges.joinToString(stringResource(Res.string.model_editor_list_separator)) { it.label },
        )
    }
    val contextShort = formatModelSelectionContextShort(model.contextTokens)
    val providerLabel = providerDisplayName(model.providerName, protocol = null)
    val remoteId = model.remoteModelId.ifBlank { model.selectionId.substringAfter("::", model.selectionId) }
    val subtitleText = buildList {
        if (remoteId.isNotBlank()) add(remoteId)
        if (providerLabel.isNotBlank()) add(providerLabel)
    }.joinToString(" · ") // wrap-check: allow 单行省略显示，不会折行

    val selectionModifier = Modifier
        .semantics { this.selected = selected }
        .selectable(
            selected = selected,
            onClick = { haptics.select(selected); onClick() },
            role = Role.RadioButton,
        )

    val rowContent: @Composable (Modifier) -> Unit = { containerMod ->
        Row(
            modifier = containerMod
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .background(
                    if (selected) scheme.secondaryContainer.copy(alpha = 0.52f) else Color.Transparent,
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                ModelBrandTile(
                    modelId = remoteId,
                    secondarySource = model.displayName,
                    size = ModelSelectionTileSize,
                    shape = ModelSelectionTileShape,
                    fallbackIcon = modelSelectionTypeIcon(typeKey),
                    withHairlineBorder = true,
                )
                networkLight?.let { light ->
                    ModelNetworkLightBadge(
                        light = light,
                        ringColor = scheme.surfaceContainer,
                        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (selected) scheme.primary else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InfinityMonospace,
                        fontSize = 11.5.sp,
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ModelCapabilityBadges(
                    typeLabel = typeLabel,
                    capabilities = badges,
                    contextLabel = contextShort,
                    capabilitiesDescription = capabilitiesDescription,
                    contextDescription = contextShort?.let {
                        stringResource(Res.string.provider_models_context_description, it)
                    },
                    typeContainerColor = typeBg,
                    typeContentColor = typeFg,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.width(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    if (groupIndex != null) {
        ProvideGroupedPress {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .bettboxListGroupItem(groupIndex, groupSize)
                    .then(selectionModifier),
            ) {
                rowContent(Modifier)
                if (groupIndex < groupSize - 1) {
                    InfinityGroupDivider(startInset = ModelSelectionDividerInset)
                }
            }
        }
    } else {
        rowContent(modifier.clip(InfinityShapeTokens.Field).then(selectionModifier))
    }
}

/**
 * 与 [ModelSelectionListItem] 左图标与右侧勾选槽完全对齐的「跟随默认模型」首行。
 */
@Composable
fun ModelSelectionFollowDefaultRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    groupIndex: Int? = null,
    groupSize: Int = 1,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current

    val selectionModifier = Modifier
        .semantics { this.selected = selected }
        .selectable(
            selected = selected,
            onClick = { haptics.select(selected); onClick() },
            role = Role.RadioButton,
        )

    val rowContent: @Composable (Modifier) -> Unit = { containerMod ->
        Row(
            modifier = containerMod
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .background(
                    if (selected) scheme.secondaryContainer.copy(alpha = 0.52f) else Color.Transparent,
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(ModelSelectionTileSize)
                    .clip(ModelSelectionTileShape)
                    .background(scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (selected) scheme.primary else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.width(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    if (groupIndex != null) {
        ProvideGroupedPress {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .bettboxListGroupItem(groupIndex, groupSize)
                    .then(selectionModifier),
            ) {
                rowContent(Modifier)
                if (groupIndex < groupSize - 1) {
                    InfinityGroupDivider(startInset = ModelSelectionDividerInset)
                }
            }
        }
    } else {
        rowContent(modifier.clip(InfinityShapeTokens.Field).then(selectionModifier))
    }
}
