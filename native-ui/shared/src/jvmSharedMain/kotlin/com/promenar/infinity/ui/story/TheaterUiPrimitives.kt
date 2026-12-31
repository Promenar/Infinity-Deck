package com.promenar.infinity.ui.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import com.promenar.infinity.ui.theme.isSilver
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.infinitySheetContainerColor
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.ModelSelectionFollowDefaultRow
import com.promenar.infinity.ui.common.ModelSelectionListItem
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import com.promenar.infinity.ui.common.parseAgentColor
import com.promenar.infinity.ui.theme.InfinityAvatarInitialInk
import com.promenar.infinity.ui.theme.InfinityKgEntityDark
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.math.abs
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_model_picker_search
import com.promenar.infinity.resources.theater_dice_crit_failure
import com.promenar.infinity.resources.theater_dice_crit_success
import com.promenar.infinity.resources.theater_dice_failure
import com.promenar.infinity.resources.theater_dice_public_prefix
import com.promenar.infinity.resources.theater_dice_secret_prefix
import com.promenar.infinity.resources.theater_dice_success
import com.promenar.infinity.resources.theater_hidden_secret_dice
import com.promenar.infinity.resources.theater_hidden_secret_dice_multi
import com.promenar.infinity.resources.theater_schedule_gm_led
import com.promenar.infinity.resources.theater_schedule_manual
import com.promenar.infinity.resources.theater_schedule_natural
import com.promenar.infinity.resources.theater_schedule_round_robin
import com.promenar.infinity.resources.theater_schedule_short_gm_led
import com.promenar.infinity.resources.theater_schedule_short_manual
import com.promenar.infinity.resources.theater_schedule_short_natural
import com.promenar.infinity.resources.theater_schedule_short_round_robin
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal data class TheaterObsidianPalette(
    val isDark: Boolean,
    val canvas: Color,
    val chrome: Color,
    val card: Color,
    val chip: Color,
    val selectedBubble: Color,
    val hairline: Color,
    val topGlint: Color,
)

@Composable
internal fun rememberTheaterObsidianPalette(): TheaterObsidianPalette {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    return if (isDark) {
        TheaterObsidianPalette(
            isDark = true,
            canvas = if (MaterialTheme.isSilver) scheme.background else InfinityPureBlack,
            chrome = LocalDeckSurfaces.current.solidContainer,
            card = LocalDeckSurfaces.current.dialogContainer,
            chip = LocalDeckSurfaces.current.solidChip,
            selectedBubble = LocalDeckSurfaces.current.menuSelected,
            hairline = InfinityPureWhite.copy(alpha = 0.11f),
            topGlint = InfinityPureWhite.copy(alpha = 0.14f),
        )
    } else {
        TheaterObsidianPalette(
            isDark = false,
            canvas = scheme.background,
            chrome = scheme.surfaceContainerLowest,
            card = scheme.surfaceContainerLow,
            chip = scheme.surfaceContainer,
            selectedBubble = scheme.primaryContainer.copy(alpha = 0.55f),
            hairline = scheme.outlineVariant.copy(alpha = 0.55f),
            topGlint = Color.Transparent,
        )
    }
}

internal fun theaterActorAccent(seed: String, hexOverride: String? = null, isGm: Boolean = false): Color {
    hexOverride?.let(::parseAgentColor)?.let { return it }
    if (isGm) return InfinityKgEntityDark[5]
    val idx = abs(seed.hashCode()) % InfinityKgEntityDark.size
    return InfinityKgEntityDark[idx]
}

internal fun theaterActorInitial(name: String, isGm: Boolean = false): String {
    if (isGm) return "主"
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    val afterDot = trimmed.substringAfter('·', "").trim()
    val source = if (afterDot.isNotEmpty()) afterDot else trimmed
    return source.take(1).uppercase(Locale.ROOT)
}

@Composable
internal fun TheaterActorAvatar(
    name: String,
    avatarPath: String? = null,
    avatarColor: String? = null,
    seed: String = name,
    isGm: Boolean = false,
    size: Dp = 36.dp,
    highlighted: Boolean = false,
    cutoutRingColor: Color? = null,
    cutoutRingWidth: Dp = 2.dp,
    modifier: Modifier = Modifier,
) {
    val accent = theaterActorAccent(seed, avatarColor, isGm)
    val topColor = lerp(LocalDeckSurfaces.current.solidContainer, accent, 0.78f)
    val bottomColor = lerp(LocalDeckSurfaces.current.solidContainer, accent, 0.44f)
    val borderMod = when {
        highlighted -> Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
        cutoutRingColor != null -> Modifier.border(cutoutRingWidth, cutoutRingColor, CircleShape)
        else -> Modifier.border(1.dp, InfinityPureWhite.copy(alpha = 0.22f), CircleShape)
    }
    val normalizedAvatarPath = avatarPath?.takeIf { !isGm && it.isNotBlank() }
    var imageState by remember(normalizedAvatarPath) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    val platformContext = LocalPlatformContext.current
    val targetPx = with(LocalDensity.current) { size.roundToPx() }.coerceIn(1, 512)
    // 移除组合体内同步 File.isFile 检查，按头像实际像素尺寸下采样交给 Coil 异步加载，失败自动回退首字母徽标。
    val avatarRequest = remember(normalizedAvatarPath, targetPx, platformContext) {
        normalizedAvatarPath?.let { path ->
            ImageRequest.Builder(platformContext)
                .data(File(path))
                .size(CoilSize(targetPx, targetPx))
                .crossfade(false)
                .build()
        }
    }
    val imageLoaded = imageState is AsyncImagePainter.State.Success
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(topColor, bottomColor)))
            .then(borderMod),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarRequest != null && imageState !is AsyncImagePainter.State.Error) {
            AsyncImage(
                model = avatarRequest,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                onState = { imageState = it },
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
            )
        }
        if (!imageLoaded) {
            if (isGm) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = name,
                    tint = InfinityAvatarInitialInk,
                    modifier = Modifier.size(size * 0.52f),
                )
            } else {
                Text(
                    text = theaterActorInitial(name, isGm = false),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = (size.value * 0.38f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = InfinityAvatarInitialInk,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
internal fun TheaterStackedAvatars(
    items: List<TheaterAvatarSpec>,
    size: Dp = 28.dp,
    ringColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier: Modifier = Modifier,
) {
    val shown = items.take(3)
    val step = size * 0.68f
    Box(
        modifier = modifier
            .width(size + step * (shown.size - 1).coerceAtLeast(0))
            .height(size),
        contentAlignment = Alignment.CenterStart,
    ) {
        shown.forEachIndexed { idx, actor ->
            Box(modifier = Modifier.offset(x = step * idx)) {
                TheaterActorAvatar(
                    name = actor.name,
                    avatarPath = actor.avatarPath,
                    avatarColor = actor.avatarColor,
                    seed = actor.seed,
                    isGm = actor.isGm,
                    size = size,
                    cutoutRingColor = ringColor,
                )
            }
        }
    }
}

@Immutable
internal data class TheaterAvatarSpec(
    val seed: String,
    val name: String,
    val avatarPath: String? = null,
    val avatarColor: String? = null,
    val isGm: Boolean = false,
)

/**
 * 扁平化模型继承副文：单层呈现 `前缀 · 实际模型名`，彻底杜绝 `跟随房间（跟随剧场默认（模型））` 嵌套括号。
 */
internal fun formatTheaterModelFollowLabel(
    prefix: String,
    effectiveModelName: String?,
): String {
    val cleanModel = effectiveModelName?.trim().orEmpty()
    if (cleanModel.isEmpty()) return prefix
    return "$prefix $InfinityMetaSeparator $cleanModel"
}

@Composable
internal fun TheaterTagBadge(
    text: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    val tagShape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(tagShape)
            .background(accent.copy(alpha = if (dark) 0.16f else 0.11f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun schedulingLabelRes(mode: String): StringResource = when (mode) {
    "ROUND_ROBIN" -> Res.string.theater_schedule_round_robin
    "NATURAL" -> Res.string.theater_schedule_natural
    "GM_LED" -> Res.string.theater_schedule_gm_led
    else -> Res.string.theater_schedule_manual
}

internal fun schedulingShortLabelRes(mode: String): StringResource = when (mode) {
    "ROUND_ROBIN" -> Res.string.theater_schedule_short_round_robin
    "NATURAL" -> Res.string.theater_schedule_short_natural
    "GM_LED" -> Res.string.theater_schedule_short_gm_led
    else -> Res.string.theater_schedule_short_manual
}

internal fun theaterRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (timestampMs <= 0L) return ""
    val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val today = Calendar.getInstance().apply { timeInMillis = nowMs }
    val sameDay = target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMs))
    } else {
        SimpleDateFormat("M/d", Locale.getDefault()).format(Date(timestampMs))
    }
}

private val diceJson = Json { ignoreUnknownKeys = true }

@Composable
internal fun TheaterDiceRollCard(
    roll: StoryDiceRollEntity,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val domain = MaterialTheme.infinityDomainColors
    val parsed = runCatching { diceJson.parseToJsonElement(roll.resultJson).jsonObject }.getOrNull()
    val input = runCatching { diceJson.parseToJsonElement(roll.inputJson).jsonObject }.getOrNull()
    val expression = parsed?.get("expression")?.jsonPrimitive?.contentOrNull
        ?: input?.get("expression")?.jsonPrimitive?.contentOrNull
        ?: "d20"
    val total = parsed?.get("total")?.jsonPrimitive?.longOrNull
        ?: parsed?.get("selected")?.jsonObject?.get("total")?.jsonPrimitive?.longOrNull
    val dc = parsed?.get("dc")?.jsonPrimitive?.longOrNull ?: input?.get("dc")?.jsonPrimitive?.longOrNull
    val skill = parsed?.get("skillValue")?.jsonPrimitive?.longOrNull
        ?: parsed?.get("skill_value")?.jsonPrimitive?.longOrNull
        ?: input?.get("skill_value")?.jsonPrimitive?.longOrNull
    val success = parsed?.get("success")?.jsonPrimitive?.booleanOrNull
    val critical = parsed?.get("critical")?.jsonPrimitive?.contentOrNull
    val isSecret = roll.visibleToJson != null

    val accent = when {
        critical == "SUCCESS" || success == true -> domain.success
        critical == "FAILURE" || success == false -> MaterialTheme.colorScheme.error
        isSecret -> domain.warning
        else -> MaterialTheme.colorScheme.primary
    }

    val prefix = if (isSecret) {
        stringResource(Res.string.theater_dice_secret_prefix)
    } else {
        stringResource(Res.string.theater_dice_public_prefix)
    }
    val outcomeText = when {
        critical == "SUCCESS" -> stringResource(Res.string.theater_dice_crit_success)
        critical == "FAILURE" -> stringResource(Res.string.theater_dice_crit_failure)
        success == true -> stringResource(Res.string.theater_dice_success)
        success == false -> stringResource(Res.string.theater_dice_failure)
        else -> null
    }
    val thresholdText = when {
        dc != null -> "DC $dc"
        skill != null -> "/ $skill"
        else -> null
    }
    val rollSummary = buildString {
        append(expression)
        if (total != null) append(" = $total")
        if (thresholdText != null) append(" $thresholdText")
        if (outcomeText != null) append("（$outcomeText）")
    }

    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Medium,
        color = palette.card,
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isSecret) Icons.Rounded.Lock else Icons.Rounded.Casino,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp),
            )
            InfinityMetaLine(
                segments = listOf(prefix, rollSummary),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = accent,
            )
        }
    }
}

@Composable
internal fun TheaterHiddenDiceStrip(
    count: Int,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    if (count <= 0) return
    val warning = MaterialTheme.infinityDomainColors.warning
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Medium,
        color = palette.card,
        border = BorderStroke(0.75.dp, warning.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = warning,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = if (count == 1) {
                    stringResource(Res.string.theater_hidden_secret_dice)
                } else {
                    stringResource(Res.string.theater_hidden_secret_dice_multi, count)
                },
                style = MaterialTheme.typography.labelMedium,
                color = warning,
            )
        }
    }
}

private val theaterChatModelTypes = setOf("chat", "reasoning")

/**
 * 过滤可用于剧场角色与房间的聊天模型：与后端路由回退口径一致，
 * 仅接受已启用的聊天和推理类型，排除未分类模型、其他专用类型、
 * `chatEndpointCompatible == UNSUPPORTED` 以及媒体通道模型。
 */
internal fun List<ModelInfo>.theaterChatModels(): List<ModelInfo> = filter {
    it.enabled &&
        it.chatEndpointCompatible != SupportState.UNSUPPORTED &&
        it.type.lowercase(Locale.ROOT) in theaterChatModelTypes &&
        it.effectiveMediaSettings() == null
}

internal fun List<ModelInfo>.theaterSpeechModels(): List<ModelInfo> = filter {
    it.enabled && it.effectiveMediaSettings()?.group == MediaGroup.SPEECH
}

@Composable
internal fun TheaterSelectRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentValue: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (accentValue) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = if (accentValue) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.86f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun TheaterCompactOptionSheet(
    show: Boolean,
    title: String?,
    onDismiss: () -> Unit,
    titleTrailing: (@Composable () -> Unit)? = null,
    centeredMaxWidth: Dp = 460.dp,
    dragGesturesEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = title,
        titleTrailing = titleTrailing,
        height = InfinitySheetHeight.Content,
        scrollContent = true,
        dragGesturesEnabled = dragGesturesEnabled,
        centeredMaxWidth = centeredMaxWidth,
        content = content,
    )
}

@Composable
internal fun TheaterPickerOptionRow(
    label: String,
    subtitle: String? = null,
    selected: Boolean = false,
    leadingIcon: ImageVector? = null,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val contentColor = when {
        destructive -> scheme.error
        selected -> scheme.primary
        else -> scheme.onSurface
    }
    val typography = MaterialTheme.typography
    // 有无副标统一对齐到 56dp（大字号按双行行高同步），尾部预留 20dp 固定勾位。
    val minRowHeight = with(LocalDensity.current) {
        maxOf(
            56.dp,
            16.dp +
                typography.bodyMedium.lineHeight.toDp() +
                2.dp +
                typography.labelSmall.lineHeight.toDp(),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minRowHeight)
            .then(
                when {
                    destructive -> Modifier.background(scheme.error.copy(alpha = 0.06f))
                    selected -> Modifier.background(scheme.primary.copy(alpha = 0.10f))
                    else -> Modifier
                },
            )
            .clickable(role = if (selected) Role.RadioButton else Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (destructive) scheme.error else if (selected) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected || destructive) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun TheaterModelPickerSheet(
    show: Boolean,
    title: String,
    defaultLabel: String,
    selectedModelId: String?,
    models: List<ModelInfo>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var searchQuery by remember(show) { mutableStateOf("") }
    val resolvedModels = remember(models) {
        models.map { it.toModelSelectionUiModel() }
    }
    val filteredModels = remember(resolvedModels, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) resolvedModels
        else resolvedModels.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.remoteModelId.contains(q, ignoreCase = true) ||
                it.providerName.contains(q, ignoreCase = true)
        }
    }
    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = title,
        height = InfinitySheetHeight.Large,
        scrollContent = false,
        dragGesturesEnabled = false,
        centeredMaxWidth = 460.dp,
    ) {
        val scheme = MaterialTheme.colorScheme
        val sheetFadeBg = infinitySheetContainerColor()
        val listState = rememberLazyListState()
        Column(modifier = Modifier.fillMaxSize()) {
            if (resolvedModels.size >= 6) {
                InfinitySearchBar(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = stringResource(Res.string.common_model_picker_search),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
            }
            if (listState.canScrollBackward) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
            }
            val showFollowRow = searchQuery.isBlank()
            val totalCount = filteredModels.size + if (showFollowRow) 1 else 0
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                ) {
                    if (showFollowRow) {
                        item(key = "__follow_default__") {
                            ModelSelectionFollowDefaultRow(
                                title = defaultLabel,
                                selected = selectedModelId.isNullOrBlank(),
                                onClick = {
                                    onSelect(null)
                                    onDismiss()
                                },
                                groupIndex = 0,
                                groupSize = totalCount,
                            )
                        }
                    }
                    itemsIndexed(filteredModels, key = { _, m -> m.selectionId }) { idx, model ->
                        val isSelected = selectedModelId == model.selectionId
                        ModelSelectionListItem(
                            model = model,
                            selected = isSelected,
                            onClick = {
                                onSelect(model.selectionId)
                                onDismiss()
                            },
                            groupIndex = idx + if (showFollowRow) 1 else 0,
                            groupSize = totalCount,
                        )
                    }
                }
                if (listState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(22.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, sheetFadeBg))),
                    )
                }
            }
        }
    }
}
