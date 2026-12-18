package com.promenar.infinity.ui.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.ChatBubbleOutline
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.provider_models_capability_audio_input
import com.promenar.infinity.resources.provider_models_capability_audio_output
import com.promenar.infinity.resources.provider_models_capability_computer_use
import com.promenar.infinity.resources.provider_models_capability_internet
import com.promenar.infinity.resources.provider_models_capability_prompt_caching
import com.promenar.infinity.resources.provider_models_capability_structured_output
import com.promenar.infinity.resources.provider_models_capability_tools
import com.promenar.infinity.resources.provider_models_capability_video
import com.promenar.infinity.resources.provider_models_capability_vision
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
import com.promenar.infinity.ui.common.InfinityChoice
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.ModelCapabilityBadge
import com.promenar.infinity.ui.testing.UiTags
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 模型类型与九项能力的图标、文案单一映射：模型列表行与编辑页共用。
 */
@Immutable
internal data class ModelCapabilitySpec(
    val key: String,
    val labelRes: StringResource,
    val icon: ImageVector,
)

internal val ModelCapabilitySpecs = listOf(
    ModelCapabilitySpec("toolcalling", Res.string.provider_models_capability_tools, Icons.Rounded.Build),
    ModelCapabilitySpec("vision", Res.string.provider_models_capability_vision, Icons.Rounded.Visibility),
    ModelCapabilitySpec("internet", Res.string.provider_models_capability_internet, Icons.Rounded.Language),
    ModelCapabilitySpec("audioinput", Res.string.provider_models_capability_audio_input, Icons.Rounded.Mic),
    ModelCapabilitySpec("audiooutput", Res.string.provider_models_capability_audio_output, Icons.AutoMirrored.Rounded.VolumeUp),
    ModelCapabilitySpec("videounderstanding", Res.string.provider_models_capability_video, Icons.Rounded.Videocam),
    ModelCapabilitySpec("structuredoutput", Res.string.provider_models_capability_structured_output, Icons.Rounded.DataObject),
    ModelCapabilitySpec("promptcaching", Res.string.provider_models_capability_prompt_caching, Icons.Rounded.Cached),
    ModelCapabilitySpec("computeruse", Res.string.provider_models_capability_computer_use, Icons.Rounded.Laptop),
)

internal val ModelTypeSpecs = listOf(
    ModelCapabilitySpec("chat", Res.string.provider_models_type_chat, Icons.Rounded.ChatBubbleOutline),
    ModelCapabilitySpec("reasoning", Res.string.provider_models_type_reasoning, Icons.Rounded.Psychology),
    ModelCapabilitySpec("image", Res.string.provider_models_type_image, Icons.Rounded.Image),
    ModelCapabilitySpec("video", Res.string.provider_models_type_video, Icons.Rounded.Movie),
    ModelCapabilitySpec("speech", Res.string.provider_models_type_speech, Icons.Rounded.RecordVoiceOver),
    ModelCapabilitySpec("music", Res.string.provider_models_type_music, Icons.Rounded.MusicNote),
    ModelCapabilitySpec("realtime", Res.string.provider_models_type_realtime, Icons.Rounded.GraphicEq),
    ModelCapabilitySpec("embedding", Res.string.provider_models_type_embedding, Icons.Rounded.ScatterPlot),
    ModelCapabilitySpec("rerank", Res.string.provider_models_type_rerank, Icons.AutoMirrored.Rounded.Sort),
)

internal fun modelTypeLabelRes(type: String): StringResource =
    when (type.lowercase()) {
        "audio" -> Res.string.provider_models_type_speech
        else -> ModelTypeSpecs.firstOrNull { it.key.equals(type, ignoreCase = true) }?.labelRes
            ?: Res.string.provider_models_type_unknown
    }

/** 列表行能力图标组：按单一映射的顺序列出模型具备的能力，未知能力不显示。 */
@Composable
internal fun modelCapabilityBadges(model: ModelInfo): List<ModelCapabilityBadge> {
    val keys = model.capabilities.mapTo(mutableSetOf()) { it.lowercase() }
    return ModelCapabilitySpecs.filter { it.key in keys }
        .map { ModelCapabilityBadge(icon = it.icon, label = stringResource(it.labelRes)) }
}

@Composable
internal fun modelTypeSegments(modelId: String): List<InfinitySegment<String>> = ModelTypeSpecs.map { spec ->
    InfinitySegment(
        value = spec.key,
        label = stringResource(spec.labelRes),
        tag = UiTags.providerModelsTypeAction(modelId, spec.key),
        leading = { Icon(spec.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
    )
}

@Composable
internal fun modelCapabilityChoices(modelId: String): List<InfinityChoice<String>> = ModelCapabilitySpecs.map {
    InfinityChoice(
        value = it.key,
        label = stringResource(it.labelRes),
        icon = it.icon,
        tag = UiTags.providerModelsCapabilityAction(modelId, it.key),
    )
}

/** 类型标签上的小图标（未知类型用问号图标）。 */
internal fun modelTypeIcon(type: String): ImageVector =
    ModelTypeSpecs.firstOrNull { it.key.equals(type, ignoreCase = true) }?.icon ?: Icons.AutoMirrored.Rounded.HelpOutline
