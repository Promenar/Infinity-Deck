package com.promenar.infinity.recording

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidate
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateCategory
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidateSource
import com.promenar.infinity.recording.contracts.RecordingHotwordExtractionResult
import com.promenar.infinity.recording.contracts.RecordingKnowledgeDocumentSummary
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_cancel
import com.promenar.infinity.recording.resources.recording_close
import com.promenar.infinity.recording.resources.recording_hotword_homophone_footnote
import com.promenar.infinity.recording.resources.recording_hotword_import
import com.promenar.infinity.recording.resources.recording_hotword_import_direct
import com.promenar.infinity.recording.resources.recording_hotword_import_direct_empty
import com.promenar.infinity.recording.resources.recording_hotword_import_extract_action
import com.promenar.infinity.recording.resources.recording_hotword_import_file_error
import com.promenar.infinity.recording.resources.recording_hotword_import_file_loaded
import com.promenar.infinity.recording.resources.recording_hotword_import_file_pick
import com.promenar.infinity.recording.resources.recording_hotword_import_file_sub
import com.promenar.infinity.recording.resources.recording_hotword_import_file_title
import com.promenar.infinity.recording.resources.recording_hotword_import_format
import com.promenar.infinity.recording.resources.recording_hotword_import_glossary_preview
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_doc_sub_kg
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_doc_sub_plain
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_empty
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_extract
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_failed
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_loading
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_pick_prompt
import com.promenar.infinity.recording.resources.recording_hotword_import_kb_section
import com.promenar.infinity.recording.resources.recording_hotword_import_kg_action
import com.promenar.infinity.recording.resources.recording_hotword_import_kg_empty
import com.promenar.infinity.recording.resources.recording_hotword_import_kg_sub
import com.promenar.infinity.recording.resources.recording_hotword_import_kg_title
import com.promenar.infinity.recording.resources.recording_hotword_import_link_only
import com.promenar.infinity.recording.resources.recording_hotword_import_placeholder
import com.promenar.infinity.recording.resources.recording_hotword_import_prose_preview
import com.promenar.infinity.recording.resources.recording_hotword_import_review_action
import com.promenar.infinity.recording.resources.recording_hotword_import_subtitle
import com.promenar.infinity.recording.resources.recording_hotword_import_tab_kb
import com.promenar.infinity.recording.resources.recording_hotword_import_tab_paste
import com.promenar.infinity.recording.resources.recording_hotword_import_waiting
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_action
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_busy
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_done_btn
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_done_sub
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_done_title
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_failed
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_retry
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_running
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_sub
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_title
import com.promenar.infinity.recording.resources.recording_hotword_review_ai_unavailable
import com.promenar.infinity.recording.resources.recording_hotword_review_back
import com.promenar.infinity.recording.resources.recording_hotword_review_cat_general
import com.promenar.infinity.recording.resources.recording_hotword_review_cat_general_heuristic
import com.promenar.infinity.recording.resources.recording_hotword_review_cat_person
import com.promenar.infinity.recording.resources.recording_hotword_review_cat_place
import com.promenar.infinity.recording.resources.recording_hotword_review_cat_term
import com.promenar.infinity.recording.resources.recording_hotword_review_commit
import com.promenar.infinity.recording.resources.recording_hotword_review_deselect_all
import com.promenar.infinity.recording.resources.recording_hotword_review_empty
import com.promenar.infinity.recording.resources.recording_hotword_review_exists_tag
import com.promenar.infinity.recording.resources.recording_hotword_review_select_all
import com.promenar.infinity.recording.resources.recording_hotword_review_stats
import com.promenar.infinity.recording.resources.recording_hotword_review_title
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityTypographicFootnote
import com.promenar.infinity.ui.common.SettingsInput
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

enum class HotwordImportSourceTab { PASTE_FILE, KNOWLEDGE_BASE }

enum class HotwordAiRefinePhase { IDLE, RUNNING, DONE, FAILED }

private val ReviewCategoryOrder = listOf(
    RecordingHotwordCandidateCategory.PLACE_PROJECT,
    RecordingHotwordCandidateCategory.PERSON_ORG,
    RecordingHotwordCandidateCategory.TERM_ACRONYM,
    RecordingHotwordCandidateCategory.GENERAL,
)

/** 第一步：多源导入弹窗（粘贴与文件 + 宿主可选的从资料库与知识图谱）。 */
@Composable
fun RecordingHotwordSourceDialog(
    tab: HotwordImportSourceTab,
    onSelectTab: (HotwordImportSourceTab) -> Unit,
    hasKnowledgeSource: Boolean,
    canReadFiles: Boolean,
    pasteText: String,
    onPasteTextChange: (String) -> Unit,
    loadedFileName: String?,
    loadedFileChars: Int?,
    fileReadError: Boolean,
    onPickFile: () -> Unit,
    offlinePreview: RecordingHotwordExtractionResult?,
    glossaryPreview: RecordingHotwordImport?,
    kbLoading: Boolean,
    kbDocuments: List<RecordingKnowledgeDocumentSummary>,
    kgEntityCount: Int,
    selectedKbIds: Set<String>,
    onToggleKbDoc: (String) -> Unit,
    kbError: Boolean,
    busy: Boolean,
    errorCode: Int?,
    onDismiss: () -> Unit,
    onDirectImportGlossary: () -> Unit,
    onReviewPaste: () -> Unit,
    onReviewKgEntities: () -> Unit,
    onReviewKbDocuments: () -> Unit,
) {
    val activeTab = if (hasKnowledgeSource) tab else HotwordImportSourceTab.PASTE_FILE
    val isLinksOnly = offlinePreview?.detectedLinksOnly == true
    val isStructured = offlinePreview?.detectedStructuredList == true
    val directAdded = glossaryPreview?.added ?: 0
    val hasPasteContent = pasteText.isNotBlank()

    RecordingDialog(
        title = stringResource(Res.string.recording_hotword_import),
        subtitle = stringResource(Res.string.recording_hotword_import_subtitle),
        dismiss = onDismiss,
        icon = Icons.Rounded.FileDownload,
        dismissEnabled = !busy,
        width = 500.dp,
        footer = {
            when (activeTab) {
                HotwordImportSourceTab.PASTE_FILE -> {
                    val primaryText = when {
                        isLinksOnly -> stringResource(Res.string.recording_hotword_import_extract_action)
                        !hasPasteContent -> stringResource(Res.string.recording_hotword_import_direct_empty)
                        isStructured -> if (directAdded > 0) {
                            stringResource(Res.string.recording_hotword_import_direct, directAdded)
                        } else {
                            stringResource(Res.string.recording_hotword_import_direct_empty)
                        }
                        else -> stringResource(Res.string.recording_hotword_import_extract_action)
                    }
                    val primaryEnabled = !busy && hasPasteContent && !isLinksOnly &&
                        (!isStructured || directAdded > 0)
                    val reviewExtra: (@Composable () -> Unit)? = if (hasPasteContent && !isLinksOnly && isStructured && (offlinePreview?.candidates?.isNotEmpty() == true)) {
                        {
                            InfinityButton(
                                text = stringResource(Res.string.recording_hotword_import_review_action),
                                onClick = onReviewPaste,
                                variant = InfinityButtonVariant.Outline,
                                size = InfinityButtonSize.Standard,
                                enabled = !busy,
                                modifier = Modifier.heightIn(min = 44.dp),
                            )
                        }
                    } else null
                    RecordingDialogActions(
                        confirm = primaryText,
                        onConfirm = {
                            if (isStructured) onDirectImportGlossary() else onReviewPaste()
                        },
                        dismiss = onDismiss,
                        enabled = !busy,
                        confirmEnabled = primaryEnabled,
                        extra = reviewExtra,
                    )
                }
                HotwordImportSourceTab.KNOWLEDGE_BASE -> {
                    val count = selectedKbIds.size
                    RecordingDialogActions(
                        confirm = if (count > 0) {
                            stringResource(Res.string.recording_hotword_import_kb_extract, count)
                        } else {
                            stringResource(Res.string.recording_hotword_import_kb_pick_prompt)
                        },
                        onConfirm = onReviewKbDocuments,
                        dismiss = onDismiss,
                        enabled = !busy && !kbLoading,
                        confirmEnabled = count > 0,
                    )
                }
            }
        },
    ) {
        if (hasKnowledgeSource) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(
                        HotwordImportSourceTab.PASTE_FILE,
                        stringResource(Res.string.recording_hotword_import_tab_paste),
                    ),
                    InfinitySegment(
                        HotwordImportSourceTab.KNOWLEDGE_BASE,
                        stringResource(Res.string.recording_hotword_import_tab_kb),
                    ),
                ),
                selected = activeTab,
                onSelect = onSelectTab,
                enabled = !busy,
                fillWidth = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when (activeTab) {
            HotwordImportSourceTab.PASTE_FILE -> {
                if (canReadFiles) {
                    HotwordActionCard(
                        title = loadedFileName ?: stringResource(Res.string.recording_hotword_import_file_title),
                        subtitle = if (loadedFileChars != null) {
                            stringResource(Res.string.recording_hotword_import_file_loaded, loadedFileChars)
                        } else {
                            stringResource(Res.string.recording_hotword_import_file_sub)
                        },
                        highlight = false,
                        trailing = {
                            InfinityButton(
                                text = stringResource(Res.string.recording_hotword_import_file_pick),
                                onClick = onPickFile,
                                variant = InfinityButtonVariant.Outline,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Description,
                                enabled = !busy,
                            )
                        },
                    )
                }

                SettingsInput(
                    value = pasteText,
                    onValueChange = onPasteTextChange,
                    label = stringResource(Res.string.recording_hotword_import_format),
                    placeholder = stringResource(Res.string.recording_hotword_import_placeholder),
                    singleLine = false,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )

                HotwordSourceStatusStrip(
                    fileReadError = fileReadError,
                    isLinksOnly = isLinksOnly,
                    hasPasteContent = hasPasteContent,
                    isStructured = isStructured,
                    glossaryPreview = glossaryPreview,
                    candidateCount = offlinePreview?.candidates?.size ?: 0,
                )

                InfinityTypographicFootnote(
                    text = stringResource(Res.string.recording_hotword_homophone_footnote),
                )
            }
            HotwordImportSourceTab.KNOWLEDGE_BASE -> {
                HotwordActionCard(
                    title = stringResource(Res.string.recording_hotword_import_kg_title),
                    subtitle = if (kgEntityCount > 0) {
                        stringResource(Res.string.recording_hotword_import_kg_sub, kgEntityCount)
                    } else {
                        stringResource(Res.string.recording_hotword_import_kg_empty)
                    },
                    highlight = true,
                    trailing = {
                        InfinityButton(
                            text = stringResource(Res.string.recording_hotword_import_kg_action),
                            onClick = onReviewKgEntities,
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Compact,
                            enabled = !busy && !kbLoading && kgEntityCount > 0,
                        )
                    },
                )

                Text(
                    text = stringResource(Res.string.recording_hotword_import_kb_section),
                    style = InfinityTypography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )

                HotwordKnowledgeDocumentList(
                    loading = kbLoading,
                    documents = kbDocuments,
                    selectedIds = selectedKbIds,
                    enabled = !busy,
                    onToggle = onToggleKbDoc,
                )

                if (kbError) {
                    Text(
                        text = stringResource(Res.string.recording_hotword_import_kb_failed),
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }

        if (errorCode != null) {
            Text(
                text = recordingMessageText(errorCode),
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** 第二步：统一候选热词勾选与按需 AI 提炼确认层（粘贴/本地文件/资料库/图谱/Android 外部分享共用）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordingHotwordReviewDialog(
    originSubtitle: String,
    detectedLinksOnly: Boolean,
    candidates: List<RecordingHotwordCandidate>,
    usedAi: Boolean,
    canRunAi: Boolean,
    aiModelLabel: String?,
    aiPhase: HotwordAiRefinePhase,
    committing: Boolean,
    errorCode: Int?,
    onToggleCandidate: (Int) -> Unit,
    onToggleAll: () -> Unit,
    onRunAiRefine: () -> Unit,
    onCommit: () -> Unit,
    onBack: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val indexed = remember(candidates) { candidates.withIndex().toList() }
    val selectable = remember(candidates) { candidates.filterNot { it.alreadyExists } }
    val selectedCount = remember(selectable) { selectable.count { it.selected } }
    val existingCount = remember(candidates) { candidates.count { it.alreadyExists } }
    val allSelected = selectable.isNotEmpty() && selectedCount == selectable.size
    val grouped = remember(indexed) {
        val byCat = indexed.groupBy { it.value.category }
        ReviewCategoryOrder.mapNotNull { cat ->
            byCat[cat]?.takeIf { it.isNotEmpty() }?.let { cat to it }
        }
    }
    val busy = committing || aiPhase == HotwordAiRefinePhase.RUNNING

    RecordingDialog(
        title = stringResource(Res.string.recording_hotword_review_title),
        subtitle = originSubtitle,
        dismiss = onDismiss,
        icon = Icons.Rounded.Check,
        dismissEnabled = !busy,
        width = 500.dp,
        footer = {
            if (detectedLinksOnly) {
                InfinityButton(
                    text = stringResource(Res.string.recording_close),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.heightIn(min = 44.dp),
                )
            } else {
                RecordingDialogActions(
                    confirm = stringResource(Res.string.recording_hotword_review_commit, selectedCount),
                    onConfirm = onCommit,
                    dismiss = onBack ?: onDismiss,
                    cancel = stringResource(if (onBack != null) Res.string.recording_hotword_review_back else Res.string.recording_cancel),
                    enabled = !busy,
                    confirmEnabled = selectedCount > 0,
                )
            }
        },
    ) {
        if (detectedLinksOnly) {
            HotwordLinkOnlyBanner()
        } else {
            if (canRunAi) {
                val aiTitle = when (aiPhase) {
                    HotwordAiRefinePhase.IDLE -> stringResource(Res.string.recording_hotword_review_ai_title)
                    HotwordAiRefinePhase.RUNNING -> stringResource(Res.string.recording_hotword_review_ai_running)
                    HotwordAiRefinePhase.DONE -> stringResource(Res.string.recording_hotword_review_ai_done_title)
                    HotwordAiRefinePhase.FAILED -> stringResource(Res.string.recording_hotword_review_ai_failed)
                }
                val aiSub = when (aiPhase) {
                    HotwordAiRefinePhase.DONE -> aiModelLabel?.let {
                        stringResource(Res.string.recording_hotword_review_ai_done_sub, it)
                    } ?: stringResource(Res.string.recording_hotword_review_ai_done_title)
                    HotwordAiRefinePhase.IDLE,
                    HotwordAiRefinePhase.RUNNING,
                    HotwordAiRefinePhase.FAILED -> aiModelLabel?.let {
                        stringResource(Res.string.recording_hotword_review_ai_sub, it)
                    } ?: stringResource(Res.string.recording_hotword_review_ai_unavailable)
                }
                val aiBtnText = when (aiPhase) {
                    HotwordAiRefinePhase.IDLE -> stringResource(Res.string.recording_hotword_review_ai_action)
                    HotwordAiRefinePhase.RUNNING -> stringResource(Res.string.recording_hotword_review_ai_busy)
                    HotwordAiRefinePhase.DONE -> stringResource(Res.string.recording_hotword_review_ai_done_btn)
                    HotwordAiRefinePhase.FAILED -> stringResource(Res.string.recording_hotword_review_ai_retry)
                }
                HotwordActionCard(
                    title = aiTitle,
                    subtitle = aiSub,
                    highlight = false,
                    trailing = {
                        InfinityButton(
                            text = aiBtnText,
                            onClick = onRunAiRefine,
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = if (aiPhase == HotwordAiRefinePhase.DONE) Icons.Rounded.Check else Icons.Rounded.AutoAwesome,
                            enabled = aiModelLabel != null && !busy && aiPhase != HotwordAiRefinePhase.DONE,
                        )
                    },
                )
            }

            if (candidates.isEmpty()) {
                Text(
                    text = stringResource(Res.string.recording_hotword_review_empty),
                    style = InfinityTypography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(
                            Res.string.recording_hotword_review_stats,
                            selectedCount,
                            selectable.size,
                            existingCount,
                        ),
                        style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    InfinityButton(
                        text = stringResource(
                            if (allSelected) Res.string.recording_hotword_review_deselect_all
                            else Res.string.recording_hotword_review_select_all,
                        ),
                        onClick = onToggleAll,
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                        enabled = !busy && selectable.isNotEmpty(),
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    grouped.forEach { (category, list) ->
                        val isHeuristicGeneral = category == RecordingHotwordCandidateCategory.GENERAL &&
                            !usedAi &&
                            list.any { it.value.source == RecordingHotwordCandidateSource.DOCUMENT_HEURISTIC }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Text(
                                text = categoryLabel(category, isHeuristicGeneral),
                                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                list.forEach { (index, candidate) ->
                                    HotwordCandidatePill(
                                        candidate = candidate,
                                        enabled = !busy && !candidate.alreadyExists,
                                        onClick = { onToggleCandidate(index) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (errorCode != null) {
            Text(
                text = recordingMessageText(errorCode),
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun categoryLabel(
    category: RecordingHotwordCandidateCategory,
    heuristicGeneral: Boolean,
): String = when (category) {
    RecordingHotwordCandidateCategory.PLACE_PROJECT -> stringResource(Res.string.recording_hotword_review_cat_place)
    RecordingHotwordCandidateCategory.PERSON_ORG -> stringResource(Res.string.recording_hotword_review_cat_person)
    RecordingHotwordCandidateCategory.TERM_ACRONYM -> stringResource(Res.string.recording_hotword_review_cat_term)
    RecordingHotwordCandidateCategory.GENERAL -> stringResource(
        if (heuristicGeneral) Res.string.recording_hotword_review_cat_general_heuristic
        else Res.string.recording_hotword_review_cat_general,
    )
}

@Composable
private fun HotwordCandidatePill(
    candidate: RecordingHotwordCandidate,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(999.dp)
    val selected = candidate.selected && !candidate.alreadyExists
    val containerColor = when {
        candidate.alreadyExists -> scheme.surface
        selected -> scheme.primary.copy(alpha = 0.16f)
        else -> scheme.surface
    }
    val contentColor = when {
        candidate.alreadyExists -> scheme.onSurfaceVariant
        selected -> scheme.primary
        else -> scheme.onSurface
    }
    val borderColor = when {
        candidate.alreadyExists -> scheme.outline
        selected -> scheme.primary.copy(alpha = 0.45f)
        else -> scheme.outline.copy(alpha = 0.72f)
    }
    val existsTag = stringResource(Res.string.recording_hotword_review_exists_tag)

    Box(
        modifier = Modifier
            .alpha(if (candidate.alreadyExists) 0.56f else 1f)
            .clip(shape)
            .background(containerColor, shape)
            .then(
                if (candidate.alreadyExists) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = borderColor,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                            ),
                        )
                    }
                } else {
                    Modifier.border(BorderStroke(1.dp, borderColor), shape)
                },
            )
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Checkbox, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .semantics {
                if (candidate.alreadyExists) stateDescription = existsTag
            }
            .heightIn(min = 34.dp)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = candidate.text,
                style = InfinityTypography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (candidate.spoken.isNotBlank()) {
                Text(
                    text = "=${candidate.spoken}",
                    style = InfinityTypography.labelSmall.copy(fontSize = 11.sp),
                    color = contentColor.copy(alpha = 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (candidate.alreadyExists) {
                Text(
                    text = existsTag,
                    style = InfinityTypography.labelSmall.copy(fontSize = 11.sp),
                    color = contentColor.copy(alpha = 0.80f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun HotwordActionCard(
    title: String,
    subtitle: String,
    highlight: Boolean,
    trailing: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = if (highlight) scheme.primary.copy(alpha = 0.13f) else scheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlight) scheme.primary.copy(alpha = 0.30f) else scheme.outlineVariant.copy(alpha = 0.75f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = InfinityTypography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = InfinityTypography.labelSmall.copy(fontSize = 11.5.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing()
        }
    }
}

@Composable
private fun HotwordSourceStatusStrip(
    fileReadError: Boolean,
    isLinksOnly: Boolean,
    hasPasteContent: Boolean,
    isStructured: Boolean,
    glossaryPreview: RecordingHotwordImport?,
    candidateCount: Int,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    when {
        isLinksOnly -> HotwordLinkOnlyBanner()
        fileReadError -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = scheme.errorContainer.copy(alpha = 0.6f),
            ) {
                Text(
                    text = stringResource(Res.string.recording_hotword_import_file_error),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        hasPasteContent && isStructured && glossaryPreview != null -> {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                shape = RoundedCornerShape(12.dp),
                color = domain.success.copy(alpha = 0.13f),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(
                            Res.string.recording_hotword_import_glossary_preview,
                            glossaryPreview.added,
                            glossaryPreview.existing,
                        ),
                        style = InfinityTypography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = domain.success,
                    )
                }
            }
        }
        hasPasteContent && !isStructured -> {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                shape = RoundedCornerShape(12.dp),
                color = scheme.surfaceContainerHigh,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(Res.string.recording_hotword_import_prose_preview, candidateCount),
                        style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        else -> {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                shape = RoundedCornerShape(12.dp),
                color = scheme.surfaceContainerHigh,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(Res.string.recording_hotword_import_waiting),
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun HotwordLinkOnlyBanner() {
    val domain = MaterialTheme.infinityDomainColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = domain.warning.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = domain.warning,
                modifier = Modifier.padding(top = 1.dp).size(16.dp),
            )
            Text(
                text = stringResource(Res.string.recording_hotword_import_link_only),
                style = InfinityTypography.bodySmall.copy(lineHeight = 18.sp),
                color = domain.warning,
            )
        }
    }
}

@Composable
private fun HotwordKnowledgeDocumentList(
    loading: Boolean,
    documents: List<RecordingKnowledgeDocumentSummary>,
    selectedIds: Set<String>,
    enabled: Boolean,
    onToggle: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.75f)),
    ) {
        when {
            loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(Res.string.recording_hotword_import_kb_loading),
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            documents.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(Res.string.recording_hotword_import_kb_empty),
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    documents.forEachIndexed { index, doc ->
                        val checked = doc.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = enabled, role = Role.Checkbox) { onToggle(doc.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (checked) scheme.primary else scheme.surface)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (checked) scheme.primary else scheme.outline,
                                        shape = RoundedCornerShape(6.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (checked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = doc.title,
                                    style = InfinityTypography.bodySmall.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (doc.kgEntityCount > 0) {
                                        stringResource(Res.string.recording_hotword_import_kb_doc_sub_kg, doc.kgEntityCount)
                                    } else {
                                        stringResource(Res.string.recording_hotword_import_kb_doc_sub_plain)
                                    },
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = scheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = doc.fileTypeLabel,
                                    style = InfinityTypography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (index < documents.lastIndex) {
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}
