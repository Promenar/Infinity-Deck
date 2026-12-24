@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationImportant
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.state.StoryProjectedField
import com.promenar.infinity.data.story.state.StoryRuleThresholdBand
import com.promenar.infinity.data.story.state.StoryRuleWeightedTerm
import com.promenar.infinity.data.story.state.StoryStateFieldRef
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateRuleEngine
import com.promenar.infinity.data.story.state.StoryStateRuleKind
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.hierarchicalTransition
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.theater_action_delete
import com.promenar.infinity.resources.theater_rules_acl_error
import com.promenar.infinity.resources.theater_rules_acl_ok
import com.promenar.infinity.resources.theater_rules_add_btn
import com.promenar.infinity.resources.theater_rules_band_add
import com.promenar.infinity.resources.theater_rules_band_label
import com.promenar.infinity.resources.theater_rules_band_max_label
import com.promenar.infinity.resources.theater_rules_bands_header
import com.promenar.infinity.resources.theater_rules_bias_label
import com.promenar.infinity.resources.theater_rules_count_badge
import com.promenar.infinity.resources.theater_rules_delta_hint
import com.promenar.infinity.resources.theater_rules_delta_title
import com.promenar.infinity.resources.theater_rules_detail_clamped
import com.promenar.infinity.resources.theater_rules_detail_delta_present
import com.promenar.infinity.resources.theater_rules_detail_delta_public
import com.promenar.infinity.resources.theater_rules_detail_disabled
import com.promenar.infinity.resources.theater_rules_detail_sum
import com.promenar.infinity.resources.theater_rules_editor_edit_title
import com.promenar.infinity.resources.theater_rules_editor_new_title
import com.promenar.infinity.resources.theater_rules_empty
import com.promenar.infinity.resources.theater_rules_enabled_title
import com.promenar.infinity.resources.theater_rules_fallback_label
import com.promenar.infinity.resources.theater_rules_fixed_template_badge
import com.promenar.infinity.resources.theater_rules_kind_delta
import com.promenar.infinity.resources.theater_rules_kind_sum
import com.promenar.infinity.resources.theater_rules_kind_threshold
import com.promenar.infinity.resources.theater_rules_max_label
import com.promenar.infinity.resources.theater_rules_min_label
import com.promenar.infinity.resources.theater_rules_no_eligible_fields
import com.promenar.infinity.resources.theater_rules_only_present_title
import com.promenar.infinity.resources.theater_rules_save_enable
import com.promenar.infinity.resources.theater_rules_save_update
import com.promenar.infinity.resources.theater_rules_section_title
import com.promenar.infinity.resources.theater_rules_select_field_title
import com.promenar.infinity.resources.theater_rules_source_field
import com.promenar.infinity.resources.theater_rules_switch_field
import com.promenar.infinity.resources.theater_rules_target_field
import com.promenar.infinity.resources.theater_rules_term_add
import com.promenar.infinity.resources.theater_rules_terms_header
import com.promenar.infinity.resources.theater_rules_weight_label
import com.promenar.infinity.resources.theater_state_clock_cancelled
import com.promenar.infinity.resources.theater_state_clock_secret_badge
import com.promenar.infinity.resources.theater_state_clock_triggered
import com.promenar.infinity.resources.theater_state_inventory_adjust
import com.promenar.infinity.resources.theater_state_inventory_count
import com.promenar.infinity.resources.theater_state_inventory_decrease_cd
import com.promenar.infinity.resources.theater_state_inventory_edit_title
import com.promenar.infinity.resources.theater_state_inventory_empty
import com.promenar.infinity.resources.theater_state_inventory_increase_cd
import com.promenar.infinity.resources.theater_state_inventory_name_placeholder
import com.promenar.infinity.resources.theater_state_inventory_note_placeholder
import com.promenar.infinity.resources.theater_state_inventory_remove_cd
import com.promenar.infinity.resources.theater_state_inventory_save
import com.promenar.infinity.resources.theater_state_list_add_item
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TheaterEvolutionPillButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val effectiveAccent = if (enabled) accent else scheme.onSurfaceVariant.copy(alpha = 0.45f)
    val bg = if (filled) effectiveAccent else effectiveAccent.copy(alpha = if (dark) 0.16f else 0.11f)
    val content = if (filled) scheme.onPrimary else effectiveAccent
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = InfinityShapeTokens.Chip,
        color = bg,
        border = if (filled) null else BorderStroke(0.65.dp, effectiveAccent.copy(alpha = 0.36f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
internal fun TheaterClockFieldBlock(
    title: String,
    clock: TheaterClockValueUi,
    isSecret: Boolean,
    accentColor: Color,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val triggered = clock.isTriggered
    val cancelled = clock.isCancelled
    val effectiveAccent = when {
        triggered -> scheme.error
        cancelled -> scheme.onSurfaceVariant
        isSecret -> domain.warning
        else -> accentColor
    }
    val containerBg = when {
        triggered -> scheme.error.copy(alpha = if (dark) 0.12f else 0.08f)
        isSecret -> palette.chip
        else -> Color.Transparent
    }
    val containerBorder = when {
        triggered -> BorderStroke(0.75.dp, scheme.error.copy(alpha = 0.45f))
        isSecret -> BorderStroke(0.65.dp, effectiveAccent.copy(alpha = 0.36f))
        else -> null
    }
    val innerPadding = if (triggered || isSecret) 9.dp else 0.dp

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = containerBg,
        border = containerBorder,
    ) {
        Column(
            modifier = Modifier.padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = when {
                        triggered -> Icons.Rounded.NotificationImportant
                        isSecret -> Icons.Rounded.Lock
                        else -> Icons.Rounded.Schedule
                    },
                    contentDescription = null,
                    tint = effectiveAccent,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (triggered) FontWeight.SemiBold else FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                when {
                    triggered -> TheaterTagBadge(
                        text = stringResource(Res.string.theater_state_clock_triggered),
                        accent = scheme.error,
                    )
                    cancelled -> TheaterTagBadge(
                        text = stringResource(Res.string.theater_state_clock_cancelled),
                        accent = scheme.onSurfaceVariant,
                    )
                    isSecret -> TheaterTagBadge(
                        text = stringResource(Res.string.theater_state_clock_secret_badge),
                        accent = effectiveAccent,
                        icon = Icons.Rounded.Lock,
                    )
                    !clock.deadline.isNullOrBlank() -> Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.chip)
                            .border(0.5.dp, palette.hairline, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = clock.deadline,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Text(
                    text = formatClockCompactSummary(clock),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = effectiveAccent,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            val segments = clock.discreteSegmentCount
            if (segments != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (index in 0 until segments) {
                        val filled = index < clock.current
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) effectiveAccent
                                    else palette.hairline.copy(alpha = if (dark) 0.85f else 0.75f),
                                ),
                        )
                    }
                }
            } else {
                InfinityLinearProgressIndicator(
                    progress = { clock.ratio },
                    modifier = Modifier.fillMaxWidth(),
                    color = effectiveAccent,
                    trackColor = palette.hairline,
                )
            }

            if (!clock.onTrigger.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = if (triggered) scheme.error else scheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = clock.onTrigger,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (triggered) scheme.error else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TheaterInventoryFieldBlock(
    field: StoryProjectedField,
    items: List<TheaterInventoryItemUi>,
    isDirectorView: Boolean,
    accentColor: Color,
    palette: TheaterObsidianPalette,
    onQuickAdjustItem: ((itemIndex: Int, delta: Double) -> Unit)? = null,
    onOpenEditor: (() -> Unit)? = null,
    initialStepperIndex: Int? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()
    var activeStepperIndex by remember(field.id, items.size) {
        mutableStateOf(
            initialStepperIndex?.takeIf { isDirectorView && it in items.indices }
                ?: if (isDirectorView && onQuickAdjustItem != null && items.isNotEmpty()) 0 else null,
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Inventory2,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = field.label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TheaterTagBadge(
                text = stringResource(Res.string.theater_state_inventory_count, items.size),
                accent = accentColor,
            )
            if (isDirectorView && onOpenEditor != null) {
                TheaterEvolutionPillButton(
                    label = stringResource(Res.string.theater_state_inventory_adjust),
                    icon = Icons.Rounded.Tune,
                    accent = accentColor,
                    onClick = onOpenEditor,
                )
            }
        }

        if (items.isEmpty()) {
            Text(
                text = stringResource(Res.string.theater_state_inventory_empty),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Medium,
                color = palette.chip,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.5.dp, palette.hairline),
            ) {
                Column {
                    items.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                        }
                        val showStepper = isDirectorView && onQuickAdjustItem != null && activeStepperIndex == index
                        TheaterInventoryCompactRow(
                            item = item,
                            showQuickStepper = showStepper,
                            accent = accentColor,
                            palette = palette,
                            animationsEnabled = animationsEnabled,
                            onRowClick = if (isDirectorView && onQuickAdjustItem != null) {
                                {
                                    activeStepperIndex = if (activeStepperIndex == index) null else index
                                }
                            } else {
                                null
                            },
                            onDecrease = { onQuickAdjustItem?.invoke(index, -1.0) },
                            onIncrease = { onQuickAdjustItem?.invoke(index, 1.0) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TheaterInventoryCompactRow(
    item: TheaterInventoryItemUi,
    showQuickStepper: Boolean,
    accent: Color,
    palette: TheaterObsidianPalette,
    animationsEnabled: Boolean,
    onRowClick: (() -> Unit)?,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val rowModifier = Modifier
        .fillMaxWidth()
        .then(if (onRowClick != null) Modifier.clickable(role = Role.Button, onClick = onRowClick) else Modifier)
        .padding(horizontal = 10.dp, vertical = 7.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.note.isNullOrBlank()) {
                Text(
                    text = item.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AnimatedContent(
            targetState = showQuickStepper,
            transitionSpec = {
                if (animationsEnabled) {
                    fadeIn(tween(InfinityMotion.DurationShort)) togetherWith
                        fadeOut(tween(InfinityMotion.DurationShort))
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "theater_inventory_stepper",
        ) { stepperActive ->
            if (stepperActive) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.card)
                        .border(0.65.dp, palette.hairline, CircleShape)
                        .padding(horizontal = 3.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        onClick = onDecrease,
                        shape = CircleShape,
                        color = scheme.onSurface.copy(alpha = 0.08f),
                        modifier = Modifier.size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = stringResource(Res.string.theater_state_inventory_decrease_cd, item.name),
                                tint = scheme.onSurface,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Text(
                        text = formatInventoryQty(item.qty),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    Surface(
                        onClick = onIncrease,
                        shape = CircleShape,
                        color = accent.copy(alpha = if (dark) 0.22f else 0.14f),
                        modifier = Modifier.size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(Res.string.theater_state_inventory_increase_cd, item.name),
                                tint = accent,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(accent.copy(alpha = if (dark) 0.16f else 0.11f))
                        .border(0.5.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = formatInventoryQty(item.qty),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TheaterInventoryEditorCard(
    fieldLabel: String,
    visibilityLabel: String,
    initialItems: List<TheaterInventoryItemUi>,
    palette: TheaterObsidianPalette,
    onCancel: () -> Unit,
    onSave: (List<TheaterInventoryItemUi>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val items = remember(fieldLabel, initialItems) {
        mutableStateListOf<TheaterInventoryItemUi>().apply { addAll(initialItems) }
    }
    var newItemName by remember(fieldLabel) { mutableStateOf("") }
    var newItemNote by remember(fieldLabel) { mutableStateOf("") }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.34f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                InfinityMetaLine(
                    segments = listOf(stringResource(Res.string.theater_state_inventory_edit_title), fieldLabel),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (visibilityLabel.isNotBlank()) {
                    TheaterTagBadge(text = visibilityLabel, accent = scheme.primary, icon = Icons.Rounded.Lock)
                }
            }

            if (items.isEmpty()) {
                Text(
                    text = stringResource(Res.string.theater_state_inventory_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                items.forEachIndexed { index, item ->
                    TheaterInventoryEditableItemRow(
                        item = item,
                        palette = palette,
                        onDecrease = {
                            val nextQty = item.qty - 1.0
                            if (nextQty <= 0.0) {
                                items.removeAt(index)
                            } else {
                                items[index] = item.copy(qty = nextQty)
                            }
                        },
                        onIncrease = {
                            items[index] = item.copy(qty = item.qty + 1.0)
                        },
                        onRemove = { items.removeAt(index) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityTextField(
                    value = newItemName,
                    onValueChange = { newItemName = it.take(StateBoardEngine.MAX_INVENTORY_NAME) },
                    placeholder = {
                        Text(
                            stringResource(Res.string.theater_state_inventory_name_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_state_list_add_item),
                    onClick = {
                        val trimmedName = newItemName.trim()
                        if (trimmedName.isNotEmpty() && items.size < StateBoardEngine.MAX_INVENTORY_ITEMS) {
                            val existingIdx = items.indexOfFirst { it.name == trimmedName }
                            val trimmedNote = newItemNote.trim().takeIf(String::isNotEmpty)
                            if (existingIdx >= 0) {
                                val prev = items[existingIdx]
                                items[existingIdx] = prev.copy(
                                    qty = prev.qty + 1.0,
                                    note = trimmedNote ?: prev.note,
                                )
                            } else {
                                items.add(TheaterInventoryItemUi(trimmedName, 1.0, trimmedNote))
                            }
                            newItemName = ""
                            newItemNote = ""
                        }
                    },
                    enabled = newItemName.isNotBlank() && items.size < StateBoardEngine.MAX_INVENTORY_ITEMS,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Add,
                )
            }

            val animationsEnabled = rememberAnimationsEnabled()
            AnimatedVisibility(
                visible = newItemName.isNotBlank(),
                enter = if (animationsEnabled) {
                    expandVertically(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort))
                } else {
                    EnterTransition.None
                },
                exit = if (animationsEnabled) {
                    shrinkVertically(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort))
                } else {
                    ExitTransition.None
                },
            ) {
                InfinityTextField(
                    value = newItemNote,
                    onValueChange = { newItemNote = it.take(StateBoardEngine.MAX_INVENTORY_NOTE) },
                    placeholder = {
                        Text(
                            stringResource(Res.string.theater_state_inventory_note_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
                InfinityPillButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onCancel,
                    tone = InfinityPillTone.NEUTRAL,
                )
                InfinityPillButton(
                    text = stringResource(Res.string.theater_state_inventory_save),
                    onClick = {
                        val pendingName = newItemName.trim()
                        val finalItems = buildList {
                            addAll(items)
                            if (pendingName.isNotEmpty() && size < StateBoardEngine.MAX_INVENTORY_ITEMS) {
                                val existingIdx = indexOfFirst { it.name == pendingName }
                                val pendingNote = newItemNote.trim().takeIf(String::isNotEmpty)
                                if (existingIdx >= 0) {
                                    val prev = this[existingIdx]
                                    this[existingIdx] = prev.copy(qty = prev.qty + 1.0, note = pendingNote ?: prev.note)
                                } else {
                                    add(TheaterInventoryItemUi(pendingName, 1.0, pendingNote))
                                }
                            }
                        }
                        onSave(finalItems)
                    },
                    tone = InfinityPillTone.PRIMARY,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TheaterInventoryEditorSheet(
    fieldLabel: String,
    visibilityLabel: String,
    initialItems: List<TheaterInventoryItemUi>,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onSave: (List<TheaterInventoryItemUi>) -> Unit,
) {
    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            TheaterInventoryEditorCard(
                fieldLabel = fieldLabel,
                visibilityLabel = visibilityLabel,
                initialItems = initialItems,
                palette = palette,
                onCancel = onDismiss,
                onSave = onSave,
            )
        }
    }
}

@Composable
internal fun TheaterInventoryEditableItemRow(
    item: TheaterInventoryItemUi,
    palette: TheaterObsidianPalette,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = palette.chip,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.5.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.note.isNullOrBlank()) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            InfinityInlineStepper(
                title = item.name,
                value = formatEvolutionNumber(item.qty),
                onDecrease = onDecrease,
                onIncrease = onIncrease,
            )
            InfinityIconButton(
                onClick = onRemove,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.theater_state_inventory_remove_cd, item.name),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun TheaterMicroRulesCard(
    rules: List<StoryStateRule>,
    fieldOptions: List<TheaterRuleFieldOption>,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onAddRule: () -> Unit,
    onEditRule: (StoryStateRule) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(Res.string.theater_rules_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TheaterTagBadge(
                    text = stringResource(Res.string.theater_rules_count_badge, rules.size, StoryStateRuleEngine.MAX_RULES),
                    accent = scheme.primary,
                )
                Spacer(Modifier.weight(1f))
                if (isDirectorView) {
                    TheaterEvolutionPillButton(
                        label = stringResource(Res.string.theater_rules_add_btn),
                        icon = Icons.Rounded.Add,
                        accent = scheme.primary,
                        enabled = rules.size < StoryStateRuleEngine.MAX_RULES && fieldOptions.isNotEmpty(),
                        onClick = onAddRule,
                    )
                }
            }

            if (rules.isEmpty()) {
                Text(
                    text = stringResource(Res.string.theater_rules_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                rules.forEachIndexed { index, rule ->
                    if (index > 0) {
                        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                    }
                    val (tagLabel, tagAccent) = when (rule.kind) {
                        StoryStateRuleKind.PER_PUBLIC_TURN_DELTA ->
                            stringResource(Res.string.theater_rules_kind_delta) to scheme.primary
                        StoryStateRuleKind.THRESHOLD_LABEL ->
                            stringResource(Res.string.theater_rules_kind_threshold) to domain.info
                        StoryStateRuleKind.LINEAR_SUM ->
                            stringResource(Res.string.theater_rules_kind_sum) to domain.success
                    }
                    val detailSegments = buildList {
                        if (!rule.enabled) {
                            add(stringResource(Res.string.theater_rules_detail_disabled))
                        }
                        when (rule) {
                            is StoryStateRule.PerPublicTurnDelta -> {
                                add(stringResource(Res.string.theater_rules_detail_delta_public))
                                if (rule.onlyWhenActorPresent) {
                                    add(stringResource(Res.string.theater_rules_detail_delta_present))
                                } else if (rule.minValue != null || rule.maxValue != null) {
                                    add(stringResource(Res.string.theater_rules_detail_clamped))
                                }
                            }
                            is StoryStateRule.ThresholdLabel -> {
                                rule.bands.take(3).forEach { band ->
                                    add("≤${formatEvolutionNumber(band.maxInclusive)} ${band.label}")
                                }
                                rule.fallbackLabel?.takeIf(String::isNotBlank)?.let { fb ->
                                    val lastMax = rule.bands.lastOrNull()?.maxInclusive
                                    if (lastMax != null) {
                                        add(">${formatEvolutionNumber(lastMax)} $fb")
                                    } else {
                                        add(fb)
                                    }
                                }
                            }
                            is StoryStateRule.LinearSum -> {
                                add(stringResource(Res.string.theater_rules_detail_sum))
                                if (rule.minValue != null || rule.maxValue != null) {
                                    add(stringResource(Res.string.theater_rules_detail_clamped))
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (isDirectorView) {
                                    Modifier.clickable(role = Role.Button) { onEditRule(rule) }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TheaterTagBadge(
                                text = tagLabel,
                                accent = if (rule.enabled) tagAccent else scheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatMicroRuleFormula(rule, fieldOptions),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = if (rule.enabled) scheme.onSurface else scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (detailSegments.isNotEmpty()) {
                            InfinityMetaLine(
                                segments = detailSegments,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class EditableRuleBand(
    val maxText: String,
    val label: String,
)

private data class EditableRuleTerm(
    val option: TheaterRuleFieldOption,
    val weightText: String,
)

private enum class RuleFieldPickerPurpose { TARGET, THRESHOLD_SOURCE, SUM_TERM }

@Composable
internal fun TheaterMicroRuleEditorCard(
    existingRule: StoryStateRule?,
    fieldOptions: List<TheaterRuleFieldOption>,
    palette: TheaterObsidianPalette,
    onCancel: () -> Unit,
    onSave: (StoryStateRule) -> Unit,
    onRequestDelete: ((StoryStateRule) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isEdit = existingRule != null

    var selectedKind by remember(existingRule?.id) {
        mutableStateOf(existingRule?.kind ?: StoryStateRuleKind.PER_PUBLIC_TURN_DELTA)
    }
    var ruleName by remember(existingRule?.id) {
        mutableStateOf(existingRule?.name.orEmpty())
    }
    var enabled by remember(existingRule?.id) {
        mutableStateOf(existingRule?.enabled ?: true)
    }

    val eligibleTargets = remember(fieldOptions, selectedKind) {
        when (selectedKind) {
            StoryStateRuleKind.PER_PUBLIC_TURN_DELTA,
            StoryStateRuleKind.LINEAR_SUM -> fieldOptions.filter { it.isDeltaTarget }
            StoryStateRuleKind.THRESHOLD_LABEL -> fieldOptions.filter { it.isTextTarget }
        }
    }
    val numericSources = remember(fieldOptions) { fieldOptions.filter { it.isNumericSource } }

    var selectedTarget by remember(existingRule?.id, selectedKind, eligibleTargets) {
        mutableStateOf(
            existingRule?.let { resolveRuleFieldOption(it.target, eligibleTargets) }
                ?: eligibleTargets.firstOrNull(),
        )
    }

    // PerPublicTurnDelta state
    var deltaValue by remember(existingRule?.id) {
        mutableDoubleStateOf((existingRule as? StoryStateRule.PerPublicTurnDelta)?.delta ?: 1.0)
    }
    var onlyWhenPresent by remember(existingRule?.id) {
        mutableStateOf((existingRule as? StoryStateRule.PerPublicTurnDelta)?.onlyWhenActorPresent ?: true)
    }
    var minText by remember(existingRule?.id) {
        mutableStateOf(
            when (existingRule) {
                is StoryStateRule.PerPublicTurnDelta -> existingRule.minValue?.let(::formatEvolutionNumber).orEmpty()
                is StoryStateRule.LinearSum -> existingRule.minValue?.let(::formatEvolutionNumber).orEmpty()
                else -> ""
            },
        )
    }
    var maxText by remember(existingRule?.id) {
        mutableStateOf(
            when (existingRule) {
                is StoryStateRule.PerPublicTurnDelta -> existingRule.maxValue?.let(::formatEvolutionNumber).orEmpty()
                is StoryStateRule.LinearSum -> existingRule.maxValue?.let(::formatEvolutionNumber).orEmpty()
                else -> ""
            },
        )
    }

    // ThresholdLabel state
    var thresholdSource by remember(existingRule?.id, numericSources) {
        mutableStateOf(
            (existingRule as? StoryStateRule.ThresholdLabel)?.let { resolveRuleFieldOption(it.source, numericSources) }
                ?: numericSources.firstOrNull(),
        )
    }
    val bands = remember(existingRule?.id) {
        mutableStateListOf<EditableRuleBand>().apply {
            val initial = (existingRule as? StoryStateRule.ThresholdLabel)?.bands.orEmpty()
            if (initial.isNotEmpty()) {
                addAll(initial.map { EditableRuleBand(formatEvolutionNumber(it.maxInclusive), it.label) })
            } else {
                add(EditableRuleBand("30", ""))
                add(EditableRuleBand("60", ""))
            }
        }
    }
    var fallbackLabel by remember(existingRule?.id) {
        mutableStateOf((existingRule as? StoryStateRule.ThresholdLabel)?.fallbackLabel.orEmpty())
    }

    // LinearSum state
    val sumTerms = remember(existingRule?.id, numericSources) {
        mutableStateListOf<EditableRuleTerm>().apply {
            val initial = (existingRule as? StoryStateRule.LinearSum)?.terms.orEmpty()
            if (initial.isNotEmpty()) {
                initial.forEach { term ->
                    resolveRuleFieldOption(term.source, numericSources)?.let { opt ->
                        add(EditableRuleTerm(opt, formatEvolutionNumber(term.weight)))
                    }
                }
            } else {
                numericSources.firstOrNull()?.let { add(EditableRuleTerm(it, "1")) }
            }
        }
    }
    var biasText by remember(existingRule?.id) {
        mutableStateOf(
            (existingRule as? StoryStateRule.LinearSum)?.bias
                ?.takeIf { it != 0.0 }
                ?.let(::formatEvolutionNumber)
                .orEmpty(),
        )
    }

    // 字段选择：≤7 项就地锚定 InfinityDropdownMenu，>7 项在当前弹层内 AnimatedContent 切子页，彻底消除弹层套弹层。
    var dropdownAnchor by remember { mutableStateOf<RuleFieldDropdownAnchor?>(null) }
    var subpagePicker by remember { mutableStateOf<RuleFieldPickerPurpose?>(null) }
    var editingSumTermIndex by remember { mutableStateOf<Int?>(null) }

    val targetOption = selectedTarget
    val sourceCandidates = remember(numericSources, targetOption?.ref) {
        numericSources.filter { it.ref != targetOption?.ref }
    }
    val applyFieldPick: (RuleFieldPickerPurpose, TheaterRuleFieldOption, Int?) -> Unit = { purpose, opt, termIdx ->
        when (purpose) {
            RuleFieldPickerPurpose.TARGET -> selectedTarget = opt
            RuleFieldPickerPurpose.THRESHOLD_SOURCE -> thresholdSource = opt
            RuleFieldPickerPurpose.SUM_TERM -> {
                if (termIdx != null && termIdx in sumTerms.indices) {
                    sumTerms[termIdx] = sumTerms[termIdx].copy(option = opt)
                } else if (sumTerms.size < StoryStateRuleEngine.MAX_LINEAR_SUM_TERMS) {
                    sumTerms.add(EditableRuleTerm(opt, "1"))
                }
            }
        }
    }
    val aclValid = remember(selectedKind, targetOption, thresholdSource, sumTerms.toList()) {
        if (targetOption == null) {
            true
        } else {
            when (selectedKind) {
                StoryStateRuleKind.PER_PUBLIC_TURN_DELTA -> true
                StoryStateRuleKind.THRESHOLD_LABEL -> thresholdSource?.let {
                    canRuleTargetDeriveFromSource(targetOption, it) && it.ref != targetOption.ref
                } ?: false
                StoryStateRuleKind.LINEAR_SUM -> sumTerms.isNotEmpty() && sumTerms.all { term ->
                    canRuleTargetDeriveFromSource(targetOption, term.option) && term.option.ref != targetOption.ref
                }
            }
        }
    }

    val parsedBands = bands.mapNotNull { band ->
        val maxVal = band.maxText.trim().toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@mapNotNull null
        val lbl = band.label.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
        StoryRuleThresholdBand(maxVal, lbl)
    }.sortedBy { it.maxInclusive }

    val parsedTerms = sumTerms.mapNotNull { term ->
        val w = term.weightText.trim().toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@mapNotNull null
        StoryRuleWeightedTerm(term.option.ref, w)
    }

    val canSave = targetOption != null && aclValid && when (selectedKind) {
        StoryStateRuleKind.PER_PUBLIC_TURN_DELTA -> deltaValue != 0.0
        StoryStateRuleKind.THRESHOLD_LABEL -> thresholdSource != null && parsedBands.isNotEmpty()
        StoryStateRuleKind.LINEAR_SUM -> parsedTerms.isNotEmpty() && parsedTerms.size == sumTerms.size
    }

    BackHandler(enabled = subpagePicker != null) {
        subpagePicker = null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        AnimatedContent(
            targetState = subpagePicker,
            transitionSpec = { hierarchicalTransition { if (it != null) 1 else 0 } },
            label = "theater_micro_rule_editor_subpage",
        ) { activeSubpage ->
            if (activeSubpage != null) {
                val candidates = when (activeSubpage) {
                    RuleFieldPickerPurpose.TARGET -> eligibleTargets
                    RuleFieldPickerPurpose.THRESHOLD_SOURCE,
                    RuleFieldPickerPurpose.SUM_TERM -> sourceCandidates
                }
                val selectedRef = when (activeSubpage) {
                    RuleFieldPickerPurpose.TARGET -> selectedTarget?.ref
                    RuleFieldPickerPurpose.THRESHOLD_SOURCE -> thresholdSource?.ref
                    RuleFieldPickerPurpose.SUM_TERM -> editingSumTermIndex?.let { sumTerms.getOrNull(it)?.option?.ref }
                }
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfinityIconButton(
                            onClick = { subpagePicker = null },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(Res.string.common_cancel),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = stringResource(Res.string.theater_rules_select_field_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (candidates.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.theater_rules_no_eligible_fields),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        BettboxListGroup {
                            candidates.forEachIndexed { idx, opt ->
                                if (idx > 0) InfinityGroupDivider()
                                TheaterPickerOptionRow(
                                    label = opt.fieldLabel,
                                    subtitle = opt.ownerLabel,
                                    selected = selectedRef == opt.ref,
                                    onClick = {
                                        applyFieldPick(activeSubpage, opt, editingSumTermIndex)
                                        subpagePicker = null
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(
                        if (isEdit) Res.string.theater_rules_editor_edit_title else Res.string.theater_rules_editor_new_title,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TheaterTagBadge(
                    text = stringResource(Res.string.theater_rules_fixed_template_badge),
                    accent = domain.info,
                )
            }

            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(StoryStateRuleKind.PER_PUBLIC_TURN_DELTA, stringResource(Res.string.theater_rules_kind_delta)),
                    InfinitySegment(StoryStateRuleKind.THRESHOLD_LABEL, stringResource(Res.string.theater_rules_kind_threshold)),
                    InfinitySegment(StoryStateRuleKind.LINEAR_SUM, stringResource(Res.string.theater_rules_kind_sum)),
                ),
                selected = selectedKind,
                onSelect = { if (!isEdit) selectedKind = it },
                compact = true,
                fillWidth = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Medium,
                color = palette.chip,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.5.dp, palette.hairline),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // 目标字段行
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.theater_rules_target_field),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (targetOption != null) {
                                InfinityMetaLine(
                                    segments = listOf(targetOption.ownerLabel, targetOption.fieldLabel),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                )
                            } else {
                                Text(
                                    text = stringResource(Res.string.theater_rules_no_eligible_fields),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (eligibleTargets.isNotEmpty()) {
                            val useDropdown = eligibleTargets.size <= RULE_FIELD_DROPDOWN_MAX
                            Box {
                                TheaterEvolutionPillButton(
                                    label = stringResource(Res.string.theater_rules_switch_field),
                                    icon = if (useDropdown) Icons.Rounded.ExpandMore else Icons.Rounded.SwapHoriz,
                                    accent = scheme.primary,
                                    onClick = {
                                        if (useDropdown) {
                                            dropdownAnchor = RuleFieldDropdownAnchor.Target
                                        } else {
                                            subpagePicker = RuleFieldPickerPurpose.TARGET
                                        }
                                    },
                                )
                                RuleFieldOptionDropdownMenu(
                                    expanded = dropdownAnchor == RuleFieldDropdownAnchor.Target,
                                    candidates = eligibleTargets,
                                    selectedRef = selectedTarget?.ref,
                                    onDismiss = { dropdownAnchor = null },
                                    onSelect = { opt ->
                                        applyFieldPick(RuleFieldPickerPurpose.TARGET, opt, null)
                                        dropdownAnchor = null
                                    },
                                )
                            }
                        }
                    }

                    when (selectedKind) {
                        StoryStateRuleKind.PER_PUBLIC_TURN_DELTA -> {
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(Res.string.theater_rules_delta_title),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(Res.string.theater_rules_delta_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                val deltaDisplay = if (deltaValue > 0.0) {
                                    "+${formatEvolutionNumber(deltaValue)}"
                                } else {
                                    formatEvolutionNumber(deltaValue)
                                }
                                InfinityInlineStepper(
                                    title = stringResource(Res.string.theater_rules_delta_title),
                                    value = deltaDisplay,
                                    onDecrease = {
                                        val next = deltaValue - 1.0
                                        deltaValue = if (next == 0.0) -1.0 else next
                                    },
                                    onIncrease = {
                                        val next = deltaValue + 1.0
                                        deltaValue = if (next == 0.0) 1.0 else next
                                    },
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(Res.string.theater_rules_only_present_title),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinitySwitch(checked = onlyWhenPresent, onCheckedChange = { onlyWhenPresent = it })
                            }
                        }

                        StoryStateRuleKind.THRESHOLD_LABEL -> {
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(Res.string.theater_rules_source_field),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val src = thresholdSource
                                    if (src != null) {
                                        InfinityMetaLine(
                                            segments = listOf(src.ownerLabel, src.fieldLabel),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(Res.string.theater_rules_no_eligible_fields),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (sourceCandidates.isNotEmpty()) {
                                    val useDropdown = sourceCandidates.size <= RULE_FIELD_DROPDOWN_MAX
                                    Box {
                                        TheaterEvolutionPillButton(
                                            label = stringResource(Res.string.theater_rules_switch_field),
                                            icon = if (useDropdown) Icons.Rounded.ExpandMore else Icons.Rounded.SwapHoriz,
                                            accent = scheme.primary,
                                            onClick = {
                                                if (useDropdown) {
                                                    dropdownAnchor = RuleFieldDropdownAnchor.ThresholdSource
                                                } else {
                                                    subpagePicker = RuleFieldPickerPurpose.THRESHOLD_SOURCE
                                                }
                                            },
                                        )
                                        RuleFieldOptionDropdownMenu(
                                            expanded = dropdownAnchor == RuleFieldDropdownAnchor.ThresholdSource,
                                            candidates = sourceCandidates,
                                            selectedRef = thresholdSource?.ref,
                                            onDismiss = { dropdownAnchor = null },
                                            onSelect = { opt ->
                                                applyFieldPick(RuleFieldPickerPurpose.THRESHOLD_SOURCE, opt, null)
                                                dropdownAnchor = null
                                            },
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                            Text(
                                text = stringResource(Res.string.theater_rules_bands_header),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            bands.forEachIndexed { idx, band ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    InfinityTextField(
                                        value = band.maxText,
                                        onValueChange = { bands[idx] = band.copy(maxText = it.take(12)) },
                                        placeholder = { Text(stringResource(Res.string.theater_rules_band_max_label), maxLines = 1, softWrap = false) },
                                        singleLine = true,
                                        compact = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.width(82.dp),
                                    )
                                    InfinityTextField(
                                        value = band.label,
                                        onValueChange = { bands[idx] = band.copy(label = it.take(40)) },
                                        placeholder = { Text(stringResource(Res.string.theater_rules_band_label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        singleLine = true,
                                        compact = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (bands.size > 1) {
                                        InfinityIconButton(
                                            onClick = { bands.removeAt(idx) },
                                            variant = InfinityIconButtonVariant.Ghost,
                                            size = InfinityIconButtonSize.Compact,
                                            contentDescription = stringResource(Res.string.theater_action_delete),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                            if (bands.size < StoryStateRuleEngine.MAX_THRESHOLD_BANDS) {
                                TheaterEvolutionPillButton(
                                    label = stringResource(Res.string.theater_rules_band_add),
                                    icon = Icons.Rounded.Add,
                                    accent = scheme.primary,
                                    onClick = { bands.add(EditableRuleBand("", "")) },
                                )
                            }
                            InfinityTextField(
                                value = fallbackLabel,
                                onValueChange = { fallbackLabel = it.take(40) },
                                label = { Text(stringResource(Res.string.theater_rules_fallback_label)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        StoryStateRuleKind.LINEAR_SUM -> {
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                            Text(
                                text = stringResource(Res.string.theater_rules_terms_header, StoryStateRuleEngine.MAX_LINEAR_SUM_TERMS),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            sumTerms.forEachIndexed { idx, term ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val useDropdown = sourceCandidates.size <= RULE_FIELD_DROPDOWN_MAX
                                    val termDropdownOpen = dropdownAnchor == RuleFieldDropdownAnchor.SumTermReplace(idx)
                                    Box(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            onClick = {
                                                if (sourceCandidates.isEmpty()) return@Surface
                                                if (useDropdown) {
                                                    dropdownAnchor = RuleFieldDropdownAnchor.SumTermReplace(idx)
                                                } else {
                                                    editingSumTermIndex = idx
                                                    subpagePicker = RuleFieldPickerPurpose.SUM_TERM
                                                }
                                            },
                                            shape = InfinityShapeTokens.Chip,
                                            color = palette.card,
                                            border = BorderStroke(0.5.dp, palette.hairline),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .infinityMenuHost(active = termDropdownOpen),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = term.option.fieldLabel,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Icon(
                                                    imageVector = if (useDropdown) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                                                    contentDescription = null,
                                                    tint = scheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        RuleFieldOptionDropdownMenu(
                                            expanded = termDropdownOpen,
                                            candidates = sourceCandidates,
                                            selectedRef = term.option.ref,
                                            onDismiss = { dropdownAnchor = null },
                                            onSelect = { opt ->
                                                applyFieldPick(RuleFieldPickerPurpose.SUM_TERM, opt, idx)
                                                dropdownAnchor = null
                                            },
                                        )
                                    }
                                    InfinityTextField(
                                        value = term.weightText,
                                        onValueChange = { sumTerms[idx] = term.copy(weightText = it.take(10)) },
                                        placeholder = { Text(stringResource(Res.string.theater_rules_weight_label), maxLines = 1, softWrap = false) },
                                        singleLine = true,
                                        compact = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.width(74.dp),
                                    )
                                    if (sumTerms.size > 1) {
                                        InfinityIconButton(
                                            onClick = { sumTerms.removeAt(idx) },
                                            variant = InfinityIconButtonVariant.Ghost,
                                            size = InfinityIconButtonSize.Compact,
                                            contentDescription = stringResource(Res.string.theater_action_delete),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                            if (sumTerms.size < StoryStateRuleEngine.MAX_LINEAR_SUM_TERMS && sourceCandidates.isNotEmpty()) {
                                val useDropdown = sourceCandidates.size <= RULE_FIELD_DROPDOWN_MAX
                                Box {
                                    TheaterEvolutionPillButton(
                                        label = stringResource(Res.string.theater_rules_term_add),
                                        icon = Icons.Rounded.Add,
                                        accent = scheme.primary,
                                        onClick = {
                                            if (useDropdown) {
                                                dropdownAnchor = RuleFieldDropdownAnchor.SumTermAdd
                                            } else {
                                                editingSumTermIndex = null
                                                subpagePicker = RuleFieldPickerPurpose.SUM_TERM
                                            }
                                        },
                                    )
                                    RuleFieldOptionDropdownMenu(
                                        expanded = dropdownAnchor == RuleFieldDropdownAnchor.SumTermAdd,
                                        candidates = sourceCandidates,
                                        selectedRef = null,
                                        onDismiss = { dropdownAnchor = null },
                                        onSelect = { opt ->
                                            applyFieldPick(RuleFieldPickerPurpose.SUM_TERM, opt, null)
                                            dropdownAnchor = null
                                        },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                InfinityTextField(
                                    value = biasText,
                                    onValueChange = { biasText = it.take(12) },
                                    label = { Text(stringResource(Res.string.theater_rules_bias_label)) },
                                    singleLine = true,
                                    compact = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityTextField(
                                    value = minText,
                                    onValueChange = { minText = it.take(12) },
                                    label = { Text(stringResource(Res.string.theater_rules_min_label)) },
                                    singleLine = true,
                                    compact = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityTextField(
                                    value = maxText,
                                    onValueChange = { maxText = it.take(12) },
                                    label = { Text(stringResource(Res.string.theater_rules_max_label)) },
                                    singleLine = true,
                                    compact = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (isEdit) {
                        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(Res.string.theater_rules_enabled_title),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            InfinitySwitch(checked = enabled, onCheckedChange = { enabled = it })
                        }
                    }
                }
            }

            // 防剧透权限校验条
            val aclAccent = if (aclValid) domain.success else scheme.error
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(aclAccent.copy(alpha = if (palette.isDark) 0.12f else 0.09f))
                    .border(0.5.dp, aclAccent.copy(alpha = 0.34f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (aclValid) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = aclAccent,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(
                        if (aclValid) Res.string.theater_rules_acl_ok else Res.string.theater_rules_acl_error,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = aclAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
                if (existingRule != null && onRequestDelete != null) {
                    InfinityPillButton(
                        text = stringResource(Res.string.theater_action_delete),
                        onClick = { onRequestDelete(existingRule) },
                        tone = InfinityPillTone.DESTRUCTIVE,
                    )
                }
                InfinityPillButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onCancel,
                    tone = InfinityPillTone.NEUTRAL,
                )
                InfinityPillButton(
                    text = stringResource(
                        if (isEdit) Res.string.theater_rules_save_update else Res.string.theater_rules_save_enable,
                    ),
                    onClick = {
                        val tgt = targetOption ?: return@InfinityPillButton
                        val id = existingRule?.id ?: "rule_${storyId().take(12)}"
                        val resolvedName = ruleName.trim().ifEmpty { tgt.fieldLabel }.take(StoryStateRuleEngine.MAX_RULE_NAME)
                        val rule = when (selectedKind) {
                            StoryStateRuleKind.PER_PUBLIC_TURN_DELTA -> StoryStateRule.PerPublicTurnDelta(
                                id = id,
                                name = resolvedName,
                                target = tgt.ref,
                                delta = deltaValue,
                                onlyWhenActorPresent = onlyWhenPresent,
                                minValue = minText.trim().toDoubleOrNull(),
                                maxValue = maxText.trim().toDoubleOrNull(),
                                enabled = enabled,
                            )
                            StoryStateRuleKind.THRESHOLD_LABEL -> {
                                val src = thresholdSource ?: return@InfinityPillButton
                                StoryStateRule.ThresholdLabel(
                                    id = id,
                                    name = resolvedName,
                                    target = tgt.ref,
                                    source = src.ref,
                                    bands = parsedBands,
                                    fallbackLabel = fallbackLabel.trim().takeIf(String::isNotEmpty),
                                    enabled = enabled,
                                )
                            }
                            StoryStateRuleKind.LINEAR_SUM -> StoryStateRule.LinearSum(
                                id = id,
                                name = resolvedName,
                                target = tgt.ref,
                                terms = parsedTerms,
                                bias = biasText.trim().toDoubleOrNull() ?: 0.0,
                                minValue = minText.trim().toDoubleOrNull(),
                                maxValue = maxText.trim().toDoubleOrNull(),
                                enabled = enabled,
                            )
                        }
                        onSave(rule)
                    },
                    enabled = canSave,
                    tone = InfinityPillTone.PRIMARY,
                )
            }
        }
            }
        }
    }
}

private const val RULE_FIELD_DROPDOWN_MAX = 7

private sealed interface RuleFieldDropdownAnchor {
    data object Target : RuleFieldDropdownAnchor
    data object ThresholdSource : RuleFieldDropdownAnchor
    data class SumTermReplace(val index: Int) : RuleFieldDropdownAnchor
    data object SumTermAdd : RuleFieldDropdownAnchor
}

@Composable
private fun RuleFieldOptionDropdownMenu(
    expanded: Boolean,
    candidates: List<TheaterRuleFieldOption>,
    selectedRef: StoryStateFieldRef?,
    onDismiss: () -> Unit,
    onSelect: (TheaterRuleFieldOption) -> Unit,
) {
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        alignToAnchorEnd = true,
        maxWidth = 280.dp,
    ) {
        candidates.forEach { opt ->
            InfinityMenuItem(
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = opt.fieldLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = opt.ownerLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                selected = selectedRef != null && selectedRef == opt.ref,
                onClick = { onSelect(opt) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TheaterMicroRuleEditorSheet(
    existingRule: StoryStateRule?,
    fieldOptions: List<TheaterRuleFieldOption>,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onSave: (StoryStateRule) -> Unit,
    onRequestDelete: ((StoryStateRule) -> Unit)? = null,
) {
    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            TheaterMicroRuleEditorCard(
                existingRule = existingRule,
                fieldOptions = fieldOptions,
                palette = palette,
                onCancel = onDismiss,
                onSave = onSave,
                onRequestDelete = onRequestDelete,
            )
        }
    }
}
