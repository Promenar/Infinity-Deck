package com.promenar.infinity.ui.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.story.catalog.StoryActorKind
import com.promenar.infinity.data.story.catalog.StoryCastProfileDiffItem
import com.promenar.infinity.data.story.catalog.StoryCastProposalKind
import com.promenar.infinity.data.story.catalog.StoryCastProposalPayload
import com.promenar.infinity.data.story.catalog.StoryCastProposalStatus
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryProfilePatchMode
import com.promenar.infinity.data.story.catalog.previewStoryCastProfileChanges
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_cast_diff_apply
import com.promenar.infinity.resources.theater_cast_diff_cancel
import com.promenar.infinity.resources.theater_cast_diff_field_appearance
import com.promenar.infinity.resources.theater_cast_diff_field_boundaries
import com.promenar.infinity.resources.theater_cast_diff_field_description
import com.promenar.infinity.resources.theater_cast_diff_field_examples
import com.promenar.infinity.resources.theater_cast_diff_field_mannerisms
import com.promenar.infinity.resources.theater_cast_diff_field_personality
import com.promenar.infinity.resources.theater_cast_diff_field_scenario
import com.promenar.infinity.resources.theater_cast_diff_field_speech_style
import com.promenar.infinity.resources.theater_cast_diff_mode_append
import com.promenar.infinity.resources.theater_cast_diff_mode_replace
import com.promenar.infinity.resources.theater_cast_diff_reason_prefix
import com.promenar.infinity.resources.theater_cast_diff_room_only_badge
import com.promenar.infinity.resources.theater_cast_diff_title
import com.promenar.infinity.resources.theater_cast_library_preview_missing
import com.promenar.infinity.resources.theater_cast_library_preview_title
import com.promenar.infinity.resources.theater_cast_proposal_action_absent_instead
import com.promenar.infinity.resources.theater_cast_proposal_action_archive
import com.promenar.infinity.resources.theater_cast_proposal_action_join
import com.promenar.infinity.resources.theater_cast_proposal_action_review_diff
import com.promenar.infinity.resources.theater_cast_proposal_action_skip
import com.promenar.infinity.resources.theater_cast_proposal_action_tweak
import com.promenar.infinity.resources.theater_cast_proposal_action_view_profile
import com.promenar.infinity.resources.theater_cast_proposal_eyebrow_archive
import com.promenar.infinity.resources.theater_cast_proposal_eyebrow_create
import com.promenar.infinity.resources.theater_cast_proposal_eyebrow_library
import com.promenar.infinity.resources.theater_cast_proposal_eyebrow_profile
import com.promenar.infinity.resources.theater_cast_proposal_title_archive
import com.promenar.infinity.resources.theater_cast_proposal_title_profile
import com.promenar.infinity.resources.theater_cast_tweak_name_label
import com.promenar.infinity.resources.theater_cast_tweak_save_library_desc
import com.promenar.infinity.resources.theater_cast_tweak_save_library_title
import com.promenar.infinity.resources.theater_cast_tweak_title
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionRow
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

/**
 * 舞台流内主持人角色变动提案条（光学左渐隐雾带，支持左滑忽略，无封闭外框与右侧孤立关闭图标）。
 */
@Composable
internal fun TheaterCastProposalStrip(
    proposal: StoryCastProposalPayload,
    busy: Boolean,
    onConfirmDirect: () -> Unit,
    onTweakCreate: () -> Unit,
    onInspectLibraryCard: () -> Unit,
    onMarkAbsentInstead: () -> Unit,
    onReviewProfileDiff: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (proposal.status != StoryCastProposalStatus.PENDING) return
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark

    val (icon, accent, eyebrow, title) = when (proposal.kind) {
        StoryCastProposalKind.CREATE_ROOM_ACTOR -> Quad(
            Icons.Rounded.PersonAddAlt1,
            scheme.primary,
            stringResource(Res.string.theater_cast_proposal_eyebrow_create),
            proposal.actorName,
        )
        StoryCastProposalKind.ADD_FROM_LIBRARY -> Quad(
            Icons.Rounded.Group,
            domain.info,
            stringResource(Res.string.theater_cast_proposal_eyebrow_library),
            proposal.actorName,
        )
        StoryCastProposalKind.ARCHIVE_ACTOR -> Quad(
            Icons.Rounded.Inventory2,
            domain.warning,
            stringResource(Res.string.theater_cast_proposal_eyebrow_archive),
            stringResource(Res.string.theater_cast_proposal_title_archive, proposal.actorName),
        )
        StoryCastProposalKind.UPDATE_ACTOR_PROFILE -> Quad(
            Icons.Rounded.EditNote,
            scheme.tertiary,
            stringResource(Res.string.theater_cast_proposal_eyebrow_profile),
            stringResource(Res.string.theater_cast_proposal_title_profile, proposal.actorName),
        )
    }

    InfinityOpticalVeilContainer(
        accent = accent,
        modifier = modifier,
        onSwipeDismiss = if (busy) null else onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = eyebrow,
                    style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = accent.copy(alpha = if (dark) 0.92f else 0.88f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (proposal.reason.isNotBlank()) {
                    Text(
                        text = proposal.reason,
                        style = InfinityTypography.bodySmall.copy(fontSize = 12.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            when (proposal.kind) {
                StoryCastProposalKind.CREATE_ROOM_ACTOR -> {
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_join),
                        tone = InfinityStripActionTone.Primary,
                        enabled = !busy,
                        onClick = onConfirmDirect,
                    )
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_tweak),
                        tone = InfinityStripActionTone.Secondary,
                        enabled = !busy,
                        onClick = onTweakCreate,
                    )
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_skip),
                        tone = InfinityStripActionTone.QuietDismiss,
                        enabled = !busy,
                        onClick = onDismiss,
                    )
                }
                StoryCastProposalKind.ADD_FROM_LIBRARY -> {
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_join),
                        tone = InfinityStripActionTone.Primary,
                        enabled = !busy,
                        onClick = onConfirmDirect,
                    )
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_view_profile),
                        tone = InfinityStripActionTone.Secondary,
                        enabled = !busy,
                        onClick = onInspectLibraryCard,
                    )
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_skip),
                        tone = InfinityStripActionTone.QuietDismiss,
                        enabled = !busy,
                        onClick = onDismiss,
                    )
                }
                StoryCastProposalKind.ARCHIVE_ACTOR -> {
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_archive),
                        tone = InfinityStripActionTone.Primary,
                        accentOverride = domain.warning,
                        enabled = !busy,
                        onClick = onConfirmDirect,
                    )
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_absent_instead),
                        tone = InfinityStripActionTone.Secondary,
                        enabled = !busy,
                        onClick = onMarkAbsentInstead,
                    )
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_skip),
                        tone = InfinityStripActionTone.QuietDismiss,
                        enabled = !busy,
                        onClick = onDismiss,
                    )
                }
                StoryCastProposalKind.UPDATE_ACTOR_PROFILE -> {
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_review_diff),
                        tone = InfinityStripActionTone.Primary,
                        accentOverride = scheme.tertiary,
                        enabled = !busy,
                        onClick = onReviewProfileDiff,
                    )
                    InfinityStripActionButton(
                        text = stringResource(Res.string.theater_cast_proposal_action_skip),
                        tone = InfinityStripActionTone.QuietDismiss,
                        enabled = !busy,
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}

/**
 * 本房人设修订单层对比确认弹层（仅作用于当前房间快照，绝不改写全局角色库）。
 */
@Composable
internal fun TheaterCastProfileDiffSheet(
    proposal: StoryCastProposalPayload?,
    targetSeat: SessionParticipantEntity?,
    onDismiss: () -> Unit,
    onConfirmApply: (StoryCastProposalPayload) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val active = proposal != null && targetSeat != null
    val diffs = remember(proposal, targetSeat) {
        if (proposal != null && targetSeat != null) {
            previewStoryCastProfileChanges(targetSeat, proposal.profileChanges)
        } else {
            emptyList()
        }
    }

    TheaterCompactOptionSheet(
        show = active,
        title = proposal?.let { stringResource(Res.string.theater_cast_diff_title, it.actorName) },
        onDismiss = onDismiss,
        titleTrailing = {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = scheme.tertiary.copy(alpha = if (dark) 0.16f else 0.11f),
            ) {
                Text(
                    text = stringResource(Res.string.theater_cast_diff_room_only_badge),
                    style = InfinityTypography.labelSmall,
                    color = scheme.tertiary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        centeredMaxWidth = 480.dp,
    ) {
        val current = proposal ?: return@TheaterCompactOptionSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (current.reason.isNotBlank()) {
                Text(
                    text = stringResource(Res.string.theater_cast_diff_reason_prefix, current.reason),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            diffs.forEach { diff ->
                CastProfileDiffFieldBlock(diff = diff)
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.theater_cast_diff_cancel),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_cast_diff_apply),
                    onClick = { onConfirmApply(current) },
                    enabled = diffs.isNotEmpty(),
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CastProfileDiffFieldBlock(diff: StoryCastProfileDiffItem) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val fieldName = when (diff.field) {
        "description" -> stringResource(Res.string.theater_cast_diff_field_description)
        "appearance" -> stringResource(Res.string.theater_cast_diff_field_appearance)
        "personality" -> stringResource(Res.string.theater_cast_diff_field_personality)
        "speechStyle" -> stringResource(Res.string.theater_cast_diff_field_speech_style)
        "mannerisms" -> stringResource(Res.string.theater_cast_diff_field_mannerisms)
        "boundaries" -> stringResource(Res.string.theater_cast_diff_field_boundaries)
        "scenario" -> stringResource(Res.string.theater_cast_diff_field_scenario)
        "messageExamples" -> stringResource(Res.string.theater_cast_diff_field_examples)
        else -> diff.field
    }
    val isAppend = diff.mode == StoryProfilePatchMode.APPEND
    val modeLabel = stringResource(
        if (isAppend) Res.string.theater_cast_diff_mode_append else Res.string.theater_cast_diff_mode_replace,
    )
    val accent = if (isAppend) scheme.primary else scheme.tertiary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(if (dark) InfinityPureWhite.copy(alpha = 0.04f) else scheme.surfaceContainerLow)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        InfinityMetaLine(
            segments = listOf(fieldName, modeLabel),
            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1,
        )
        if (diff.before.isNotBlank()) {
            Text(
                text = diff.before,
                style = if (isAppend) {
                    InfinityTypography.bodySmall
                } else {
                    InfinityTypography.bodySmall.copy(textDecoration = TextDecoration.LineThrough)
                },
                color = scheme.onSurfaceVariant.copy(alpha = if (isAppend) 0.85f else 0.72f),
            )
        }
        Text(
            text = if (isAppend) "+ ${diff.addedText}" else diff.after,
            style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = if (isAppend) accent else scheme.onSurface,
        )
    }
}

/**
 * 新角色提案「微调」单层弹层（支持修改名称、简介、性格、背景，并可选同时存入全局角色库，默认关闭）。
 */
@Composable
internal fun TheaterCastProposalTweakSheet(
    proposal: StoryCastProposalPayload?,
    onDismiss: () -> Unit,
    onConfirmCreate: (proposal: StoryCastProposalPayload, draft: StoryParticipantDraft, saveToLibrary: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("") }
    var scenario by remember { mutableStateOf("") }
    var saveToLibrary by remember { mutableStateOf(false) }

    LaunchedEffect(proposal?.id) {
        if (proposal != null) {
            name = proposal.actorName
            description = proposal.description
            personality = proposal.personality
            scenario = proposal.scenario
            saveToLibrary = false
        }
    }

    TheaterCompactOptionSheet(
        show = proposal != null,
        title = stringResource(Res.string.theater_cast_tweak_title),
        onDismiss = onDismiss,
        centeredMaxWidth = 480.dp,
    ) {
        val current = proposal ?: return@TheaterCompactOptionSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfinityTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text(stringResource(Res.string.theater_cast_tweak_name_label)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = description,
                onValueChange = { description = it.take(1200) },
                label = { Text(stringResource(Res.string.theater_cast_diff_field_description)) },
                minLines = 2,
                maxLines = 4,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = personality,
                onValueChange = { personality = it.take(800) },
                label = { Text(stringResource(Res.string.theater_cast_diff_field_personality)) },
                minLines = 2,
                maxLines = 3,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = scenario,
                onValueChange = { scenario = it.take(800) },
                label = { Text(stringResource(Res.string.theater_cast_diff_field_scenario)) },
                minLines = 2,
                maxLines = 3,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            BettboxListGroup {
                SettingsToggle(
                    title = stringResource(Res.string.theater_cast_tweak_save_library_title),
                    description = stringResource(Res.string.theater_cast_tweak_save_library_desc),
                    checked = saveToLibrary,
                    onCheckedChange = { saveToLibrary = it },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.theater_cast_proposal_action_skip),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_cast_proposal_action_join),
                    onClick = {
                        val draft = StoryParticipantDraft(
                            name = name.trim(),
                            kind = StoryActorKind.CHARACTER,
                            description = description.trim(),
                            appearance = current.appearance,
                            personality = personality.trim(),
                            speechStyle = current.speechStyle,
                            mannerisms = current.mannerisms,
                            boundaries = current.boundaries,
                            scenario = scenario.trim(),
                            messageExamples = current.messageExamples,
                            saveToLibrary = false,
                        )
                        onConfirmCreate(current, draft, saveToLibrary)
                    },
                    enabled = name.isNotBlank(),
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * 角色库候选提案「查看人设」单层弹层（预览完整简介与性格后一键拉入房间）。
 */
@Composable
internal fun TheaterCastLibraryPreviewSheet(
    proposal: StoryCastProposalPayload?,
    card: CharacterCardEntity?,
    onDismiss: () -> Unit,
    onConfirmJoin: (StoryCastProposalPayload) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    TheaterCompactOptionSheet(
        show = proposal != null,
        title = proposal?.let { stringResource(Res.string.theater_cast_library_preview_title, it.actorName) },
        onDismiss = onDismiss,
        centeredMaxWidth = 460.dp,
    ) {
        val current = proposal ?: return@TheaterCompactOptionSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (card == null) {
                Text(
                    text = stringResource(Res.string.theater_cast_library_preview_missing),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                listOf(
                    stringResource(Res.string.theater_cast_diff_field_description) to card.description.ifBlank { card.descriptionShort },
                    stringResource(Res.string.theater_cast_diff_field_personality) to card.personality,
                    stringResource(Res.string.theater_cast_diff_field_scenario) to card.scenario,
                ).filter { (_, value) -> value.isNotBlank() }.forEach { (label, value) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Medium)
                            .background(if (dark) InfinityPureWhite.copy(alpha = 0.04f) else scheme.surfaceContainerLow)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = label,
                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.primary,
                        )
                        Text(
                            text = value,
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurface,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.theater_cast_proposal_action_skip),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_cast_proposal_action_join),
                    onClick = { onConfirmJoin(current) },
                    enabled = card != null,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
