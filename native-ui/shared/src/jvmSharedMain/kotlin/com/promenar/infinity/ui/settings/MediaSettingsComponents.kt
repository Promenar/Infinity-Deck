package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.mediagen.cloud.BillingUnit
import com.promenar.infinity.data.mediagen.comfy.ComfyAuthKind
import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_settings_auth_basic
import com.promenar.infinity.resources.media_settings_auth_bearer
import com.promenar.infinity.resources.media_settings_auth_none
import com.promenar.infinity.resources.media_settings_back_full_body
import com.promenar.infinity.resources.media_settings_chat
import com.promenar.infinity.resources.media_settings_checking
import com.promenar.infinity.resources.media_settings_composite
import com.promenar.infinity.resources.media_settings_error_address
import com.promenar.infinity.resources.media_settings_error_amount
import com.promenar.infinity.resources.media_settings_error_credential
import com.promenar.infinity.resources.media_settings_error_currency
import com.promenar.infinity.resources.media_settings_error_duplicate_unit
import com.promenar.infinity.resources.media_settings_error_free_units
import com.promenar.infinity.resources.media_settings_error_name
import com.promenar.infinity.resources.media_settings_error_per_units
import com.promenar.infinity.resources.media_settings_face_close_up
import com.promenar.infinity.resources.media_settings_failed
import com.promenar.infinity.resources.media_settings_front_full_body
import com.promenar.infinity.resources.media_settings_image
import com.promenar.infinity.resources.media_settings_loading
import com.promenar.infinity.resources.media_settings_missing_items
import com.promenar.infinity.resources.media_settings_mode_first
import com.promenar.infinity.resources.media_settings_mode_first_last
import com.promenar.infinity.resources.media_settings_mode_last
import com.promenar.infinity.resources.media_settings_mode_music
import com.promenar.infinity.resources.media_settings_mode_reference
import com.promenar.infinity.resources.media_settings_mode_speech
import com.promenar.infinity.resources.media_settings_mode_text
import com.promenar.infinity.resources.media_settings_move_up
import com.promenar.infinity.resources.media_settings_music
import com.promenar.infinity.resources.media_settings_offline
import com.promenar.infinity.resources.media_settings_online
import com.promenar.infinity.resources.media_settings_pass
import com.promenar.infinity.resources.media_settings_reference_limit
import com.promenar.infinity.resources.media_settings_retry
import com.promenar.infinity.resources.media_settings_review
import com.promenar.infinity.resources.media_settings_separate
import com.promenar.infinity.resources.media_settings_side_full_body
import com.promenar.infinity.resources.media_settings_speech
import com.promenar.infinity.resources.media_settings_unchecked
import com.promenar.infinity.resources.media_settings_unit_characters
import com.promenar.infinity.resources.media_settings_unit_input_audio
import com.promenar.infinity.resources.media_settings_unit_input_images
import com.promenar.infinity.resources.media_settings_unit_input_video
import com.promenar.infinity.resources.media_settings_unit_output_seconds
import com.promenar.infinity.resources.media_settings_unit_task
import com.promenar.infinity.resources.media_settings_unit_tokens
import com.promenar.infinity.resources.media_settings_video
import com.promenar.infinity.resources.media_settings_voice_tag
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.theme.InfinityMotion
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MediaSettingsPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    InfinitySettingsPageLayout(title = title, onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .animateContentSize(InfinityMotion.contentSizeSpec())
                .padding(padding),
            content = content,
        )
    }
}

@Composable
internal fun MediaValue(label: String, value: String) = MediaValue(label, listOf(value))

@Composable
internal fun MediaValue(label: String, segments: List<String>) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (segments.size <= 1) {
            Text(segments.firstOrNull().orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        } else {
            InfinityMetaLine(segments, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** 预检结果标签：通过为绿色，缺项为红色，需复核为黄色。 */
@Composable
internal fun PreflightChip(result: PreflightResult) {
    ProductionStatusChip(
        preflightLabel(result),
        when (result.status) {
            PreflightStatus.PASS -> ProductionTone.SUCCESS
            PreflightStatus.MISSING -> ProductionTone.ERROR
            PreflightStatus.REVIEW -> ProductionTone.WARNING
        },
    )
}

@Composable
internal fun ConnectionChip(value: ComfyConnection) {
    ProductionStatusChip(
        connectionLabel(value),
        when (value) {
            ComfyConnection.ONLINE -> ProductionTone.SUCCESS
            ComfyConnection.OFFLINE -> ProductionTone.ERROR
            ComfyConnection.CHECKING -> ProductionTone.INFO
            ComfyConnection.UNKNOWN -> ProductionTone.NEUTRAL
        },
    )
}

@Composable
internal fun MediaAction(text: String, onClick: () -> Unit, enabled: Boolean = true, primary: Boolean = false) {
    InfinityPillButton(
        text = text,
        onClick = onClick,
        enabled = enabled,
        tone = if (primary) InfinityPillTone.PRIMARY else InfinityPillTone.NEUTRAL,
        compact = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
internal fun MediaNotice(text: String, error: Boolean = false) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(16.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun MediaOperationState(state: MediaSettingsUiState, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(3.dp)) {
        AnimatedVisibility(
            visible = state.busy,
            enter = fadeIn(tween(InfinityMotion.DurationShort)),
            exit = fadeOut(tween(InfinityMotion.DurationShort)),
        ) {
            InfinityLinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp))
        }
    }
    AnimatedVisibility(
        visible = !state.loaded && !state.failed,
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) {
        MediaNotice(stringResource(Res.string.media_settings_loading))
    }
    AnimatedVisibility(
        visible = state.failed,
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) {
        Column(Modifier.fillMaxWidth()) {
            MediaNotice(stringResource(Res.string.media_settings_failed), error = true)
            MediaAction(stringResource(Res.string.media_settings_retry), onRetry, !state.busy)
        }
    }
}

@Composable
internal fun ReferenceOrderList(order: List<String>, enabled: Boolean, onMoveUp: (String) -> Unit) {
    order.forEachIndexed { index, name ->
        val slotLabel = referenceSlotLabel(name)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${index + 1}", Modifier.widthIn(min = 28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(slotLabel, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            InfinityIconButton(onClick = { onMoveUp(name) }, enabled = enabled && index > 0, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(Res.string.media_settings_move_up, slotLabel))
            }
        }
    }
}

@Composable
internal fun referenceSlotLabel(name: String): String = when (name) {
    "front", "front_full_body" -> stringResource(Res.string.media_settings_front_full_body)
    "side", "side_full_body" -> stringResource(Res.string.media_settings_side_full_body)
    "back", "back_full_body" -> stringResource(Res.string.media_settings_back_full_body)
    "face_close_up" -> stringResource(Res.string.media_settings_face_close_up)
    else -> name
}

@Composable
internal fun mediaGroupLabel(group: MediaGroup): String = stringResource(
    when (group) {
        MediaGroup.IMAGE -> Res.string.media_settings_image
        MediaGroup.VIDEO -> Res.string.media_settings_video
        MediaGroup.SPEECH -> Res.string.media_settings_speech
        MediaGroup.MUSIC -> Res.string.media_settings_music
    },
)

internal fun mediaGroupIcon(group: MediaGroup): ImageVector = when (group) {
    MediaGroup.IMAGE -> Icons.Rounded.Image
    MediaGroup.VIDEO -> Icons.Rounded.Movie
    MediaGroup.SPEECH -> Icons.Rounded.RecordVoiceOver
    MediaGroup.MUSIC -> Icons.Rounded.MusicNote
}

@Composable
internal fun generationModeLabel(mode: GenerationMode): String = stringResource(
    when (mode) {
        GenerationMode.TEXT -> Res.string.media_settings_mode_text
        GenerationMode.REFERENCE -> Res.string.media_settings_mode_reference
        GenerationMode.FIRST_FRAME -> Res.string.media_settings_mode_first
        GenerationMode.LAST_FRAME -> Res.string.media_settings_mode_last
        GenerationMode.FIRST_LAST_FRAME -> Res.string.media_settings_mode_first_last
        GenerationMode.SPEECH -> Res.string.media_settings_mode_speech
        GenerationMode.MUSIC -> Res.string.media_settings_mode_music
    },
)

@Composable
internal fun referenceModeLabel(mode: CharacterReferenceMode): String = stringResource(
    if (mode == CharacterReferenceMode.COMPOSITE) Res.string.media_settings_composite else Res.string.media_settings_separate,
)

@Composable
internal fun referenceDescription(value: ReferenceInputDescription): String =
    stringResource(Res.string.media_settings_reference_limit, referenceModeLabel(value.mode), value.limit)

@Composable
internal fun channelDescriptionSegments(row: MediaChannelRow): List<String> {
    val sortedModes = row.channel.capabilities.modes.sortedBy { it.ordinal }
    val voiceId = row.voiceId
    val references = row.references
    val segments = ArrayList<String>(row.sourceSegments.size + sortedModes.size + 2)
    segments.addAll(row.sourceSegments)
    for (mode in sortedModes) {
        segments.add(generationModeLabel(mode))
    }
    if (voiceId != null) {
        segments.add(stringResource(Res.string.media_settings_voice_tag, voiceId))
    }
    if (references != null) {
        segments.add(referenceDescription(references))
    }
    return segments
}

@Composable
internal fun preflightLabel(result: PreflightResult): String {
    val label = templateStatusLabel(result)
    return when (label.status) {
        PreflightStatus.PASS -> stringResource(Res.string.media_settings_pass)
        PreflightStatus.MISSING -> stringResource(Res.string.media_settings_missing_items, label.missingCount)
        PreflightStatus.REVIEW -> stringResource(Res.string.media_settings_review)
    }
}

@Composable
internal fun connectionLabel(value: ComfyConnection): String = stringResource(
    when (value) {
        ComfyConnection.UNKNOWN -> Res.string.media_settings_unchecked
        ComfyConnection.CHECKING -> Res.string.media_settings_checking
        ComfyConnection.ONLINE -> Res.string.media_settings_online
        ComfyConnection.OFFLINE -> Res.string.media_settings_offline
    },
)

@Composable
internal fun authKindLabel(kind: ComfyAuthKind): String = stringResource(
    when (kind) {
        ComfyAuthKind.NONE -> Res.string.media_settings_auth_none
        ComfyAuthKind.BEARER -> Res.string.media_settings_auth_bearer
        ComfyAuthKind.BASIC -> Res.string.media_settings_auth_basic
    },
)

@Composable
internal fun billingUnitLabel(unit: BillingUnit): String = stringResource(
    when (unit) {
        BillingUnit.TOKENS -> Res.string.media_settings_unit_tokens
        BillingUnit.OUTPUT_SECONDS -> Res.string.media_settings_unit_output_seconds
        BillingUnit.INPUT_IMAGES -> Res.string.media_settings_unit_input_images
        BillingUnit.INPUT_VIDEO_SECONDS -> Res.string.media_settings_unit_input_video
        BillingUnit.INPUT_AUDIO_SECONDS -> Res.string.media_settings_unit_input_audio
        BillingUnit.CHARACTERS -> Res.string.media_settings_unit_characters
        BillingUnit.TASK -> Res.string.media_settings_unit_task
    },
)

@Composable
internal fun formErrorLabel(error: MediaFormError): String = stringResource(
    when (error) {
        MediaFormError.NAME -> Res.string.media_settings_error_name
        MediaFormError.ADDRESS -> Res.string.media_settings_error_address
        MediaFormError.CREDENTIAL -> Res.string.media_settings_error_credential
        MediaFormError.CURRENCY -> Res.string.media_settings_error_currency
        MediaFormError.AMOUNT -> Res.string.media_settings_error_amount
        MediaFormError.PER_UNITS -> Res.string.media_settings_error_per_units
        MediaFormError.FREE_UNITS -> Res.string.media_settings_error_free_units
        MediaFormError.DUPLICATE_UNIT -> Res.string.media_settings_error_duplicate_unit
    },
)

@Composable
internal fun providerMediaCountSegments(count: ProviderMediaCount): List<String> = listOf(
    "${stringResource(Res.string.media_settings_chat)} ${count.chat}",
    "${stringResource(Res.string.media_settings_video)} ${count.video}",
    "${stringResource(Res.string.media_settings_speech)} ${count.speech}",
    "${stringResource(Res.string.media_settings_music)} ${count.music}",
    "${stringResource(Res.string.media_settings_image)} ${count.image}",
)
