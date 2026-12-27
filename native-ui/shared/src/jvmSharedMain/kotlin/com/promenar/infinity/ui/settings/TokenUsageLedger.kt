package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.rag.KgUsageStore
import com.promenar.infinity.domain.repository.CategoryTokenStats
import com.promenar.infinity.domain.repository.SessionTokenUsage
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.usageColors
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

@Composable
internal fun UsageHeading(title: String, note: String = "", action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 39.dp), verticalAlignment = Alignment.CenterVertically) {
        UsageText(title, 15, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f).semantics { heading() }, lines = 2)
        if (action != null) action()
        else if (note.isNotBlank()) UsageText(note, 12, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun UsageListRow(
    name: String,
    info: List<String>,
    value: String,
    detail: String = "",
    brand: String? = null,
    position: Int? = null,
    progress: Float? = null,
    active: Boolean = false,
    extra: String? = null,
    action: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.usageColors
    val ink = if (active) colors.input else MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val large = LocalDensity.current.fontScale > 1.15f
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                .background(if (active) colors.input.copy(.115f) else Color.Transparent)
                .then(if (action == null) Modifier else Modifier.clickable(role = Role.Button, onClick = action))
                .semantics(mergeDescendants = true) { if (action != null && progress != null) selected = active }
                .padding(horizontal = 4.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (large) 7.dp else 12.dp),
        ) {
            if (brand != null) ModelBrandTile(brand, if (large) 29.dp else 34.dp)
            if (position != null) UsageText(position.toString().padStart(2, '0'), 13, if (position <= 3) colors.input else muted)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                UsageText(name, 15, ink, FontWeight.Medium, lines = 2)
                InfinityMetaLine(
                    segments = info,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum"),
                    color = muted,
                )
                if (extra != null) UsageText(extra, 12, muted, lines = 2)
                if (progress != null) {
                    Spacer(Modifier.height(1.dp))
                    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
                        drawRect(colors.divider)
                        drawRect(colors.input.copy(.9f), size = Size(size.width * progress.coerceIn(0f, 1f), size.height))
                    }
                }
            }
            Column(
                Modifier.widthIn(max = if (large) 108.dp else 130.dp),
                horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                UsageText(value, 14, ink, FontWeight.SemiBold, fit = true)
                if (detail.isNotBlank()) UsageText(detail, 12, muted, fit = true)
            }
            if (action != null) {
                Icon(
                    when {
                        active -> Icons.Rounded.Check
                        progress != null -> Icons.Rounded.FilterList
                        else -> Icons.Rounded.Edit
                    },
                    null, Modifier.size(16.dp), tint = if (active) colors.input else muted,
                )
            }
        }
        HorizontalDivider(color = colors.divider, thickness = .6.dp)
    }
}

@Composable
private fun ProviderLine(row: ProviderUsageInfo, active: Boolean, total: Long, select: (String?) -> Unit) {
    val note = when {
        row.isUnattributed -> stringResource(Res.string.token_provider_legacy_note)
        row.cache.hitRate != null -> stringResource(Res.string.token_cache_hit_short, usageRate(row.cache.hitRate)).replace(' ', '\u00a0')
        else -> null
    }
    val info = listOfNotNull(
        pluralStringResource(Res.plurals.usage_model_count, row.modelCount, row.modelCount), note,
        if (row.pricedModelCount > 0 && row.unpricedModelCount > 0) stringResource(Res.string.token_provider_partial_pricing) else null,
        if (row.cacheDiscountMissing) stringResource(Res.string.token_cost_no_cache_discount) else null,
    )
    UsageListRow(
        name = localizedProviderDisplayName(row),
        info = info,
        value = if (row.pricedModelCount == 0) stringResource(Res.string.usage_no_rates) else usageCost(row.costUSD),
        detail = compactUsageCount(row.totalTokens) + " " + stringResource(Res.string.token_tokens),
        brand = providerBrandHint(row).orEmpty(),
        progress = row.totalTokens.toFloat() / total.coerceAtLeast(1), active = active,
        action = { select(row.providerId) },
    )
}

@Composable
private fun usageInOut(input: Long, output: Long): String {
    val separator = if (LocalDensity.current.fontScale > 1.15f) "\n" else "   "
    return stringResource(Res.string.token_input_label) + "\u00a0" + compactUsageCount(input) + separator +
        stringResource(Res.string.token_output_label) + "\u00a0" + compactUsageCount(output)
}

@Composable
private fun ModelLine(row: ModelCostInfo, updated: Pair<String, Boolean>?, edit: ((String) -> Unit)?) {
    val historical = row.modelId == KgUsageStore.OTHER_MODEL_ID
    val canEdit = !historical && edit != null
    val info = if (row.modelId == updated?.first) {
        listOf(stringResource(if (updated.second) Res.string.token_pricing_saved else Res.string.token_pricing_reset_done))
    } else listOfNotNull(
        localizedModelProviderLabel(row),
        if (row.cache.hitRate != null) stringResource(Res.string.token_cache_hit_short, usageRate(row.cache.hitRate)).replace(' ', '\u00a0') else null,
        if (row.hasCustomPricing) stringResource(Res.string.token_pricing_custom_badge) else null,
        if (row.cacheDiscountMissing) stringResource(Res.string.token_cost_no_cache_discount) else null,
    )
    UsageListRow(
        name = if (historical) stringResource(Res.string.kg_usage_other_models) else row.name,
        info = info,
        value = when {
            row.pricingAvailable -> usageCost(row.costUSD)
            canEdit -> stringResource(Res.string.token_pricing_set_action)
            else -> stringResource(Res.string.usage_no_rates)
        },
        detail = compactUsageCount(row.inputTokens + row.outputTokens) + " " + stringResource(Res.string.token_tokens),
        brand = row.remoteModelId,
        extra = usageInOut(row.inputTokens, row.outputTokens),
        action = if (canEdit) ({ edit?.invoke(row.modelId) }) else null,
    )
}

@Composable
private fun ModelHeading(state: TokenStatsState, select: (String?) -> Unit) {
    val current = state.providerBreakdown.firstOrNull { it.providerId == state.selectedProviderFilterId }
    if (current == null) {
        UsageHeading(stringResource(Res.string.usage_all), pluralStringResource(Res.plurals.usage_model_count, state.modelBreakdown.size, state.modelBreakdown.size))
    } else {
        UsageHeading(stringResource(Res.string.usage_provider_models, localizedProviderDisplayName(current))) {
            InfinityButton(
                stringResource(Res.string.token_filter_clear), { select(null) },
                icon = Icons.Rounded.Close, size = InfinityButtonSize.Compact,
            )
        }
    }
}

@Composable
private fun ProvidersHeading() {
    UsageHeading(stringResource(Res.string.usage_providers), stringResource(Res.string.usage_share))
}

@Composable
private fun UsageColumns(modifier: Modifier, left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Box(Modifier.weight(1f)) { left() }
        Box(Modifier.weight(1.1f)) { right() }
    }
}

internal fun usageProviderKey(id: String) = "provider-$id"

internal fun LazyListScope.usageModels(
    state: TokenStatsState,
    wide: Boolean,
    updated: Pair<String, Boolean>?,
    edit: ((String) -> Unit)?,
    select: (String?) -> Unit,
) {
    val providers = state.providerBreakdown
    val models = state.modelBreakdown
    val total = state.globalInput + state.globalOutput
    if (wide && providers.isNotEmpty()) {
        item("columns") {
            UsageColumns(usageItem(), { ProvidersHeading() }) {
                ModelHeading(state, select)
            }
        }
        items(maxOf(providers.size, models.size), key = { "pair-$it" }) { index ->
            UsageColumns(usageItem().heightIn(min = 89.dp), {
                providers.getOrNull(index)?.let { ProviderLine(it, it.providerId == state.selectedProviderFilterId, total, select) }
            }) {
                val model = models.getOrNull(index)
                if (LocalDesktopReduceMotion.current) {
                    if (model != null) ModelLine(model, updated, edit)
                } else {
                    AnimatedContent(
                        model, contentKey = { it?.modelId }, label = "筛选模型",
                        transitionSpec = { fadeIn(usageFadeIn) togetherWith fadeOut(usageFadeOut) },
                    ) { entry ->
                        if (entry != null) ModelLine(entry, updated, edit)
                    }
                }
            }
        }
        return
    }
    if (providers.isNotEmpty()) {
        item("providers") { Column(usageItem()) { ProvidersHeading() } }
        items(providers.size, key = { usageProviderKey(providers[it].providerId) }) { index ->
            val row = providers[index]
            Column(usageItem()) { ProviderLine(row, row.providerId == state.selectedProviderFilterId, total, select) }
        }
    }
    item("models") {
        Column(usageItem().padding(top = if (providers.isEmpty()) 0.dp else 16.dp)) { ModelHeading(state, select) }
    }
    if (models.isEmpty()) emptyListNote()
    items(models.size, key = { "model-" + models[it].modelId }) { index ->
        Column(usageItem()) { ModelLine(models[index], updated, edit) }
    }
}

private fun LazyListScope.emptyListNote() {
    item("no-details") {
        UsageText(stringResource(Res.string.usage_missing), 14, MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = usageItem().padding(vertical = 12.dp))
    }
}

internal fun LazyListScope.usageSessions(rows: List<SessionTokenUsage>) {
    item("ranking") {
        Column(usageItem()) {
            UsageHeading(stringResource(Res.string.token_top_sessions), if (rows.isEmpty()) "" else stringResource(Res.string.usage_top, rows.size))
        }
    }
    if (rows.isEmpty()) emptyListNote()
    itemsIndexed(rows, key = { _, row -> "session-" + row.sessionId }) { index, row ->
        Column(usageItem()) {
            UsageListRow(
                row.title?.takeIf { it.isNotBlank() } ?: row.sessionId.take(8),
                listOf(usageInOut(row.inputTokens, row.outputTokens)),
                compactUsageCount(row.totalTokens), position = index + 1,
            )
        }
    }
}

internal fun LazyListScope.usageCategories(rows: List<CategoryTokenStats>, total: Long) {
    item("groups") {
        Column(usageItem()) { UsageHeading(stringResource(Res.string.token_usage_categories), stringResource(Res.string.token_tokens)) }
    }
    if (rows.isEmpty()) emptyListNote()
    itemsIndexed(rows, key = { i, _ -> "group-$i" }) { _, row ->
        val category = stringResource(when (row.category) {
            "kg" -> Res.string.token_usage_kg
            "pet" -> Res.string.token_usage_pet
            "subagent" -> Res.string.token_usage_subagent
            else -> Res.string.token_usage_chat
        })
        val notes = listOfNotNull(
            if (row.category == "kg") stringResource(Res.string.kg_usage_calls, row.calls) else null,
            if (row.usage.estimated) stringResource(Res.string.usage_estimated) else null,
        )
        val usage = row.usage
        Column(usageItem()) {
            UsageListRow(
                category, notes,
                extra = usageInOut(usage.inputTokens, usage.outputTokens),
                value = usageNumber(usage.totalTokens), detail = if (total > 0) usageRate(usage.totalTokens.toDouble() / total) else "—",
                progress = usage.totalTokens.toFloat() / total.coerceAtLeast(1),
            )
        }
    }
}
