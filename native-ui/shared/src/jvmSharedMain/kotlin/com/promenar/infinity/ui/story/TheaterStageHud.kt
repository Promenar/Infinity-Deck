package com.promenar.infinity.ui.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshot
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_hud_automatic
import com.promenar.infinity.resources.theater_hud_filter
import com.promenar.infinity.resources.theater_hud_manual
import com.promenar.infinity.resources.theater_hud_off
import com.promenar.infinity.resources.theater_hud_reset
import com.promenar.infinity.resources.theater_hud_slots
import com.promenar.infinity.resources.theater_hud_title
import com.promenar.infinity.resources.theater_hud_unavailable
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinityTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** 从舞台进入指定子页。即便检视器已经展开，也能回到读数所在的状态板。 */
internal class TheaterStageLinks {
    var board by mutableStateOf(false)
    var scenes by mutableStateOf(false)
}

internal val LocalTheaterStageLinks = staticCompositionLocalOf<TheaterStageLinks?> { null }
internal val LocalTheaterHud = compositionLocalOf<TheaterHudState?> { null }

internal class TheaterHudState(
    val metrics: List<TheaterHudMetric>,
    val pins: List<String>?,
    val update: (List<String>?) -> Unit,
) {
    val selected = selectTheaterHud(metrics, pins)
    val slots = pins ?: normalizedTheaterHudSlots(selected.map { it.id })
}

private val hudWrites = Dispatchers.IO.limitedParallelism(1)

@Composable
internal fun rememberTheaterHud(
    sessionId: String?,
    snapshot: StoryRoomSnapshot?,
    store: TheaterInspectorPreferenceStore?,
): TheaterHudState? {
    if (sessionId.isNullOrBlank() || snapshot?.room?.sessionId != sessionId) return null
    val scope = rememberCoroutineScope()
    var pins by remember(sessionId, store) { mutableStateOf<List<String>?>(null) }
    var ready by remember(sessionId, store) { mutableStateOf(store == null) }
    if (store != null) {
        LaunchedEffect(sessionId, store) {
            pins = withContext(hudWrites) { store.readHud(sessionId) }
            ready = true
        }
    }
    if (!ready) return null
    val metrics = remember(snapshot.stateBoard, snapshot.participants) {
        theaterHudMetrics(snapshot.stateBoard, snapshot.participants)
    }
    return remember(sessionId, store, metrics, pins) {
        TheaterHudState(metrics, pins) { selection ->
            pins = selection
            // 立即反映在舞台上，按点击顺序保存。退出房间也要完成已发起的那一次写入。
            if (store != null) {
                scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                    withContext(hudWrites + NonCancellable) { store.recordHud(sessionId, selection) }
                }
            }
        }
    }
}

@Composable
internal fun TheaterHudSettings() {
    val hud = LocalTheaterHud.current ?: return
    if (hud.metrics.isEmpty() && hud.pins == null) return
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            Modifier.padding(start = 6.dp, end = 12.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.theater_hud_title),
                Modifier.weight(1f),
                color = c.primary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(
                    if (hud.pins == null) Res.string.theater_hud_automatic
                    else Res.string.theater_hud_manual
                ),
                color = c.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.surfaceContainerLow)
        ) {
            hud.slots.forEachIndexed { i, id -> HudFieldSelector(hud, i, id) }
            InfinitySettingsItem(
                icon = Icons.Rounded.RestartAlt,
                title = stringResource(Res.string.theater_hud_reset),
                enabled = hud.pins != null,
                onClick = { hud.update(null) },
            )
        }
    }
}

internal fun TheaterHudMetric.displayName(all: List<TheaterHudMetric>): String =
    if (isActor || all.any { it.id != id && it.label == label })
        listOfNotNull(source, label).joinToString(" / ")
    else label

@Composable
private fun HudFieldSelector(hud: TheaterHudState, index: Int, id: String) {
    val off = stringResource(Res.string.theater_hud_off)
    val current = hud.metrics.firstOrNull { it.id == id }
    val label =
        current?.displayName(hud.metrics)
            ?: if (id.isEmpty()) off else stringResource(Res.string.theater_hud_unavailable)
    var expanded by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Box {
        InfinitySettingsItem(
            title = stringResource(Res.string.theater_hud_slots, index + 1),
            onClick = { expanded = true },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        Modifier.widthIn(max = 125.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.ExpandMore, null, tint = c.onSurfaceVariant)
                }
            },
        )
        InfinityDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            minWidth = 216.dp,
        ) {
            var query by remember { mutableStateOf("") }
            if (hud.metrics.size > 6) {
                InfinityTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.width(224.dp).padding(6.dp),
                    placeholder = { Text(stringResource(Res.string.theater_hud_filter)) },
                    singleLine = true,
                )
            }
            fun choose(next: String) {
                hud.update(pinTheaterHud(hud.slots, index, next))
                expanded = false
            }
            InfinityMenuItem(
                text = { Text(off) },
                selected = id.isEmpty(),
                onClick = { choose("") },
            )
            hud.metrics.forEach { item ->
                if (
                    query.isBlank() ||
                        item.label.contains(query, true) ||
                        item.source.orEmpty().contains(query, true)
                ) {
                    key(item.id) {
                        InfinityMenuItem(
                            text = {
                                Column {
                                    Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    InfinityMetaLine(
                                        segments = listOfNotNull(item.source, item.text),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            },
                            selected = id == item.id,
                            onClick = { choose(item.id) },
                        )
                    }
                }
            }
        }
    }
}
