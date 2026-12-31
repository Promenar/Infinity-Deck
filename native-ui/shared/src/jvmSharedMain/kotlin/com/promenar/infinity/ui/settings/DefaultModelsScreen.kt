package com.promenar.infinity.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.remote.ModelTimeoutKind
import com.promenar.infinity.data.remote.ModelTimeoutSettings
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cd_clear
import com.promenar.infinity.resources.common_model_picker_title
import com.promenar.infinity.resources.settings_default_cloud_image
import com.promenar.infinity.resources.settings_default_cloud_music
import com.promenar.infinity.resources.settings_default_cloud_speech
import com.promenar.infinity.resources.settings_default_cloud_video
import com.promenar.infinity.resources.settings_default_media_section
import com.promenar.infinity.resources.settings_default_models
import com.promenar.infinity.resources.settings_default_text_section
import com.promenar.infinity.resources.settings_model_embedding
import com.promenar.infinity.resources.settings_model_image
import com.promenar.infinity.ui.chat.rememberMergedProviderModels
import com.promenar.infinity.resources.settings_model_quick_description
import com.promenar.infinity.resources.settings_model_rerank
import com.promenar.infinity.resources.settings_model_summary
import com.promenar.infinity.resources.settings_model_timeout_llm
import com.promenar.infinity.resources.settings_model_timeout_section
import com.promenar.infinity.resources.settings_model_timeout_unit
import com.promenar.infinity.resources.settings_not_set
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityNumericSetting
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.ModelPicker
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.providerDisplayName
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class DefaultModelRole(
    val type: String,
    val filter: String,
    val labelRes: StringResource,
) {
    SUMMARY("summary", "chat", Res.string.settings_model_summary),
    EMBEDDING("embedding", "embedding", Res.string.settings_model_embedding),
    RERANK("rerank", "rerank", Res.string.settings_model_rerank),
    IMAGE("image", "cloud_image", Res.string.settings_default_cloud_image),
    VIDEO("video", "cloud_video", Res.string.settings_default_cloud_video),
    SPEECH("speech", "cloud_speech", Res.string.settings_default_cloud_speech),
    MUSIC("music", "cloud_music", Res.string.settings_default_cloud_music),
}

@Composable
fun DefaultModelsScreen(
    viewModel: ProviderSettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToMediaModels: (() -> Unit)? = null,
) {
    val persistedModels by viewModel.providerModels.collectAsState()
    val allModels = rememberMergedProviderModels(persistedModels)
    val summaryModelId by viewModel.summaryModelId.collectAsState()
    val embeddingModelId by viewModel.embeddingModelId.collectAsState()
    val rerankModelId by viewModel.rerankModelId.collectAsState()
    val imageModelId by viewModel.imageModelId.collectAsState()
    val videoModelId by viewModel.videoModelId.collectAsState()
    val speechModelId by viewModel.speechModelId.collectAsState()
    val musicModelId by viewModel.musicModelId.collectAsState()
    val timeouts by viewModel.modelTimeouts.collectAsState()

    DefaultModelsScreenHost(
        allModels = allModels,
        summaryModelId = summaryModelId,
        embeddingModelId = embeddingModelId,
        rerankModelId = rerankModelId,
        imageModelId = imageModelId,
        videoModelId = videoModelId,
        speechModelId = speechModelId,
        musicModelId = musicModelId,
        timeouts = timeouts,
        onNavigateBack = onNavigateBack,
        onSetPresetModel = viewModel::setPresetModel,
        onSetModelTimeout = viewModel::setModelTimeout,
        onNavigateToMediaModels = onNavigateToMediaModels,
    )
}

@Composable
internal fun DefaultModelsScreenHost(
    allModels: List<ModelInfo>,
    summaryModelId: String,
    embeddingModelId: String,
    rerankModelId: String,
    imageModelId: String,
    videoModelId: String,
    speechModelId: String,
    musicModelId: String,
    timeouts: ModelTimeoutSettings,
    onNavigateBack: () -> Unit,
    onSetPresetModel: (String, String) -> Unit,
    onSetModelTimeout: (ModelTimeoutKind, Int) -> Unit,
    onNavigateToMediaModels: (() -> Unit)? = null,
) {
    var activePickerRole by remember { mutableStateOf<DefaultModelRole?>(null) }

    val resolver = ModelCatalogRuntime.resolver
    // 建 O(1) 模型索引，主界面仅解析当前绑定的 7 个模型 ID，彻底消除主线程全量 ModelMetadataResolver.resolve 与 O(N^2) 过滤。
    val modelsById = remember(allModels) { allModels.associateBy { it.id } }

    val state = remember(
        modelsById,
        resolver,
        summaryModelId,
        embeddingModelId,
        rerankModelId,
        imageModelId,
        videoModelId,
        speechModelId,
        musicModelId,
        timeouts,
    ) {
        fun resolveBound(id: String): ModelSelectionUiModel? =
            if (id.isEmpty()) null else modelsById[id]?.toModelSelectionUiModel(resolver)
        val summaryInfo = resolveBound(summaryModelId)
        val embeddingInfo = resolveBound(embeddingModelId)
        val rerankInfo = resolveBound(rerankModelId)
        val imageInfo = resolveBound(imageModelId)
        val videoInfo = resolveBound(videoModelId)
        val speechInfo = resolveBound(speechModelId)
        val musicInfo = resolveBound(musicModelId)
        DefaultModelsScreenState(
            summaryModelName = if (summaryModelId.isEmpty()) "" else summaryInfo?.displayName ?: summaryModelId,
            embeddingModelName = if (embeddingModelId.isEmpty()) "" else embeddingInfo?.displayName ?: embeddingModelId,
            rerankModelName = if (rerankModelId.isEmpty()) "" else rerankInfo?.displayName ?: rerankModelId,
            imageModelName = if (imageModelId.isEmpty()) "" else imageInfo?.displayName ?: imageModelId,
            videoModelName = if (videoModelId.isEmpty()) "" else videoInfo?.displayName ?: videoModelId,
            speechModelName = if (speechModelId.isEmpty()) "" else speechInfo?.displayName ?: speechModelId,
            musicModelName = if (musicModelId.isEmpty()) "" else musicInfo?.displayName ?: musicModelId,
            summaryProviderName = summaryInfo?.providerName,
            embeddingProviderName = embeddingInfo?.providerName,
            rerankProviderName = rerankInfo?.providerName,
            imageProviderName = imageInfo?.providerName,
            videoProviderName = videoInfo?.providerName,
            speechProviderName = speechInfo?.providerName,
            musicProviderName = musicInfo?.providerName,
            timeouts = timeouts,
        )
    }

    // 完整候选模型列表仅在打开选择器时于后台线程按需构建，避免主页面进页解析数百模型。
    val pickerModelItems by produceState<List<ModelSelectionUiModel>>(
        initialValue = emptyList(),
        activePickerRole,
        allModels,
        resolver,
    ) {
        if (activePickerRole == null) {
            value = emptyList()
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            allModels
                .asSequence()
                .filter { it.enabled }
                .map { model -> model.toModelSelectionUiModel(resolver) }
                .toList()
        }
    }

    val actions = remember(onNavigateBack, onSetPresetModel, onSetModelTimeout) {
        DefaultModelsScreenActions(
            onNavigateBack = onNavigateBack,
            onShowModelPicker = { role ->
                activePickerRole = role
            },
            onClearModel = { role -> onSetPresetModel(role.type, "") },
            onTimeoutChange = onSetModelTimeout,
        )
    }

    DefaultModelsScreenContent(
        state = state,
        actions = actions,
        onMediaModels = onNavigateToMediaModels,
    )

    if (activePickerRole != null) {
        val role = activePickerRole!!
        val currentId = when (role) {
            DefaultModelRole.SUMMARY -> summaryModelId
            DefaultModelRole.EMBEDDING -> embeddingModelId
            DefaultModelRole.RERANK -> rerankModelId
            DefaultModelRole.IMAGE -> imageModelId
            DefaultModelRole.VIDEO -> videoModelId
            DefaultModelRole.SPEECH -> speechModelId
            DefaultModelRole.MUSIC -> musicModelId
        }

        ModelPicker(
            show = true,
            title = stringResource(role.labelRes),
            filterTag = role.filter,
            currentModelId = currentId,
            models = pickerModelItems,
            onDismiss = { activePickerRole = null },
            onSelect = { id, _ ->
                onSetPresetModel(role.type, id)
                activePickerRole = null
            },
        )
    }
}

internal fun resolveDefaultModelName(models: List<ModelSelectionUiModel>, id: String): String {
    if (id.isEmpty()) return ""
    return models.firstOrNull { it.selectionId == id }?.displayName ?: id
}

internal data class DefaultModelsScreenState(
    val summaryModelName: String = "",
    val embeddingModelName: String = "",
    val rerankModelName: String = "",
    val imageModelName: String = "",
    val videoModelName: String = "",
    val speechModelName: String = "",
    val musicModelName: String = "",
    val summaryProviderName: String? = null,
    val embeddingProviderName: String? = null,
    val rerankProviderName: String? = null,
    val imageProviderName: String? = null,
    val videoProviderName: String? = null,
    val speechProviderName: String? = null,
    val musicProviderName: String? = null,
    val timeouts: ModelTimeoutSettings = ModelTimeoutSettings(),
)

internal data class DefaultModelsScreenActions(
    val onNavigateBack: () -> Unit = {},
    val onShowModelPicker: (DefaultModelRole) -> Unit = {},
    val onClearModel: (DefaultModelRole) -> Unit = {},
    val onTimeoutChange: (ModelTimeoutKind, Int) -> Unit = { _, _ -> },
)

@Composable
internal fun DefaultModelsScreenContent(
    state: DefaultModelsScreenState,
    actions: DefaultModelsScreenActions,
    onMediaModels: (() -> Unit)? = null,
) {
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.settings_default_models),
        onBack = actions.onNavigateBack,
    ) { contentPadding ->
        LazyColumn(contentPadding = contentPadding) {
            item("models") {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_default_text_section),
                    ordinal = 1,
                    footer = stringResource(Res.string.settings_model_quick_description),
                    footerModifier = Modifier.testTag("default_model_quick_description"),
                ) {
                    listOf(DefaultModelRole.SUMMARY, DefaultModelRole.EMBEDDING, DefaultModelRole.RERANK).forEach { role ->
                        val (selectedModelName, providerName) = when (role) {
                            DefaultModelRole.SUMMARY -> state.summaryModelName to state.summaryProviderName
                            DefaultModelRole.EMBEDDING -> state.embeddingModelName to state.embeddingProviderName
                            DefaultModelRole.RERANK -> state.rerankModelName to state.rerankProviderName
                            else -> "" to null
                        }
                        DefaultModelSettingItem(
                            role = role,
                            selectedModelName = selectedModelName,
                            onSelectModel = { actions.onShowModelPicker(role) },
                            onClearModel = { actions.onClearModel(role) },
                            providerName = providerName,
                        )
                    }
                }
            }
            item("cloud-media-models") {
                InfinitySettingsSection(
                    title = stringResource(Res.string.settings_default_media_section),
                    ordinal = 2,
                ) {
                    listOf(DefaultModelRole.IMAGE, DefaultModelRole.VIDEO, DefaultModelRole.SPEECH, DefaultModelRole.MUSIC).forEach { role ->
                        val (selectedModelName, providerName) = when (role) {
                            DefaultModelRole.IMAGE -> state.imageModelName to state.imageProviderName
                            DefaultModelRole.VIDEO -> state.videoModelName to state.videoProviderName
                            DefaultModelRole.SPEECH -> state.speechModelName to state.speechProviderName
                            DefaultModelRole.MUSIC -> state.musicModelName to state.musicProviderName
                            else -> "" to null
                        }
                        DefaultModelSettingItem(
                            role = role,
                            selectedModelName = selectedModelName,
                            onSelectModel = { actions.onShowModelPicker(role) },
                            onClearModel = { actions.onClearModel(role) },
                            providerName = providerName,
                        )
                    }
                }
            }
            item("timeouts") {
                ModelTimeoutSection(timeouts = state.timeouts, onTimeoutChange = actions.onTimeoutChange)
            }
        }
    }
}

/** 四类模型各一行“等待响应超时”，点开为预设加自定义的数值弹层；改动立即写入设置。 */
@Composable
private fun ModelTimeoutSection(
    timeouts: ModelTimeoutSettings,
    onTimeoutChange: (ModelTimeoutKind, Int) -> Unit,
) {
    val unit = stringResource(Res.string.settings_model_timeout_unit)
    InfinitySettingsSection(
        title = stringResource(Res.string.settings_model_timeout_section),
        ordinal = 3,
    ) {
        ModelTimeoutKind.entries.forEach { kind ->
            val spec = remember(kind, unit) { modelTimeoutSpec(kind, unit) }
            InfinityNumericSetting(
                title = stringResource(kind.labelRes),
                value = timeouts.seconds(kind),
                spec = spec,
                onValueChange = { onTimeoutChange(kind, it.toInt()) },
                modifier = Modifier.testTag("model_timeout:${kind.name.lowercase()}"),
            )
        }
    }
}

private val ModelTimeoutKind.labelRes: StringResource
    get() = when (this) {
        ModelTimeoutKind.LLM -> Res.string.settings_model_timeout_llm
        ModelTimeoutKind.IMAGE -> Res.string.settings_model_image
        ModelTimeoutKind.EMBEDDING -> Res.string.settings_model_embedding
        ModelTimeoutKind.RERANK -> Res.string.settings_model_rerank
    }

private fun DefaultModelRole.vectorIcon() = when (this) {
    DefaultModelRole.SUMMARY -> Icons.AutoMirrored.Rounded.ShortText
    DefaultModelRole.EMBEDDING -> Icons.Rounded.Hub
    DefaultModelRole.RERANK -> Icons.AutoMirrored.Rounded.Sort
    DefaultModelRole.IMAGE -> Icons.Rounded.Image
    DefaultModelRole.VIDEO -> Icons.Rounded.Movie
    DefaultModelRole.SPEECH -> Icons.Rounded.RecordVoiceOver
    DefaultModelRole.MUSIC -> Icons.Rounded.MusicNote
}

@Composable
internal fun DefaultModelSettingItem(
    role: DefaultModelRole,
    selectedModelName: String,
    onSelectModel: () -> Unit,
    onClearModel: () -> Unit,
    providerName: String? = null,
) {
    val selectModelLabel = stringResource(Res.string.common_model_picker_title)
    val clearLabel = stringResource(Res.string.common_cd_clear)
    val subtitleText = when {
        selectedModelName.isEmpty() -> stringResource(Res.string.settings_not_set)
        !providerName.isNullOrBlank() -> "$selectedModelName · ${providerDisplayName(providerName, protocol = null)}" // wrap-check: allow 单行模型与提供商短语副标题
        else -> selectedModelName
    }
    Column {
        InfinitySettingsItem(
            icon = role.vectorIcon(),
            title = stringResource(role.labelRes),
            subtitle = subtitleText,
            subtitleIsIdentifier = selectedModelName.isNotEmpty(),
            onClick = onSelectModel,
            showChevron = selectedModelName.isEmpty(),
            modifier = Modifier
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .testTag("default_model_role:${role.type}"),
            onClickLabel = selectModelLabel,
            trailingContent = if (selectedModelName.isEmpty()) null else {
                {
                    InfinityIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = clearLabel,
                        onClick = onClearModel,
                        variant = InfinityIconButtonVariant.Ghost,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("default_model_clear:${role.type}"),
                    )
                }
            },
        )
    }
}
