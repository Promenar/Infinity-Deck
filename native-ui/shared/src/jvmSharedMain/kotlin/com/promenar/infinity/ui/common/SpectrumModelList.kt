package com.promenar.infinity.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_model_picker_empty
import com.promenar.infinity.resources.model_editor_list_separator
import com.promenar.infinity.resources.provider_models_capability_audio_input
import com.promenar.infinity.resources.provider_models_capability_audio_output
import com.promenar.infinity.resources.provider_models_capability_internet
import com.promenar.infinity.resources.provider_models_capability_video
import com.promenar.infinity.resources.provider_models_capability_vision
import com.promenar.infinity.resources.provider_models_context_description
import com.promenar.infinity.resources.provider_models_default_provider
import com.promenar.infinity.resources.provider_models_type_chat
import com.promenar.infinity.resources.provider_models_type_music
import com.promenar.infinity.resources.provider_models_type_realtime
import com.promenar.infinity.resources.provider_models_type_reasoning
import com.promenar.infinity.resources.provider_models_type_rerank
import com.promenar.infinity.resources.provider_models_type_speech
import com.promenar.infinity.resources.provider_models_type_video
import com.promenar.infinity.resources.spectrum_all_providers
import com.promenar.infinity.resources.spectrum_cache
import com.promenar.infinity.resources.spectrum_computer
import com.promenar.infinity.resources.spectrum_context
import com.promenar.infinity.resources.spectrum_embedding
import com.promenar.infinity.resources.spectrum_empty
import com.promenar.infinity.resources.spectrum_image
import com.promenar.infinity.resources.spectrum_no_features
import com.promenar.infinity.resources.spectrum_reset
import com.promenar.infinity.resources.spectrum_search
import com.promenar.infinity.resources.spectrum_search_short
import com.promenar.infinity.resources.spectrum_structured
import com.promenar.infinity.resources.spectrum_tool
import com.promenar.infinity.resources.spectrum_unknown_context
import com.promenar.infinity.resources.spectrum_unknown_features
import com.promenar.infinity.resources.spectrum_unknown_type
import com.promenar.infinity.ui.common.network.ModelNetworkLight
import com.promenar.infinity.ui.common.network.ModelNetworkLightBadge
import com.promenar.infinity.ui.common.network.NetworkLightsUiState
import com.promenar.infinity.ui.common.network.lightFor
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import org.jetbrains.compose.resources.stringResource

private val featureIcons = mapOf(
    ModelCapability.REASONING to Icons.Rounded.Psychology,
    ModelCapability.TOOL_CALLING to Icons.Rounded.Build,
    ModelCapability.VISION_INPUT to Icons.Rounded.Visibility,
    ModelCapability.WEB_ACCESS to Icons.Rounded.Language,
    ModelCapability.AUDIO_INPUT to Icons.Rounded.Mic,
    ModelCapability.AUDIO_OUTPUT to Icons.AutoMirrored.Rounded.VolumeUp,
    ModelCapability.VIDEO_INPUT to Icons.Rounded.Videocam,
    ModelCapability.STRUCTURED_OUTPUT to Icons.Rounded.DataObject,
    ModelCapability.PROMPT_CACHING to Icons.Rounded.Cached,
    ModelCapability.COMPUTER_USE to Icons.Rounded.Laptop,
)

@Composable
private fun spectrumLabels() = SpectrumLabels(
    types = mapOf(
        "chat" to stringResource(Res.string.provider_models_type_chat),
        "reasoning" to stringResource(Res.string.provider_models_type_reasoning),
        "embedding" to stringResource(Res.string.spectrum_embedding),
        "rerank" to stringResource(Res.string.provider_models_type_rerank),
        "image" to stringResource(Res.string.spectrum_image),
        "speech" to stringResource(Res.string.provider_models_type_speech),
        "music" to stringResource(Res.string.provider_models_type_music),
        "video" to stringResource(Res.string.provider_models_type_video),
        "realtime" to stringResource(Res.string.provider_models_type_realtime),
        "unknown" to stringResource(Res.string.spectrum_unknown_type),
    ),
    features = mapOf(
        ModelCapability.REASONING to stringResource(Res.string.provider_models_type_reasoning),
        ModelCapability.TOOL_CALLING to stringResource(Res.string.spectrum_tool),
        ModelCapability.VISION_INPUT to stringResource(Res.string.provider_models_capability_vision),
        ModelCapability.WEB_ACCESS to stringResource(Res.string.provider_models_capability_internet),
        ModelCapability.AUDIO_INPUT to stringResource(Res.string.provider_models_capability_audio_input),
        ModelCapability.AUDIO_OUTPUT to stringResource(Res.string.provider_models_capability_audio_output),
        ModelCapability.VIDEO_INPUT to stringResource(Res.string.provider_models_capability_video),
        ModelCapability.STRUCTURED_OUTPUT to stringResource(Res.string.spectrum_structured),
        ModelCapability.PROMPT_CACHING to stringResource(Res.string.spectrum_cache),
        ModelCapability.COMPUTER_USE to stringResource(Res.string.spectrum_computer),
    ),
    unknownContext = stringResource(Res.string.spectrum_unknown_context),
    unknownFeatures = stringResource(Res.string.spectrum_unknown_features),
    noFeatures = stringResource(Res.string.spectrum_no_features),
    separator = stringResource(Res.string.model_editor_list_separator),
)

internal fun spectrumGutter(width: Dp, fontScale: Float) = when {
    width >= 620.dp * fontScale -> 24.dp
    width < 360.dp * fontScale -> 12.dp
    else -> 16.dp
}

@Composable
internal fun SpectrumModelList(
    models: List<ModelSelectionUiModel>,
    selectedModelId: String,
    onSelect: (ModelSelectionUiModel) -> Unit,
    modifier: Modifier = Modifier,
    networkLights: NetworkLightsUiState? = null,
    session: Boolean = false,
) {
    var query by remember { mutableStateOf("") }
    SpectrumModelList(models, selectedModelId, onSelect, modifier, networkLights, session, query) { query = it }
}

@Composable
internal fun SpectrumModelList(
    models: List<ModelSelectionUiModel>,
    selectedModelId: String,
    onSelect: (ModelSelectionUiModel) -> Unit,
    modifier: Modifier,
    networkLights: NetworkLightsUiState?,
    session: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val labels = spectrumLabels()
    val defaultProvider = stringResource(Res.string.provider_models_default_provider)
    val protocols = ProtocolType.entries.associateWith { it.label() }
    val catalog = remember(models, labels, protocols, defaultProvider) {
        SpectrumModelIndex(models, labels) { model ->
            providerDisplayName(
                name = model.providerName,
                protocol = null,
                protocolLabel = { protocols.getValue(it) },
                defaultLabel = model.providerId.ifBlank { defaultProvider },
            )
        }
    }
    val available = catalog.available
    val providers = catalog.providers
    var origin by remember(providers, available) { mutableStateOf<String?>(null) }
    var filters by remember(available) { mutableStateOf(emptySet<ModelCapability>()) }
    val shown = remember(catalog, query, origin, filters) { catalog.filter(query, filters, origin) }
    val focus = LocalFocusManager.current
    val accent = MaterialTheme.colorScheme.primary
    val upperBound = catalog.upperBound
    // 初次打开时显示当前模型附近的条目，选择本身不触发列表位移。
    val launchRow = remember(catalog) {
        val pos = catalog.rows.indexOfFirst { it.model.selectionId == selectedModelId }
        if (pos < 4) 0 else pos - 1
    }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (query.isBlank()) launchRow else 0)
    LaunchedEffect(query, origin, filters, launchRow) {
        val initial = query.isBlank() && origin == null && filters.isEmpty()
        list.scrollToItem(if (initial) launchRow else 0)
    }
    val motion = rememberAnimationsEnabled()
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 620.dp * fontScale
        val small = maxWidth < 360.dp * fontScale
        val gutter = spectrumGutter(maxWidth, fontScale)
        val scaleWidth = (maxWidth - gutter * 2f) * 0.29f
        Column(Modifier.fillMaxSize().padding(horizontal = gutter)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                InfinitySearchBar(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f),
                    fieldModifier = Modifier.testTag("model_search"),
                    placeholder = stringResource(if (small) Res.string.spectrum_search_short else Res.string.spectrum_search),
                    onEscape = { if (query.isNotEmpty()) onQueryChange("") else focus.clearFocus() },
                )
                if (wide) {
                    Spacer(Modifier.width(16.dp))
                    ResultCount(shown.size, models.size, accent)
                }
            }
            if (models.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityScrollingLine(Modifier.weight(1f), fadeWidth = 16.dp) {
                        if (available.isEmpty()) {
                            FilterMenu(
                                text = origin ?: defaultProvider,
                                options = listOf(stringResource(Res.string.spectrum_all_providers)) + providers,
                                active = providers.indexOfFirst { it == origin } + 1,
                                accent = accent,
                            ) { origin = providers.getOrNull(it - 1) }
                        }
                        available.forEach { feature ->
                            InfinityFilterChip(
                                selected = feature in filters,
                                onClick = { filters = if (feature in filters) filters - feature else filters + feature },
                                label = { Text(labels.features.getValue(feature), maxLines = 1, softWrap = false) },
                                leadingIcon = { Icon(featureIcons.getValue(feature), null, Modifier.size(15.dp)) },
                                accentOverride = accent,
                                shape = InfinityShapeTokens.Small,
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                    }
                    if (!wide) {
                        Spacer(Modifier.width(10.dp))
                        ResultCount(shown.size, models.size, accent)
                    }
                }
            }
            if (upperBound > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 10.dp, end = if (small) 36.dp else 40.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.spectrum_context), style = MaterialTheme.typography.labelMedium, color = accent)
                    if (wide) Spacer(Modifier.weight(1f)) else Spacer(Modifier.width(12.dp))
                    Row(
                        if (wide) Modifier.width(scaleWidth) else Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "0", style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
                            color = accent, maxLines = 1, softWrap = false,
                        )
                        TokenScale(upperBound, upperBound, accent, Modifier.weight(1f))
                        Text(
                            formatModelSelectionContextShort(upperBound).orEmpty(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
                            color = accent, maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize().selectableGroup()
                        .then(if (session) Modifier.testTag(UiTags.CHAT_MODEL_LIST) else Modifier)
                        .verticalFadingEdges(list.canScrollBackward, list.canScrollForward, 15.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                ) {
                    if (shown.isEmpty()) {
                        item(key = "empty") {
                            Column(
                                Modifier.fillMaxWidth().padding(top = 24.dp).then(if (motion) Modifier.animateItem() else Modifier),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    stringResource(if (models.isEmpty()) Res.string.common_model_picker_empty else Res.string.spectrum_empty),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (models.isNotEmpty()) {
                                    InfinityButton(stringResource(Res.string.spectrum_reset), {
                                        onQueryChange("")
                                        filters = emptySet()
                                        origin = null
                                        focus.clearFocus()
                                    }, size = InfinityButtonSize.Compact)
                                }
                            }
                        }
                    }
                    itemsIndexed(shown, key = { _, row -> "model:${row.model.selectionId}" }) { index, row ->
                        val model = row.model
                        val tag = if (session) UiTags.chatModelOption(model.selectionId) else "model_picker_item:${model.selectionId}"
                        ModelLine(
                            entry = row,
                            labels = labels,
                            index = index,
                            size = shown.size,
                            wide = wide,
                            small = small,
                            accent = accent,
                            checked = model.selectionId == selectedModelId,
                            light = networkLights?.lightFor(model),
                            upperBound = upperBound,
                            scaleWidth = scaleWidth,
                            motion = motion,
                            modifier = (if (motion) Modifier.animateItem() else Modifier).testTag(tag),
                        ) {
                            focus.clearFocus()
                            onSelect(model)
                        }
                    }
                }
                InfinityVerticalScrollbar(list)
            }
        }
    }
}

@Composable
private fun FilterMenu(
    text: String,
    options: List<String>,
    active: Int,
    accent: Color,
    onChange: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Box {
        InfinityFilterChip(
            modifier = Modifier.infinityMenuHost(open),
            selected = active > 0,
            onClick = { focus.clearFocus(); open = true },
            label = { Text(text, Modifier.widthIn(max = 110.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(Icons.Rounded.ExpandMore, null, Modifier.size(16.dp)) },
            accentOverride = accent,
        )
        InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { i, label ->
                InfinityMenuItem(
                    text = { InfinityHeaderTitle(label, heading = false) },
                    selected = i == active,
                    onClick = { open = false; onChange(i) },
                )
            }
        }
    }
}

@Composable
private fun ResultCount(count: Int, total: Int, accent: Color) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace)
        Text("$count", style = style, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, softWrap = false)
        Text("/ $total", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ModelLine(
    entry: SpectrumModelEntry,
    labels: SpectrumLabels,
    index: Int,
    size: Int,
    wide: Boolean,
    small: Boolean,
    accent: Color,
    checked: Boolean,
    light: ModelNetworkLight?,
    upperBound: Int,
    scaleWidth: Dp,
    motion: Boolean,
    modifier: Modifier,
    choose: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val duration = if (motion) 160 else 0
    val ink by animateColorAsState(if (checked) accent else c.onSurface, tween(duration))
    val fill by animateFloatAsState(if (checked) 1f else 0f, tween(duration))
    val inset = 10.dp
    val brandGap = if (small) 9.dp else 12.dp
    ProvideGroupedPress {
        Column(
            modifier.fillMaxWidth().clip(InfinityShapeTokens.Small)
                .background(Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.13f * fill), accent.copy(alpha = 0.045f * fill)),
                ))
                .infinityPointerHand()
                .selectable(
                    selected = checked, role = Role.RadioButton,
                    onClick = { haptics.select(checked); choose() },
                ),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    ModelBrandTile(
                        modelId = entry.model.remoteModelId.ifBlank { entry.id },
                        secondarySource = entry.name, size = 38.dp,
                        shape = RoundedCornerShape(11.dp), withHairlineBorder = true,
                        fallbackIcon = when (entry.model.workload) {
                            ModelWorkload.IMAGE_GENERATION -> Icons.Rounded.Image
                            ModelWorkload.VIDEO -> Icons.Rounded.Movie
                            ModelWorkload.MUSIC -> Icons.Rounded.MusicNote
                            ModelWorkload.SPEECH -> Icons.Rounded.Mic
                            else -> Icons.Rounded.Memory
                        },
                    )
                    if (light != null) {
                        ModelNetworkLightBadge(
                            light, c.surfaceContainer, Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp),
                        )
                    }
                }
                Spacer(Modifier.width(brandGap))
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    val title = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    if (checked) {
                        InfinityMarqueeText(entry.name, Modifier.fillMaxWidth(), title, ink, fadeWidth = 16.dp)
                    } else {
                        InfinityHeaderTitle(entry.name, Modifier.fillMaxWidth(), title, ink, heading = false)
                    }
                    IdentityLine(entry)
                    CapabilityLine(entry, labels, accent)
                    if (upperBound > 0 && !wide) {
                        TokenScale(entry.context, upperBound, accent, Modifier.fillMaxWidth())
                    }
                }
                if (wide && upperBound > 0) {
                    Spacer(Modifier.width(20.dp))
                    TokenScale(entry.context, upperBound, accent, Modifier.width(scaleWidth))
                }
                Spacer(Modifier.width(if (small) 4.dp else 8.dp))
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Check,
                        null, Modifier.size(20.dp).alpha(fill), tint = accent,
                    )
                }
            }
            if (index + 1 < size) {
                InfinityGroupDivider(startInset = 0.dp)
            }
        }
    }
}

@Composable
private fun IdentityLine(entry: SpectrumModelEntry) {
    val c = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val providerMax = maxWidth * 0.44f
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            InfinityScrollingLine(Modifier.widthIn(max = providerMax), fadeWidth = 10.dp) {
                Text(entry.provider, style = style, color = c.onSurfaceVariant, softWrap = false, maxLines = 1)
            }
            Text(" / ", style = style, color = c.outline, maxLines = 1, softWrap = false)
            InfinityScrollingLine(Modifier.weight(1f), fadeWidth = 12.dp) {
                Text(entry.id, style = style, color = c.onSurfaceVariant, softWrap = false, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CapabilityLine(entry: SpectrumModelEntry, labels: SpectrumLabels, accent: Color) {
    val c = MaterialTheme.colorScheme
    val tinted = entry.typeKey == "reasoning"
    val badges = remember(entry) {
        entry.known.filterNot { tinted && it == ModelCapability.REASONING }
            .map { ModelCapabilityBadge(featureIcons.getValue(it), labels.features.getValue(it)) }
    }
    InfinityScrollingLine(Modifier.fillMaxWidth(), fadeWidth = 10.dp) {
        ModelCapabilityBadges(
            typeLabel = entry.kind,
            capabilities = badges,
            contextLabel = entry.contextLabel,
            contextDescription = entry.context?.let {
                stringResource(Res.string.provider_models_context_description, it.toString())
            } ?: labels.unknownContext,
            capabilitiesDescription = entry.description,
            typeContainerColor = if (tinted) accent.copy(alpha = 0.11f) else c.secondaryContainer.copy(alpha = 0.70f),
            typeContentColor = if (tinted) accent else c.onSecondaryContainer,
        )
        if (entry.known.isEmpty()) {
            Text(
                entry.description, Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                maxLines = 1, softWrap = false,
            )
        }
    }
}

/** 按当前选择器全部模型的最大已知窗口等比投影。未知值留空，筛选不改变标尺。 */
@Composable
private fun TokenScale(tokens: Int?, upper: Int, accent: Color, modifier: Modifier) {
    val quiet = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.height(10.dp)) {
        if (tokens == null || tokens <= 0 || upper <= 0) return@Canvas
        val end = size.width * (tokens.toFloat() / upper).coerceIn(0f, 1f)
        val y = size.height * 0.5f
        val tick = 1.dp.toPx()
        val count = (size.width / 5.dp.toPx()).toInt().coerceIn(1, 100)
        for (i in 0 until count) {
            val x = (i + 0.5f) * size.width / count
            val h = if (i % 5 == 0) 3.5.dp.toPx() else 1.8.dp.toPx()
            drawLine(if (x <= end) accent.copy(alpha = 0.75f) else quiet, Offset(x, y - h), Offset(x, y + h), tick)
        }
        drawLine(accent, Offset(0f, y), Offset(end, y), tick)
    }
}
