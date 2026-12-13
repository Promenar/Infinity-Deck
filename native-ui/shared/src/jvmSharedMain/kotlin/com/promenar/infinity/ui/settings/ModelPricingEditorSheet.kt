package com.promenar.infinity.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.ModelPricingSource
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.model_editor_pricing_source_row
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.resources.token_pricing_action_reset
import com.promenar.infinity.resources.token_pricing_error_invalid
import com.promenar.infinity.resources.token_pricing_error_required
import com.promenar.infinity.resources.token_pricing_field_cache_read
import com.promenar.infinity.resources.token_pricing_field_cache_write
import com.promenar.infinity.resources.token_pricing_field_input
import com.promenar.infinity.resources.token_pricing_field_output
import com.promenar.infinity.resources.token_pricing_placeholder_cache
import com.promenar.infinity.resources.token_pricing_placeholder_input
import com.promenar.infinity.resources.token_pricing_placeholder_output
import com.promenar.infinity.resources.token_pricing_source_catalog
import com.promenar.infinity.resources.token_pricing_source_custom
import com.promenar.infinity.resources.token_pricing_source_none
import com.promenar.infinity.resources.token_pricing_source_static
import com.promenar.infinity.resources.token_pricing_unit_short
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFieldRow
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.theme.InfinitySans
import java.math.BigDecimal
import java.util.Locale
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UsageMicroTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun pricingSourceLabel(source: ModelPricingSource?): String = stringResource(
    when (source) {
        ModelPricingSource.USER_CUSTOM -> Res.string.token_pricing_source_custom
        ModelPricingSource.CATALOG -> Res.string.token_pricing_source_catalog
        ModelPricingSource.STATIC_FALLBACK -> Res.string.token_pricing_source_static
        null -> Res.string.token_pricing_source_none
    },
)

internal fun formatUsdInput(value: Double?): String {
    if (value == null || !value.isFinite() || value < 0.0) return ""
    return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}

internal fun formatUsdPerMillion(value: Double?): String {
    if (value == null || !value.isFinite() || value < 0.0) return "—"
    return "$" + BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}

internal fun formatUsdCostCompact(costUSD: Double): String = when {
    !costUSD.isFinite() || costUSD <= 0.0 -> "$0.00"
    costUSD < 0.0001 -> "<$0.0001"
    costUSD < 1.0 -> String.format(Locale.US, "$%.4f", costUSD)
    else -> String.format(Locale.US, "$%.2f", costUSD)
}

internal fun parseOptionalNonNegativePrice(raw: String): Pair<Double?, Boolean> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null to true
    val parsed = trimmed.toDoubleOrNull()
    return if (parsed != null && parsed.isFinite() && parsed >= 0.0) parsed to true else null to false
}

internal fun parseRequiredNonNegativePrice(raw: String): Pair<Double?, Boolean> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null to false
    val parsed = trimmed.toDoubleOrNull()
    return if (parsed != null && parsed.isFinite() && parsed >= 0.0) parsed to true else null to false
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelPricingEditorSheet(
    modelName: String,
    brandModelId: String,
    providerLabel: String?,
    currentPricing: ModelPricing?,
    pricingSource: ModelPricingSource?,
    hasCustomOverride: Boolean,
    onDismiss: () -> Unit,
    onSave: (ModelPricing?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var inputText by remember(brandModelId, currentPricing) { mutableStateOf(formatUsdInput(currentPricing?.inputPerMillion)) }
    var outputText by remember(brandModelId, currentPricing) { mutableStateOf(formatUsdInput(currentPricing?.outputPerMillion)) }
    var cacheReadText by remember(brandModelId, currentPricing) { mutableStateOf(formatUsdInput(currentPricing?.cacheReadPerMillion)) }
    var cacheWriteText by remember(brandModelId, currentPricing) { mutableStateOf(formatUsdInput(currentPricing?.cacheWritePerMillion)) }
    var submitted by remember(brandModelId) { mutableStateOf(false) }

    val (inputVal, inputOk) = parseRequiredNonNegativePrice(inputText)
    val (outputVal, outputOk) = parseRequiredNonNegativePrice(outputText)
    val (cacheReadVal, cacheReadOk) = parseOptionalNonNegativePrice(cacheReadText)
    val (cacheWriteVal, cacheWriteOk) = parseOptionalNonNegativePrice(cacheWriteText)

    val fieldLabelStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
    )
    val fieldValueStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 14.sp,
        fontFeatureSettings = "tnum",
    )
    val fieldPlaceholderStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = InfinitySans,
        fontSize = 12.5.sp,
    )
    val decimalKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val sourceSegments = listOf(
        stringResource(Res.string.model_editor_pricing_source_row, pricingSourceLabel(pricingSource)),
        stringResource(Res.string.token_pricing_unit_short),
    )

    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModelBrandTile(
                    modelId = brandModelId,
                    size = 36.dp,
                    shape = RoundedCornerShape(10.dp),
                    withHairlineBorder = true,
                    secondarySource = providerLabel,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = modelName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (!providerLabel.isNullOrBlank()) {
                            UsageMicroTag(
                                text = providerLabel,
                                containerColor = scheme.surfaceContainerHighest,
                                contentColor = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    InfinityMetaLine(
                        segments = sourceSegments,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            InfinitySettingsGroup {
                InfinityFieldRow(
                    label = stringResource(Res.string.token_pricing_field_input),
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = stringResource(Res.string.token_pricing_placeholder_input),
                    error = if (submitted && !inputOk) stringResource(Res.string.token_pricing_error_required) else null,
                    monospace = true,
                    keyboardOptions = decimalKeyboard,
                    labelStyle = fieldLabelStyle,
                    textStyle = fieldValueStyle,
                    placeholderStyle = fieldPlaceholderStyle,
                )
                InfinityGroupDivider(startInset = 16.dp)
                InfinityFieldRow(
                    label = stringResource(Res.string.token_pricing_field_output),
                    value = outputText,
                    onValueChange = { outputText = it },
                    placeholder = stringResource(Res.string.token_pricing_placeholder_output),
                    error = if (submitted && !outputOk) stringResource(Res.string.token_pricing_error_required) else null,
                    monospace = true,
                    keyboardOptions = decimalKeyboard,
                    labelStyle = fieldLabelStyle,
                    textStyle = fieldValueStyle,
                    placeholderStyle = fieldPlaceholderStyle,
                )
                InfinityGroupDivider(startInset = 16.dp)
                InfinityFieldRow(
                    label = stringResource(Res.string.token_pricing_field_cache_read),
                    value = cacheReadText,
                    onValueChange = { cacheReadText = it },
                    placeholder = stringResource(Res.string.token_pricing_placeholder_cache),
                    error = if (submitted && !cacheReadOk) stringResource(Res.string.token_pricing_error_invalid) else null,
                    monospace = true,
                    keyboardOptions = decimalKeyboard,
                    labelStyle = fieldLabelStyle,
                    textStyle = fieldValueStyle,
                    placeholderStyle = fieldPlaceholderStyle,
                )
                InfinityGroupDivider(startInset = 16.dp)
                InfinityFieldRow(
                    label = stringResource(Res.string.token_pricing_field_cache_write),
                    value = cacheWriteText,
                    onValueChange = { cacheWriteText = it },
                    placeholder = stringResource(Res.string.token_pricing_placeholder_cache),
                    error = if (submitted && !cacheWriteOk) stringResource(Res.string.token_pricing_error_invalid) else null,
                    monospace = true,
                    keyboardOptions = decimalKeyboard,
                    labelStyle = fieldLabelStyle,
                    textStyle = fieldValueStyle,
                    placeholderStyle = fieldPlaceholderStyle,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasCustomOverride) {
                    InfinityButton(
                        text = stringResource(Res.string.token_pricing_action_reset),
                        onClick = { onSave(null) },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Restore,
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfinityButton(
                        text = stringResource(Res.string.common_cancel),
                        onClick = onDismiss,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    )
                    InfinityButton(
                        text = stringResource(Res.string.shared_btn_save),
                        onClick = {
                            submitted = true
                            if (inputOk && outputOk && cacheReadOk && cacheWriteOk && inputVal != null && outputVal != null) {
                                onSave(
                                    ModelPricing(
                                        inputPerMillion = inputVal,
                                        outputPerMillion = outputVal,
                                        cacheReadPerMillion = cacheReadVal,
                                        cacheWritePerMillion = cacheWriteVal,
                                        cacheWriteLongTtlPerMillion = currentPricing?.cacheWriteLongTtlPerMillion
                                            ?.takeIf { cacheWriteVal == currentPricing.cacheWritePerMillion },
                                    ),
                                )
                            }
                        },
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                    )
                }
            }
        }
    }
}
