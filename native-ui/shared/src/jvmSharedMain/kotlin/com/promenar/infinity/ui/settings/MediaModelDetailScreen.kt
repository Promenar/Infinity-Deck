package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.mediagen.cloud.BillingUnit
import com.promenar.infinity.data.mediagen.cloud.MediaTariff
import com.promenar.infinity.data.model.CloudMediaApi
import com.promenar.infinity.data.model.GEMINI_TTS_PREBUILT_VOICES
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_settings_add_rate
import com.promenar.infinity.resources.media_settings_amount
import com.promenar.infinity.resources.media_settings_audio_format_label
import com.promenar.infinity.resources.media_settings_billing
import com.promenar.infinity.resources.media_settings_billing_unit
import com.promenar.infinity.resources.media_settings_cancel
import com.promenar.infinity.resources.media_settings_capabilities
import com.promenar.infinity.resources.media_settings_currency
import com.promenar.infinity.resources.media_settings_duration
import com.promenar.infinity.resources.media_settings_edit
import com.promenar.infinity.resources.media_settings_free_units
import com.promenar.infinity.resources.media_settings_limit_audio
import com.promenar.infinity.resources.media_settings_limit_images
import com.promenar.infinity.resources.media_settings_limit_videos
import com.promenar.infinity.resources.media_settings_limits
import com.promenar.infinity.resources.media_settings_modes
import com.promenar.infinity.resources.media_settings_native_audio
import com.promenar.infinity.resources.media_settings_per_units
import com.promenar.infinity.resources.media_settings_prompt_format
import com.promenar.infinity.resources.media_settings_prompt_generic
import com.promenar.infinity.resources.media_settings_prompt_h3
import com.promenar.infinity.resources.media_settings_prompt_seedance
import com.promenar.infinity.resources.media_settings_providers
import com.promenar.infinity.resources.media_settings_rate_free_units
import com.promenar.infinity.resources.media_settings_rate_unit_price
import com.promenar.infinity.resources.media_settings_reference_input
import com.promenar.infinity.resources.media_settings_references
import com.promenar.infinity.resources.media_settings_remove_rate
import com.promenar.infinity.resources.media_settings_save
import com.promenar.infinity.resources.media_settings_specs
import com.promenar.infinity.resources.media_settings_supported
import com.promenar.infinity.resources.media_settings_tariff_unknown
import com.promenar.infinity.resources.media_settings_type
import com.promenar.infinity.resources.media_settings_unsupported
import com.promenar.infinity.resources.media_settings_voice_footer
import com.promenar.infinity.resources.media_settings_voice_label
import com.promenar.infinity.resources.media_settings_voice_section
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.rememberLastNonNull
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MediaModelDetailScreenContent(
    model: ModelInfo,
    state: MediaSettingsUiState,
    onBack: () -> Unit = {},
    onMode: (CharacterReferenceMode) -> Unit = {},
    onReferenceUp: (String) -> Unit = {},
    onSaveVoice: (String, () -> Unit) -> Unit = { _, _ -> },
    onSaveTariff: (MediaTariffDraft, () -> Unit) -> Unit = { _, _ -> },
    onRetry: () -> Unit = {},
) {
    val settings = model.effectiveMediaSettings() ?: return
    val caps = settings.capabilities
    var editing by remember(model.id) { mutableStateOf(false) }
    var draft by remember(model.id, settings.tariff) { mutableStateOf(MediaTariffDraft.from(settings.tariff)) }
    var voiceDraft by remember(model.id, settings.options.voiceId) { mutableStateOf(settings.options.voiceId) }
    MediaSettingsPage(model.name, onBack) {
        MediaOperationState(state, onRetry)
        MediaValue(stringResource(Res.string.media_settings_providers), model.providerName)
        MediaCapabilitiesSection(settings.group, caps)
        if (settings.group == MediaGroup.SPEECH) {
            InfinitySettingsSection(
                title = stringResource(Res.string.media_settings_voice_section),
                footer = stringResource(Res.string.media_settings_voice_footer),
            ) {
                if (settings.api == CloudMediaApi.GEMINI_TTS) {
                    InfinitySegmentedControl(
                        segments = GEMINI_TTS_PREBUILT_VOICES.map { InfinitySegment(it, it) },
                        selected = voiceDraft.trim().takeIf { it in GEMINI_TTS_PREBUILT_VOICES },
                        onSelect = { selectedVoice ->
                            voiceDraft = selectedVoice
                            onSaveVoice(selectedVoice) {}
                        },
                        enabled = !state.busy,
                        compact = true,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaFormField(
                        label = stringResource(Res.string.media_settings_voice_label),
                        value = voiceDraft,
                        onChange = { voiceDraft = it },
                        enabled = !state.busy,
                    )
                    if (voiceDraft.trim() != settings.options.voiceId.trim()) {
                        MediaAction(
                            text = stringResource(Res.string.media_settings_save),
                            onClick = { onSaveVoice(voiceDraft.trim()) {} },
                            enabled = !state.busy,
                            primary = true,
                        )
                    }
                }
                MediaValue(
                    stringResource(Res.string.media_settings_audio_format_label),
                    settings.options.audioFormat.uppercase(),
                )
            }
        }
        if (caps.maxImages > 0) {
            InfinitySettingsSection(title = stringResource(Res.string.media_settings_reference_input)) {
                val referenceSegments = ArrayList<InfinitySegment<CharacterReferenceMode>>(CharacterReferenceMode.entries.size)
                for (mode in CharacterReferenceMode.entries) {
                    referenceSegments.add(InfinitySegment(mode, referenceModeLabel(mode)))
                }
                InfinitySegmentedControl(
                    segments = referenceSegments,
                    selected = caps.characterReferenceMode,
                    onSelect = onMode,
                    enabled = !state.busy,
                    fillWidth = true,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                )
            }
            AnimatedVisibility(
                visible = caps.characterReferenceMode == CharacterReferenceMode.SEPARATE,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                InfinitySettingsSection(title = stringResource(Res.string.media_settings_references)) {
                    ReferenceOrderList(caps.referenceOrder, !state.busy, onReferenceUp)
                }
            }
        }
        InfinitySettingsSection(title = stringResource(Res.string.media_settings_billing)) {
            AnimatedContent(
                targetState = editing,
                transitionSpec = { InfinityMotion.fadeThrough() },
                label = "media_model_tariff_mode",
            ) { isEditing ->
                Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec())) {
                    if (isEditing) {
                        val validationError = draft.validationError()
                        val lastValidationError = rememberLastNonNull(validationError, model.id)
                        MediaTariffEditor(draft, !state.busy, { draft = it })
                        AnimatedVisibility(
                            visible = validationError != null,
                            enter = InfinityMotion.expandIn,
                            exit = InfinityMotion.shrinkOut,
                        ) {
                            if (lastValidationError != null) {
                                MediaNotice(formErrorLabel(lastValidationError), error = true)
                            }
                        }
                        MediaAction(
                            stringResource(Res.string.media_settings_save),
                            onClick = { onSaveTariff(draft) { editing = false } },
                            enabled = !state.busy && validationError == null,
                            primary = true,
                        )
                        MediaAction(stringResource(Res.string.media_settings_cancel), { editing = false }, !state.busy)
                    } else {
                        MediaTariffValues(settings.tariff)
                        MediaAction(
                            stringResource(Res.string.media_settings_edit),
                            { draft = MediaTariffDraft.from(settings.tariff); editing = true },
                            !state.busy,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MediaCapabilitiesSection(group: MediaGroup, caps: MediaCapabilities, workflowSpecs: List<String> = emptyList()) {
    InfinitySettingsSection(title = stringResource(Res.string.media_settings_capabilities)) {
        MediaValue(stringResource(Res.string.media_settings_type), mediaGroupLabel(group))
        val sortedModes = caps.modes.sortedBy { it.ordinal }
        val modeLabels = ArrayList<String>(sortedModes.size)
        for (mode in sortedModes) {
            modeLabels.add(generationModeLabel(mode))
        }
        MediaValue(stringResource(Res.string.media_settings_modes), modeLabels)
        MediaValue(
            stringResource(Res.string.media_settings_limits),
            listOf(
                stringResource(Res.string.media_settings_limit_images, caps.maxImages),
                stringResource(Res.string.media_settings_limit_videos, caps.maxVideos),
                stringResource(Res.string.media_settings_limit_audio, caps.maxAudio),
            ),
        )
        MediaValue(
            stringResource(Res.string.media_settings_native_audio),
            stringResource(if (caps.nativeAudio) Res.string.media_settings_supported else Res.string.media_settings_unsupported),
        )
        val specs = caps.resolutions + if (caps.minDurationSeconds != null || caps.maxDurationSeconds != null) {
            listOf(
                stringResource(
                    Res.string.media_settings_duration,
                    caps.minDurationSeconds?.toString() ?: "—",
                    caps.maxDurationSeconds?.toString() ?: "—",
                ),
            )
        } else {
            emptyList()
        }
        MediaValue(stringResource(Res.string.media_settings_specs), specs.ifEmpty { workflowSpecs.ifEmpty { listOf("—") } })
        MediaValue(
            stringResource(Res.string.media_settings_prompt_format),
            stringResource(
                when (caps.promptFormat) {
                    PromptFormat.H3 -> Res.string.media_settings_prompt_h3
                    PromptFormat.SEEDANCE -> Res.string.media_settings_prompt_seedance
                    PromptFormat.GENERIC -> Res.string.media_settings_prompt_generic
                },
            ),
        )
    }
}

@Composable
private fun MediaTariffValues(tariff: MediaTariff?) {
    if (tariff == null) {
        MediaNotice(stringResource(Res.string.media_settings_tariff_unknown))
    } else {
        MediaValue(stringResource(Res.string.media_settings_currency), tariff.currency)
        tariff.rates.forEach { rate ->
            MediaValue(
                billingUnitLabel(rate.unit),
                listOf(
                    stringResource(Res.string.media_settings_rate_unit_price, rate.amount, rate.perUnits.toString()),
                    stringResource(Res.string.media_settings_rate_free_units, rate.freeUnits.toString()),
                ),
            )
        }
    }
}

@Composable
private fun MediaTariffEditor(draft: MediaTariffDraft, enabled: Boolean, onChange: (MediaTariffDraft) -> Unit) {
    val billingUnitSegments = ArrayList<InfinitySegment<BillingUnit>>(BillingUnit.entries.size)
    for (unit in BillingUnit.entries) {
        billingUnitSegments.add(InfinitySegment(unit, billingUnitLabel(unit)))
    }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MediaFormField(stringResource(Res.string.media_settings_currency), draft.currency, { onChange(draft.copy(currency = it)) }, enabled)
        draft.rates.forEachIndexed { index, rate ->
            fun change(value: MediaRateDraft) = onChange(draft.copy(rates = draft.rates.toMutableList().also { it[index] = value }))
            Text(stringResource(Res.string.media_settings_billing_unit), style = MaterialTheme.typography.labelMedium)
            InfinitySegmentedControl(
                segments = billingUnitSegments,
                selected = rate.unit,
                onSelect = { change(rate.copy(unit = it)) },
                enabled = enabled,
            )
            MediaFormField(stringResource(Res.string.media_settings_amount), rate.amount, { change(rate.copy(amount = it)) }, enabled, KeyboardType.Decimal)
            MediaFormField(stringResource(Res.string.media_settings_per_units), rate.perUnits, { change(rate.copy(perUnits = it)) }, enabled, KeyboardType.Number)
            MediaFormField(stringResource(Res.string.media_settings_free_units), rate.freeUnits, { change(rate.copy(freeUnits = it)) }, enabled, KeyboardType.Number)
            MediaAction(stringResource(Res.string.media_settings_remove_rate), { onChange(draft.copy(rates = draft.rates.filterIndexed { i, _ -> i != index })) }, enabled)
        }
        val nextUnit = BillingUnit.entries.firstOrNull { unit -> draft.rates.none { it.unit == unit } }
        if (nextUnit != null) {
            MediaAction(
                stringResource(Res.string.media_settings_add_rate),
                { onChange(draft.copy(rates = draft.rates + MediaRateDraft(unit = nextUnit))) },
                enabled,
            )
        }
    }
}

@Composable
internal fun MediaFormField(label: String, value: String, onChange: (String) -> Unit, enabled: Boolean, keyboardType: KeyboardType = KeyboardType.Text) {
    InfinityTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        textStyle = LocalTextStyle.current.forInput(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    )
}
