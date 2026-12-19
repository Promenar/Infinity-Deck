package com.promenar.infinity.ui.production

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.production.*
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityChip
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_add_dialogue
import com.promenar.infinity.resources.p2_cast
import com.promenar.infinity.resources.p2_cast_assets
import com.promenar.infinity.resources.p2_change_unavailable
import com.promenar.infinity.resources.p2_choose_character
import com.promenar.infinity.resources.p2_content_request_hint
import com.promenar.infinity.resources.p2_edit_content
import com.promenar.infinity.resources.p2_field_camera
import com.promenar.infinity.resources.p2_field_continuity
import com.promenar.infinity.resources.p2_field_dialogue
import com.promenar.infinity.resources.p2_field_duration
import com.promenar.infinity.resources.p2_field_movement
import com.promenar.infinity.resources.p2_field_performance
import com.promenar.infinity.resources.p2_field_size
import com.promenar.infinity.resources.p2_field_sound
import com.promenar.infinity.resources.p2_field_title
import com.promenar.infinity.resources.p2_field_tone
import com.promenar.infinity.resources.p2_field_transition
import com.promenar.infinity.resources.p2_field_visual
import com.promenar.infinity.resources.p2_no_characters
import com.promenar.infinity.resources.p2_no_locations
import com.promenar.infinity.resources.p2_none
import com.promenar.infinity.resources.p2_remove_dialogue
import com.promenar.infinity.resources.p2_shot_content
import com.promenar.infinity.resources.p2_submit_change
import com.promenar.infinity.resources.production_panel_action_failed
import com.promenar.infinity.resources.production_panel_asset_character
import com.promenar.infinity.resources.production_panel_asset_location
import com.promenar.infinity.resources.production_panel_asset_prop
import com.promenar.infinity.resources.production_panel_save
import org.jetbrains.compose.resources.stringResource

/** 内容表单只编辑结构化字段；锁定场交给待审请求入口，保持原快照不变。 */
@Composable
internal fun ProductionShotContentEditor(location: ShotLocation, production: Production, revision: Long, services: ProductionPanelServices, onSubmit: suspend (ProductionUserAction) -> String?, onDismiss: () -> Unit) {
    var proposed by remember(location.shot) { mutableStateOf(location.shot) }
    var seconds by rememberSaveable(location.shot.code) { mutableStateOf(formatShotSeconds(location.shot.durationSeconds)) }
    var characterIndex by remember { mutableStateOf<Int?>(null) }
    var locationPickerOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val locked = location.scene.storyboardLocked
    val connected = !locked || services.requestContentChange != null
    val failed = stringResource(Res.string.production_panel_action_failed)
    val characters = remember(production.assets) { production.assets.filter { it.kind == AssetKind.CHARACTER } }
    val locations = remember(production.assets) { production.assets.filter { it.kind == AssetKind.LOCATION } }
    val props = remember(production.assets) { production.assets.filter { it.kind == AssetKind.PROP } }
    val noneLabel = stringResource(Res.string.p2_none)
    val characterOptions = remember(characters) { characters.map { it.id to it.name } }
    val locationOptions = remember(locations, noneLabel) {
        listOf<Pair<String?, String>>(null to noneLabel) + locations.map { it.id to it.name }
    }
    LaunchedEffect(saving) {
        if (saving) {
            characterIndex = null
            locationPickerOpen = false
        }
    }
    InfinityBottomSheet(show = true, title = stringResource(Res.string.p2_edit_content), onDismiss = { if (!saving) onDismiss() }, scrollContent = true) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (locked) Text(stringResource(if (connected) Res.string.p2_content_request_hint else Res.string.p2_change_unavailable), style = MaterialTheme.typography.bodySmall)
            ContentField(stringResource(Res.string.p2_field_title), proposed.title, !saving) { proposed = proposed.copy(title = it) }
            ContentField(stringResource(Res.string.p2_field_size), proposed.size.orEmpty(), !saving) { proposed = proposed.copy(size = it) }
            ContentField(stringResource(Res.string.p2_field_camera), proposed.camera.orEmpty(), !saving) { proposed = proposed.copy(camera = it) }
            ContentField(stringResource(Res.string.p2_field_movement), proposed.cameraMovement.orEmpty(), !saving) { proposed = proposed.copy(cameraMovement = it) }
            ContentField(stringResource(Res.string.p2_field_duration), seconds, !saving) { seconds = it }
            ContentField(stringResource(Res.string.p2_field_visual), proposed.visual.orEmpty(), !saving) { proposed = proposed.copy(visual = it) }
            ContentField(stringResource(Res.string.p2_field_performance), proposed.performance.orEmpty(), !saving) { proposed = proposed.copy(performance = it) }
            if (characters.isNotEmpty() || locations.isNotEmpty() || props.isNotEmpty()) {
                ProductionSectionTitle(stringResource(Res.string.p2_cast_assets))
                if (characters.isNotEmpty()) {
                    val charactersScroll = rememberScrollState()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(charactersScroll)
                            .horizontalScroll(charactersScroll),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        characters.forEach { character ->
                            val selected = proposed.appearances.any { it.characterAssetId == character.id }
                            InfinityChip(
                                label = character.name,
                                selected = selected,
                                enabled = !saving,
                                onClick = {
                                    proposed = proposed.copy(
                                        appearances = if (selected) {
                                            proposed.appearances.filterNot { it.characterAssetId == character.id }
                                        } else {
                                            val defaultLook = character.looks.firstOrNull()
                                            proposed.appearances + ShotAppearance(
                                                characterAssetId = character.id,
                                                lookId = defaultLook?.id ?: "default",
                                                referenceSlotIds = defaultLook?.let(ProductionRules::defaultSlotIds).orEmpty(),
                                            )
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
                if (locations.isNotEmpty()) {
                    ProductionInlineDropdownRow(
                        title = stringResource(Res.string.production_panel_asset_location),
                        value = proposed.locationAssetId?.let { production.findAsset(it)?.name } ?: noneLabel,
                        options = locationOptions,
                        selected = proposed.locationAssetId,
                        expanded = locationPickerOpen,
                        enabled = !saving,
                        emptyText = stringResource(Res.string.p2_no_locations),
                        onOpen = { locationPickerOpen = true },
                        onDismiss = { locationPickerOpen = false },
                        onSelect = { id -> proposed = proposed.copy(locationAssetId = id) },
                    )
                }
                if (props.isNotEmpty()) {
                    val propsScroll = rememberScrollState()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(propsScroll)
                            .horizontalScroll(propsScroll),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        props.forEach { prop ->
                            val selected = prop.id in proposed.propAssetIds
                            InfinityChip(
                                label = prop.name,
                                selected = selected,
                                enabled = !saving,
                                onClick = {
                                    proposed = proposed.copy(
                                        propAssetIds = if (selected) proposed.propAssetIds - prop.id else (proposed.propAssetIds + prop.id).distinct(),
                                    )
                                },
                            )
                        }
                    }
                }
            }
            proposed.dialogue.forEachIndexed { index, line ->
                ProductionInlineDropdownRow(
                    title = stringResource(Res.string.production_panel_asset_character),
                    value = production.findAsset(line.characterAssetId)?.name ?: stringResource(Res.string.p2_choose_character),
                    options = characterOptions,
                    selected = line.characterAssetId,
                    expanded = characterIndex == index,
                    enabled = !saving,
                    emptyText = stringResource(Res.string.p2_no_characters),
                    onOpen = { characterIndex = index },
                    onDismiss = { if (characterIndex == index) characterIndex = null },
                    onSelect = { id ->
                        proposed = proposed.copy(
                            dialogue = proposed.dialogue.mapIndexed { i, old ->
                                if (i == index) old.copy(characterAssetId = id) else old
                            },
                        )
                    },
                )
                ContentField(stringResource(Res.string.p2_field_dialogue), line.text, !saving) { value -> proposed = proposed.copy(dialogue = proposed.dialogue.mapIndexed { i, old -> if (i == index) old.copy(text = value) else old }) }
                ContentField(stringResource(Res.string.p2_field_tone), line.tone.orEmpty(), !saving) { value -> proposed = proposed.copy(dialogue = proposed.dialogue.mapIndexed { i, old -> if (i == index) old.copy(tone = value) else old }) }
                ProductionCommand(stringResource(Res.string.p2_remove_dialogue), enabled = !saving) {
                    characterIndex = null
                    proposed = proposed.copy(dialogue = proposed.dialogue.filterIndexed { i, _ -> i != index })
                }
            }
            ProductionCommand(stringResource(Res.string.p2_add_dialogue), enabled = !saving) { proposed = proposed.copy(dialogue = proposed.dialogue + ShotDialogue("", "")) }
            ContentField(stringResource(Res.string.p2_field_sound), proposed.sound.orEmpty(), !saving) { proposed = proposed.copy(sound = it) }
            ContentField(stringResource(Res.string.p2_field_transition), proposed.transition.orEmpty(), !saving) { proposed = proposed.copy(transition = it) }
            ContentField(stringResource(Res.string.p2_field_continuity), proposed.continuity.orEmpty(), !saving) { proposed = proposed.copy(continuity = it) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            ProductionCommand(stringResource(if (locked) Res.string.p2_submit_change else Res.string.production_panel_save), enabled = connected && !saving && seconds.toDoubleOrNull()?.let { it.isFinite() && it > 0 } == true && proposed.title.isNotBlank() && proposed.dialogue.all { it.characterAssetId.isNotBlank() && it.text.isNotBlank() }, primary = true) {
                saving = true
                scope.launch {
                    try {
                        val shot = proposed.copy(durationSeconds = seconds.toDouble())
                        error = if (locked) services.requestContentChange?.invoke(revision, location, shot) else onSubmit(ProductionUserAction.EditShotContent(location.episode.id, location.shot.code, shot))
                        if (error == null) onDismiss()
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { error = failed }
                    finally { saving = false }
                }
            }
        }
    }
}

/** 编辑弹层内的行尾贴合下拉选择器：可滚动且含空态禁用项，避免在编辑弹层内再套第二层底部弹层。 */
@Composable
private fun <T> ProductionInlineDropdownRow(
    title: String,
    value: String,
    options: List<Pair<T, String>>,
    selected: T?,
    expanded: Boolean,
    enabled: Boolean,
    emptyText: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    val menuActive = expanded && enabled
    ProductionRow(
        title = title,
        chevron = false,
        enabled = enabled,
        modifier = Modifier
            .infinityMenuHost(active = menuActive)
            .semantics { stateDescription = value },
        trailing = {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinityDropdownMenu(
                    expanded = menuActive,
                    onDismissRequest = onDismiss,
                    alignToAnchorEnd = true,
                    modifier = Modifier.heightIn(max = 320.dp),
                ) {
                    if (options.isEmpty()) {
                        InfinityMenuItem(
                            text = {
                                Text(
                                    text = emptyText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            enabled = false,
                            onClick = {},
                        )
                    } else {
                        options.forEach { (id, label) ->
                            InfinityMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                selected = id == selected,
                                onClick = {
                                    onDismiss()
                                    onSelect(id)
                                },
                            )
                        }
                    }
                }
            }
        },
        onClick = onOpen,
    )
}

@Composable
private fun ContentField(label: String, value: String, enabled: Boolean, onValueChange: (String) -> Unit) {
    InfinityTextField(
        value,
        onValueChange = { onValueChange(it.take(PRODUCTION_PROMPT_MAX)) },
        label = { Text(label) },
        textStyle = LocalTextStyle.current.forInput(),
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun contentFieldLabel(field: String): String = stringResource(when (field) {
    "title" -> Res.string.p2_field_title
    "size" -> Res.string.p2_field_size
    "camera" -> Res.string.p2_field_camera
    "cameraMovement" -> Res.string.p2_field_movement
    "durationSeconds" -> Res.string.p2_field_duration
    "visual" -> Res.string.p2_field_visual
    "performance" -> Res.string.p2_field_performance
    "dialogue" -> Res.string.p2_field_dialogue
    "sound" -> Res.string.p2_field_sound
    "transition" -> Res.string.p2_field_transition
    "continuity" -> Res.string.p2_field_continuity
    "appearances" -> Res.string.p2_cast
    "locationAssetId" -> Res.string.production_panel_asset_location
    "propAssetIds" -> Res.string.production_panel_asset_prop
    else -> Res.string.p2_shot_content
})
