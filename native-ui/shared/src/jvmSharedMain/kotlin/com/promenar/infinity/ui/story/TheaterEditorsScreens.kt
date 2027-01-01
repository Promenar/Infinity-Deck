package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.chat.rememberMergedProviderModels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.story.catalog.StoryCharacterSoulProfile
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.portraitManifest
import com.promenar.infinity.data.story.catalog.soulProfile
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.catalog.withSoulProfile
import com.promenar.infinity.data.story.studio.TheaterAssetGenerationRequest
import com.promenar.infinity.data.story.studio.TheaterAssetGenerationTarget
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.data.story.interop.CardSpecVersion
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.lore.LorebookFormat
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.desktop.dragdrop.classifyDesktopTheaterDrop
import com.promenar.infinity.resources.desktop_drop_notice_unsupported
import com.promenar.infinity.resources.desktop_drop_pill_browser_image
import com.promenar.infinity.resources.desktop_drop_pill_images
import com.promenar.infinity.resources.desktop_drop_theater_editor_hint
import com.promenar.infinity.resources.desktop_drop_theater_editor_title
import com.promenar.infinity.ui.avatar.rememberAvatarCropFromUriLauncher
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.DesktopDropOverlay
import com.promenar.infinity.ui.common.DesktopDropOverlayPill
import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.RegisterDesktopDropTarget
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySplitPillButton
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.ui.avatar.avatarFileImageUri
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.avatar_editor_replace_failed
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_cd_back
import com.promenar.infinity.resources.theater_action_cancel
import com.promenar.infinity.resources.theater_action_close
import com.promenar.infinity.resources.theater_action_delete
import com.promenar.infinity.resources.theater_action_save
import com.promenar.infinity.resources.theater_asset_all_expressions_filled
import com.promenar.infinity.resources.theater_asset_complete_expressions
import com.promenar.infinity.resources.theater_asset_menu_open_studio
import com.promenar.infinity.resources.theater_asset_menu_redraw_portrait
import com.promenar.infinity.resources.theater_asset_menu_replace_local
import com.promenar.infinity.resources.theater_asset_refine_close_cd
import com.promenar.infinity.resources.theater_asset_refine_placeholder
import com.promenar.infinity.resources.theater_asset_refine_send
import com.promenar.infinity.resources.theater_asset_split_draw
import com.promenar.infinity.resources.theater_asset_split_more_cd
import com.promenar.infinity.resources.theater_asset_split_refine
import com.promenar.infinity.resources.theater_asset_split_refining
import com.promenar.infinity.resources.theater_asset_workshop_title
import com.promenar.infinity.resources.theater_delete_character_message
import com.promenar.infinity.resources.theater_delete_character_title
import com.promenar.infinity.resources.theater_delete_lorebook_message
import com.promenar.infinity.resources.theater_delete_lorebook_title
import com.promenar.infinity.resources.theater_delete_persona_message
import com.promenar.infinity.resources.theater_delete_persona_title
import com.promenar.infinity.resources.theater_editor_advanced_summary
import com.promenar.infinity.resources.theater_editor_advanced_title
import com.promenar.infinity.resources.theater_editor_character_edit
import com.promenar.infinity.resources.theater_editor_character_new
import com.promenar.infinity.resources.theater_editor_lorebook_edit
import com.promenar.infinity.resources.theater_editor_lorebook_new
import com.promenar.infinity.resources.theater_editor_persona_edit
import com.promenar.infinity.resources.theater_editor_persona_new
import com.promenar.infinity.resources.theater_export_failed
import com.promenar.infinity.resources.theater_export_json
import com.promenar.infinity.resources.theater_export_png
import com.promenar.infinity.resources.theater_export_success
import com.promenar.infinity.resources.theater_field_appearance
import com.promenar.infinity.resources.theater_field_appearance_hint
import com.promenar.infinity.resources.theater_field_boundaries
import com.promenar.infinity.resources.theater_field_character_background
import com.promenar.infinity.resources.theater_field_default_persona
import com.promenar.infinity.resources.theater_field_description
import com.promenar.infinity.resources.theater_field_examples
import com.promenar.infinity.resources.theater_field_examples_hint
import com.promenar.infinity.resources.theater_field_first_message
import com.promenar.infinity.resources.theater_field_mannerisms
import com.promenar.infinity.resources.theater_field_model_default
import com.promenar.infinity.resources.theater_field_model_override
import com.promenar.infinity.resources.theater_field_name
import com.promenar.infinity.resources.theater_field_personality
import com.promenar.infinity.resources.theater_field_post_history
import com.promenar.infinity.resources.theater_field_scan_depth
import com.promenar.infinity.resources.theater_field_scenario
import com.promenar.infinity.resources.theater_field_secret_notes
import com.promenar.infinity.resources.theater_field_secret_notes_hint
import com.promenar.infinity.resources.theater_field_short_desc
import com.promenar.infinity.resources.theater_field_speech_default
import com.promenar.infinity.resources.theater_field_speech_model
import com.promenar.infinity.resources.theater_field_speech_style
import com.promenar.infinity.resources.theater_field_speech_style_hint
import com.promenar.infinity.resources.theater_field_system_prompt
import com.promenar.infinity.resources.theater_field_tags
import com.promenar.infinity.resources.theater_field_tags_hint
import com.promenar.infinity.resources.theater_field_voice_id
import com.promenar.infinity.resources.theater_lore_add_entry
import com.promenar.infinity.resources.theater_lore_constant_desc
import com.promenar.infinity.resources.theater_lore_constant_title
import com.promenar.infinity.resources.theater_lore_edit_entry_title
import com.promenar.infinity.resources.theater_lore_entries_title
import com.promenar.infinity.resources.theater_lore_entry_constant
import com.promenar.infinity.resources.theater_lore_entry_content
import com.promenar.infinity.resources.theater_lore_entry_keys
import com.promenar.infinity.resources.theater_lore_entry_secondary
import com.promenar.infinity.resources.theater_lore_entry_title
import com.promenar.infinity.resources.theater_lore_vis_badge_custom
import com.promenar.infinity.resources.theater_lore_vis_badge_gm
import com.promenar.infinity.resources.theater_lore_vis_gm_only
import com.promenar.infinity.resources.theater_lore_vis_hint
import com.promenar.infinity.resources.theater_lore_vis_public
import com.promenar.infinity.resources.theater_lore_vis_role_gm
import com.promenar.infinity.resources.theater_lore_vis_role_player
import com.promenar.infinity.resources.theater_lore_vis_section
import com.promenar.infinity.resources.theater_lore_vis_selected
import com.promenar.infinity.resources.theater_portrait_avatar_change
import com.promenar.infinity.resources.theater_portrait_avatar_choose_new
import com.promenar.infinity.resources.theater_portrait_avatar_clear
import com.promenar.infinity.resources.theater_portrait_avatar_configured_badge
import com.promenar.infinity.resources.theater_portrait_avatar_from_portrait
import com.promenar.infinity.resources.theater_portrait_avatar_sync_hint
import com.promenar.infinity.resources.theater_portrait_avatar_title
import com.promenar.infinity.resources.theater_portrait_badge_dynamic
import com.promenar.infinity.resources.theater_portrait_badge_loop
import com.promenar.infinity.resources.theater_portrait_batch_import
import com.promenar.infinity.resources.theater_portrait_batch_imported
import com.promenar.infinity.resources.theater_portrait_clear
import com.promenar.infinity.resources.theater_portrait_expressions_hint
import com.promenar.infinity.resources.theater_portrait_expressions_title
import com.promenar.infinity.resources.theater_portrait_main_hint
import com.promenar.infinity.resources.theater_portrait_main_title
import com.promenar.infinity.resources.theater_portrait_pick
import com.promenar.infinity.resources.theater_portrait_replace
import com.promenar.infinity.resources.theater_portrait_section_title
import com.promenar.infinity.resources.theater_portrait_slot_add_cd
import com.promenar.infinity.resources.theater_portrait_slot_clear
import com.promenar.infinity.resources.theater_portrait_slot_preview
import com.promenar.infinity.resources.theater_portrait_slot_replace
import com.promenar.infinity.resources.theater_section_model_voice
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.getString

@Composable
internal fun TheaterCharacterEditorScreen(
    cardId: String?,
    onNavigateBack: () -> Unit,
    embeddedInWidePane: Boolean = false,
) {
    val host = rememberPlatformTheaterHost()
    val readCroppedAvatar = rememberTheaterCroppedAvatarReader()
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val avatarReplaceFailedMsg = stringResource(Res.string.avatar_editor_replace_failed)
    val persistedProviderModels by host.providerManager.providerModels.collectAsState()
    val providerModels = rememberMergedProviderModels(persistedProviderModels)

    var loaded by remember(cardId) { mutableStateOf<CharacterCardEntity?>(null) }
    var name by remember(cardId) { mutableStateOf("") }
    var shortDesc by remember(cardId) { mutableStateOf("") }
    var avatarPath by remember(cardId) { mutableStateOf<String?>(null) }
    var portraitManifest by remember(cardId) { mutableStateOf(StoryPortraitManifest()) }
    var importingPortrait by remember(cardId) { mutableStateOf(false) }
    var activeExpressionPickMood by remember(cardId) { mutableStateOf<StoryMood?>(null) }
    var slotActionMood by remember(cardId) { mutableStateOf<StoryMood?>(null) }
    var lightboxMood by remember(cardId) { mutableStateOf<String?>(null) }
    var showLightbox by remember(cardId) { mutableStateOf(false) }
    val stagedPortraits = remember(cardId) { mutableStateListOf<StoryPortraitAsset>() }
    val stagedAvatars = remember(cardId) { mutableStateListOf<String>() }
    var description by remember(cardId) { mutableStateOf("") }
    var appearance by remember(cardId) { mutableStateOf("") }
    var personality by remember(cardId) { mutableStateOf("") }
    var speechStyle by remember(cardId) { mutableStateOf("") }
    var mannerisms by remember(cardId) { mutableStateOf("") }
    var boundaries by remember(cardId) { mutableStateOf("") }
    var scenario by remember(cardId) { mutableStateOf("") }
    var firstMessage by remember(cardId) { mutableStateOf("") }
    var examples by remember(cardId) { mutableStateOf("") }
    var systemPrompt by remember(cardId) { mutableStateOf("") }
    var postHistory by remember(cardId) { mutableStateOf("") }
    var secretNotes by remember(cardId) { mutableStateOf("") }
    var tagsText by remember(cardId) { mutableStateOf("") }
    var modelId by remember(cardId) { mutableStateOf<String?>(null) }
    var speechModelId by remember(cardId) { mutableStateOf<String?>(null) }
    var voiceId by remember(cardId) { mutableStateOf("") }
    var saving by remember(cardId) { mutableStateOf(false) }
    var refineBarExpanded by remember(cardId) { mutableStateOf(false) }
    var refineNote by remember(cardId) { mutableStateOf("") }
    var assetBusy by remember(cardId) { mutableStateOf(false) }
    var advancedExpanded by remember(cardId) { mutableStateOf(false) }

    val animationsEnabled = rememberAnimationsEnabled()
    val expandEnter = if (animationsEnabled) {
        expandVertically(
            animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
            expandFrom = Alignment.Top,
        ) + fadeIn(tween(180))
    } else EnterTransition.None
    val collapseExit = if (animationsEnabled) {
        shrinkVertically(
            animationSpec = tween(180, easing = InfinityMotion.EmphasizedAccelerate),
            shrinkTowards = Alignment.Top,
        ) + fadeOut(tween(140))
    } else ExitTransition.None

    var showModelPicker by remember(cardId) { mutableStateOf(false) }
    var showSpeechPicker by remember(cardId) { mutableStateOf(false) }
    var showDeleteConfirm by remember(cardId) { mutableStateOf(false) }

    LaunchedEffect(cardId) {
        if (cardId != null) {
            val row = withContext(Dispatchers.IO) { host.catalog.getCharacter(cardId) }
            if (row != null) {
                loaded = row
                val soul = row.soulProfile()
                name = row.name
                shortDesc = row.descriptionShort
                avatarPath = row.avatarPath
                portraitManifest = row.portraitManifest()
                description = row.description
                appearance = soul.appearance
                personality = row.personality
                speechStyle = soul.speechStyle
                mannerisms = soul.mannerisms
                boundaries = soul.boundaries
                scenario = row.scenario
                firstMessage = row.firstMessage
                examples = row.messageExamples
                systemPrompt = row.systemPrompt
                postHistory = row.postHistoryInstructions
                secretNotes = row.secretNotes
                tagsText = parseCardTags(row.tagsJson).joinToString(", ")
                modelId = row.modelId
                speechModelId = row.speechModelId
                voiceId = row.voiceId.orEmpty()
            }
        }
    }

    val saveCroppedAvatar: (LegacyImageUri) -> Unit = { croppedUri ->
        scope.launch {
            runCatching {
                val bytes = readCroppedAvatar(croppedUri)
                withContext(Dispatchers.IO) { host.avatarFiles.saveImage(bytes) }
            }.onSuccess { savedPath ->
                stagedAvatars += savedPath
                avatarPath = savedPath
            }.onFailure { err ->
                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
            }
        }
    }

    val avatarCropLauncher = rememberAvatarCropLauncher(
        onCropped = saveCroppedAvatar,
        onFailure = {
            notice?.show(InfinityNoticeSeverity.ERROR, avatarReplaceFailedMsg, source = InfinityNoticeSource.THEATER)
        },
    )

    val avatarFromPortraitCropLauncher = rememberAvatarCropFromUriLauncher(
        onCropped = saveCroppedAvatar,
        onFailure = {
            notice?.show(InfinityNoticeSeverity.ERROR, avatarReplaceFailedMsg, source = InfinityNoticeSource.THEATER)
        },
    )

    val mainPortraitCropLauncher = rememberTheaterPortraitCropLauncher(
        onImported = { imported ->
            stagedPortraits += imported
            portraitManifest = portraitManifest.copy(default = imported)
        },
        onError = { err ->
            notice?.show(InfinityNoticeSeverity.ERROR, err, source = InfinityNoticeSource.THEATER)
        },
    )

    val expressionPortraitCropLauncher = rememberTheaterPortraitCropLauncher(
        onImported = { imported ->
            val targetMood = activeExpressionPickMood
            activeExpressionPickMood = null
            if (targetMood != null) {
                stagedPortraits += imported
                portraitManifest = portraitManifest.copy(
                    expressions = portraitManifest.expressions + (targetMood.key to imported),
                )
            } else {
                scope.launch {
                    runCatching { host.catalog.discardUnreferencedPortrait(imported) }
                }
            }
        },
        onError = { err ->
            activeExpressionPickMood = null
            notice?.show(InfinityNoticeSeverity.ERROR, err, source = InfinityNoticeSource.THEATER)
        },
    )

    val batchImportExpressions = rememberTheaterBatchPortraitPicker(
        catalog = host.catalog,
        allowVideo = true,
        onLoadingChange = { importingPortrait = it },
        onImported = { importedItems ->
            scope.launch {
                var importedCount = 0
                var nextMap = portraitManifest.expressions
                val unmatched = mutableListOf<StoryPortraitAsset>()
                for (item in importedItems) {
                    stagedPortraits += item.asset
                    val matched = matchMoodFromFileName(item.displayName)
                    if (matched != null) {
                        nextMap = nextMap + (matched.key to item.asset)
                        importedCount++
                    } else {
                        unmatched += item.asset
                    }
                }
                if (unmatched.isNotEmpty()) {
                    val openMoods = StoryMood.entries.filter { it.key !in nextMap }
                    unmatched.forEachIndexed { idx, asset ->
                        val slot = openMoods.getOrNull(idx)
                        if (slot != null) {
                            nextMap = nextMap + (slot.key to asset)
                            importedCount++
                        } else {
                            runCatching { host.catalog.discardUnreferencedPortrait(asset) }
                        }
                    }
                }
                portraitManifest = portraitManifest.copy(expressions = nextMap)
                if (importedCount > 0) {
                    notice?.show(
                        InfinityNoticeSeverity.SUCCESS,
                        getString(Res.string.theater_portrait_batch_imported, importedCount),
                        source = InfinityNoticeSource.THEATER,
                    )
                }
            }
        },
        onError = { err ->
            notice?.show(InfinityNoticeSeverity.ERROR, err, source = InfinityNoticeSource.THEATER)
        },
    )

    val discardStagedAndBack: () -> Unit = {
        val toClean = stagedPortraits.toList()
        stagedPortraits.clear()
        val avatarsToClean = stagedAvatars.toList()
        stagedAvatars.clear()
        if (toClean.isNotEmpty() || avatarsToClean.isNotEmpty()) {
            scope.launch {
                toClean.forEach { runCatching { host.catalog.discardUnreferencedPortrait(it) } }
                avatarsToClean.forEach { runCatching { host.catalog.discardUnreferencedAvatar(it) } }
            }
        }
        onNavigateBack()
    }

    val exportPng = rememberTheaterFileExporter(
        mimeType = "image/png",
        onSuccess = {
            scope.launch {
                notice?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.theater_export_success, name), source = InfinityNoticeSource.THEATER)
            }
        },
        onError = { err ->
            scope.launch {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_export_failed, err), source = InfinityNoticeSource.THEATER)
            }
        },
    )

    val exportJson = rememberTheaterFileExporter(
        mimeType = "application/json",
        onSuccess = {
            scope.launch {
                notice?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.theater_export_success, name), source = InfinityNoticeSource.THEATER)
            }
        },
        onError = { err ->
            scope.launch {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_export_failed, err), source = InfinityNoticeSource.THEATER)
            }
        },
    )

    suspend fun ensureCharacterSavedForAsset(): CharacterCardEntity {
        val tags = tagsText.split(',', '，', '、').map(String::trim).filter(String::isNotEmpty).distinct()
        val now = System.currentTimeMillis()
        val existing = loaded
        val entity = (existing ?: CharacterCardEntity(
            id = storyId(),
            name = name.trim().ifBlank { "未命名角色" },
            createdAt = now,
            updatedAt = now,
        )).copy(
            name = name.trim().ifBlank { existing?.name ?: "未命名角色" },
            descriptionShort = shortDesc.trim(),
            avatarPath = avatarPath,
            description = description,
            personality = personality,
            scenario = scenario,
            firstMessage = firstMessage,
            messageExamples = examples,
            systemPrompt = systemPrompt,
            postHistoryInstructions = postHistory,
            secretNotes = secretNotes,
            tagsJson = JsonArray(tags.map(::JsonPrimitive)).toString(),
            modelId = modelId?.takeIf(String::isNotBlank),
            speechModelId = speechModelId?.takeIf(String::isNotBlank),
            voiceId = voiceId.trim().takeIf(String::isNotBlank),
        ).withSoulProfile(
            StoryCharacterSoulProfile(
                appearance = appearance,
                speechStyle = speechStyle,
                mannerisms = mannerisms,
                boundaries = boundaries,
            ),
        )
        val saved = host.catalog.saveCharacter(entity)
        host.catalog.updateCharacterPortraitManifest(saved.id, portraitManifest)
        val reloaded = host.catalog.getCharacter(saved.id) ?: saved
        loaded = reloaded
        return reloaded
    }

    fun triggerCharacterAssetGeneration(targetBuilder: (String) -> TheaterAssetGenerationTarget, note: String = "") {
        if (assetBusy || saving) return
        scope.launch {
            assetBusy = true
            runCatching {
                val savedCard = withContext(Dispatchers.IO) { ensureCharacterSavedForAsset() }
                val res = withContext(Dispatchers.IO) {
                    host.studioActions.dispatchAssetGeneration(
                        TheaterAssetGenerationRequest(
                            target = targetBuilder(savedCard.id),
                            feedbackNote = note.trim(),
                        ),
                    )
                }
                val refreshed = withContext(Dispatchers.IO) { host.catalog.getCharacter(savedCard.id) }
                if (refreshed != null) {
                    loaded = refreshed
                    portraitManifest = refreshed.portraitManifest()
                }
                res
            }.onSuccess { res ->
                if (res.waitingApproval) {
                    notice?.show(
                        severity = InfinityNoticeSeverity.WARNING,
                        message = res.message,
                        action = InfinityNoticeAction(
                            label = getString(Res.string.theater_asset_menu_open_studio),
                            onClick = { host.studioActions.openStudioSession(res.studioSessionId, false) },
                        ),
                        source = InfinityNoticeSource.THEATER,
                    )
                } else {
                    refineNote = ""
                    refineBarExpanded = false
                    notice?.show(InfinityNoticeSeverity.SUCCESS, res.message, source = InfinityNoticeSource.THEATER)
                }
            }.onFailure { err ->
                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
            }
            assetBusy = false
        }
    }

    val chatModels = remember(providerModels) { providerModels.theaterChatModels() }
    val speechModels = remember(providerModels) { providerModels.theaterSpeechModels() }
    var editorDropPreview by remember(cardId) { mutableStateOf<DesktopDropPreview?>(null) }

    RegisterDesktopDropTarget(
        enabled = !showModelPicker && !showSpeechPicker && !showDeleteConfirm && !showLightbox,
        priority = 20,
        onDragChanged = { editorDropPreview = it },
        onDrop = { droppedFiles ->
            scope.launch {
                val plan = withContext(Dispatchers.IO) {
                    classifyDesktopTheaterDrop(droppedFiles, acceptsPortraitDrop = true)
                }
                val portraitFile = plan.portraitImageFiles.firstOrNull()
                if (portraitFile != null && mainPortraitCropLauncher.launchWithPathOrUri(portraitFile.absolutePath)) {
                    return@launch
                }
                notice?.show(InfinityNoticeSeverity.WARNING, getString(Res.string.desktop_drop_notice_unsupported), source = InfinityNoticeSource.THEATER)
            }
            true
        },
    )

    val formScrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = if (embeddedInWidePane) 16.dp else 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!embeddedInWidePane) {
                InfinityIconButton(onClick = discardStagedAndBack, contentDescription = stringResource(Res.string.common_cd_back)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(
                        if (cardId == null) Res.string.theater_editor_character_new else Res.string.theater_editor_character_edit,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (embeddedInWidePane && name.isNotBlank()) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (loaded != null) {
                InfinityIconButton(
                    onClick = { showDeleteConfirm = true },
                    size = if (embeddedInWidePane) InfinityIconButtonSize.Compact else InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.theater_action_delete),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(if (embeddedInWidePane) 18.dp else 22.dp))
                }
            }
            if (embeddedInWidePane) {
                InfinityIconButton(
                    onClick = onNavigateBack,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(Res.string.theater_action_close),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (embeddedInWidePane || formScrollState.value > 0) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .then(if (embeddedInWidePane) Modifier.fillMaxWidth() else Modifier.widthIn(max = 640.dp).fillMaxWidth())
                    .verticalScroll(formScrollState)
                    .padding(horizontal = 16.dp, vertical = if (embeddedInWidePane) 12.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // Main Portrait + Decoupled Avatar Card (PortraitV2-05)
            val mainPortrait = portraitManifest.default
            val thumbShape = RoundedCornerShape(14.dp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.50f)),
            ) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(136.dp)
                                .clip(thumbShape)
                                .background(scheme.surfaceContainer)
                                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), thumbShape)
                                .clickable(role = Role.Button) {
                                    if (mainPortrait != null) {
                                        lightboxMood = StoryMood.NEUTRAL.key
                                        showLightbox = true
                                    } else {
                                        mainPortraitCropLauncher.launch()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (mainPortrait != null) {
                                TheaterPortraitMediaSurface(
                                    asset = mainPortrait,
                                    contentDescription = name.ifBlank { stringResource(Res.string.theater_portrait_main_title) },
                                    playMotion = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (mainPortrait.isDynamicMotion()) {
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp),
                                        shape = RoundedCornerShape(999.dp),
                                        color = InfinityPureBlack.copy(alpha = 0.72f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MotionPhotosOn,
                                                contentDescription = null,
                                                tint = InfinityPureWhite,
                                                modifier = Modifier.size(11.dp),
                                            )
                                            Text(
                                                text = stringResource(Res.string.theater_portrait_badge_loop),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InfinityPureWhite,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Portrait,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Text(
                                        text = stringResource(Res.string.theater_portrait_pick),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(Res.string.theater_portrait_section_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (mainPortrait != null) {
                                    TheaterTagBadge(
                                        text = stringResource(storyPortraitMediaKindLabelRes(mainPortrait.mediaKind)),
                                        accent = domain.success,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_asset_workshop_title),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            InfinitySplitPillButton(
                                text = stringResource(
                                    when {
                                        refineBarExpanded -> Res.string.theater_asset_split_refining
                                        mainPortrait != null -> Res.string.theater_asset_split_refine
                                        else -> Res.string.theater_asset_split_draw
                                    },
                                ),
                                icon = Icons.Rounded.AutoAwesome,
                                tone = if (refineBarExpanded) InfinityPillTone.NEUTRAL else InfinityPillTone.PRIMARY,
                                enabled = !importingPortrait && !assetBusy,
                                moreContentDescription = stringResource(Res.string.theater_asset_split_more_cd),
                                menuMinWidth = 204.dp,
                                onClick = {
                                    if (mainPortrait != null) {
                                        refineBarExpanded = !refineBarExpanded
                                    } else {
                                        triggerCharacterAssetGeneration({ TheaterAssetGenerationTarget.CharacterMainPortrait(it) })
                                    }
                                },
                                menuContent = { dismiss ->
                                    InfinityMenuItem(
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        text = { Text(stringResource(Res.string.theater_asset_menu_open_studio)) },
                                        onClick = {
                                            dismiss()
                                            scope.launch {
                                                runCatching { host.studioActions.ensureAssetWorkshopSession() }
                                                    .onSuccess { sid -> host.studioActions.openStudioSession(sid, false) }
                                                    .onFailure { err -> notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "无法打开画室", source = InfinityNoticeSource.THEATER) }
                                            }
                                        },
                                    )
                                    InfinityMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        text = { Text(stringResource(Res.string.theater_asset_menu_redraw_portrait)) },
                                        onClick = {
                                            dismiss()
                                            triggerCharacterAssetGeneration({ TheaterAssetGenerationTarget.CharacterMainPortrait(it) })
                                        },
                                    )
                                    InfinityMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        text = { Text(stringResource(Res.string.theater_asset_menu_replace_local)) },
                                        onClick = {
                                            dismiss()
                                            mainPortraitCropLauncher.launch()
                                        },
                                    )
                                    if (mainPortrait != null) {
                                        InfinityMenuDivider()
                                        InfinityMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text(stringResource(Res.string.theater_portrait_slot_preview)) },
                                            onClick = {
                                                dismiss()
                                                lightboxMood = StoryMood.NEUTRAL.key
                                                showLightbox = true
                                            },
                                        )
                                        InfinityMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text(stringResource(Res.string.theater_portrait_clear)) },
                                            destructive = true,
                                            onClick = {
                                                dismiss()
                                                portraitManifest = portraitManifest.copy(default = null)
                                            },
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = refineBarExpanded,
                        enter = expandEnter,
                        exit = collapseExit,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityTextField(
                                value = refineNote,
                                onValueChange = { refineNote = it },
                                placeholder = { Text(stringResource(Res.string.theater_asset_refine_placeholder)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                text = stringResource(Res.string.theater_asset_refine_send),
                                icon = Icons.AutoMirrored.Rounded.Send,
                                variant = InfinityButtonVariant.Primary,
                                size = InfinityButtonSize.Compact,
                                enabled = !assetBusy && refineNote.trim().isNotEmpty(),
                                onClick = {
                                    triggerCharacterAssetGeneration(
                                        { TheaterAssetGenerationTarget.CharacterMainPortrait(it) },
                                        note = refineNote,
                                    )
                                },
                            )
                            InfinityIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.theater_asset_refine_close_cd),
                                variant = InfinityIconButtonVariant.Surface,
                                size = InfinityIconButtonSize.Compact,
                                onClick = { refineBarExpanded = false },
                            )
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TheaterActorAvatar(
                                name = name.ifBlank { "?" },
                                avatarPath = avatarPath,
                                seed = loaded?.id ?: name,
                                size = 44.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(Res.string.theater_portrait_avatar_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!avatarPath.isNullOrBlank()) {
                                        TheaterTagBadge(
                                            text = stringResource(Res.string.theater_portrait_avatar_configured_badge),
                                            accent = scheme.primary,
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(Res.string.theater_portrait_avatar_sync_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (mainPortrait != null) {
                                val portraitImageSource = mainPortrait.posterPath ?: mainPortrait.path
                                InfinityButton(
                                    text = stringResource(Res.string.theater_portrait_avatar_from_portrait),
                                    onClick = {
                                        val file = File(portraitImageSource)
                                        if (file.isFile) {
                                            avatarFromPortraitCropLauncher.launch(avatarFileImageUri(file))
                                        } else {
                                            avatarCropLauncher.launch()
                                        }
                                    },
                                    enabled = !importingPortrait,
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Crop,
                                )
                            }
                            InfinityButton(
                                text = stringResource(
                                    if (!avatarPath.isNullOrBlank()) {
                                        Res.string.theater_portrait_avatar_change
                                    } else {
                                        Res.string.theater_portrait_avatar_choose_new
                                    },
                                ),
                                onClick = { avatarCropLauncher.launch() },
                                variant = InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Image,
                                modifier = Modifier.weight(1f),
                            )
                            if (!avatarPath.isNullOrBlank()) {
                                InfinityIconButton(
                                    onClick = { avatarPath = null },
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = stringResource(Res.string.theater_portrait_avatar_clear),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7-Mood Expression Pack Grid (PortraitV2-05)
            val filledCount = StoryMood.entries.count { portraitManifest.expressions[it.key] != null }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.theater_portrait_expressions_title, filledCount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.primary,
                        )
                        Text(
                            text = stringResource(Res.string.theater_portrait_expressions_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinityButton(
                        text = stringResource(Res.string.theater_asset_complete_expressions),
                        onClick = {
                            val missing = StoryMood.entries.filter { portraitManifest.expressions[it.key] == null }
                            if (missing.isEmpty()) {
                                scope.launch {
                                    notice?.show(InfinityNoticeSeverity.INFO, getString(Res.string.theater_asset_all_expressions_filled), source = InfinityNoticeSource.THEATER)
                                }
                            } else {
                                triggerCharacterAssetGeneration({ TheaterAssetGenerationTarget.CharacterBatchExpressions(it, missing) })
                            }
                        },
                        enabled = !importingPortrait && !assetBusy,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.AutoAwesome,
                    )
                    InfinityButton(
                        text = stringResource(Res.string.theater_portrait_batch_import),
                        onClick = batchImportExpressions,
                        enabled = !importingPortrait && !assetBusy,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Add,
                    )
                }
                val topRowMoods = listOf(StoryMood.NEUTRAL, StoryMood.HAPPY, StoryMood.SURPRISED, StoryMood.SERIOUS)
                val bottomRowMoods = listOf(StoryMood.SAD, StoryMood.ANGRY, StoryMood.NERVOUS)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    topRowMoods.forEach { mood ->
                        CharacterExpressionSlotWithMenu(
                            mood = mood,
                            asset = portraitManifest.expressions[mood.key],
                            menuExpanded = slotActionMood == mood && portraitManifest.expressions[mood.key] != null,
                            onTileClick = {
                                if (portraitManifest.expressions[mood.key] != null) {
                                    slotActionMood = mood
                                } else {
                                    activeExpressionPickMood = mood
                                    expressionPortraitCropLauncher.launch()
                                }
                            },
                            onDismissMenu = { if (slotActionMood == mood) slotActionMood = null },
                            onPreview = {
                                slotActionMood = null
                                lightboxMood = mood.key
                                showLightbox = true
                            },
                            onReplace = {
                                slotActionMood = null
                                activeExpressionPickMood = mood
                                expressionPortraitCropLauncher.launch()
                            },
                            onClear = {
                                slotActionMood = null
                                portraitManifest = portraitManifest.copy(
                                    expressions = portraitManifest.expressions - mood.key,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bottomRowMoods.forEach { mood ->
                        CharacterExpressionSlotWithMenu(
                            mood = mood,
                            asset = portraitManifest.expressions[mood.key],
                            menuExpanded = slotActionMood == mood && portraitManifest.expressions[mood.key] != null,
                            onTileClick = {
                                if (portraitManifest.expressions[mood.key] != null) {
                                    slotActionMood = mood
                                } else {
                                    activeExpressionPickMood = mood
                                    expressionPortraitCropLauncher.launch()
                                }
                            },
                            onDismissMenu = { if (slotActionMood == mood) slotActionMood = null },
                            onPreview = {
                                slotActionMood = null
                                lightboxMood = mood.key
                                showLightbox = true
                            },
                            onReplace = {
                                slotActionMood = null
                                activeExpressionPickMood = mood
                                expressionPortraitCropLauncher.launch()
                            },
                            onClear = {
                                slotActionMood = null
                                portraitManifest = portraitManifest.copy(
                                    expressions = portraitManifest.expressions - mood.key,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }

            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(Res.string.theater_field_name)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = shortDesc,
                onValueChange = { shortDesc = it },
                label = { Text(stringResource(Res.string.theater_field_short_desc)) },
                minLines = 1,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = appearance,
                onValueChange = { appearance = it },
                label = { Text(stringResource(Res.string.theater_field_appearance)) },
                placeholder = { Text(stringResource(Res.string.theater_field_appearance_hint)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = personality,
                onValueChange = { personality = it },
                label = { Text(stringResource(Res.string.theater_field_personality)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = speechStyle,
                onValueChange = { speechStyle = it },
                label = { Text(stringResource(Res.string.theater_field_speech_style)) },
                placeholder = { Text(stringResource(Res.string.theater_field_speech_style_hint)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = examples,
                onValueChange = { examples = it },
                label = { Text(stringResource(Res.string.theater_field_examples)) },
                placeholder = { Text(stringResource(Res.string.theater_field_examples_hint)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(Res.string.theater_field_character_background)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text(stringResource(Res.string.theater_field_tags)) },
                placeholder = { Text(stringResource(Res.string.theater_field_tags_hint)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = domain.warning.copy(alpha = 0.08f),
                border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(15.dp))
                        Text(
                            text = stringResource(Res.string.theater_field_secret_notes),
                            style = MaterialTheme.typography.labelMedium,
                            color = domain.warning,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    InfinityTextField(
                        value = secretNotes,
                        onValueChange = { secretNotes = it },
                        placeholder = { Text(stringResource(Res.string.theater_field_secret_notes_hint)) },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 折叠高阶设定分组（习惯动作 · 底线原则 · 开场情境 · 开场白 · 高级指令，平滑展开）
            BettboxListGroup(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (animationsEnabled) {
                            Modifier.animateContentSize(
                                tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                            )
                        } else Modifier,
                    ),
            ) {
                InfinitySettingsItem(
                    title = stringResource(Res.string.theater_editor_advanced_title),
                    subtitle = stringResource(Res.string.theater_editor_advanced_summary),
                    icon = Icons.Rounded.Tune,
                    trailingContent = {
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = { advancedExpanded = !advancedExpanded },
                )
                AnimatedVisibility(
                    visible = advancedExpanded,
                    enter = expandEnter,
                    exit = collapseExit,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InfinityTextField(
                            value = mannerisms,
                            onValueChange = { mannerisms = it },
                            label = { Text(stringResource(Res.string.theater_field_mannerisms)) },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = boundaries,
                            onValueChange = { boundaries = it },
                            label = { Text(stringResource(Res.string.theater_field_boundaries)) },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = scenario,
                            onValueChange = { scenario = it },
                            label = { Text(stringResource(Res.string.theater_field_scenario)) },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = firstMessage,
                            onValueChange = { firstMessage = it },
                            label = { Text(stringResource(Res.string.theater_field_first_message)) },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = systemPrompt,
                            onValueChange = { systemPrompt = it },
                            label = { Text(stringResource(Res.string.theater_field_system_prompt)) },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = postHistory,
                            onValueChange = { postHistory = it },
                            label = { Text(stringResource(Res.string.theater_field_post_history)) },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            InfinitySettingsSection(title = stringResource(Res.string.theater_section_model_voice), bottomSpacing = 0.dp) {
                TheaterSelectRow(
                    icon = Icons.Rounded.SmartToy,
                    title = stringResource(Res.string.theater_field_model_override),
                    value = chatModels.firstOrNull { it.id == modelId }?.name
                        ?: modelId?.let { resolveModelDisplayName(it, providerModels) }?.takeIf(String::isNotBlank)
                        ?: stringResource(Res.string.theater_field_model_default),
                    onClick = { showModelPicker = true },
                )
                InfinityGroupDivider()
                TheaterSelectRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = stringResource(Res.string.theater_field_speech_model),
                    value = speechModels.firstOrNull { it.id == speechModelId }?.name
                        ?: speechModelId?.let { resolveModelDisplayName(it, providerModels) }?.takeIf(String::isNotBlank)
                        ?: stringResource(Res.string.theater_field_speech_default),
                    onClick = { showSpeechPicker = true },
                )
                InfinityGroupDivider()
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    InfinityTextField(
                        value = voiceId,
                        onValueChange = { voiceId = it },
                        label = { Text(stringResource(Res.string.theater_field_voice_id)) },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (loaded != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_export_png),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        host.catalog.exportCharacterPng(loaded!!.id, includeSecrets = false)
                                    }
                                }.onSuccess { bytes ->
                                    exportPng("${name.ifBlank { "character" }}.png", bytes)
                                }.onFailure { err ->
                                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                                }
                            }
                        },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.theater_export_json),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        host.catalog.exportCharacterJson(loaded!!.id, CardSpecVersion.V3, includeSecrets = false)
                                            .toByteArray(Charsets.UTF_8)
                                    }
                                }.onSuccess { bytes ->
                                    exportJson("${name.ifBlank { "character" }}.json", bytes)
                                }.onFailure { err ->
                                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                                }
                            }
                        },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            }
        }

        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = scheme.background,
        ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfinityButton(
                text = stringResource(Res.string.theater_action_save),
                onClick = {
                    if (saving || name.isBlank()) return@InfinityButton
                    saving = true
                    val tags = tagsText.split(',', '，', '、').map(String::trim).filter(String::isNotEmpty).distinct()
                    val now = System.currentTimeMillis()
                    val existing = loaded
                    val entity = (existing ?: CharacterCardEntity(
                        id = storyId(),
                        name = name.trim(),
                        createdAt = now,
                        updatedAt = now,
                    )).copy(
                        name = name.trim(),
                        descriptionShort = shortDesc.trim(),
                        avatarPath = avatarPath,
                        description = description,
                        personality = personality,
                        scenario = scenario,
                        firstMessage = firstMessage,
                        messageExamples = examples,
                        systemPrompt = systemPrompt,
                        postHistoryInstructions = postHistory,
                        secretNotes = secretNotes,
                        tagsJson = JsonArray(tags.map(::JsonPrimitive)).toString(),
                        modelId = modelId?.takeIf(String::isNotBlank),
                        speechModelId = speechModelId?.takeIf(String::isNotBlank),
                        voiceId = voiceId.trim().takeIf(String::isNotBlank),
                    ).withSoulProfile(
                        StoryCharacterSoulProfile(
                            appearance = appearance,
                            speechStyle = speechStyle,
                            mannerisms = mannerisms,
                            boundaries = boundaries,
                        ),
                    )
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                val saved = host.catalog.saveCharacter(entity)
                                host.catalog.updateCharacterPortraitManifest(saved.id, portraitManifest)
                                val keptPaths = portraitManifest.allPaths()
                                val unused = stagedPortraits.filter { it.path !in keptPaths }
                                unused.forEach { runCatching { host.catalog.discardUnreferencedPortrait(it) } }
                                val unusedAvatars = stagedAvatars.filter { it != avatarPath }
                                unusedAvatars.forEach { runCatching { host.catalog.discardUnreferencedAvatar(it) } }
                            }
                        }.onSuccess {
                            stagedPortraits.clear()
                            stagedAvatars.clear()
                            saving = false
                            onNavigateBack()
                        }.onFailure { err ->
                            saving = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                        }
                    }
                },
                enabled = name.isNotBlank() && !saving,
                variant = InfinityButtonVariant.Primary,
                size = if (embeddedInWidePane) InfinityButtonSize.Compact else InfinityButtonSize.Large,
                icon = Icons.Rounded.Check,
                modifier = if (embeddedInWidePane) Modifier.fillMaxWidth() else Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            )
        }
        }
    }

    val editorPreviewFiles = editorDropPreview?.files.orEmpty()
    val portraitCount = editorPreviewFiles.count { !it.isDirectory && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif") }
    val editorDropPills = buildList {
        if (portraitCount > 0) {
            add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_images, portraitCount), accent = true))
        } else if (editorDropPreview?.hasImageFlavor == true) {
            add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_browser_image), accent = true))
        }
    }
    DesktopDropOverlay(
        visible = editorDropPreview != null,
        icon = Icons.Rounded.Image,
        title = stringResource(Res.string.desktop_drop_theater_editor_title),
        subtitle = stringResource(Res.string.desktop_drop_theater_editor_hint),
        pills = editorDropPills,
    )
    }

    TheaterModelPickerSheet(
        show = showModelPicker,
        title = stringResource(Res.string.theater_field_model_override),
        defaultLabel = stringResource(Res.string.theater_field_model_default),
        selectedModelId = modelId,
        models = chatModels,
        onSelect = { modelId = it },
        onDismiss = { showModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showSpeechPicker,
        title = stringResource(Res.string.theater_field_speech_model),
        defaultLabel = stringResource(Res.string.theater_field_speech_default),
        selectedModelId = speechModelId,
        models = speechModels,
        onSelect = { speechModelId = it },
        onDismiss = { showSpeechPicker = false },
    )

    if (showLightbox) {
        TheaterPortraitLightbox(
            actorName = name.ifBlank { stringResource(Res.string.theater_editor_character_edit) },
            subtitle = shortDesc.takeIf(String::isNotBlank),
            avatarPath = avatarPath,
            actorSeed = loaded?.id ?: name,
            actorColor = null,
            isGm = false,
            manifest = portraitManifest,
            roomOverride = null,
            roomOverrideLabel = null,
            initialMood = lightboxMood,
            onDismiss = { showLightbox = false },
        )
    }

    if (showDeleteConfirm && loaded != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_delete_character_title),
            message = stringResource(Res.string.theater_delete_character_message),
            confirmText = stringResource(Res.string.theater_action_delete),
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { host.catalog.deleteCharacter(loaded!!.id) }
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }
}

@Composable
private fun CharacterExpressionSlotWithMenu(
    mood: StoryMood,
    asset: StoryPortraitAsset?,
    menuExpanded: Boolean,
    onTileClick: () -> Unit,
    onDismissMenu: () -> Unit,
    onPreview: () -> Unit,
    onReplace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        CharacterExpressionSlotTile(
            mood = mood,
            asset = asset,
            onClick = onTileClick,
            modifier = Modifier
                .fillMaxWidth()
                .infinityMenuHost(active = menuExpanded),
        )
        InfinityDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = onDismissMenu,
            minWidth = 176.dp,
        ) {
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.theater_portrait_slot_preview), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                onClick = onPreview,
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.theater_portrait_slot_replace), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                onClick = onReplace,
            )
            InfinityMenuDivider()
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.theater_portrait_slot_clear), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                destructive = true,
                onClick = onClear,
            )
        }
    }
}

@Composable
private fun CharacterExpressionSlotTile(
    mood: StoryMood,
    asset: StoryPortraitAsset?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(storyMoodLabelRes(mood.key))
    val filled = asset != null
    val tileShape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .clip(tileShape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = tileShape,
        color = if (filled) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (filled) 1.dp else 0.75.dp,
            color = if (filled) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.55f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (asset != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.surfaceContainer),
                ) {
                    TheaterPortraitMediaSurface(
                        asset = asset,
                        contentDescription = label,
                        playMotion = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (asset.isDynamicMotion()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(InfinityPureBlack.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MotionPhotosOn,
                                contentDescription = stringResource(Res.string.theater_portrait_badge_dynamic),
                                tint = InfinityPureWhite,
                                modifier = Modifier.size(10.dp),
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.surfaceContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(Res.string.theater_portrait_slot_add_cd, label),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 玩家人设编辑弹窗：展开内屏以 `520dp` 居中圆角浮层呈现（不切走右侧房间），折叠外屏自动以底部面板呈现。
 */
@Composable
internal fun TheaterPersonaEditorSheet(
    show: Boolean,
    personaId: String?,
    onDismiss: () -> Unit,
) {
    val host = rememberPlatformTheaterHost()
    val readCroppedAvatar = rememberTheaterCroppedAvatarReader()
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val avatarReplaceFailedMsg = stringResource(Res.string.avatar_editor_replace_failed)

    var loaded by remember(show, personaId) { mutableStateOf<PlayerPersonaEntity?>(null) }
    var name by remember(show, personaId) { mutableStateOf("") }
    var avatarPath by remember(show, personaId) { mutableStateOf<String?>(null) }
    val stagedAvatars = remember(show, personaId) { mutableStateListOf<String>() }
    var description by remember(show, personaId) { mutableStateOf("") }
    var secretNotes by remember(show, personaId) { mutableStateOf("") }
    var isDefault by remember(show, personaId) { mutableStateOf(false) }
    var saving by remember(show, personaId) { mutableStateOf(false) }
    var showDeleteConfirm by remember(show, personaId) { mutableStateOf(false) }

    LaunchedEffect(show, personaId) {
        if (!show || personaId == null) return@LaunchedEffect
        val row = withContext(Dispatchers.IO) { host.catalog.getPersona(personaId) }
        if (row != null) {
            loaded = row
            name = row.name
            avatarPath = row.avatarPath
            description = row.description
            secretNotes = row.secretNotes
            isDefault = row.defaultSlot == 1
        }
    }

    val avatarCropLauncher = rememberAvatarCropLauncher(
        onCropped = { croppedUri ->
            scope.launch {
                runCatching {
                    val bytes = readCroppedAvatar(croppedUri)
                    withContext(Dispatchers.IO) { host.avatarFiles.saveImage(bytes) }
                }.onSuccess { savedPath ->
                    stagedAvatars += savedPath
                    avatarPath = savedPath
                }.onFailure { err ->
                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                }
            }
        },
        onFailure = {
            notice?.show(InfinityNoticeSeverity.ERROR, avatarReplaceFailedMsg, source = InfinityNoticeSource.THEATER)
        },
    )

    val discardStagedAndDismiss: () -> Unit = {
        val toClean = stagedAvatars.toList()
        stagedAvatars.clear()
        if (toClean.isNotEmpty()) {
            scope.launch {
                toClean.forEach { runCatching { host.catalog.discardUnreferencedAvatar(it) } }
            }
        }
        onDismiss()
    }

    TheaterCompactOptionSheet(
        show = show,
        onDismiss = discardStagedAndDismiss,
        title = stringResource(
            if (personaId == null) Res.string.theater_editor_persona_new else Res.string.theater_editor_persona_edit,
        ),
        titleTrailing = if (loaded != null) {
            {
                InfinityIconButton(
                    onClick = { showDeleteConfirm = true },
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(Res.string.theater_action_delete),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        } else null,
        centeredMaxWidth = 520.dp,
        dragGesturesEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TheaterActorAvatar(name = name.ifBlank { "?" }, avatarPath = avatarPath, seed = loaded?.id ?: name, size = 50.dp)
                InfinityButton(
                    text = stringResource(
                        if (!avatarPath.isNullOrBlank()) {
                            Res.string.theater_portrait_avatar_change
                        } else {
                            Res.string.theater_portrait_avatar_choose_new
                        },
                    ),
                    onClick = { avatarCropLauncher.launch() },
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Image,
                    modifier = Modifier.weight(1f),
                )
                if (!avatarPath.isNullOrBlank()) {
                    InfinityIconButton(
                        onClick = { avatarPath = null },
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(Res.string.theater_portrait_avatar_clear),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(Res.string.theater_field_name)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(Res.string.theater_field_description)) },
                minLines = 2,
                maxLines = 4,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = secretNotes,
                onValueChange = { secretNotes = it },
                label = { Text(stringResource(Res.string.theater_field_secret_notes)) },
                minLines = 2,
                maxLines = 3,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(Res.string.theater_field_default_persona), style = MaterialTheme.typography.titleSmall)
                    Switch(checked = isDefault, onCheckedChange = { isDefault = it })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = discardStagedAndDismiss,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(0.8f),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_action_save),
                    onClick = {
                        if (saving || name.isBlank()) return@InfinityButton
                        saving = true
                        val now = System.currentTimeMillis()
                        val targetId = loaded?.id ?: storyId()
                        val row = (loaded ?: PlayerPersonaEntity(
                            id = targetId,
                            name = name.trim(),
                            createdAt = now,
                            updatedAt = now,
                        )).copy(
                            name = name.trim(),
                            avatarPath = avatarPath,
                            description = description,
                            secretNotes = secretNotes,
                        )
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    host.catalog.savePersona(row)
                                    if (isDefault) host.catalog.setDefaultPersona(targetId)
                                    else if (loaded?.defaultSlot == 1) host.catalog.setDefaultPersona(null)
                                    stagedAvatars.filter { it != avatarPath }.forEach {
                                        runCatching { host.catalog.discardUnreferencedAvatar(it) }
                                    }
                                }
                            }.onSuccess {
                                stagedAvatars.clear()
                                saving = false
                                onDismiss()
                            }.onFailure { err ->
                                saving = false
                                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                            }
                        }
                    },
                    enabled = name.isNotBlank() && !saving,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Check,
                    modifier = Modifier.weight(1.2f),
                )
            }
        }
    }

    if (showDeleteConfirm && loaded != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_delete_persona_title),
            message = stringResource(Res.string.theater_delete_persona_message),
            confirmText = stringResource(Res.string.theater_action_delete),
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { host.catalog.deletePersona(loaded!!.id) }
                    onDismiss()
                }
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }
}

@Composable
internal fun TheaterPersonaEditorScreen(
    personaId: String?,
    onNavigateBack: () -> Unit,
) {
    val host = rememberPlatformTheaterHost()
    val readCroppedAvatar = rememberTheaterCroppedAvatarReader()
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val avatarReplaceFailedMsg = stringResource(Res.string.avatar_editor_replace_failed)

    var loaded by remember(personaId) { mutableStateOf<PlayerPersonaEntity?>(null) }
    var name by remember(personaId) { mutableStateOf("") }
    var avatarPath by remember(personaId) { mutableStateOf<String?>(null) }
    val stagedAvatars = remember(personaId) { mutableStateListOf<String>() }
    var description by remember(personaId) { mutableStateOf("") }
    var secretNotes by remember(personaId) { mutableStateOf("") }
    var isDefault by remember(personaId) { mutableStateOf(false) }
    var saving by remember(personaId) { mutableStateOf(false) }
    var showDeleteConfirm by remember(personaId) { mutableStateOf(false) }

    LaunchedEffect(personaId) {
        if (personaId != null) {
            val row = withContext(Dispatchers.IO) { host.catalog.getPersona(personaId) }
            if (row != null) {
                loaded = row
                name = row.name
                avatarPath = row.avatarPath
                description = row.description
                secretNotes = row.secretNotes
                isDefault = row.defaultSlot == 1
            }
        }
    }

    val avatarCropLauncher = rememberAvatarCropLauncher(
        onCropped = { croppedUri ->
            scope.launch {
                runCatching {
                    val bytes = readCroppedAvatar(croppedUri)
                    withContext(Dispatchers.IO) { host.avatarFiles.saveImage(bytes) }
                }.onSuccess { savedPath ->
                    stagedAvatars += savedPath
                    avatarPath = savedPath
                }.onFailure { err ->
                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                }
            }
        },
        onFailure = {
            notice?.show(InfinityNoticeSeverity.ERROR, avatarReplaceFailedMsg, source = InfinityNoticeSource.THEATER)
        },
    )

    val discardStagedAndBack: () -> Unit = {
        val toClean = stagedAvatars.toList()
        stagedAvatars.clear()
        if (toClean.isNotEmpty()) {
            scope.launch {
                toClean.forEach { runCatching { host.catalog.discardUnreferencedAvatar(it) } }
            }
        }
        onNavigateBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityIconButton(onClick = discardStagedAndBack, contentDescription = stringResource(Res.string.common_cd_back)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            InfinityHeaderTitle(
                text = stringResource(
                    if (personaId == null) Res.string.theater_editor_persona_new else Res.string.theater_editor_persona_edit,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (loaded != null) {
                InfinityIconButton(
                    onClick = { showDeleteConfirm = true },
                    contentDescription = stringResource(Res.string.theater_action_delete),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TheaterActorAvatar(name = name.ifBlank { "?" }, avatarPath = avatarPath, seed = loaded?.id ?: name, size = 56.dp)
                    InfinityButton(
                        text = stringResource(
                            if (!avatarPath.isNullOrBlank()) {
                                Res.string.theater_portrait_avatar_change
                            } else {
                                Res.string.theater_portrait_avatar_choose_new
                            },
                        ),
                        onClick = { avatarCropLauncher.launch() },
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Image,
                        modifier = Modifier.weight(1f),
                    )
                    if (!avatarPath.isNullOrBlank()) {
                        InfinityIconButton(
                            onClick = { avatarPath = null },
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(Res.string.theater_portrait_avatar_clear),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                InfinityTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.theater_field_name)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(Res.string.theater_field_description)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = secretNotes,
                    onValueChange = { secretNotes = it },
                    label = { Text(stringResource(Res.string.theater_field_secret_notes)) },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                BettboxListGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(Res.string.theater_field_default_persona), style = MaterialTheme.typography.titleSmall)
                        Switch(checked = isDefault, onCheckedChange = { isDefault = it })
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfinityButton(
                text = stringResource(Res.string.theater_action_save),
                onClick = {
                    if (saving || name.isBlank()) return@InfinityButton
                    saving = true
                    val now = System.currentTimeMillis()
                    val targetId = loaded?.id ?: storyId()
                    val row = (loaded ?: PlayerPersonaEntity(
                        id = targetId,
                        name = name.trim(),
                        createdAt = now,
                        updatedAt = now,
                    )).copy(
                        name = name.trim(),
                        avatarPath = avatarPath,
                        description = description,
                        secretNotes = secretNotes,
                    )
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                host.catalog.savePersona(row)
                                if (isDefault) host.catalog.setDefaultPersona(targetId)
                                else if (loaded?.defaultSlot == 1) host.catalog.setDefaultPersona(null)
                                stagedAvatars.filter { it != avatarPath }.forEach {
                                    runCatching { host.catalog.discardUnreferencedAvatar(it) }
                                }
                            }
                        }.onSuccess {
                            stagedAvatars.clear()
                            saving = false
                            onNavigateBack()
                        }.onFailure { err ->
                            saving = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                        }
                    }
                },
                enabled = name.isNotBlank() && !saving,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                icon = Icons.Rounded.Check,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            )
        }
    }

    if (showDeleteConfirm && loaded != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_delete_persona_title),
            message = stringResource(Res.string.theater_delete_persona_message),
            confirmText = stringResource(Res.string.theater_action_delete),
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { host.catalog.deletePersona(loaded!!.id) }
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }
}

@Composable
internal fun TheaterLorebookEditorScreen(
    bookId: String?,
    onNavigateBack: () -> Unit,
    embeddedInWidePane: Boolean = false,
) {
    val host = rememberPlatformTheaterHost()
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme

    var name by remember(bookId) { mutableStateOf("") }
    var description by remember(bookId) { mutableStateOf("") }
    var scanDepth by remember(bookId) { mutableIntStateOf(20) }
    val entries = remember(bookId) { mutableStateListOf<LorebookEntry>() }
    var saving by remember(bookId) { mutableStateOf(false) }
    var editingEntryIndex by remember(bookId) { mutableStateOf<Int?>(null) }
    var addingEntry by remember(bookId) { mutableStateOf(false) }
    var showDeleteConfirm by remember(bookId) { mutableStateOf(false) }
    val libraryCharacters by remember(host) { host.catalog.observeCharacters() }.collectAsState(initial = emptyList())

    LaunchedEffect(bookId) {
        if (bookId != null) {
            val loaded = withContext(Dispatchers.IO) { host.catalog.getLorebook(bookId) }
            if (loaded != null) {
                name = loaded.book.name.orEmpty()
                description = loaded.book.description.orEmpty()
                scanDepth = loaded.book.scanDepth ?: 20
                entries.clear()
                entries.addAll(loaded.book.entries)
            }
        }
    }

    val exportLorebookJson = rememberTheaterFileExporter(
        mimeType = "application/json",
        onSuccess = {
            scope.launch {
                notice?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.theater_export_success, name), source = InfinityNoticeSource.THEATER)
            }
        },
        onError = { err ->
            scope.launch {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_export_failed, err), source = InfinityNoticeSource.THEATER)
            }
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = if (embeddedInWidePane) 16.dp else 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!embeddedInWidePane) {
                InfinityIconButton(onClick = onNavigateBack, contentDescription = stringResource(Res.string.common_cd_back)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(
                        if (bookId == null) Res.string.theater_editor_lorebook_new else Res.string.theater_editor_lorebook_edit,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (embeddedInWidePane && name.isNotBlank()) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (bookId != null) {
                InfinityIconButton(
                    onClick = {
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    host.catalog.exportLorebook(bookId, LorebookFormat.WORLD_INFO_OBJECT)
                                }
                            }.onSuccess { json ->
                                exportLorebookJson("${name.ifBlank { "lorebook" }}.json", json.toByteArray(Charsets.UTF_8))
                            }.onFailure { err ->
                                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                            }
                        }
                    },
                    size = if (embeddedInWidePane) InfinityIconButtonSize.Compact else InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.theater_export_json),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(if (embeddedInWidePane) 18.dp else 22.dp))
                }
                InfinityIconButton(
                    onClick = { showDeleteConfirm = true },
                    size = if (embeddedInWidePane) InfinityIconButtonSize.Compact else InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.theater_action_delete),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(if (embeddedInWidePane) 18.dp else 22.dp))
                }
            }
            if (embeddedInWidePane) {
                InfinityIconButton(
                    onClick = onNavigateBack,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(Res.string.theater_action_close),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (embeddedInWidePane) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .then(if (embeddedInWidePane) Modifier.fillMaxWidth() else Modifier.widthIn(max = 640.dp).fillMaxWidth())
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = if (embeddedInWidePane) 12.dp else 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(Res.string.theater_field_name)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(Res.string.theater_field_short_desc)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = InfinitySpacing.RowSingleLineHeight)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    InfinityScrollingLine(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.theater_field_scan_depth),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    InfinityInlineStepper(
                        title = stringResource(Res.string.theater_field_scan_depth),
                        value = scanDepth.toString(),
                        onDecrease = { if (scanDepth > 2) scanDepth -= 2 },
                        onIncrease = { if (scanDepth < 60) scanDepth += 2 },
                        canDecrease = scanDepth > 2,
                        canIncrease = scanDepth < 60,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.theater_lore_entries_title, entries.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_lore_add_entry),
                    onClick = { addingEntry = true },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Add,
                )
            }

            if (entries.isNotEmpty()) {
                BettboxListGroup {
                    entries.forEachIndexed { idx, entry ->
                        if (idx > 0) InfinityGroupDivider()
                        val entryTitle = entry.name?.takeIf(String::isNotBlank) ?: entry.primaryKeys.firstOrNull() ?: "#${idx + 1}"
                        val entryPreview = entry.content.lineSequence()
                            .map(String::trim)
                            .filter(String::isNotEmpty)
                            .joinToString(" ")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                                .clickable(role = Role.Button) { editingEntryIndex = idx }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    InfinityScrollingLine(Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = entryTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    if (entry.constant) {
                                        TheaterTagBadge(text = stringResource(Res.string.theater_lore_entry_constant))
                                    }
                                    val visRoles = entry.visibleRoles
                                    if (!visRoles.isNullOrEmpty()) {
                                        val visLabel = when {
                                            visRoles == listOf("GM") -> stringResource(Res.string.theater_lore_vis_badge_gm)
                                            else -> stringResource(Res.string.theater_lore_vis_badge_custom, visRoles.size)
                                        }
                                        TheaterTagBadge(
                                            text = visLabel,
                                            accent = MaterialTheme.infinityDomainColors.warning,
                                            icon = Icons.Rounded.Lock,
                                        )
                                    }
                                }
                                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                    Text(
                                        text = entryPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            InfinityIconButton(
                                onClick = { entries.removeAt(idx) },
                                contentDescription = stringResource(Res.string.theater_action_delete),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            }
        }

        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = scheme.background,
        ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfinityButton(
                text = stringResource(Res.string.theater_action_save),
                onClick = {
                    if (saving || name.isBlank()) return@InfinityButton
                    saving = true
                    val book = Lorebook(
                        name = name.trim(),
                        description = description.trim(),
                        scanDepth = scanDepth,
                        entries = entries.toList(),
                    )
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) { host.catalog.saveLorebook(book, id = bookId) }
                        }.onSuccess {
                            saving = false
                            onNavigateBack()
                        }.onFailure { err ->
                            saving = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName, source = InfinityNoticeSource.THEATER)
                        }
                    }
                },
                enabled = name.isNotBlank() && !saving,
                variant = InfinityButtonVariant.Primary,
                size = if (embeddedInWidePane) InfinityButtonSize.Compact else InfinityButtonSize.Large,
                icon = Icons.Rounded.Check,
                modifier = if (embeddedInWidePane) Modifier.fillMaxWidth() else Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            )
        }
        }
    }

    val entryToEdit = editingEntryIndex?.let { entries.getOrNull(it) }
    if (addingEntry || entryToEdit != null) {
        LoreEntryEditDialog(
            initial = entryToEdit,
            libraryCharacters = libraryCharacters,
            onDismiss = {
                addingEntry = false
                editingEntryIndex = null
            },
            onSave = { updated ->
                val idx = editingEntryIndex
                if (idx != null && idx in entries.indices) entries[idx] = updated
                else entries.add(updated)
                addingEntry = false
                editingEntryIndex = null
            },
        )
    }

    if (showDeleteConfirm && bookId != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_delete_lorebook_title),
            message = stringResource(Res.string.theater_delete_lorebook_message),
            confirmText = stringResource(Res.string.theater_action_delete),
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { host.catalog.deleteLorebook(bookId) }
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoreEntryEditDialog(
    initial: LorebookEntry?,
    libraryCharacters: List<CharacterCardEntity>,
    onDismiss: () -> Unit,
    onSave: (LorebookEntry) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = rememberTheaterObsidianPalette()
    var title by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var keysText by remember(initial) { mutableStateOf(initial?.primaryKeys.orEmpty().joinToString(", ")) }
    var secondaryText by remember(initial) { mutableStateOf(initial?.secondaryKeys.orEmpty().joinToString(", ")) }
    var content by remember(initial) { mutableStateOf(initial?.content.orEmpty()) }
    var constant by remember(initial) { mutableStateOf(initial?.constant ?: false) }

    val initialRoles = remember(initial) { initial?.visibleRoles.orEmpty().toSet() }
    val initialMode = remember(initialRoles) {
        when {
            initialRoles.isEmpty() -> "PUBLIC"
            initialRoles == setOf("GM") -> "GM_ONLY"
            else -> "SELECTED"
        }
    }
    var visibilityMode by remember(initial) { mutableStateOf(initialMode) }
    var selectedRoles by remember(initial) {
        mutableStateOf(if (initialRoles.isEmpty()) setOf("GM") else initialRoles)
    }
    val knownRoleKeys = remember(libraryCharacters) {
        buildSet {
            add("GM")
            add("PLAYER")
            libraryCharacters.forEach { add("card:${it.id}") }
        }
    }
    val extraLegacyRoles = remember(initialRoles, knownRoleKeys) {
        initialRoles.filter { it !in knownRoleKeys }
    }

    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = stringResource(if (initial == null) Res.string.theater_lore_add_entry else Res.string.theater_lore_edit_entry_title),
        height = InfinitySheetHeight.Content,
        centeredMaxWidth = 520.dp,
        dragGesturesEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfinityTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(Res.string.theater_lore_entry_title)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = keysText,
                    onValueChange = { keysText = it },
                    label = { Text(stringResource(Res.string.theater_lore_entry_keys)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = secondaryText,
                    onValueChange = { secondaryText = it },
                    label = { Text(stringResource(Res.string.theater_lore_entry_secondary)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(Res.string.theater_lore_entry_content)) },
                    minLines = 3,
                    maxLines = 6,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(Res.string.theater_lore_vis_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("PUBLIC", stringResource(Res.string.theater_lore_vis_public)),
                            InfinitySegment("GM_ONLY", stringResource(Res.string.theater_lore_vis_gm_only)),
                            InfinitySegment("SELECTED", stringResource(Res.string.theater_lore_vis_selected)),
                        ),
                        selected = visibilityMode,
                        onSelect = { visibilityMode = it },
                        fillWidth = true,
                        compact = true,
                    )
                    if (visibilityMode == "SELECTED") {
                        val rolesScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalFadingEdges(rolesScroll)
                                .horizontalScroll(rolesScroll),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            fun toggle(roleKey: String) {
                                val next = selectedRoles.toMutableSet()
                                if (!next.add(roleKey) && next.size > 1) next.remove(roleKey)
                                selectedRoles = next
                            }
                            InfinityFilterChip(
                                selected = "GM" in selectedRoles,
                                onClick = { toggle("GM") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(12.dp)) },
                                label = { Text(stringResource(Res.string.theater_lore_vis_role_gm)) },
                            )
                            libraryCharacters.forEach { card ->
                                val key = "card:${card.id}"
                                InfinityFilterChip(
                                    selected = key in selectedRoles,
                                    onClick = { toggle(key) },
                                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(12.dp)) },
                                    label = { Text(card.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                            InfinityFilterChip(
                                selected = "PLAYER" in selectedRoles,
                                onClick = { toggle("PLAYER") },
                                label = { Text(stringResource(Res.string.theater_lore_vis_role_player)) },
                            )
                            extraLegacyRoles.forEach { raw ->
                                InfinityFilterChip(
                                    selected = raw in selectedRoles,
                                    onClick = { toggle(raw) },
                                    label = { Text(raw, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                        Text(
                            text = stringResource(Res.string.theater_lore_vis_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                BettboxListGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    text = stringResource(Res.string.theater_lore_constant_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    text = stringResource(Res.string.theater_lore_constant_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        InfinitySwitch(checked = constant, onCheckedChange = { constant = it })
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = palette.hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.theater_action_cancel),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_action_save),
                    onClick = {
                        val keys = keysText.split(',', '，').map(String::trim).filter(String::isNotEmpty)
                        val secondary = secondaryText.split(',', '，').map(String::trim).filter(String::isNotEmpty)
                        val roles: List<String>? = when (visibilityMode) {
                            "PUBLIC" -> null
                            "GM_ONLY" -> listOf("GM")
                            else -> selectedRoles.toList().sorted().takeIf { it.isNotEmpty() } ?: listOf("GM")
                        }
                        onSave(
                            (initial ?: LorebookEntry(id = storyId(), content = content.trim())).copy(
                                name = title.trim().takeIf(String::isNotBlank),
                                primaryKeys = keys,
                                secondaryKeys = secondary,
                                selective = secondary.isNotEmpty(),
                                content = content.trim(),
                                constant = constant,
                                visibleRoles = roles,
                            ),
                        )
                    },
                    enabled = content.isNotBlank(),
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.Check,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
