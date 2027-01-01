package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.chat.rememberMergedProviderModels

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.story.catalog.StoryDefaultModels
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryIntentPov
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryNarrativeStyle
import com.promenar.infinity.data.story.catalog.StoryOpaquePortraitScenePolicy
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryPlayerInputMode
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.external.StoryExternalChapterItem
import com.promenar.infinity.data.story.external.StoryExternalCollectionCandidate
import com.promenar.infinity.data.story.external.StoryExternalFileCandidate
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryRoomStudioConfig
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.effectivePortraitOverrideManifest
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.isArchivedOnBranch
import com.promenar.infinity.data.story.catalog.isRoomOnlyActor
import com.promenar.infinity.data.story.catalog.playerProfile
import com.promenar.infinity.data.story.catalog.portraitDisplayModeOverride
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.catalog.roomPortraitOverrideLabel
import com.promenar.infinity.ui.avatar.rememberAvatarCropFromUriLauncher
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomLorebookInfo
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshot
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.relation.StoryRelationUpdate
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.LorebookEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.storage.StorySceneAssetEntity
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.common.InfinityStepperSetting
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.roundToInt
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.ui.avatar.avatarFileImageUri
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.avatar_editor_replace_failed
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.common_cd_back
import com.promenar.infinity.resources.theater_inspector_cast_present
import com.promenar.infinity.resources.theater_inspector_cast_present_host
import com.promenar.infinity.resources.theater_inspector_away_hint
import com.promenar.infinity.resources.theater_inspector_archive_hint
import com.promenar.infinity.resources.theater_inspector_away_note
import com.promenar.infinity.resources.theater_inspector_empty_agents
import com.promenar.infinity.resources.theater_allow_backstage_desc
import com.promenar.infinity.resources.theater_allow_backstage_title
import com.promenar.infinity.resources.theater_allow_self_state_desc
import com.promenar.infinity.resources.theater_allow_self_state_title
import com.promenar.infinity.resources.theater_badge_gm
import com.promenar.infinity.resources.theater_cast_absence_dialog_title
import com.promenar.infinity.resources.theater_cast_absence_note_gm_line
import com.promenar.infinity.resources.theater_cast_absence_note_line
import com.promenar.infinity.resources.theater_cast_absent_section
import com.promenar.infinity.resources.theater_cast_absent_short
import com.promenar.infinity.resources.theater_cast_add_character
import com.promenar.infinity.resources.theater_cast_add_guest
import com.promenar.infinity.resources.theater_cast_edit_host_btn
import com.promenar.infinity.resources.theater_cast_edit_host_cd
import com.promenar.infinity.resources.theater_cast_edit_seat_btn
import com.promenar.infinity.resources.theater_cast_edit_seat_cd
import com.promenar.infinity.resources.theater_cast_present
import com.promenar.infinity.resources.theater_cast_remove
import com.promenar.infinity.resources.theater_cast_set_absent
import com.promenar.infinity.resources.theater_cast_set_present
import com.promenar.infinity.resources.theater_clone_locked_hint
import com.promenar.infinity.resources.theater_empty_characters_desc
import com.promenar.infinity.resources.theater_field_appearance
import com.promenar.infinity.resources.theater_field_boundaries
import com.promenar.infinity.resources.theater_field_mannerisms
import com.promenar.infinity.resources.theater_field_personality
import com.promenar.infinity.resources.theater_field_post_history
import com.promenar.infinity.resources.theater_field_scenario
import com.promenar.infinity.resources.theater_field_speech_default
import com.promenar.infinity.resources.theater_field_speech_style
import com.promenar.infinity.resources.theater_field_system_prompt
import com.promenar.infinity.resources.theater_field_voice_id
import com.promenar.infinity.resources.theater_follow_room_model_plain
import com.promenar.infinity.resources.theater_follow_room_short
import com.promenar.infinity.resources.theater_follow_theater_chat_model
import com.promenar.infinity.resources.theater_follow_theater_host_model
import com.promenar.infinity.resources.theater_graph_disabled_desc
import com.promenar.infinity.resources.theater_graph_disabled_title
import com.promenar.infinity.resources.theater_graph_edges_section
import com.promenar.infinity.resources.theater_graph_empty
import com.promenar.infinity.resources.theater_graph_entities_section
import com.promenar.infinity.resources.theater_graph_go_settings
import com.promenar.infinity.resources.theater_graph_sync_counts
import com.promenar.infinity.resources.theater_graph_sync_counts_with_mem
import com.promenar.infinity.resources.theater_graph_sync_failed_title
import com.promenar.infinity.resources.theater_graph_sync_idle_title
import com.promenar.infinity.resources.theater_graph_sync_ok_title
import com.promenar.infinity.resources.theater_graph_sync_running_title
import com.promenar.infinity.resources.theater_graph_sync_unconfigured_title
import com.promenar.infinity.resources.theater_graph_world_section
import com.promenar.infinity.resources.theater_host_display_name
import com.promenar.infinity.resources.theater_host_editor_title
import com.promenar.infinity.resources.theater_host_save_btn
import com.promenar.infinity.resources.theater_inspector_tab_cast
import com.promenar.infinity.resources.theater_inspector_tab_graph
import com.promenar.infinity.resources.theater_inspector_tab_settings
import com.promenar.infinity.resources.theater_inspector_tab_state
import com.promenar.infinity.resources.theater_inspector_tab_studio
import com.promenar.infinity.resources.theater_lore_sem_failed
import com.promenar.infinity.resources.theater_lore_sem_ready
import com.promenar.infinity.resources.theater_lore_sem_running
import com.promenar.infinity.resources.theater_lore_sem_unconfigured
import com.promenar.infinity.resources.theater_lorebook_meta
import com.promenar.infinity.resources.theater_max_auto_replies_label
import com.promenar.infinity.resources.theater_menu_clone_draft
import com.promenar.infinity.resources.theater_menu_reset_draft
import com.promenar.infinity.resources.theater_no_available_lorebooks
import com.promenar.infinity.resources.theater_player_persona_default
import com.promenar.infinity.resources.theater_portrait_avatar_change
import com.promenar.infinity.resources.theater_portrait_avatar_choose_new
import com.promenar.infinity.resources.theater_portrait_avatar_clear
import com.promenar.infinity.resources.theater_portrait_avatar_from_portrait
import com.promenar.infinity.resources.theater_portrait_mode_follow_default
import com.promenar.infinity.resources.theater_portrait_override_clear_default_msg
import com.promenar.infinity.resources.theater_portrait_override_clear_default_title
import com.promenar.infinity.resources.theater_portrait_override_restore_btn
import com.promenar.infinity.resources.theater_rehearsal_section_title
import com.promenar.infinity.resources.theater_reset_locked_hint
import com.promenar.infinity.resources.theater_room_chat_model
import com.promenar.infinity.resources.theater_room_lorebook_entries_count
import com.promenar.infinity.resources.theater_room_lorebook_refresh_cd
import com.promenar.infinity.resources.theater_room_lorebook_snapshot_rev
import com.promenar.infinity.resources.theater_room_lorebook_source_removed
import com.promenar.infinity.resources.theater_room_lorebook_unbind_cd
import com.promenar.infinity.resources.theater_room_lorebooks_bind
import com.promenar.infinity.resources.theater_room_lorebooks_empty
import com.promenar.infinity.resources.theater_room_lorebooks_section
import com.promenar.infinity.resources.theater_room_model_section
import com.promenar.infinity.resources.theater_room_pacing_section
import com.promenar.infinity.resources.theater_room_player_apply
import com.promenar.infinity.resources.theater_room_player_desc_label
import com.promenar.infinity.resources.theater_room_player_name_label
import com.promenar.infinity.resources.theater_room_player_persona_collapse
import com.promenar.infinity.resources.theater_room_player_persona_edit
import com.promenar.infinity.resources.theater_room_player_persona_section
import com.promenar.infinity.resources.theater_room_player_persona_switch
import com.promenar.infinity.resources.theater_room_player_writeback
import com.promenar.infinity.resources.theater_room_portrait_mode
import com.promenar.infinity.resources.theater_room_scenario_edit_btn
import com.promenar.infinity.resources.theater_room_scenario_edit_public_btn
import com.promenar.infinity.resources.theater_room_scenario_empty_desc
import com.promenar.infinity.resources.theater_room_scenario_empty_title
import com.promenar.infinity.resources.theater_room_scenario_has_secret
import com.promenar.infinity.resources.theater_room_scenario_section
import com.promenar.infinity.resources.theater_seat_absence_note_label
import com.promenar.infinity.resources.theater_seat_absence_note_placeholder
import com.promenar.infinity.resources.theater_seat_avatar_none
import com.promenar.infinity.resources.theater_seat_avatar_override_badge
import com.promenar.infinity.resources.theater_seat_avatar_section
import com.promenar.infinity.resources.theater_seat_avatar_set_badge
import com.promenar.infinity.resources.theater_seat_chat_model
import com.promenar.infinity.resources.theater_seat_display_name
import com.promenar.infinity.resources.theater_seat_editor_back_cd
import com.promenar.infinity.resources.theater_seat_editor_title
import com.promenar.infinity.resources.theater_seat_gm_always_present
import com.promenar.infinity.resources.theater_seat_model_override_badge
import com.promenar.infinity.resources.theater_seat_model_section
import com.promenar.infinity.resources.theater_seat_persona_section
import com.promenar.infinity.resources.theater_seat_portrait_section
import com.promenar.infinity.resources.theater_seat_presence_section
import com.promenar.infinity.resources.theater_stage_presentation_section
import com.promenar.infinity.resources.theater_seat_profile_changes
import com.promenar.infinity.resources.theater_narrative_style_novel
import com.promenar.infinity.resources.theater_narrative_style_novel_desc
import com.promenar.infinity.resources.theater_narrative_style_rpg
import com.promenar.infinity.resources.theater_narrative_style_rpg_desc
import com.promenar.infinity.resources.theater_narrative_style_title
import com.promenar.infinity.resources.theater_seat_save_btn
import com.promenar.infinity.resources.theater_seat_secret_director_label
import com.promenar.infinity.resources.theater_seat_speech_model
import com.promenar.infinity.resources.theater_seat_writeback_avatar_desc
import com.promenar.infinity.resources.theater_seat_writeback_title
import com.promenar.infinity.resources.theater_settings_char_word_target
import com.promenar.infinity.resources.theater_settings_compaction_threshold_desc
import com.promenar.infinity.resources.theater_settings_compaction_threshold_title
import com.promenar.infinity.resources.theater_settings_count_items
import com.promenar.infinity.resources.theater_settings_count_off
import com.promenar.infinity.resources.theater_settings_expander_model
import com.promenar.infinity.resources.theater_settings_expander_model_desc
import com.promenar.infinity.resources.theater_settings_host_model
import com.promenar.infinity.resources.theater_settings_host_model_desc
import com.promenar.infinity.resources.theater_settings_intent_pov_auto
import com.promenar.infinity.resources.theater_settings_intent_pov_desc_auto
import com.promenar.infinity.resources.theater_settings_intent_pov_desc_first
import com.promenar.infinity.resources.theater_settings_intent_pov_desc_second
import com.promenar.infinity.resources.theater_settings_intent_pov_desc_third
import com.promenar.infinity.resources.theater_settings_intent_pov_first
import com.promenar.infinity.resources.theater_settings_intent_pov_second
import com.promenar.infinity.resources.theater_settings_intent_pov_third
import com.promenar.infinity.resources.theater_settings_intent_pov_title
import com.promenar.infinity.resources.theater_settings_intent_section
import com.promenar.infinity.resources.theater_settings_intent_word_target
import com.promenar.infinity.resources.theater_settings_intent_word_target_desc
import com.promenar.infinity.resources.theater_settings_keep_recent_desc
import com.promenar.infinity.resources.theater_settings_keep_recent_title
import com.promenar.infinity.resources.theater_settings_memory_section_v3
import com.promenar.infinity.resources.theater_settings_narrator_model
import com.promenar.infinity.resources.theater_settings_narrator_model_desc
import com.promenar.infinity.resources.theater_settings_narrator_word_target
import com.promenar.infinity.resources.theater_settings_rag_top_k_desc
import com.promenar.infinity.resources.theater_settings_rag_top_k_title
import com.promenar.infinity.resources.theater_settings_room_model_desc
import com.promenar.infinity.resources.theater_settings_word_target_approx
import com.promenar.infinity.resources.theater_settings_word_target_max
import com.promenar.infinity.resources.theater_settings_word_target_unlimited
import com.promenar.infinity.resources.theater_state_filter_player
import com.promenar.infinity.resources.theater_summary_card_title
import com.promenar.infinity.resources.theater_summary_collapse
import com.promenar.infinity.resources.theater_summary_covered_turns
import com.promenar.infinity.resources.theater_summary_expand
import com.promenar.infinity.resources.theater_toggle_choices_desc
import com.promenar.infinity.resources.theater_toggle_choices_title
import com.promenar.infinity.resources.theater_toggle_graph_desc
import com.promenar.infinity.resources.theater_toggle_graph_title
import com.promenar.infinity.resources.theater_toggle_host_cast_proposals_desc
import com.promenar.infinity.resources.theater_toggle_host_cast_proposals_title
import com.promenar.infinity.resources.theater_toggle_presence_iso_desc
import com.promenar.infinity.resources.theater_toggle_presence_iso_title
import com.promenar.infinity.resources.theater_toggle_rag_desc
import com.promenar.infinity.resources.theater_toggle_rag_title
import com.promenar.infinity.resources.theater_cast_active_quota
import com.promenar.infinity.resources.theater_cast_archive_btn
import com.promenar.infinity.resources.theater_cast_archive_confirm
import com.promenar.infinity.resources.theater_cast_archive_dialog_title
import com.promenar.infinity.resources.theater_cast_archive_reason_label
import com.promenar.infinity.resources.theater_cast_archived_badge
import com.promenar.infinity.resources.theater_cast_archived_section
import com.promenar.infinity.resources.theater_cast_room_only_badge
import com.promenar.infinity.resources.theater_cast_save_to_library
import com.promenar.infinity.resources.theater_cast_unarchive_btn
import org.jetbrains.compose.resources.stringResource

internal data class TheaterRoomConfigPatch(
    val ragEnabled: Boolean? = null,
    val graphEnabled: Boolean? = null,
    val quickChoicesEnabled: Boolean? = null,
    val presenceIsolationEnabled: Boolean? = null,
    val hostCastProposalsEnabled: Boolean? = null,
    val ragTopK: Int? = null,
    val autoCompactionThreshold: Double? = null,
    val keepRecentMessages: Int? = null,
    val characterWordTarget: Int? = null,
    val narratorWordTarget: Int? = null,
    val narratorModelId: String? = null,
    val clearNarratorModel: Boolean = false,
    val hostModelId: String? = null,
    val clearHostModel: Boolean = false,
    val intentExpanderModelId: String? = null,
    val clearIntentExpanderModel: Boolean = false,
    val playerIntentWordTarget: Int? = null,
    val playerIntentPov: StoryIntentPov? = null,
    val defaultInputMode: StoryPlayerInputMode? = null,
    val narrativeStyle: StoryNarrativeStyle? = null,
)

internal enum class TheaterSettingsSectionTarget { NONE, LOREBOOKS, EXTERNAL_KNOWLEDGE }

/**
 * 嵌入三形态毛玻璃检视器（TheaterStageInspectorCard / TheaterStagePortraitDrawer + HorizontalPager）的单页签正文：
 * 保持透明底以完整透出外层 FrostedChromeBackdropLayer，不再重复绘制顶部页签条。
 */
@Composable
internal fun TheaterInspectorTabContent(
    snapshot: StoryRoomSnapshot,
    tab: TheaterInspectorTab,
    isDirectorView: Boolean,
    libraryCharacters: List<CharacterCardEntity>,
    libraryScenes: List<StorySceneAssetEntity> = emptyList(),
    libraryPersonas: List<PlayerPersonaEntity>,
    libraryLorebooks: List<LorebookEntity>,
    theaterDefaultModels: StoryDefaultModels,
    dailyAgents: List<AgentEntity>,
    backgroundStatus: StoryRoomBackgroundStatus,
    isSpoilerLocked: Boolean,
    docked: Boolean,
    settingsSectionTarget: TheaterSettingsSectionTarget,
    settingsSectionNonce: Int,
    onSelectTab: (TheaterInspectorTab) -> Unit,
    onSubpageOpenChanged: (Boolean) -> Unit,
    onTogglePerspective: () -> Unit,
    onRequestUnlock: () -> Unit,
    onTogglePresence: (participantId: String, present: Boolean, note: String) -> Unit,
    onUpdateParticipantInRoom: (participantId: String, patch: StoryParticipantPatch, writeBackToLibrary: Boolean, onDone: () -> Unit) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    onAddManualStateField: (target: StoryStateTarget, key: String, label: String, type: String, rawValue: String, meterMax: Double?, unit: String?, listItems: List<String>?, visibility: StoryStateFieldVisibility) -> Unit,
    onUpdateManualStateField: (sourceTarget: StoryStateTarget, fieldId: String, label: String, type: String, rawValue: String, meterMax: Double?, unit: String?, listItems: List<String>?, destTarget: StoryStateTarget?, visibility: StoryStateFieldVisibility?) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteManualStateField: (sourceTarget: StoryStateTarget, fieldId: String) -> Unit = { _, _ -> },
    onReorderOrMoveManualStateField: (sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget, targetIndex: Int, visibility: StoryStateFieldVisibility?, onFailureRollback: () -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateStateFieldVisibility: (sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget, visibility: StoryStateFieldVisibility) -> Unit = { _, _, _, _ -> },
    onNarrowNpcPublicFields: (cardId: String, fieldIds: List<String>) -> Unit = { _, _ -> },
    onUpdateRoomModel: (String?) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onUpdateScenePresentation: (
        sceneBackdropModeOverride: StorySceneBackdropMode?,
        sceneScrimLevelOverride: StorySceneScrimLevel?,
        opaquePortraitScenePolicyOverride: StoryOpaquePortraitScenePolicy?,
    ) -> Unit = { _, _, _ -> },
    onBindLorebook: (bookId: String, title: String) -> Unit,
    onUnbindLorebook: (bindingId: String, title: String) -> Unit,
    onRefreshLorebook: (bindingId: String, title: String) -> Unit,
    onSwitchPlayerPersona: (String?) -> Unit,
    onUpdatePlayerPersona: (name: String, description: String, secretNotes: String?, writeBackToLibrary: Boolean) -> Unit,
    onUpdateRoomSettings: (StoryScheduling?, Int?, Boolean?, Boolean?) -> Unit,
    onUpdateRoomConfig: (TheaterRoomConfigPatch) -> Unit,
    onUpdateRoomScenario: (StoryRoomScenario) -> Unit,
    onRetryBackgroundTasks: () -> Unit,
    onUpdateExternalKnowledge: (StoryExternalKnowledgeConfig) -> Unit,
    onLoadExternalSources: suspend () -> Pair<List<StoryExternalCollectionCandidate>, List<StoryExternalFileCandidate>>,
    onLoadCollectionChapters: suspend (String) -> List<StoryExternalChapterItem>,
    onUpsertStateRule: (StoryStateRule) -> Unit = {},
    onRemoveStateRule: (String) -> Unit = {},
    onUpdateRelations: (StoryRelationUpdate) -> Unit = {},
    onRequestCreateBookmark: () -> Unit = {},
    onRequestEditBookmark: (StoryChapterBookmarkItem) -> Unit = {},
    onRequestRestoreBookmark: (StoryChapterBookmarkItem) -> Unit = {},
    onRequestCompileChapter: (() -> Unit)? = null,
    onSetRoomPortraitOverride: (seatId: String, mood: StoryMood?, asset: StoryPortraitAsset, label: String?) -> Unit = { _, _, _, _ -> },
    onBatchSetRoomPortraitOverrides: (seatId: String, entries: List<Pair<StoryMood?, StoryPortraitAsset>>, label: String?) -> Unit = { _, _, _ -> },
    onClearRoomPortraitOverride: (seatId: String, mood: StoryMood?) -> Unit = { _, _ -> },
    onRequestCloneRoom: () -> Unit = {},
    onRequestResetRoom: () -> Unit = {},
    exportingProduction: Boolean = false,
    resolveStudioMediaFile: suspend (String, String) -> File? = { _, _ -> null },
    onOpenBindStudio: () -> Unit = {},
    onOpenStudioSession: (String) -> Unit = {},
    onSetActiveRoomScene: (String?, Boolean) -> Unit = { _, _ -> },
    onRequestEditSceneCast: (SessionSceneAssetEntity) -> Unit = {},
    onBindLibraryScene: (String) -> Unit = {},
    onUnbindRoomScene: (String) -> Unit = {},
    onRequestDrawNewScene: () -> Unit = {},
    onOpenStageImageLightbox: (StoryStageMediaPayload) -> Unit = {},
    onPlayStageVideo: (StoryStageMediaPayload, File) -> Unit = { _, _ -> },
    onExportToProduction: () -> Unit = {},
    onUpdateStudioConfig: (StoryRoomStudioConfig) -> Unit = {},
    onArchiveParticipant: (participantId: String, reason: String) -> Unit = { _, _ -> },
    onUnarchiveParticipant: (participantId: String) -> Unit = {},
    onSaveRoomActorToLibrary: (participantId: String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = rememberTheaterObsidianPalette()
    val host = rememberPlatformTheaterHost()
    val persistedProviderModels by host.providerManager.providerModels.collectAsState()
    val providerModels = rememberMergedProviderModels(persistedProviderModels)
    val activeCast = remember(snapshot.participants) {
        snapshot.participants.filterNot { it.profile().retired || it.profile().notYetJoinedOnBranch }
    }
    var editingSeatId by remember(snapshot.room.sessionId, tab) { mutableStateOf<String?>(null) }
    val editingSeat = editingSeatId?.let { id -> activeCast.firstOrNull { it.id == id } }
    LaunchedEffect(editingSeat != null) {
        onSubpageOpenChanged(editingSeat != null)
    }

    val inspectorPages = remember(editingSeat?.id) {
        if (editingSeat != null) {
            listOf(TheaterInspectorPanePage.Tabs, TheaterInspectorPanePage.SeatEditor(editingSeat.id))
        } else {
            listOf(TheaterInspectorPanePage.Tabs)
        }
    }

    InfinityPageStack(
        pages = inspectorPages,
        popped = if (inspectorPages.size > 1) inspectorPages.dropLast(1) else null,
        onPop = { editingSeatId = null },
        modifier = modifier,
    ) { stack ->
        when (val top = stack.last()) {
            is TheaterInspectorPanePage.SeatEditor -> {
                val targetSeat = activeCast.firstOrNull { it.id == top.seatId }
                if (targetSeat != null) {
                    TheaterInPaneSeatEditor(
                        seat = targetSeat,
                        roomModelId = snapshot.session.modelId,
                        theaterDefaultModels = theaterDefaultModels,
                        providerModels = providerModels,
                        presentCount = activeCast.count { it.presence == "PRESENT" },
                        isDirectorView = isDirectorView,
                        canWriteBackToLibrary = targetSeat.characterCardId != null &&
                            libraryCharacters.any { it.id == targetSeat.characterCardId },
                        palette = palette,
                        docked = docked,
                        onBack = { editingSeatId = null },
                        onSave = { patch, writeBack ->
                            onUpdateParticipantInRoom(targetSeat.id, patch, writeBack) {
                                editingSeatId = null
                            }
                        },
                        onSetRoomPortraitOverride = { mood, asset, label ->
                            onSetRoomPortraitOverride(targetSeat.id, mood, asset, label)
                        },
                        onBatchSetRoomPortraitOverrides = { entries, label ->
                            onBatchSetRoomPortraitOverrides(targetSeat.id, entries, label)
                        },
                        onClearRoomPortraitOverride = { mood ->
                            onClearRoomPortraitOverride(targetSeat.id, mood)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            TheaterInspectorPanePage.Tabs -> {
                when (tab) {
                    TheaterInspectorTab.STATE -> TheaterStateInspectorHub(
                        stateBoard = snapshot.stateBoard,
                        rules = snapshot.stateBoard.rules,
                        diceLog = snapshot.diceLog,
                        hiddenDiceCount = snapshot.hiddenDiceCount,
                        bookmarks = snapshot.bookmarks,
                        canCreateBookmark = snapshot.room.activeHeadMessageId != null ||
                            snapshot.timeline.any { it is StoryTimelineItem.Visible },
                        participants = activeCast,
                        playerDisplayName = snapshot.room.playerProfile().name,
                        isDirectorView = isDirectorView,
                        isSpoilerLocked = isSpoilerLocked,
                        palette = palette,
                        onTogglePerspective = onTogglePerspective,
                        onAddManualStateField = onAddManualStateField,
                        onUpdateManualStateField = onUpdateManualStateField,
                        onDeleteManualStateField = onDeleteManualStateField,
                        onReorderOrMoveManualStateField = onReorderOrMoveManualStateField,
                        onUpdateStateFieldVisibility = onUpdateStateFieldVisibility,
                        onNarrowNpcPublicFields = onNarrowNpcPublicFields,
                        onUpsertStateRule = onUpsertStateRule,
                        onRemoveStateRule = onRemoveStateRule,
                        onRequestCreateBookmark = onRequestCreateBookmark,
                        onRequestEditBookmark = onRequestEditBookmark,
                        onRequestRestoreBookmark = onRequestRestoreBookmark,
                        isDirectorParticipation = snapshot.isDirectorParticipation,
                        onRequestCompileChapter = onRequestCompileChapter,
                        modifier = Modifier.fillMaxSize(),
                    )
                    TheaterInspectorTab.CAST -> TheaterCastTab(
                        snapshot = snapshot,
                        participants = activeCast,
                        hasStoryTurns = snapshot.hasStoryTurns,
                        roomModelId = snapshot.session.modelId,
                        theaterDefaultModels = theaterDefaultModels,
                        providerModels = providerModels,
                        libraryCharacters = libraryCharacters,
                        dailyAgents = dailyAgents,
                        palette = palette,
                        onEditSeat = { editingSeatId = it },
                        onTogglePresence = onTogglePresence,
                        onRemoveParticipant = onRemoveParticipant,
                        onArchiveParticipant = onArchiveParticipant,
                        onUnarchiveParticipant = onUnarchiveParticipant,
                        onSaveRoomActorToLibrary = onSaveRoomActorToLibrary,
                        onAddCharacter = onAddCharacter,
                        onAddGuestAgent = onAddGuestAgent,
                        modifier = Modifier.fillMaxSize(),
                    )
                    TheaterInspectorTab.STUDIO -> TheaterInspectorStudioTab(
                        snapshot = snapshot,
                        libraryScenes = libraryScenes,
                        exportingProduction = exportingProduction,
                        resolveFile = resolveStudioMediaFile,
                        onOpenBindStudio = onOpenBindStudio,
                        onOpenStudioSession = onOpenStudioSession,
                        onSetActiveScene = onSetActiveRoomScene,
                        onRequestEditSceneCast = onRequestEditSceneCast,
                        onBindLibraryScene = onBindLibraryScene,
                        onUnbindRoomScene = onUnbindRoomScene,
                        onRequestDrawNewScene = onRequestDrawNewScene,
                        onOpenImageLightbox = onOpenStageImageLightbox,
                        onPlayVideo = onPlayStageVideo,
                        onExportToProduction = onExportToProduction,
                        modifier = Modifier.fillMaxSize(),
                    )
                    TheaterInspectorTab.GRAPH -> TheaterGraphTab(
                        snapshot = snapshot,
                        isDirectorView = isDirectorView,
                        backgroundStatus = backgroundStatus,
                        palette = palette,
                        onUpdateRelations = onUpdateRelations,
                        onOpenSettings = { onSelectTab(TheaterInspectorTab.SETTINGS) },
                        onRetryBackgroundTasks = onRetryBackgroundTasks,
                        modifier = Modifier.fillMaxSize(),
                    )
                    TheaterInspectorTab.SETTINGS -> TheaterRoomSettingsTab(
                        snapshot = snapshot,
                        activeCast = activeCast,
                        isDirectorView = isDirectorView,
                        libraryPersonas = libraryPersonas,
                        libraryLorebooks = libraryLorebooks,
                        theaterDefaultModels = theaterDefaultModels,
                        providerModels = providerModels,
                        palette = palette,
                        settingsSectionTarget = settingsSectionTarget,
                        settingsSectionNonce = settingsSectionNonce,
                        onUpdateRoomModel = onUpdateRoomModel,
                        onUpdateRoomPortraitMode = onUpdateRoomPortraitMode,
                        onUpdateScenePresentation = onUpdateScenePresentation,
                        onBindLorebook = onBindLorebook,
                        onUnbindLorebook = onUnbindLorebook,
                        onRefreshLorebook = onRefreshLorebook,
                        onSwitchPlayerPersona = onSwitchPlayerPersona,
                        onUpdatePlayerPersona = onUpdatePlayerPersona,
                        onUpdateRoomSettings = onUpdateRoomSettings,
                        onUpdateRoomConfig = onUpdateRoomConfig,
                        onUpdateRoomScenario = onUpdateRoomScenario,
                        isSpoilerLocked = isSpoilerLocked,
                        onUpdateExternalKnowledge = onUpdateExternalKnowledge,
                        onLoadExternalSources = onLoadExternalSources,
                        onLoadCollectionChapters = onLoadCollectionChapters,
                        onRequestCloneRoom = onRequestCloneRoom,
                        onRequestResetRoom = onRequestResetRoom,
                        onOpenBindStudio = onOpenBindStudio,
                        onUpdateStudioConfig = onUpdateStudioConfig,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun TheaterInspectorPanel(
    snapshot: StoryRoomSnapshot,
    activeTab: TheaterInspectorTab,
    onSelectTab: (TheaterInspectorTab) -> Unit,
    isDirectorView: Boolean,
    libraryCharacters: List<CharacterCardEntity>,
    libraryScenes: List<StorySceneAssetEntity> = emptyList(),
    libraryPersonas: List<PlayerPersonaEntity>,
    libraryLorebooks: List<LorebookEntity>,
    theaterDefaultModels: StoryDefaultModels,
    dailyAgents: List<AgentEntity>,
    onTogglePresence: (participantId: String, present: Boolean, note: String) -> Unit,
    onUpdateParticipantInRoom: (participantId: String, patch: StoryParticipantPatch, writeBackToLibrary: Boolean, onDone: () -> Unit) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    onAddManualStateField: (target: StoryStateTarget, key: String, label: String, type: String, rawValue: String, meterMax: Double?, unit: String?, listItems: List<String>?, visibility: StoryStateFieldVisibility) -> Unit,
    onUpdateManualStateField: (sourceTarget: StoryStateTarget, fieldId: String, label: String, type: String, rawValue: String, meterMax: Double?, unit: String?, listItems: List<String>?, destTarget: StoryStateTarget?, visibility: StoryStateFieldVisibility?) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteManualStateField: (sourceTarget: StoryStateTarget, fieldId: String) -> Unit = { _, _ -> },
    onReorderOrMoveManualStateField: (sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget, targetIndex: Int, visibility: StoryStateFieldVisibility?, onFailureRollback: () -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateStateFieldVisibility: (sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget, visibility: StoryStateFieldVisibility) -> Unit = { _, _, _, _ -> },
    onNarrowNpcPublicFields: (cardId: String, fieldIds: List<String>) -> Unit = { _, _ -> },
    onUpdateRoomModel: (String?) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onUpdateScenePresentation: (
        sceneBackdropModeOverride: StorySceneBackdropMode?,
        sceneScrimLevelOverride: StorySceneScrimLevel?,
        opaquePortraitScenePolicyOverride: StoryOpaquePortraitScenePolicy?,
    ) -> Unit = { _, _, _ -> },
    onBindLorebook: (bookId: String, title: String) -> Unit,
    onUnbindLorebook: (bindingId: String, title: String) -> Unit,
    onRefreshLorebook: (bindingId: String, title: String) -> Unit,
    onSwitchPlayerPersona: (String?) -> Unit,
    onUpdatePlayerPersona: (name: String, description: String, secretNotes: String?, writeBackToLibrary: Boolean) -> Unit,
    onUpdateRoomSettings: (StoryScheduling?, Int?, Boolean?, Boolean?) -> Unit,
    backgroundStatus: StoryRoomBackgroundStatus = StoryRoomBackgroundStatus(),
    onUpdateRoomConfig: (TheaterRoomConfigPatch) -> Unit = {},
    onUpdateRoomScenario: (StoryRoomScenario) -> Unit = {},
    onRetryBackgroundTasks: () -> Unit = {},
    isSpoilerLocked: Boolean = false,
    onUpdateExternalKnowledge: (StoryExternalKnowledgeConfig) -> Unit = {},
    onLoadExternalSources: suspend () -> Pair<List<StoryExternalCollectionCandidate>, List<StoryExternalFileCandidate>> = { emptyList<StoryExternalCollectionCandidate>() to emptyList() },
    onLoadCollectionChapters: suspend (String) -> List<StoryExternalChapterItem> = { emptyList() },
    onUpsertStateRule: (StoryStateRule) -> Unit = {},
    onRemoveStateRule: (String) -> Unit = {},
    onUpdateRelations: (StoryRelationUpdate) -> Unit = {},
    onRequestCreateBookmark: () -> Unit = {},
    onRequestEditBookmark: (StoryChapterBookmarkItem) -> Unit = {},
    onRequestRestoreBookmark: (StoryChapterBookmarkItem) -> Unit = {},
    onRequestCompileChapter: (() -> Unit)? = null,
    onSetRoomPortraitOverride: (seatId: String, mood: StoryMood?, asset: StoryPortraitAsset, label: String?) -> Unit = { _, _, _, _ -> },
    onBatchSetRoomPortraitOverrides: (seatId: String, entries: List<Pair<StoryMood?, StoryPortraitAsset>>, label: String?) -> Unit = { _, _, _ -> },
    onClearRoomPortraitOverride: (seatId: String, mood: StoryMood?) -> Unit = { _, _ -> },
    onRequestCloneRoom: () -> Unit = {},
    onRequestResetRoom: () -> Unit = {},
    exportingProduction: Boolean = false,
    resolveStudioMediaFile: suspend (String, String) -> File? = { _, _ -> null },
    onOpenBindStudio: () -> Unit = {},
    onOpenStudioSession: (String) -> Unit = {},
    onSetActiveRoomScene: (String?, Boolean) -> Unit = { _, _ -> },
    onRequestEditSceneCast: (SessionSceneAssetEntity) -> Unit = {},
    onBindLibraryScene: (String) -> Unit = {},
    onUnbindRoomScene: (String) -> Unit = {},
    onRequestDrawNewScene: () -> Unit = {},
    onOpenStageImageLightbox: (StoryStageMediaPayload) -> Unit = {},
    onPlayStageVideo: (StoryStageMediaPayload, File) -> Unit = { _, _ -> },
    onExportToProduction: () -> Unit = {},
    onUpdateStudioConfig: (StoryRoomStudioConfig) -> Unit = {},
    onArchiveParticipant: (participantId: String, reason: String) -> Unit = { _, _ -> },
    onUnarchiveParticipant: (participantId: String) -> Unit = {},
    onSaveRoomActorToLibrary: (participantId: String) -> Unit = {},
    docked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = rememberTheaterObsidianPalette()
    val host = rememberPlatformTheaterHost()
    val persistedProviderModels by host.providerManager.providerModels.collectAsState()
    val providerModels = rememberMergedProviderModels(persistedProviderModels)
    val activeCast = remember(snapshot.participants) {
        snapshot.participants.filterNot { it.profile().retired || it.profile().notYetJoinedOnBranch }
    }
    var editingSeatId by remember(snapshot.room.sessionId) { mutableStateOf<String?>(null) }
    val editingSeat = editingSeatId?.let { id -> activeCast.firstOrNull { it.id == id } }
    val animationsEnabled = rememberAnimationsEnabled()
    val inspectorPages = remember(editingSeat?.id) {
        if (editingSeat != null) {
            listOf(TheaterInspectorPanePage.Tabs, TheaterInspectorPanePage.SeatEditor(editingSeat.id))
        } else {
            listOf(TheaterInspectorPanePage.Tabs)
        }
    }

    InfinityPageStack(
        pages = inspectorPages,
        popped = if (inspectorPages.size > 1) inspectorPages.dropLast(1) else null,
        onPop = { editingSeatId = null },
        modifier = modifier,
    ) { stack ->
        when (val top = stack.last()) {
            is TheaterInspectorPanePage.SeatEditor -> {
                val targetSeat = activeCast.firstOrNull { it.id == top.seatId }
                if (targetSeat != null) {
                    TheaterInPaneSeatEditor(
                        seat = targetSeat,
                        roomModelId = snapshot.session.modelId,
                        theaterDefaultModels = theaterDefaultModels,
                        providerModels = providerModels,
                        presentCount = activeCast.count { it.presence == "PRESENT" },
                        isDirectorView = isDirectorView,
                        canWriteBackToLibrary = targetSeat.characterCardId != null &&
                            libraryCharacters.any { it.id == targetSeat.characterCardId },
                        palette = palette,
                        docked = docked,
                        onBack = { editingSeatId = null },
                        onSave = { patch, writeBack ->
                            onUpdateParticipantInRoom(targetSeat.id, patch, writeBack) {
                                editingSeatId = null
                            }
                        },
                        onSetRoomPortraitOverride = { mood, asset, label ->
                            onSetRoomPortraitOverride(targetSeat.id, mood, asset, label)
                        },
                        onBatchSetRoomPortraitOverrides = { entries, label ->
                            onBatchSetRoomPortraitOverrides(targetSeat.id, entries, label)
                        },
                        onClearRoomPortraitOverride = { mood ->
                            onClearRoomPortraitOverride(targetSeat.id, mood)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            TheaterInspectorPanePage.Tabs -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.chrome),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (docked) Modifier.heightIn(min = 64.dp) else Modifier)
                            .padding(horizontal = 10.dp, vertical = if (docked) 8.dp else 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment(TheaterInspectorTab.STATE, stringResource(Res.string.theater_inspector_tab_state)),
                                InfinitySegment(TheaterInspectorTab.CAST, stringResource(Res.string.theater_inspector_tab_cast)),
                                InfinitySegment(TheaterInspectorTab.STUDIO, stringResource(Res.string.theater_inspector_tab_studio)),
                                InfinitySegment(TheaterInspectorTab.GRAPH, stringResource(Res.string.theater_inspector_tab_graph)),
                                InfinitySegment(TheaterInspectorTab.SETTINGS, stringResource(Res.string.theater_inspector_tab_settings)),
                            ),
                            selected = activeTab,
                            onSelect = onSelectTab,
                            fillWidth = true,
                            compact = true,
                        )
                    }
                    HorizontalDivider(color = palette.hairline)

                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            if (animationsEnabled) {
                                fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                            } else {
                                EnterTransition.None togetherWith ExitTransition.None
                            }
                        },
                        label = "theater-inspector-tab",
                        modifier = Modifier.weight(1f),
                    ) { currentTab ->
                        when (currentTab) {
                            TheaterInspectorTab.STATE -> TheaterStateInspectorHub(
                                stateBoard = snapshot.stateBoard,
                                rules = snapshot.stateBoard.rules,
                                diceLog = snapshot.diceLog,
                                hiddenDiceCount = snapshot.hiddenDiceCount,
                                bookmarks = snapshot.bookmarks,
                                canCreateBookmark = snapshot.room.activeHeadMessageId != null ||
                                    snapshot.timeline.any { it is StoryTimelineItem.Visible },
                                participants = activeCast,
                                playerDisplayName = snapshot.room.playerProfile().name,
                                isDirectorView = isDirectorView,
                                isSpoilerLocked = isSpoilerLocked,
                                palette = palette,
                                onTogglePerspective = {},
                                onAddManualStateField = onAddManualStateField,
                                onUpdateManualStateField = onUpdateManualStateField,
                                onDeleteManualStateField = onDeleteManualStateField,
                                onReorderOrMoveManualStateField = onReorderOrMoveManualStateField,
                                onUpdateStateFieldVisibility = onUpdateStateFieldVisibility,
                                onNarrowNpcPublicFields = onNarrowNpcPublicFields,
                                onUpsertStateRule = onUpsertStateRule,
                                onRemoveStateRule = onRemoveStateRule,
                                onRequestCreateBookmark = onRequestCreateBookmark,
                                onRequestEditBookmark = onRequestEditBookmark,
                                onRequestRestoreBookmark = onRequestRestoreBookmark,
                                isDirectorParticipation = snapshot.isDirectorParticipation,
                                onRequestCompileChapter = onRequestCompileChapter,
                                modifier = Modifier.fillMaxSize(),
                            )
                            TheaterInspectorTab.CAST -> TheaterCastTab(
                                snapshot = snapshot,
                                participants = activeCast,
                                hasStoryTurns = snapshot.hasStoryTurns,
                                roomModelId = snapshot.session.modelId,
                                theaterDefaultModels = theaterDefaultModels,
                                providerModels = providerModels,
                                libraryCharacters = libraryCharacters,
                                dailyAgents = dailyAgents,
                                palette = palette,
                                onEditSeat = { editingSeatId = it },
                                onTogglePresence = onTogglePresence,
                                onRemoveParticipant = onRemoveParticipant,
                                onArchiveParticipant = onArchiveParticipant,
                                onUnarchiveParticipant = onUnarchiveParticipant,
                                onSaveRoomActorToLibrary = onSaveRoomActorToLibrary,
                                onAddCharacter = onAddCharacter,
                                onAddGuestAgent = onAddGuestAgent,
                                modifier = Modifier.fillMaxSize(),
                            )
                            TheaterInspectorTab.STUDIO -> TheaterInspectorStudioTab(
                                snapshot = snapshot,
                                libraryScenes = libraryScenes,
                                exportingProduction = exportingProduction,
                                resolveFile = resolveStudioMediaFile,
                                onOpenBindStudio = onOpenBindStudio,
                                onOpenStudioSession = onOpenStudioSession,
                                onSetActiveScene = onSetActiveRoomScene,
                                onRequestEditSceneCast = onRequestEditSceneCast,
                                onBindLibraryScene = onBindLibraryScene,
                                onUnbindRoomScene = onUnbindRoomScene,
                                onRequestDrawNewScene = onRequestDrawNewScene,
                                onOpenImageLightbox = onOpenStageImageLightbox,
                                onPlayVideo = onPlayStageVideo,
                                onExportToProduction = onExportToProduction,
                                modifier = Modifier.fillMaxSize(),
                            )
                            TheaterInspectorTab.GRAPH -> TheaterGraphTab(
                                snapshot = snapshot,
                                isDirectorView = isDirectorView,
                                backgroundStatus = backgroundStatus,
                                palette = palette,
                                onUpdateRelations = onUpdateRelations,
                                onOpenSettings = { onSelectTab(TheaterInspectorTab.SETTINGS) },
                                onRetryBackgroundTasks = onRetryBackgroundTasks,
                                modifier = Modifier.fillMaxSize(),
                            )
                            TheaterInspectorTab.SETTINGS -> TheaterRoomSettingsTab(
                                snapshot = snapshot,
                                activeCast = activeCast,
                                isDirectorView = isDirectorView,
                                libraryPersonas = libraryPersonas,
                                libraryLorebooks = libraryLorebooks,
                                theaterDefaultModels = theaterDefaultModels,
                                providerModels = providerModels,
                                palette = palette,
                                onUpdateRoomModel = onUpdateRoomModel,
                                onUpdateRoomPortraitMode = onUpdateRoomPortraitMode,
                                onBindLorebook = onBindLorebook,
                                onUnbindLorebook = onUnbindLorebook,
                                onRefreshLorebook = onRefreshLorebook,
                                onSwitchPlayerPersona = onSwitchPlayerPersona,
                                onUpdatePlayerPersona = onUpdatePlayerPersona,
                                onUpdateRoomSettings = onUpdateRoomSettings,
                                onUpdateRoomConfig = onUpdateRoomConfig,
                                onUpdateRoomScenario = onUpdateRoomScenario,
                                isSpoilerLocked = isSpoilerLocked,
                                onUpdateExternalKnowledge = onUpdateExternalKnowledge,
                                onLoadExternalSources = onLoadExternalSources,
                                onLoadCollectionChapters = onLoadCollectionChapters,
                                onRequestCloneRoom = onRequestCloneRoom,
                                onRequestResetRoom = onRequestResetRoom,
                                onOpenBindStudio = onOpenBindStudio,
                                onUpdateStudioConfig = onUpdateStudioConfig,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private sealed interface TheaterInspectorPanePage {
    data object Tabs : TheaterInspectorPanePage
    data class SeatEditor(val seatId: String) : TheaterInspectorPanePage
}

private enum class TheaterCastPicker { CHARACTER, AGENT }

private class TheaterCastPrompt(val seatId: String, val away: Boolean) {
    var note by mutableStateOf("")
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun TheaterCastTab(
    snapshot: StoryRoomSnapshot,
    participants: List<SessionParticipantEntity>,
    hasStoryTurns: Boolean,
    roomModelId: String?,
    theaterDefaultModels: StoryDefaultModels,
    providerModels: List<ModelInfo>,
    libraryCharacters: List<CharacterCardEntity>,
    dailyAgents: List<AgentEntity>,
    palette: TheaterObsidianPalette,
    onEditSeat: (String) -> Unit,
    onTogglePresence: (participantId: String, present: Boolean, note: String) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onArchiveParticipant: (participantId: String, reason: String) -> Unit,
    onUnarchiveParticipant: (participantId: String) -> Unit,
    onSaveRoomActorToLibrary: (participantId: String) -> Unit,
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    var picker by remember(snapshot.room.sessionId) { mutableStateOf<TheaterCastPicker?>(null) }
    var prompt by remember(snapshot.room.sessionId) { mutableStateOf<TheaterCastPrompt?>(null) }
    val seatsState = rememberLazyListState()
    val moving = rememberAnimationsEnabled()
    BackHandler(enabled = picker != null || prompt != null) {
        if (picker != null) picker = null else prompt = null
    }
    val scene = remember(snapshot.scenes, snapshot.activeSceneBindingId) {
        snapshot.scenes.firstOrNull { it.id == snapshot.activeSceneBindingId }
    }
    val linkedSeats = scene?.let { snapshot.sceneCastMap[it.id] }.orEmpty()
    var archivedExpanded by remember { mutableStateOf(true) }

    val activeParticipants = remember(participants) { participants.filter { it.isActiveOnBranch() } }
    val presentActors = remember(activeParticipants) { activeParticipants.filter { it.presence == "PRESENT" } }
    val absentActors = remember(activeParticipants) { activeParticipants.filter { it.presence != "PRESENT" } }
    val archivedActors = remember(participants) { participants.filter { it.isArchivedOnBranch() } }
    val presentCharacterCount = remember(presentActors) { presentActors.count { it.kind == "CHARACTER" } }

    val roomModelDisplay = roomModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val theaterModelDisplay = theaterDefaultModels.chatModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }

    // 保留在场与暂离席位各自的限制。确认时按最新快照复核，防止席位变化后沿用旧操作。
    @Composable
    fun ActorRow(seat: SessionParticipantEntity, number: Int, lastInGroup: Boolean) {
        val present = seat.presence == "PRESENT"
        val canMarkAbsent = present && seat.kind != "GM" && presentActors.size > 1
        val canArchive = hasStoryTurns && seat.kind == "CHARACTER" &&
            (if (present) presentCharacterCount > 1 else presentCharacterCount >= 1)
        val canRemove = !hasStoryTurns && activeParticipants.size > 1 && (!present || presentActors.size > 1)
        val current = prompt?.takeIf { it.seatId == seat.id }
        AnimatedContent(
            targetState = current,
            transitionSpec = {
                if (moving) fadeIn(tween(185)) togetherWith fadeOut(tween(185))
                else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "theater_cast_actions",
        ) { editing ->
            if (editing == null) {
                TheaterCastActorRow(
                    seat = seat,
                    number = number,
                    lastInGroup = lastInGroup,
                    linkedScene = scene?.takeIf { seat.kind != "GM" && seat.id in linkedSeats },
                    roomModelDisplay = roomModelDisplay,
                    theaterModelDisplay = theaterModelDisplay,
                    providerModels = providerModels,
                    canMarkAbsent = canMarkAbsent,
                    canRemove = canRemove,
                    canArchive = canArchive,
                    palette = palette,
                    onEdit = { onEditSeat(seat.id) },
                    onMarkAbsent = { prompt = TheaterCastPrompt(seat.id, away = true) },
                    onMarkPresent = { onTogglePresence(seat.id, true, "") },
                    onRemove = { onRemoveParticipant(seat.id) },
                    onArchive = { prompt = TheaterCastPrompt(seat.id, away = false) },
                    onSaveToLibrary = { onSaveRoomActorToLibrary(seat.id) },
                )
            } else {
                TheaterInlineCastPrompt(
                    name = seat.displayName,
                    prompt = editing,
                    enabled = current === editing && (if (editing.away) canMarkAbsent else canArchive),
                    onCancel = { if (prompt === editing) prompt = null },
                    onConfirm = {
                        if (prompt === editing) {
                            prompt = null
                            if (editing.away) onTogglePresence(seat.id, false, editing.note.trim())
                            else onArchiveParticipant(seat.id, editing.note.trim())
                        }
                    },
                )
            }
        }
    }

    AnimatedContent(
        targetState = picker,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            if (moving) fadeIn(tween(185)) togetherWith fadeOut(tween(185))
            else EnterTransition.None togetherWith ExitTransition.None
        },
        label = "theater_cast_picker",
    ) { mode ->
        if (mode == null) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_cast_add_character),
                        onClick = { picker = TheaterCastPicker.CHARACTER },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Group,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.theater_cast_add_guest),
                        onClick = { picker = TheaterCastPicker.AGENT },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.SmartToy,
                        modifier = Modifier.weight(1f),
                    )
                }

                LazyColumn(
                    state = seatsState,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    if (presentActors.isNotEmpty()) {
                        item(key = "cast-header-present") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 7.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        if (presentActors.any { it.kind == "GM" }) Res.string.theater_inspector_cast_present_host
                                        else Res.string.theater_inspector_cast_present,
                                        presentCharacterCount,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_cast_active_quota, activeParticipants.size),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                        itemsIndexed(presentActors, key = { _, seat -> seat.id }) { index, seat ->
                            ActorRow(seat, index + 1, lastInGroup = index == presentActors.lastIndex)
                        }
                    }

                    if (absentActors.isNotEmpty()) {
                        item(key = "cast-header-absent") {
                            Text(
                                text = stringResource(Res.string.theater_cast_absent_section, absentActors.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = domain.warning,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 5.dp),
                            )
                        }
                        itemsIndexed(absentActors, key = { _, seat -> seat.id }) { index, seat ->
                            ActorRow(seat, presentActors.size + index + 1, lastInGroup = index == absentActors.lastIndex)
                        }
                    }

                    if (archivedActors.isNotEmpty()) {
                        item(key = "cast-header-archived") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(InfinityShapeTokens.Small)
                                    .clickable(role = Role.Button) { archivedExpanded = !archivedExpanded }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_cast_archived_section, archivedActors.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = if (archivedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (archivedExpanded) {
                            itemsIndexed(archivedActors, key = { _, seat -> "archived-${seat.id}" }) { index, seat ->
                                if (index > 0) Spacer(Modifier.height(8.dp))
                                TheaterArchivedActorCard(
                                    seat = seat,
                                    palette = palette,
                                    canRestore = activeParticipants.size < 12,
                                    onRestore = { onUnarchiveParticipant(seat.id) },
                                )
                            }
                        }
                    }

                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(
                            if (mode == TheaterCastPicker.CHARACTER) Res.string.theater_cast_add_character
                            else Res.string.theater_cast_add_guest,
                        ),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InfinityButton(
                        text = stringResource(Res.string.common_cd_back),
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        onClick = { picker = null },
                    )
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    if (mode == TheaterCastPicker.CHARACTER) {
                        if (libraryCharacters.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.theater_empty_characters_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            BettboxListGroup {
                                libraryCharacters.forEachIndexed { idx, card ->
                                    if (idx > 0) InfinityGroupDivider()
                                    TheaterPickerOptionRow(
                                        label = card.name,
                                        subtitle = card.descriptionShort.ifBlank { card.description.lineSequence().firstOrNull().orEmpty() }.takeIf(String::isNotBlank),
                                        leadingIcon = Icons.Rounded.Group,
                                        onClick = {
                                            onAddCharacter(card.id)
                                            picker = null
                                        },
                                    )
                                }
                            }
                        }
                    } else if (dailyAgents.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.theater_inspector_empty_agents),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    } else {
                        BettboxListGroup {
                            dailyAgents.forEachIndexed { idx, agent ->
                                if (idx > 0) InfinityGroupDivider()
                                TheaterPickerOptionRow(
                                    label = agent.name,
                                    subtitle = agent.description.takeIf(String::isNotBlank),
                                    leadingIcon = Icons.Rounded.SmartToy,
                                    onClick = {
                                        onAddGuestAgent(agent)
                                        picker = null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TheaterInlineCastPrompt(
    name: String,
    prompt: TheaterCastPrompt,
    enabled: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().background(scheme.surfaceContainerHigh, InfinityShapeTokens.Large).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Text(
            text = stringResource(
                if (prompt.away) Res.string.theater_cast_absence_dialog_title else Res.string.theater_cast_archive_dialog_title,
                name,
            ),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(
                if (prompt.away) Res.string.theater_inspector_away_hint else Res.string.theater_inspector_archive_hint,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        InfinityTextField(
            value = prompt.note,
            onValueChange = { prompt.note = it.take(160) },
            label = {
                Text(stringResource(if (prompt.away) Res.string.theater_inspector_away_note else Res.string.theater_cast_archive_reason_label))
            },
            singleLine = true,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityButton(
                text = stringResource(Res.string.common_cancel),
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = stringResource(if (prompt.away) Res.string.theater_cast_set_absent else Res.string.theater_cast_archive_confirm),
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
                enabled = enabled,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TheaterArchivedActorCard(
    seat: SessionParticipantEntity,
    palette: TheaterObsidianPalette,
    canRestore: Boolean,
    onRestore: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val profile = remember(seat.characterSnapshotJson) { seat.profile() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.78f),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TheaterActorAvatar(
                name = seat.displayName,
                avatarPath = seat.avatarPath,
                avatarColor = profile.avatarColor,
                seed = seat.id,
                isGm = false,
                size = 34.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = seat.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TheaterTagBadge(
                        text = stringResource(Res.string.theater_cast_archived_badge),
                        accent = domain.warning,
                    )
                }
                if (profile.archivedReason.isNotBlank()) {
                    Text(
                        text = profile.archivedReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            InfinityStripActionButton(
                text = stringResource(Res.string.theater_cast_unarchive_btn),
                icon = Icons.Rounded.Restore,
                tone = InfinityStripActionTone.Primary,
                accentOverride = scheme.primary,
                enabled = canRestore,
                onClick = onRestore,
            )
        }
    }
}

@Composable
private fun TheaterInspectorSectionTitle(
    title: String,
    number: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.heightIn(min = 22.dp).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = number.toString().padStart(2, '0'),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = scheme.primary,
        )
        Text(
            text = title,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TheaterCastActorRow(
    seat: SessionParticipantEntity,
    number: Int,
    lastInGroup: Boolean,
    linkedScene: SessionSceneAssetEntity?,
    roomModelDisplay: String?,
    theaterModelDisplay: String?,
    providerModels: List<ModelInfo>,
    canMarkAbsent: Boolean,
    canRemove: Boolean,
    canArchive: Boolean,
    palette: TheaterObsidianPalette,
    onEdit: () -> Unit,
    onMarkAbsent: () -> Unit,
    onMarkPresent: () -> Unit,
    onRemove: () -> Unit,
    onArchive: () -> Unit,
    onSaveToLibrary: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val profile = remember(seat.characterSnapshotJson) { seat.profile() }
    val isGm = seat.kind == "GM"
    val isAbsent = seat.presence != "PRESENT"
    val seatModelDisplay = seat.modelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val effectiveRoomModelDisplay = roomModelDisplay ?: theaterModelDisplay
    val modelBadgeText = when {
        seatModelDisplay != null -> stringResource(Res.string.theater_seat_model_override_badge, seatModelDisplay)
        effectiveRoomModelDisplay != null -> formatTheaterModelFollowLabel(
            prefix = stringResource(Res.string.theater_follow_room_short),
            effectiveModelName = effectiveRoomModelDisplay,
        )
        else -> stringResource(Res.string.theater_follow_room_model_plain)
    }

    val editDescription = if (isGm) stringResource(Res.string.theater_cast_edit_host_cd)
        else stringResource(Res.string.theater_cast_edit_seat_cd, seat.displayName)
    val tone = if (isAbsent) domain.warning else scheme.primary
    val status = stringResource(
        when {
            isGm -> Res.string.theater_badge_gm
            isAbsent -> Res.string.theater_cast_absent_short
            else -> Res.string.theater_cast_present
        },
    )
    val indexStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    val railWidth = with(LocalDensity.current) { maxOf(20.dp, indexStyle.fontSize.toDp() * 1.6f) }
    val inset = railWidth + 6.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Small)
            .clickable(role = Role.Button, onClickLabel = editDescription, onClick = onEdit),
    ) {
        // 先测量席位正文，序号下的竖线只占剩余高度，避免大字或暂离说明挤压。
        Box(Modifier.matchParentSize()) {
            Column(
                modifier = Modifier.width(railWidth).fillMaxHeight().padding(top = 23.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(number.toString().padStart(2, '0'), style = indexStyle, color = tone, maxLines = 1, softWrap = false)
                Spacer(Modifier.weight(1f).width(0.75.dp).background(tone.copy(alpha = 0.32f)))
            }
            if (!lastInGroup) {
                HorizontalDivider(
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = inset),
                    color = palette.hairline,
                    thickness = 0.65.dp,
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = inset, top = 10.dp, end = 4.dp, bottom = 3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InspectorCastFace(
                    name = seat.displayName,
                    id = seat.id,
                    avatarPath = seat.avatarPath,
                    avatarColor = profile.avatarColor,
                    isGm = isGm,
                    absent = isAbsent,
                    linkedScene = linkedScene,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            text = seat.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (!isGm || seat.displayName != status) {
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelMedium,
                                color = tone,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = modelBadgeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (seat.isRoomOnlyActor()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.theater_cast_room_only_badge),
                        color = scheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.BookmarkAdd,
                        contentDescription = stringResource(Res.string.theater_cast_save_to_library),
                        onClick = onSaveToLibrary,
                        size = InfinityIconButtonSize.Compact,
                    )
                }
            }
            if (isAbsent && profile.absenceNote.isNotBlank()) {
                val noteLine = if (profile.absenceUpdatedBy == "GM") {
                    stringResource(Res.string.theater_cast_absence_note_gm_line, profile.absenceNote)
                } else {
                    stringResource(Res.string.theater_cast_absence_note_line, profile.absenceNote)
                }
                Text(
                    text = noteLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = domain.warning,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isGm) {
                    InfinityButton(
                        text = if (isAbsent) {
                            stringResource(Res.string.theater_cast_set_present)
                        } else {
                            stringResource(Res.string.theater_cast_set_absent)
                        },
                        onClick = if (isAbsent) onMarkPresent else onMarkAbsent,
                        enabled = isAbsent || canMarkAbsent,
                        variant = if (isAbsent) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (seat.isRoomOnlyActor()) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = editDescription,
                        onClick = onEdit,
                        size = InfinityIconButtonSize.Compact,
                        tint = scheme.primary,
                    )
                } else {
                    InfinityButton(
                        text = stringResource(
                            if (isGm) Res.string.theater_cast_edit_host_btn
                            else Res.string.theater_cast_edit_seat_btn,
                        ),
                        onClick = onEdit,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        modifier = Modifier.weight(1.12f, fill = !isGm),
                    )
                }
                if (canRemove) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_cast_remove),
                        onClick = onRemove,
                        variant = InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Compact,
                    )
                } else if (canArchive) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_cast_archive_btn),
                        onClick = onArchive,
                        variant = InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Compact,
                    )
                }
            }
        }
    }
}

@Composable
private fun TheaterInPaneSeatEditor(
    seat: SessionParticipantEntity,
    roomModelId: String?,
    theaterDefaultModels: StoryDefaultModels,
    providerModels: List<ModelInfo>,
    presentCount: Int,
    isDirectorView: Boolean,
    canWriteBackToLibrary: Boolean,
    palette: TheaterObsidianPalette,
    docked: Boolean,
    onBack: () -> Unit,
    onSave: (patch: StoryParticipantPatch, writeBackToLibrary: Boolean) -> Unit,
    onSetRoomPortraitOverride: (mood: StoryMood?, asset: StoryPortraitAsset, label: String?) -> Unit = { _, _, _ -> },
    onBatchSetRoomPortraitOverrides: (entries: List<Pair<StoryMood?, StoryPortraitAsset>>, label: String?) -> Unit = { _, _ -> },
    onClearRoomPortraitOverride: (mood: StoryMood?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val host = rememberPlatformTheaterHost()
    val readCroppedAvatar = rememberTheaterCroppedAvatarReader()
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val avatarReplaceFailedMsg = stringResource(Res.string.avatar_editor_replace_failed)
    val profile = remember(seat.id, seat.characterSnapshotJson) { seat.profile() }
    val manifest = remember(seat.id, seat.characterSnapshotJson) { seat.effectivePortraitManifest() }
    val overrideManifest = remember(seat.id, seat.characterSnapshotJson) { seat.effectivePortraitOverrideManifest() }
    val initialOverrideLabel = remember(seat.id, seat.characterSnapshotJson) { seat.roomPortraitOverrideLabel().orEmpty() }
    val isGm = seat.kind == "GM"
    val libraryAvatarPath by produceState<String?>(initialValue = null, seat.characterCardId) {
        value = seat.characterCardId?.let { cardId ->
            withContext(Dispatchers.IO) {
                runCatching { host.catalog.getCharacter(cardId)?.avatarPath }.getOrNull()
            }
        }
    }

    var displayName by remember(seat.id) { mutableStateOf(seat.displayName) }
    var isPresent by remember(seat.id) { mutableStateOf(seat.presence == "PRESENT") }
    var absenceNote by remember(seat.id) { mutableStateOf(profile.absenceNote) }
    var avatarPath by remember(seat.id) { mutableStateOf(seat.avatarPath) }
    var avatarDirty by remember(seat.id) { mutableStateOf(false) }
    val stagedAvatars = remember(seat.id) { mutableStateListOf<String>() }
    var portraitOverrideLabel by remember(seat.id, initialOverrideLabel) { mutableStateOf(initialOverrideLabel) }
    var pendingOverrideSlot by remember(seat.id) { mutableStateOf<StoryMood?>(null) }
    var pendingClearPackConfirm by remember(seat.id) { mutableStateOf(false) }
    var importingPortrait by remember(seat.id) { mutableStateOf(false) }
    var showPortraitLightbox by remember(seat.id) { mutableStateOf(false) }
    var modelId by remember(seat.id) { mutableStateOf(seat.modelId) }
    var speechModelId by remember(seat.id) { mutableStateOf(seat.speechModelId) }
    var voiceId by remember(seat.id) { mutableStateOf(seat.voiceId.orEmpty()) }
    var description by remember(seat.id) { mutableStateOf(profile.description) }
    var appearance by remember(seat.id) { mutableStateOf(profile.appearance) }
    var personality by remember(seat.id) { mutableStateOf(profile.personality) }
    var speechStyle by remember(seat.id) { mutableStateOf(profile.speechStyle) }
    var mannerisms by remember(seat.id) { mutableStateOf(profile.mannerisms) }
    var boundaries by remember(seat.id) { mutableStateOf(profile.boundaries) }
    var scenario by remember(seat.id) { mutableStateOf(profile.scenario) }
    var systemPrompt by remember(seat.id) { mutableStateOf(seat.promptOverride ?: profile.systemPrompt) }
    var postHistory by remember(seat.id) { mutableStateOf(profile.postHistoryInstructions) }
    var secretNotes by remember(seat.id) { mutableStateOf(seat.secretNotes) }
    var writeBackToLibrary by remember(seat.id) { mutableStateOf(false) }

    val saveCroppedAvatar: (LegacyImageUri) -> Unit = { croppedUri ->
        scope.launch {
            runCatching {
                val bytes = readCroppedAvatar(croppedUri)
                withContext(Dispatchers.IO) { host.avatarFiles.saveImage(bytes) }
            }.onSuccess { savedPath ->
                stagedAvatars += savedPath
                avatarPath = savedPath
                avatarDirty = true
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

    val portraitCropLauncher = rememberTheaterPortraitCropLauncher(
        onImported = { imported ->
            onSetRoomPortraitOverride(
                pendingOverrideSlot,
                imported,
                portraitOverrideLabel.trim().takeIf(String::isNotBlank),
            )
        },
        onError = { err ->
            notice?.show(InfinityNoticeSeverity.ERROR, err, source = InfinityNoticeSource.THEATER)
        },
    )

    val batchPortraitPickerLauncher = rememberTheaterBatchPortraitPicker(
        catalog = host.catalog,
        allowVideo = false,
        onLoadingChange = { importingPortrait = it },
        onImported = { importedItems ->
            val occupiedMoods = overrideManifest?.expressions?.keys.orEmpty().toMutableSet()
            var hasDefault = overrideManifest?.default != null
            val importedEntries = mutableListOf<Pair<StoryMood?, StoryPortraitAsset>>()
            for (item in importedItems) {
                val matchedMood = matchMoodFromFileName(item.displayName)
                val targetSlot: StoryMood? = when {
                    matchedMood != null -> matchedMood
                    !hasDefault -> {
                        hasDefault = true
                        null
                    }
                    else -> StoryMood.entries.firstOrNull { it.key !in occupiedMoods }
                }
                if (targetSlot != null) {
                    occupiedMoods += targetSlot.key
                } else {
                    hasDefault = true
                }
                importedEntries += (targetSlot to item.asset)
            }
            if (importedEntries.isNotEmpty()) {
                onBatchSetRoomPortraitOverrides(
                    importedEntries,
                    portraitOverrideLabel.trim().takeIf(String::isNotBlank),
                )
            }
        },
        onError = { err ->
            notice?.show(InfinityNoticeSeverity.ERROR, err, source = InfinityNoticeSource.THEATER)
        },
    )

    val discardStagedAndBack: () -> Unit = {
        val avatarsToClean = stagedAvatars.toList()
        stagedAvatars.clear()
        if (avatarsToClean.isNotEmpty()) {
            scope.launch {
                avatarsToClean.forEach { runCatching { host.catalog.discardUnreferencedAvatar(it) } }
            }
        }
        onBack()
    }

    var showChatModelPicker by remember { mutableStateOf(false) }
    var showSpeechModelPicker by remember { mutableStateOf(false) }

    val chatModels = remember(providerModels) { providerModels.theaterChatModels() }
    val speechModels = remember(providerModels) { providerModels.theaterSpeechModels() }
    val roomModelDisplay = roomModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val theaterChatDisplay = theaterDefaultModels.chatModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val effectiveRoomDisplay = roomModelDisplay ?: theaterChatDisplay
    val defaultChatLabel = if (effectiveRoomDisplay != null) {
        formatTheaterModelFollowLabel(
            prefix = stringResource(Res.string.theater_follow_room_short),
            effectiveModelName = effectiveRoomDisplay,
        )
    } else {
        stringResource(Res.string.theater_follow_room_model_plain)
    }
    val seatChatValue = modelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: defaultChatLabel
    val seatSpeechValue = speechModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: stringResource(Res.string.theater_field_speech_default)

    val canSetAbsent = !isGm && (seat.presence != "PRESENT" || presentCount > 1)

    val seatChrome = com.promenar.infinity.ui.common.LocalFrostedChromeMaterial.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(seatChrome?.let { it.frostedTint?.copy(alpha = 0.96f) ?: it.container } ?: palette.chrome),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 8.dp, end = 6.dp, bottom = 6.dp)
                .heightIn(min = if (docked) 50.dp else 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            InfinityIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                onClick = discardStagedAndBack,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.theater_seat_editor_back_cd),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(
                        if (isGm) Res.string.theater_host_editor_title else Res.string.theater_seat_editor_title,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isGm) stringResource(Res.string.theater_host_display_name) else seat.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InspectorCastFace(
                name = seat.displayName,
                id = seat.id,
                avatarPath = avatarPath,
                avatarColor = profile.avatarColor,
                isGm = isGm,
                absent = !isPresent,
                linkedScene = null,
            )
        }
        HorizontalDivider(color = palette.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TheaterInspectorSectionTitle(stringResource(Res.string.theater_seat_presence_section), 1)
            if (isGm) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(Res.string.theater_seat_gm_always_present),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(true, stringResource(Res.string.theater_cast_present)),
                        InfinitySegment(false, stringResource(Res.string.theater_cast_absent_short)),
                    ),
                    selected = isPresent,
                    onSelect = { targetPresent ->
                        if (targetPresent || canSetAbsent) {
                            isPresent = targetPresent
                        }
                    },
                    fillWidth = true,
                    compact = true,
                )
                AnimatedVisibility(
                    visible = !isPresent,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    InfinityTextField(
                        value = absenceNote,
                        onValueChange = { absenceNote = it.take(160) },
                        label = { Text(stringResource(Res.string.theater_seat_absence_note_label)) },
                        placeholder = { Text(stringResource(Res.string.theater_seat_absence_note_placeholder)) },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 角色头像与房内多情绪立绘覆盖（非主持人席位）
            if (!isGm) {
                val previewAsset = overrideManifest?.default
                    ?: overrideManifest?.expressions?.values?.firstOrNull()
                    ?: manifest.default
                    ?: manifest.expressions.values.firstOrNull()
                val isRoomAvatarOverride = !avatarPath.isNullOrBlank() &&
                    !libraryAvatarPath.isNullOrBlank() &&
                    avatarPath != libraryAvatarPath

                TheaterInspectorSectionTitle(stringResource(Res.string.theater_seat_avatar_section), 2)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TheaterActorAvatar(
                                name = displayName.ifBlank { seat.displayName },
                                avatarPath = avatarPath,
                                seed = seat.id,
                                isGm = false,
                                size = 48.dp,
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                when {
                                    isRoomAvatarOverride -> {
                                        TheaterTagBadge(
                                            text = stringResource(Res.string.theater_seat_avatar_override_badge),
                                            accent = domain.warning,
                                        )
                                    }
                                    !avatarPath.isNullOrBlank() -> {
                                        TheaterTagBadge(
                                            text = stringResource(Res.string.theater_seat_avatar_set_badge),
                                            accent = scheme.primary,
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = stringResource(Res.string.theater_seat_avatar_none),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (previewAsset != null) {
                                val portraitImageSource = previewAsset.posterPath ?: previewAsset.path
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
                                    onClick = {
                                        avatarPath = null
                                        avatarDirty = true
                                    },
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

                TheaterInspectorSectionTitle(stringResource(Res.string.theater_seat_portrait_section), 3)
                TheaterRoomPortraitOverrideCard(
                    overrideManifest = overrideManifest,
                    overrideLabel = portraitOverrideLabel,
                    hasAnyPreviewAsset = previewAsset != null,
                    busy = importingPortrait,
                    palette = palette,
                    onLabelChange = { portraitOverrideLabel = it },
                    onPickSlot = { mood ->
                        pendingOverrideSlot = mood
                        portraitCropLauncher.launch()
                    },
                    onClearSlot = { mood ->
                        if (mood == null && overrideManifest?.expressions?.isNotEmpty() == true) {
                            pendingClearPackConfirm = true
                        } else {
                            onClearRoomPortraitOverride(mood)
                        }
                    },
                    onRestoreLibrary = { pendingClearPackConfirm = true },
                    onBatchImport = batchPortraitPickerLauncher,
                    onOpenLightbox = { showPortraitLightbox = true },
                )
            }

            TheaterInspectorSectionTitle(stringResource(Res.string.theater_seat_model_section), if (isGm) 2 else 4)
            BettboxListGroup {
                TheaterSelectRow(
                    icon = Icons.Rounded.SmartToy,
                    title = stringResource(Res.string.theater_seat_chat_model),
                    value = seatChatValue,
                    onClick = { showChatModelPicker = true },
                )
                InfinityGroupDivider()
                TheaterSelectRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = stringResource(Res.string.theater_seat_speech_model),
                    value = seatSpeechValue,
                    onClick = { showSpeechModelPicker = true },
                )
            }
            InfinityTextField(
                value = voiceId,
                onValueChange = { voiceId = it },
                label = { Text(stringResource(Res.string.theater_field_voice_id)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!isGm) {
                TheaterInspectorSectionTitle(stringResource(Res.string.theater_seat_persona_section), 5)
                InfinityTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(stringResource(Res.string.theater_seat_display_name)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(Res.string.theater_seat_profile_changes)) },
                    minLines = 2,
                    maxLines = 4,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = appearance,
                    onValueChange = { appearance = it },
                    label = { Text(stringResource(Res.string.theater_field_appearance)) },
                    minLines = 2,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = personality,
                    onValueChange = { personality = it },
                    label = { Text(stringResource(Res.string.theater_field_personality)) },
                    minLines = 2,
                    maxLines = 4,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = speechStyle,
                    onValueChange = { speechStyle = it },
                    label = { Text(stringResource(Res.string.theater_field_speech_style)) },
                    minLines = 2,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = mannerisms,
                    onValueChange = { mannerisms = it },
                    label = { Text(stringResource(Res.string.theater_field_mannerisms)) },
                    minLines = 1,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = boundaries,
                    onValueChange = { boundaries = it },
                    label = { Text(stringResource(Res.string.theater_field_boundaries)) },
                    minLines = 1,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = scenario,
                    onValueChange = { scenario = it },
                    label = { Text(stringResource(Res.string.theater_field_scenario)) },
                    minLines = 2,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isDirectorView) {
                    InfinityTextField(
                        value = systemPrompt,
                        onValueChange = { systemPrompt = it },
                        label = { Text(stringResource(Res.string.theater_field_system_prompt)) },
                        minLines = 2,
                        maxLines = 4,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = postHistory,
                        onValueChange = { postHistory = it },
                        label = { Text(stringResource(Res.string.theater_field_post_history)) },
                        minLines = 2,
                        maxLines = 3,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = domain.warning.copy(alpha = 0.08f),
                        border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(13.dp))
                                Text(
                                    text = stringResource(Res.string.theater_seat_secret_director_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = domain.warning,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            InfinityTextField(
                                value = secretNotes,
                                onValueChange = { secretNotes = it },
                                minLines = 2,
                                maxLines = 4,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                if (canWriteBackToLibrary) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(Res.string.theater_seat_writeback_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = stringResource(Res.string.theater_seat_writeback_avatar_desc),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            InfinitySwitch(checked = writeBackToLibrary, onCheckedChange = { writeBackToLibrary = it })
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.hairline)
        Box(modifier = Modifier.padding(12.dp)) {
            InfinityButton(
                text = stringResource(
                    if (isGm) Res.string.theater_host_save_btn else Res.string.theater_seat_save_btn,
                ),
                onClick = {
                    val patch = if (isGm) {
                        StoryParticipantPatch(
                            modelId = modelId?.takeIf(String::isNotBlank),
                            updateModelId = true,
                            speechModelId = speechModelId?.takeIf(String::isNotBlank),
                            updateSpeechModelId = true,
                            voiceId = voiceId.trim().takeIf(String::isNotBlank),
                            updateVoiceId = true,
                        )
                    } else {
                        val presenceChanged = isPresent != (seat.presence == "PRESENT")
                        val noteChanged = !isPresent && absenceNote.trim() != profile.absenceNote
                        StoryParticipantPatch(
                            displayName = displayName.trim(),
                            description = description,
                            appearance = appearance,
                            personality = personality,
                            speechStyle = speechStyle,
                            mannerisms = mannerisms,
                            boundaries = boundaries,
                            scenario = scenario,
                            systemPrompt = if (isDirectorView) systemPrompt else null,
                            postHistoryInstructions = if (isDirectorView) postHistory else null,
                            secretNotes = if (isDirectorView) secretNotes else null,
                            modelId = modelId?.takeIf(String::isNotBlank),
                            updateModelId = true,
                            speechModelId = speechModelId?.takeIf(String::isNotBlank),
                            updateSpeechModelId = true,
                            voiceId = voiceId.trim().takeIf(String::isNotBlank),
                            updateVoiceId = true,
                            present = if (presenceChanged) isPresent else null,
                            absenceNote = if (presenceChanged || noteChanged) absenceNote.trim() else null,
                            updateRoomPortraitOverride = false,
                            avatarPath = avatarPath,
                            updateAvatarPath = avatarDirty,
                        )
                    }
                    val trimmedLabel = portraitOverrideLabel.trim()
                    if (!isGm && overrideManifest != null && trimmedLabel != initialOverrideLabel) {
                        val anchorSlot = overrideManifest.default?.let { null to it }
                            ?: overrideManifest.expressions.entries.firstOrNull()?.let { (key, asset) ->
                                StoryMood.fromKey(key) to asset
                            }
                        if (anchorSlot != null) {
                            onSetRoomPortraitOverride(anchorSlot.first, anchorSlot.second, trimmedLabel)
                        }
                    }
                    val unusedAvatars = stagedAvatars.filter { it != avatarPath }
                    stagedAvatars.clear()
                    if (unusedAvatars.isNotEmpty()) {
                        scope.launch {
                            unusedAvatars.forEach { runCatching { host.catalog.discardUnreferencedAvatar(it) } }
                        }
                    }
                    onSave(patch, !isGm && canWriteBackToLibrary && writeBackToLibrary)
                },
                enabled = isGm || displayName.isNotBlank(),
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Check,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    TheaterModelPickerSheet(
        show = showChatModelPicker,
        title = stringResource(Res.string.theater_seat_chat_model),
        defaultLabel = defaultChatLabel,
        selectedModelId = modelId,
        models = chatModels,
        onSelect = { modelId = it },
        onDismiss = { showChatModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showSpeechModelPicker,
        title = stringResource(Res.string.theater_seat_speech_model),
        defaultLabel = stringResource(Res.string.theater_field_speech_default),
        selectedModelId = speechModelId,
        models = speechModels,
        onSelect = { speechModelId = it },
        onDismiss = { showSpeechModelPicker = false },
    )

    if (pendingClearPackConfirm) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_portrait_override_clear_default_title),
            message = stringResource(Res.string.theater_portrait_override_clear_default_msg),
            confirmText = stringResource(Res.string.theater_portrait_override_restore_btn),
            cancelText = stringResource(Res.string.common_cancel),
            isDestructive = true,
            onConfirm = {
                pendingClearPackConfirm = false
                onClearRoomPortraitOverride(null)
            },
            onCancel = { pendingClearPackConfirm = false },
        )
    }

    if (showPortraitLightbox && !isGm) {
        TheaterPortraitLightbox(
            actorName = displayName.ifBlank { seat.displayName },
            subtitle = null,
            avatarPath = seat.avatarPath,
            actorSeed = seat.id,
            actorColor = profile.avatarColor,
            isGm = isGm,
            manifest = manifest,
            roomOverride = overrideManifest?.default,
            roomOverrideManifest = overrideManifest,
            roomOverrideLabel = portraitOverrideLabel.trim().takeIf(String::isNotBlank),
            initialMood = null,
            onDismiss = { showPortraitLightbox = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TheaterRoomSettingsTab(
    snapshot: StoryRoomSnapshot,
    activeCast: List<SessionParticipantEntity>,
    isDirectorView: Boolean,
    libraryPersonas: List<PlayerPersonaEntity>,
    libraryLorebooks: List<LorebookEntity>,
    theaterDefaultModels: StoryDefaultModels,
    providerModels: List<ModelInfo>,
    palette: TheaterObsidianPalette,
    settingsSectionTarget: TheaterSettingsSectionTarget = TheaterSettingsSectionTarget.NONE,
    settingsSectionNonce: Int = 0,
    onUpdateRoomModel: (String?) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onUpdateScenePresentation: (
        sceneBackdropModeOverride: StorySceneBackdropMode?,
        sceneScrimLevelOverride: StorySceneScrimLevel?,
        opaquePortraitScenePolicyOverride: StoryOpaquePortraitScenePolicy?,
    ) -> Unit = { _, _, _ -> },
    onBindLorebook: (bookId: String, title: String) -> Unit,
    onUnbindLorebook: (bindingId: String, title: String) -> Unit,
    onRefreshLorebook: (bindingId: String, title: String) -> Unit,
    onSwitchPlayerPersona: (String?) -> Unit,
    onUpdatePlayerPersona: (name: String, description: String, secretNotes: String?, writeBackToLibrary: Boolean) -> Unit,
    onUpdateRoomSettings: (StoryScheduling?, Int?, Boolean?, Boolean?) -> Unit,
    onUpdateRoomConfig: (TheaterRoomConfigPatch) -> Unit = {},
    onUpdateRoomScenario: (StoryRoomScenario) -> Unit = {},
    isSpoilerLocked: Boolean = false,
    onUpdateExternalKnowledge: (StoryExternalKnowledgeConfig) -> Unit = {},
    onLoadExternalSources: suspend () -> Pair<List<StoryExternalCollectionCandidate>, List<StoryExternalFileCandidate>> = { emptyList<StoryExternalCollectionCandidate>() to emptyList() },
    onLoadCollectionChapters: suspend (String) -> List<StoryExternalChapterItem> = { emptyList() },
    onRequestCloneRoom: () -> Unit = {},
    onRequestResetRoom: () -> Unit = {},
    onOpenBindStudio: () -> Unit = {},
    onUpdateStudioConfig: (StoryRoomStudioConfig) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val room = snapshot.room
    val config = snapshot.roomConfig
    val scenario = snapshot.scenario
    val playerProfile = remember(room.playerSnapshotJson) { room.playerProfile() }
    val hasPresentGm = activeCast.any { it.kind == "GM" && it.presence == "PRESENT" }

    val chatModels = remember(providerModels) { providerModels.theaterChatModels() }
    val theaterDefaultChatName = theaterDefaultModels.chatModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val theaterDefaultHostName = theaterDefaultModels.hostModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val followTheaterLabel = formatTheaterModelFollowLabel(
        prefix = stringResource(Res.string.theater_follow_theater_chat_model),
        effectiveModelName = theaterDefaultChatName,
    )
    val explicitRoomModelName = snapshot.session.modelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val roomModelLabel = explicitRoomModelName ?: followTheaterLabel
    val effectiveRoomModelName = explicitRoomModelName ?: theaterDefaultChatName
    val followRoomLabel = if (effectiveRoomModelName != null) {
        formatTheaterModelFollowLabel(
            prefix = stringResource(Res.string.theater_follow_room_short),
            effectiveModelName = effectiveRoomModelName,
        )
    } else {
        stringResource(Res.string.theater_follow_room_model_plain)
    }
    val followHostLabel = if (theaterDefaultHostName != null) {
        formatTheaterModelFollowLabel(
            prefix = stringResource(Res.string.theater_follow_theater_host_model),
            effectiveModelName = theaterDefaultHostName,
        )
    } else {
        followRoomLabel
    }
    val gmSeat = activeCast.firstOrNull { it.kind == "GM" }
    val effectiveHostModelId = config.hostModelId?.takeIf(String::isNotBlank)
        ?: gmSeat?.modelId?.takeIf(String::isNotBlank)
    val hostModelLabel = effectiveHostModelId
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: followHostLabel
    val narratorModelLabel = config.narratorModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: followRoomLabel
    val expanderModelLabel = config.intentExpanderModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: followRoomLabel

    var showRoomModelPicker by remember { mutableStateOf(false) }
    var showHostModelPicker by remember { mutableStateOf(false) }
    var showNarratorModelPicker by remember { mutableStateOf(false) }
    var showExpanderModelPicker by remember { mutableStateOf(false) }
    var showLorebookPicker by remember { mutableStateOf(false) }
    var showPersonaPicker by remember { mutableStateOf(false) }
    var showScenarioEditor by remember { mutableStateOf(false) }
    var showExternalMountPicker by remember { mutableStateOf(false) }
    var loadingExternalSources by remember { mutableStateOf(false) }
    var availableExternalCollections by remember { mutableStateOf<List<StoryExternalCollectionCandidate>>(emptyList()) }
    var availableExternalFiles by remember { mutableStateOf<List<StoryExternalFileCandidate>>(emptyList()) }
    var cutoffPickerTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var loadingCutoffChapters by remember { mutableStateOf(false) }
    var cutoffChapters by remember { mutableStateOf<List<StoryExternalChapterItem>>(emptyList()) }
    var editingPersonaInline by remember(room.sessionId) { mutableStateOf(false) }

    val settingsListState = rememberLazyListState()
    LaunchedEffect(settingsSectionTarget, settingsSectionNonce) {
        if (settingsSectionNonce <= 0) return@LaunchedEffect
        // 分区索引顺序：0=scenario, 1=stage-presentation, 2=hud, 3=studio, 4=memory-rag, 5=narrative-intent, 6=external-mounts, 7=room-models, 8=lorebooks
        when (settingsSectionTarget) {
            TheaterSettingsSectionTarget.EXTERNAL_KNOWLEDGE -> settingsListState.animateScrollToItem(6)
            TheaterSettingsSectionTarget.LOREBOOKS -> settingsListState.animateScrollToItem(8)
            TheaterSettingsSectionTarget.NONE -> Unit
        }
    }

    LaunchedEffect(showExternalMountPicker) {
        if (!showExternalMountPicker) return@LaunchedEffect
        loadingExternalSources = true
        val (cols, files) = onLoadExternalSources()
        availableExternalCollections = cols
        availableExternalFiles = files
        loadingExternalSources = false
    }

    LaunchedEffect(cutoffPickerTarget?.first) {
        val colId = cutoffPickerTarget?.first ?: return@LaunchedEffect
        loadingCutoffChapters = true
        cutoffChapters = onLoadCollectionChapters(colId)
        loadingCutoffChapters = false
    }
    var playerNameDraft by remember(room.playerSnapshotJson) { mutableStateOf(playerProfile.name) }
    var playerDescDraft by remember(room.playerSnapshotJson) { mutableStateOf(playerProfile.description) }
    var playerSecretDraft by remember(room.playerSnapshotJson) { mutableStateOf(playerProfile.secretNotes) }
    var writeBackPersona by remember(room.sessionId, room.sourcePlayerPersonaId) { mutableStateOf(false) }

    val canWriteBackPersona = room.sourcePlayerPersonaId != null &&
        libraryPersonas.any { it.id == room.sourcePlayerPersonaId }
    val boundSourceIds = remember(snapshot.lorebookInfos) {
        snapshot.lorebookInfos.mapNotNull { it.sourceLorebookId }.toSet()
    }
    val availableLorebooks = remember(libraryLorebooks, boundSourceIds) {
        libraryLorebooks.filter { it.id !in boundSourceIds }
    }

    LazyColumn(
        state = settingsListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "scenario") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TheaterInspectorSectionTitle(stringResource(Res.string.theater_room_scenario_section), 1)
                    InspectorChapterThread(snapshot.bookmarks, Modifier.weight(1f))
                }
                val hasGmSecret = isDirectorView && (
                    scenario.hiddenTruth.isNotBlank() ||
                        scenario.worldTimeline.isNotBlank() ||
                        scenario.privateObjective.isNotBlank()
                    )
                val scenarioTitle = scenario.currentAct.ifBlank { stringResource(Res.string.theater_room_scenario_empty_title) }
                val scenarioPreview = scenario.publicObjective
                    .ifBlank { scenario.premise }
                    .ifBlank { stringResource(Res.string.theater_room_scenario_empty_desc) }
                Box(Modifier.fillMaxWidth()) {
                    Spacer(
                        Modifier.matchParentSize().wrapContentWidth(Alignment.Start)
                            .width(1.dp).background(scheme.primary.copy(alpha = 0.22f)),
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(start = 15.dp, top = 8.dp, end = 6.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = scenarioTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (hasGmSecret) {
                                TheaterTagBadge(
                                    text = stringResource(Res.string.theater_room_scenario_has_secret),
                                    accent = domain.warning,
                                    icon = Icons.Rounded.Lock,
                                )
                            }
                        }
                        Text(
                            text = scenarioPreview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfinityButton(
                            text = stringResource(
                                if (isDirectorView) Res.string.theater_room_scenario_edit_btn
                                else Res.string.theater_room_scenario_edit_public_btn,
                            ),
                            onClick = { showScenarioEditor = true },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Edit,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        item(key = "stage-presentation") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterInspectorSectionTitle(stringResource(Res.string.theater_stage_presentation_section), 2)
                TheaterStagePresentationSection(
                    showHeader = false,
                    portraitModeOverride = room.portraitDisplayModeOverride(),
                    defaultPortraitMode = theaterDefaultModels.portraitDisplayMode,
                    sceneBackdropModeOverride = config.sceneBackdropModeOverride,
                    defaultSceneBackdropMode = theaterDefaultModels.sceneBackdropMode,
                    sceneScrimLevelOverride = config.sceneScrimLevelOverride,
                    defaultSceneScrimLevel = theaterDefaultModels.sceneScrimLevel,
                    opaquePolicyOverride = config.opaquePortraitScenePolicyOverride,
                    defaultOpaquePolicy = theaterDefaultModels.opaquePortraitScenePolicy,
                    allowFollowDefault = true,
                    onSelectPortraitMode = onUpdateRoomPortraitMode,
                    onSelectSceneBackdropMode = { next ->
                        onUpdateScenePresentation(next, config.sceneScrimLevelOverride, config.opaquePortraitScenePolicyOverride)
                    },
                    onSelectSceneScrimLevel = { next ->
                        onUpdateScenePresentation(config.sceneBackdropModeOverride, next, config.opaquePortraitScenePolicyOverride)
                    },
                    onSelectOpaquePolicy = { next ->
                        onUpdateScenePresentation(config.sceneBackdropModeOverride, config.sceneScrimLevelOverride, next)
                    },
                )
            }
        }

        item(key = "hud") {
            TheaterHudSettings()
        }

        // 0.35 视觉画室（绑定普通智能体会话、默认画幅、画风锚点与触发方式）
        item(key = "studio") {
            TheaterRoomSettingsStudioSection(
                snapshot = snapshot,
                onOpenBindStudio = onOpenBindStudio,
                onUpdateStudioConfig = onUpdateStudioConfig,
            )
        }

        // 0.5 记忆、RAG 与自动压缩（取消 4K/16K/40K 强控，统一 RAG 召回条数与模型窗口占比自动压缩）
        item(key = "memory-rag") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterInspectorSectionTitle(stringResource(Res.string.theater_settings_memory_section_v3), 3)
                val ragTopK = config.ragTopK.coerceIn(0, 20)
                val thresholdPct = (config.autoCompactionThreshold * 100.0).roundToInt().coerceIn(50, 95)
                val keepRecent = config.keepRecentMessages.coerceIn(6, 30)
                BettboxListGroup {
                    InfinityStepperSetting(
                        title = stringResource(Res.string.theater_settings_rag_top_k_title),
                        description = stringResource(Res.string.theater_settings_rag_top_k_desc),
                        value = if (ragTopK == 0) {
                            stringResource(Res.string.theater_settings_count_off)
                        } else {
                            stringResource(Res.string.theater_settings_count_items, ragTopK)
                        },
                        onDecrease = {
                            if (ragTopK > 0) onUpdateRoomConfig(TheaterRoomConfigPatch(ragTopK = ragTopK - 1))
                        },
                        onIncrease = {
                            if (ragTopK < 20) onUpdateRoomConfig(TheaterRoomConfigPatch(ragTopK = ragTopK + 1))
                        },
                        canDecrease = ragTopK > 0,
                        canIncrease = ragTopK < 20,
                    )
                    InfinityGroupDivider()
                    InfinityStepperSetting(
                        title = stringResource(Res.string.theater_settings_compaction_threshold_title),
                        description = stringResource(Res.string.theater_settings_compaction_threshold_desc),
                        value = "$thresholdPct%",
                        onDecrease = {
                            val next = (thresholdPct - 5).coerceAtLeast(50)
                            if (next != thresholdPct) {
                                onUpdateRoomConfig(TheaterRoomConfigPatch(autoCompactionThreshold = next / 100.0))
                            }
                        },
                        onIncrease = {
                            val next = (thresholdPct + 5).coerceAtMost(95)
                            if (next != thresholdPct) {
                                onUpdateRoomConfig(TheaterRoomConfigPatch(autoCompactionThreshold = next / 100.0))
                            }
                        },
                        canDecrease = thresholdPct > 50,
                        canIncrease = thresholdPct < 95,
                    )
                    InfinityGroupDivider()
                    InfinityStepperSetting(
                        title = stringResource(Res.string.theater_settings_keep_recent_title),
                        description = stringResource(Res.string.theater_settings_keep_recent_desc),
                        value = stringResource(Res.string.theater_settings_count_items, keepRecent),
                        onDecrease = {
                            val next = (keepRecent - 2).coerceAtLeast(6)
                            if (next != keepRecent) {
                                onUpdateRoomConfig(TheaterRoomConfigPatch(keepRecentMessages = next))
                            }
                        },
                        onIncrease = {
                            val next = (keepRecent + 2).coerceAtMost(30)
                            if (next != keepRecent) {
                                onUpdateRoomConfig(TheaterRoomConfigPatch(keepRecentMessages = next))
                            }
                        },
                        canDecrease = keepRecent > 6,
                        canIncrease = keepRecent < 30,
                    )
                    InfinityGroupDivider()
                    TheaterRoomConfigSwitchRow(
                        title = stringResource(Res.string.theater_toggle_rag_title),
                        subtitle = stringResource(Res.string.theater_toggle_rag_desc),
                        checked = config.ragEnabled,
                        onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(ragEnabled = it)) },
                    )
                    InfinityGroupDivider()
                    TheaterRoomConfigSwitchRow(
                        title = stringResource(Res.string.theater_toggle_graph_title),
                        subtitle = stringResource(Res.string.theater_toggle_graph_desc),
                        checked = config.graphEnabled,
                        onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(graphEnabled = it)) },
                    )
                    if (!snapshot.isDirectorParticipation) {
                        InfinityGroupDivider()
                        TheaterRoomConfigSwitchRow(
                            title = stringResource(Res.string.theater_toggle_choices_title),
                            subtitle = stringResource(Res.string.theater_toggle_choices_desc),
                            checked = config.quickChoicesEnabled,
                            onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(quickChoicesEnabled = it)) },
                        )
                    }
                    InfinityGroupDivider()
                    TheaterRoomConfigSwitchRow(
                        title = stringResource(Res.string.theater_toggle_presence_iso_title),
                        subtitle = stringResource(Res.string.theater_toggle_presence_iso_desc),
                        checked = config.presenceIsolationEnabled,
                        onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(presenceIsolationEnabled = it)) },
                    )
                    InfinityGroupDivider()
                    TheaterRoomConfigSwitchRow(
                        title = stringResource(Res.string.theater_toggle_host_cast_proposals_title),
                        subtitle = stringResource(Res.string.theater_toggle_host_cast_proposals_desc),
                        checked = config.hostCastProposalsEnabled,
                        onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(hostCastProposalsEnabled = it)) },
                    )
                }
            }
        }

        // 0.65 叙事风格与篇幅引导（导演模式隐藏主角指令扩写，保留叙事风格与角色/旁白篇幅）
        item(key = "narrative-intent") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterInspectorSectionTitle(stringResource(Res.string.theater_settings_intent_section), 4)
                val protagonistDisplayName = playerProfile.name.ifBlank { stringResource(Res.string.theater_state_filter_player) }
                var narrativeStyleMenuOpen by remember { mutableStateOf(false) }
                BettboxListGroup {
                    Box(modifier = Modifier.infinityMenuHost(active = narrativeStyleMenuOpen)) {
                        val styleLabel = stringResource(
                            if (config.narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE) {
                                Res.string.theater_narrative_style_novel
                            } else {
                                Res.string.theater_narrative_style_rpg
                            },
                        )
                        val styleDesc = stringResource(
                            if (config.narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE) {
                                Res.string.theater_narrative_style_novel_desc
                            } else {
                                Res.string.theater_narrative_style_rpg_desc
                            },
                        )
                        InfinitySettingsItem(
                            title = stringResource(Res.string.theater_narrative_style_title),
                            subtitle = styleDesc,
                            icon = Icons.Rounded.AutoStories,
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = styleLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            onClick = { narrativeStyleMenuOpen = true },
                        )
                        InfinityDropdownMenu(
                            expanded = narrativeStyleMenuOpen,
                            onDismissRequest = { narrativeStyleMenuOpen = false },
                            alignToAnchorEnd = true,
                            minWidth = 220.dp,
                        ) {
                            InfinityMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                text = {
                                    Column {
                                        Text(stringResource(Res.string.theater_narrative_style_rpg), maxLines = 1, softWrap = false)
                                        Text(
                                            text = stringResource(Res.string.theater_narrative_style_rpg_desc),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                selected = config.narrativeStyle == StoryNarrativeStyle.RPG_DIALOGUE,
                                onClick = {
                                    narrativeStyleMenuOpen = false
                                    if (config.narrativeStyle != StoryNarrativeStyle.RPG_DIALOGUE) {
                                        onUpdateRoomConfig(TheaterRoomConfigPatch(narrativeStyle = StoryNarrativeStyle.RPG_DIALOGUE))
                                    }
                                },
                            )
                            InfinityMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                text = {
                                    Column {
                                        Text(stringResource(Res.string.theater_narrative_style_novel), maxLines = 1, softWrap = false)
                                        Text(
                                            text = stringResource(Res.string.theater_narrative_style_novel_desc),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                selected = config.narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE,
                                onClick = {
                                    narrativeStyleMenuOpen = false
                                    if (config.narrativeStyle != StoryNarrativeStyle.NOVEL_ENSEMBLE) {
                                        onUpdateRoomConfig(TheaterRoomConfigPatch(narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE))
                                    }
                                },
                            )
                        }
                    }
                    if (!snapshot.isDirectorParticipation) {
                        InfinityGroupDivider()
                        TheaterIntentPovSelectorRow(
                            selectedPov = config.playerIntentPov,
                            protagonistName = protagonistDisplayName,
                            onSelectPov = { pov ->
                                if (pov != config.playerIntentPov) {
                                    onUpdateRoomConfig(TheaterRoomConfigPatch(playerIntentPov = pov))
                                }
                            },
                        )
                        InfinityGroupDivider()
                        TheaterWordTargetSliderRow(
                            title = stringResource(Res.string.theater_settings_intent_word_target),
                            savedValue = config.playerIntentWordTarget,
                            maxWords = 1000,
                            stepWords = 20,
                            onCommit = { target ->
                                onUpdateRoomConfig(TheaterRoomConfigPatch(playerIntentWordTarget = target))
                            },
                            description = stringResource(Res.string.theater_settings_intent_word_target_desc),
                        )
                    }
                    InfinityGroupDivider()
                    TheaterWordTargetSliderRow(
                        title = stringResource(Res.string.theater_settings_char_word_target),
                        savedValue = config.characterWordTarget,
                        maxWords = 2000,
                        stepWords = 50,
                        onCommit = { target ->
                            onUpdateRoomConfig(TheaterRoomConfigPatch(characterWordTarget = target))
                        },
                    )
                    InfinityGroupDivider()
                    TheaterWordTargetSliderRow(
                        title = stringResource(Res.string.theater_settings_narrator_word_target),
                        savedValue = config.narratorWordTarget,
                        maxWords = 3000,
                        stepWords = 100,
                        onCommit = { target ->
                            onUpdateRoomConfig(TheaterRoomConfigPatch(narratorWordTarget = target))
                        },
                    )
                }
            }
        }

        // 0.75 Phase B: Read-Only External Library & Canon Mounts
        item(key = "external-mounts") {
            TheaterExternalMountsSection(
                externalConfig = config.externalKnowledge,
                diagnostics = snapshot.externalMountDiagnostics,
                isDirectorView = isDirectorView,
                isSpoilerLocked = isSpoilerLocked,
                palette = palette,
                onUpdateExternal = onUpdateExternalKnowledge,
                onOpenMountPicker = { showExternalMountPicker = true },
                onOpenCutoffPicker = { colId, currentDocId ->
                    cutoffPickerTarget = colId to currentDocId
                },
            )
        }

        // 1. 房间模型（含内置旁白独立模型）
        item(key = "room-models") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterInspectorSectionTitle(stringResource(Res.string.theater_room_model_section), 5)
                BettboxListGroup {
                    TheaterSelectRow(
                        icon = Icons.Rounded.SmartToy,
                        title = stringResource(Res.string.theater_room_chat_model),
                        subtitle = stringResource(Res.string.theater_settings_room_model_desc),
                        value = roomModelLabel,
                        onClick = { showRoomModelPicker = true },
                    )
                    InfinityGroupDivider()
                    TheaterSelectRow(
                        icon = Icons.Rounded.Psychology,
                        title = stringResource(Res.string.theater_settings_host_model),
                        subtitle = stringResource(Res.string.theater_settings_host_model_desc),
                        value = hostModelLabel,
                        accentValue = effectiveHostModelId != null,
                        onClick = { showHostModelPicker = true },
                    )
                    InfinityGroupDivider()
                    TheaterSelectRow(
                        icon = Icons.Rounded.Campaign,
                        title = stringResource(Res.string.theater_settings_narrator_model),
                        subtitle = stringResource(Res.string.theater_settings_narrator_model_desc),
                        value = narratorModelLabel,
                        accentValue = !config.narratorModelId.isNullOrBlank(),
                        onClick = { showNarratorModelPicker = true },
                    )
                    if (!snapshot.isDirectorParticipation) {
                        InfinityGroupDivider()
                        TheaterSelectRow(
                            icon = Icons.Rounded.AutoFixHigh,
                            title = stringResource(Res.string.theater_settings_expander_model),
                            subtitle = stringResource(Res.string.theater_settings_expander_model_desc),
                            value = expanderModelLabel,
                            accentValue = !config.intentExpanderModelId.isNullOrBlank(),
                            onClick = { showExpanderModelPicker = true },
                        )
                    }
                }
            }
        }

        // 2. Bound Lorebooks
        item(key = "lorebooks") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TheaterInspectorSectionTitle(stringResource(Res.string.theater_room_lorebooks_section, snapshot.lorebookInfos.size), 6, Modifier.weight(1f))
                    InfinityButton(
                        text = stringResource(Res.string.theater_room_lorebooks_bind),
                        onClick = { showLorebookPicker = true },
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Add,
                    )
                }
                if (snapshot.lorebookInfos.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Text(
                            text = stringResource(Res.string.theater_room_lorebooks_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    BettboxListGroup {
                        snapshot.lorebookInfos.forEachIndexed { idx, info ->
                            if (idx > 0) InfinityGroupDivider()
                            BoundLorebookRow(
                                info = info,
                                showSemanticStatus = config.ragEnabled,
                                onRefresh = { onRefreshLorebook(info.bindingId, info.title) },
                                onUnbind = { onUnbindLorebook(info.bindingId, info.title) },
                            )
                        }
                    }
                }
            }
        }

        // 3. In-room Player Persona (switch + inline hot-edit; hidden in Director Mode)
        if (!snapshot.isDirectorParticipation) {
            item(key = "player-persona") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TheaterInspectorSectionTitle(stringResource(Res.string.theater_room_player_persona_section), 7, Modifier.weight(1f))
                        InfinityButton(
                            text = stringResource(Res.string.theater_room_player_persona_switch),
                            onClick = { showPersonaPicker = true },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.SwapHoriz,
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playerProfile.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (playerProfile.description.isNotBlank()) {
                                        Text(
                                            text = playerProfile.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                InfinityButton(
                                    text = stringResource(
                                        if (editingPersonaInline) Res.string.theater_room_player_persona_collapse
                                        else Res.string.theater_room_player_persona_edit,
                                    ),
                                    onClick = { editingPersonaInline = !editingPersonaInline },
                                    variant = InfinityButtonVariant.Subtle,
                                    size = InfinityButtonSize.Compact,
                                )
                            }
                            AnimatedVisibility(
                                visible = editingPersonaInline,
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    InfinityTextField(
                                        value = playerNameDraft,
                                        onValueChange = { playerNameDraft = it },
                                        label = { Text(stringResource(Res.string.theater_room_player_name_label)) },
                                        singleLine = true,
                                        compact = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    InfinityTextField(
                                        value = playerDescDraft,
                                        onValueChange = { playerDescDraft = it },
                                        label = { Text(stringResource(Res.string.theater_room_player_desc_label)) },
                                        minLines = 2,
                                        maxLines = 4,
                                        compact = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (isDirectorView) {
                                        InfinityTextField(
                                            value = playerSecretDraft,
                                            onValueChange = { playerSecretDraft = it },
                                            label = { Text(stringResource(Res.string.theater_seat_secret_director_label)) },
                                            minLines = 2,
                                            maxLines = 3,
                                            compact = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    if (canWriteBackPersona) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(Res.string.theater_room_player_writeback),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = scheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            InfinitySwitch(checked = writeBackPersona, onCheckedChange = { writeBackPersona = it })
                                        }
                                    }
                                    InfinityButton(
                                        text = stringResource(Res.string.theater_room_player_apply),
                                        onClick = {
                                            onUpdatePlayerPersona(
                                                playerNameDraft.trim(),
                                                playerDescDraft,
                                                if (isDirectorView) playerSecretDraft else null,
                                                canWriteBackPersona && writeBackPersona,
                                            )
                                            editingPersonaInline = false
                                        },
                                        enabled = playerNameDraft.isNotBlank(),
                                        variant = InfinityButtonVariant.Primary,
                                        size = InfinityButtonSize.Compact,
                                        icon = Icons.Rounded.Check,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Scheduling & Rules
        item(key = "pacing") {
            val pacingSection = if (snapshot.isDirectorParticipation) 7 else 8
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterInspectorSectionTitle(stringResource(Res.string.theater_room_pacing_section), pacingSection)
                val modes = buildList {
                    add(StoryScheduling.MANUAL)
                    add(StoryScheduling.ROUND_ROBIN)
                    add(StoryScheduling.NATURAL)
                    if (hasPresentGm) add(StoryScheduling.GM_LED)
                }
                InfinitySegmentedControl(
                    segments = modes.map { InfinitySegment(it, stringResource(schedulingShortLabelRes(it.name))) },
                    selected = StoryScheduling.valueOf(room.schedulingMode),
                    onSelect = { onUpdateRoomSettings(it, null, null, null) },
                    fillWidth = true,
                    compact = true,
                )
                BettboxListGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = theaterTwoLineRowMinHeight())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InfinityScrollingLine(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.theater_max_auto_replies_label),
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        InfinityInlineStepper(
                            title = stringResource(Res.string.theater_max_auto_replies_label),
                            value = room.maxAutoReplies.toString(),
                            onDecrease = {
                                if (room.maxAutoReplies > 1) onUpdateRoomSettings(null, room.maxAutoReplies - 1, null, null)
                            },
                            onIncrease = {
                                if (room.maxAutoReplies < 8) onUpdateRoomSettings(null, room.maxAutoReplies + 1, null, null)
                            },
                            canDecrease = room.maxAutoReplies > 1,
                            canIncrease = room.maxAutoReplies < 8,
                        )
                    }
                    InfinityGroupDivider()
                    TheaterRoomConfigSwitchRow(
                        title = stringResource(Res.string.theater_allow_backstage_title),
                        subtitle = stringResource(Res.string.theater_allow_backstage_desc),
                        checked = room.allowBackstageActions,
                        onCheckedChange = { onUpdateRoomSettings(null, null, it, null) },
                    )
                    InfinityGroupDivider()
                    TheaterRoomConfigSwitchRow(
                        title = stringResource(Res.string.theater_allow_self_state_title),
                        subtitle = stringResource(Res.string.theater_allow_self_state_desc),
                        checked = room.allowSelfStateWrite,
                        onCheckedChange = { onUpdateRoomSettings(null, null, null, it) },
                    )
                }
            }
        }

        // 5. 试演与草稿（#8 克隆为新草稿 & 重置回开场草稿）
        item(key = "rehearsal") {
            val pacingSection = if (snapshot.isDirectorParticipation) 7 else 8
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterInspectorSectionTitle(stringResource(Res.string.theater_rehearsal_section_title), pacingSection + 1)
                val canCloneRoom = !(isSpoilerLocked && !isDirectorView)
                val canResetRoom = !room.spoilerLocked
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityButton(
                                text = stringResource(Res.string.theater_menu_clone_draft),
                                onClick = onRequestCloneRoom,
                                enabled = canCloneRoom,
                                variant = InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.ContentCopy,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                text = stringResource(Res.string.theater_menu_reset_draft),
                                onClick = onRequestResetRoom,
                                enabled = canResetRoom,
                                variant = InfinityButtonVariant.DestructiveSurface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.RestartAlt,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!canCloneRoom || !canResetRoom) {
                            Text(
                                text = stringResource(
                                    if (!canCloneRoom) Res.string.theater_clone_locked_hint
                                    else Res.string.theater_reset_locked_hint,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = domain.warning,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item(key = "bottom-spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }

    TheaterModelPickerSheet(
        show = showRoomModelPicker,
        title = stringResource(Res.string.theater_room_chat_model),
        defaultLabel = followTheaterLabel,
        selectedModelId = snapshot.session.modelId,
        models = chatModels,
        onSelect = onUpdateRoomModel,
        onDismiss = { showRoomModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showHostModelPicker,
        title = stringResource(Res.string.theater_settings_host_model),
        defaultLabel = followHostLabel,
        selectedModelId = effectiveHostModelId,
        models = chatModels,
        onSelect = { selected ->
            if (selected.isNullOrBlank()) {
                onUpdateRoomConfig(TheaterRoomConfigPatch(clearHostModel = true))
            } else {
                onUpdateRoomConfig(TheaterRoomConfigPatch(hostModelId = selected))
            }
        },
        onDismiss = { showHostModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showNarratorModelPicker,
        title = stringResource(Res.string.theater_settings_narrator_model),
        defaultLabel = followRoomLabel,
        selectedModelId = config.narratorModelId,
        models = chatModels,
        onSelect = { selected ->
            if (selected.isNullOrBlank()) {
                onUpdateRoomConfig(TheaterRoomConfigPatch(clearNarratorModel = true))
            } else {
                onUpdateRoomConfig(TheaterRoomConfigPatch(narratorModelId = selected))
            }
        },
        onDismiss = { showNarratorModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showExpanderModelPicker,
        title = stringResource(Res.string.theater_settings_expander_model),
        defaultLabel = followRoomLabel,
        selectedModelId = config.intentExpanderModelId,
        models = chatModels,
        onSelect = { selected ->
            if (selected.isNullOrBlank()) {
                onUpdateRoomConfig(TheaterRoomConfigPatch(clearIntentExpanderModel = true))
            } else {
                onUpdateRoomConfig(TheaterRoomConfigPatch(intentExpanderModelId = selected))
            }
        },
        onDismiss = { showExpanderModelPicker = false },
    )

    TheaterCompactOptionSheet(
        show = showLorebookPicker,
        onDismiss = { showLorebookPicker = false },
        title = stringResource(Res.string.theater_room_lorebooks_bind),
        centeredMaxWidth = 460.dp,
    ) {
        if (availableLorebooks.isEmpty()) {
            Text(
                text = stringResource(Res.string.theater_no_available_lorebooks),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            BettboxListGroup {
                availableLorebooks.forEachIndexed { idx, book ->
                    if (idx > 0) InfinityGroupDivider()
                    TheaterPickerOptionRow(
                        label = book.name,
                        subtitle = book.description.ifBlank { stringResource(Res.string.theater_lorebook_meta, book.scanDepth) },
                        leadingIcon = Icons.AutoMirrored.Rounded.MenuBook,
                        onClick = {
                            onBindLorebook(book.id, book.name)
                            showLorebookPicker = false
                        },
                    )
                }
            }
        }
    }

    TheaterCompactOptionSheet(
        show = showPersonaPicker,
        onDismiss = { showPersonaPicker = false },
        title = stringResource(Res.string.theater_room_player_persona_switch),
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            TheaterPickerOptionRow(
                label = stringResource(Res.string.theater_player_persona_default),
                selected = room.sourcePlayerPersonaId == null,
                leadingIcon = Icons.Rounded.Person,
                onClick = {
                    onSwitchPlayerPersona(null)
                    showPersonaPicker = false
                },
            )
            libraryPersonas.forEach { persona ->
                InfinityGroupDivider()
                val selected = room.sourcePlayerPersonaId == persona.id
                TheaterPickerOptionRow(
                    label = persona.name,
                    subtitle = persona.description.takeIf(String::isNotBlank),
                    selected = selected,
                    leadingIcon = Icons.Rounded.Person,
                    onClick = {
                        onSwitchPlayerPersona(persona.id)
                        showPersonaPicker = false
                    },
                )
            }
        }
    }

    if (showScenarioEditor) {
        TheaterScenarioEditorDialog(
            initial = scenario,
            isDirectorView = isDirectorView,
            palette = palette,
            onDismiss = { showScenarioEditor = false },
            onSave = { updated ->
                showScenarioEditor = false
                onUpdateRoomScenario(updated)
            },
        )
    }

    if (showExternalMountPicker) {
        TheaterMountSourcePickerDialog(
            initialConfig = config.externalKnowledge,
            collections = availableExternalCollections,
            files = availableExternalFiles,
            loading = loadingExternalSources,
            palette = palette,
            onDismiss = { showExternalMountPicker = false },
            onConfirm = { updated ->
                showExternalMountPicker = false
                onUpdateExternalKnowledge(updated)
            },
        )
    }

    val activeCutoffPicker = cutoffPickerTarget
    if (activeCutoffPicker != null) {
        val (collectionId, currentDocId) = activeCutoffPicker
        TheaterChapterCutoffPickerDialog(
            chapters = cutoffChapters,
            selectedDocId = currentDocId,
            loading = loadingCutoffChapters,
            palette = palette,
            onDismiss = { cutoffPickerTarget = null },
            onSelect = { chosen ->
                cutoffPickerTarget = null
                val nextCollections = config.externalKnowledge.collections.map { mount ->
                    if (mount.collectionId == collectionId) {
                        mount.copy(
                            cutoffDocId = chosen?.docId,
                            cutoffOrdinal = chosen?.ordinal,
                            orderFingerprint = null,
                        )
                    } else {
                        mount
                    }
                }
                onUpdateExternalKnowledge(config.externalKnowledge.copy(collections = nextCollections))
            },
        )
    }
}

/** 剧场双行配置组最小行高：以 64dp 为下限并随字号同步双行实测高度，保证步进器行与开关行严格等高。 */
@Composable
private fun theaterTwoLineRowMinHeight(): Dp {
    val typography = MaterialTheme.typography
    return with(LocalDensity.current) {
        maxOf(
            InfinitySpacing.RowTwoLineHeight,
            InfinitySpacing.RowTwoLineVertical * 2 +
                typography.bodyLarge.lineHeight.toDp() +
                InfinitySpacing.RowTwoLineGap +
                typography.bodySmall.lineHeight.toDp(),
        )
    }
}

@Composable
private fun TheaterIntentPovSelectorRow(
    selectedPov: StoryIntentPov,
    protagonistName: String,
    onSelectPov: (StoryIntentPov) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    var menuOpen by remember { mutableStateOf(false) }
    val povOptions = listOf(
        StoryIntentPov.AUTO to stringResource(Res.string.theater_settings_intent_pov_auto),
        StoryIntentPov.FIRST_PERSON to stringResource(Res.string.theater_settings_intent_pov_first),
        StoryIntentPov.SECOND_PERSON to stringResource(Res.string.theater_settings_intent_pov_second),
        StoryIntentPov.THIRD_PERSON to stringResource(Res.string.theater_settings_intent_pov_third, protagonistName),
    )
    val selectedLabel = povOptions.firstOrNull { it.first == selectedPov }?.second
        ?: stringResource(Res.string.theater_settings_intent_pov_auto)
    val helperText = when (selectedPov) {
        StoryIntentPov.AUTO -> stringResource(Res.string.theater_settings_intent_pov_desc_auto)
        StoryIntentPov.FIRST_PERSON -> stringResource(Res.string.theater_settings_intent_pov_desc_first)
        StoryIntentPov.SECOND_PERSON -> stringResource(Res.string.theater_settings_intent_pov_desc_second)
        StoryIntentPov.THIRD_PERSON -> stringResource(Res.string.theater_settings_intent_pov_desc_third, protagonistName)
    }
    val chipShape = InfinityShapeTokens.Chip
    val triggerFill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow
    val triggerBorder = if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.55f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.theater_settings_intent_pov_title),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box {
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(chipShape)
                        .background(triggerFill)
                        .border(0.65.dp, triggerBorder, chipShape)
                        .clickable(role = Role.Button) {
                            haptics.perform(InfinityHapticEvent.SELECTION)
                            menuOpen = true
                        }
                        .padding(start = 10.dp, end = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = selectedLabel,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
                InfinityDropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    minWidth = 200.dp,
                ) {
                    povOptions.forEach { (pov, label) ->
                        InfinityMenuItem(
                            text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = selectedPov == pov,
                            onClick = {
                                menuOpen = false
                                onSelectPov(pov)
                            },
                        )
                    }
                }
            }
        }
        Text(
            text = helperText,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TheaterWordTargetSliderRow(
    title: String,
    savedValue: Int,
    maxWords: Int,
    stepWords: Int,
    onCommit: (Int) -> Unit,
    description: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    var draft by remember(savedValue) { mutableIntStateOf(savedValue.coerceIn(0, maxWords)) }
    val valueText = if (draft <= 0) {
        stringResource(Res.string.theater_settings_word_target_unlimited)
    } else {
        stringResource(Res.string.theater_settings_word_target_approx, draft)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            InfinityScrollingLine(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = valueText,
                style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = if (draft <= 0) scheme.onSurfaceVariant else scheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
        InfinitySlider(
            value = draft.toFloat(),
            onValueChange = { raw ->
                val snapped = ((raw / stepWords).roundToInt() * stepWords).coerceIn(0, maxWords)
                draft = snapped
            },
            valueRange = 0f..maxWords.toFloat(),
            onValueChangeFinished = {
                if (draft != savedValue) onCommit(draft)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(Res.string.theater_settings_word_target_unlimited),
                style = InfinityTypography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = stringResource(Res.string.theater_settings_word_target_max, maxWords),
                style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TheaterRoomConfigSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = theaterTwoLineRowMinHeight())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        InfinitySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun BoundLorebookRow(
    info: StoryRoomLorebookInfo,
    showSemanticStatus: Boolean,
    onRefresh: () -> Unit,
    onUnbind: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val semText = if (showSemanticStatus && info.semanticStatus != StoryBackgroundStageState.IDLE) {
        when (info.semanticStatus) {
            StoryBackgroundStageState.RUNNING -> stringResource(
                Res.string.theater_lore_sem_running,
                info.indexedEntryCount,
                info.entryCount,
            )
            StoryBackgroundStageState.SUCCESS -> stringResource(
                Res.string.theater_lore_sem_ready,
                info.indexedEntryCount,
                info.entryCount,
            )
            StoryBackgroundStageState.UNCONFIGURED -> stringResource(Res.string.theater_lore_sem_unconfigured)
            StoryBackgroundStageState.FAILED -> info.semanticError?.takeIf(String::isNotBlank)
                ?: stringResource(Res.string.theater_lore_sem_failed)
            StoryBackgroundStageState.IDLE -> ""
        }
    } else {
        ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = theaterTwoLineRowMinHeight())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.MenuBook,
            contentDescription = null,
            tint = if (info.sourceExists) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = info.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = listOf(
                        stringResource(Res.string.theater_room_lorebook_entries_count, info.entryCount),
                        if (info.sourceExists) {
                            stringResource(Res.string.theater_room_lorebook_snapshot_rev, info.bindingRevision)
                        } else {
                            stringResource(Res.string.theater_room_lorebook_source_removed)
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (semText.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    TheaterStatusDot(info.semanticStatus.toIndicatorTone())
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = semText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (info.semanticStatus == StoryBackgroundStageState.FAILED) scheme.error else scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        InfinityIconButton(
            onClick = onRefresh,
            enabled = info.sourceExists || info.semanticStatus == StoryBackgroundStageState.FAILED,
            size = InfinityIconButtonSize.Compact,
            contentDescription = stringResource(Res.string.theater_room_lorebook_refresh_cd),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        InfinityIconButton(
            onClick = onUnbind,
            size = InfinityIconButtonSize.Compact,
            contentDescription = stringResource(Res.string.theater_room_lorebook_unbind_cd),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TheaterGraphTab(
    snapshot: StoryRoomSnapshot,
    isDirectorView: Boolean,
    backgroundStatus: StoryRoomBackgroundStatus,
    palette: TheaterObsidianPalette,
    onUpdateRelations: (StoryRelationUpdate) -> Unit,
    onOpenSettings: () -> Unit,
    onRetryBackgroundTasks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val graph = snapshot.graph
    val config = snapshot.roomConfig
    val summary = snapshot.activeSummary
    var summaryExpanded by remember(summary?.text) { mutableStateOf(false) }
    val playerProfile = remember(snapshot.room.playerSnapshotJson) { snapshot.room.playerProfile() }
    val activeCast = remember(snapshot.participants) {
        snapshot.participants.filter { it.isActiveOnBranch() }
    }
    val playerSubtitle = stringResource(Res.string.theater_state_filter_player)
    val presentLabel = stringResource(Res.string.theater_cast_present)
    val absentLabel = stringResource(Res.string.theater_cast_absent_short)
    val relationActors = remember(playerProfile, activeCast, playerSubtitle, presentLabel, absentLabel) {
        storyRelationActorOptions(
            playerDisplayName = playerProfile.name,
            playerAvatarPath = null,
            participants = activeCast,
            playerSubtitle = playerSubtitle,
            presentLabel = presentLabel,
            absentLabel = absentLabel,
        )
    }
    var editingRelationPair by remember(snapshot.room.sessionId) { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "relations-section") {
            TheaterRelationsSection(
                actors = relationActors,
                edges = snapshot.relations,
                isDirectorView = isDirectorView,
                isSpoilerLocked = snapshot.room.spoilerLocked,
                palette = palette,
                onRequestEditPair = { fromId, toId -> editingRelationPair = fromId to toId },
            )
        }

        item(key = "world-graph-divider") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = palette.hairline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                    Text(
                        text = stringResource(Res.string.theater_graph_world_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (config.graphEnabled && (graph.nodes.isNotEmpty() || graph.edges.isNotEmpty())) {
                        TheaterTagBadge(
                            text = stringResource(Res.string.theater_graph_sync_counts, graph.nodes.size, graph.edges.size),
                            accent = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (!config.graphEnabled) {
            item(key = "graph-disabled") {
                InspectorLedgerSection {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Hub, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(Res.string.theater_graph_disabled_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(Res.string.theater_graph_disabled_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        InfinityButton(
                            text = stringResource(Res.string.theater_graph_go_settings),
                            onClick = onOpenSettings,
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Tune,
                        )
                    }
                }
            }
        } else {
            item(key = "graph-sync-strip") {
                val stage = backgroundStatus.graphExtraction
                val tone = stage.state.toIndicatorTone().let {
                    if (stage.state == StoryBackgroundStageState.IDLE && graph.edges.isNotEmpty()) TheaterIndicatorTone.OK else it
                }
                val title = when (stage.state) {
                    StoryBackgroundStageState.RUNNING -> stringResource(Res.string.theater_graph_sync_running_title)
                    StoryBackgroundStageState.FAILED -> stringResource(Res.string.theater_graph_sync_failed_title)
                    StoryBackgroundStageState.UNCONFIGURED -> stringResource(Res.string.theater_graph_sync_unconfigured_title)
                    StoryBackgroundStageState.SUCCESS -> stringResource(Res.string.theater_graph_sync_ok_title)
                    StoryBackgroundStageState.IDLE -> if (graph.edges.isNotEmpty()) {
                        stringResource(Res.string.theater_graph_sync_ok_title)
                    } else {
                        stringResource(Res.string.theater_graph_sync_idle_title)
                    }
                }
                val subtitle = when {
                    stage.state == StoryBackgroundStageState.FAILED && !stage.lastError.isNullOrBlank() -> stage.lastError
                    config.ragEnabled && backgroundStatus.memoryEmbedding.totalCount > 0 -> stringResource(
                        Res.string.theater_graph_sync_counts_with_mem,
                        graph.nodes.size,
                        graph.edges.size,
                        "${backgroundStatus.memoryEmbedding.completedCount}/${backgroundStatus.memoryEmbedding.totalCount}",
                    )
                    else -> stringResource(Res.string.theater_graph_sync_counts, graph.nodes.size, graph.edges.size)
                }
                TheaterInspectorSyncStrip(
                    tone = tone,
                    title = title,
                    subtitle = subtitle,
                    palette = palette,
                    showRetryButton = stage.state == StoryBackgroundStageState.FAILED,
                    onAction = onRetryBackgroundTasks,
                )
            }
        }

        if (summary != null) {
            item(key = "rolling-summary") {
                InspectorLedgerSection {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Summarize, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                            Text(
                                text = stringResource(Res.string.theater_summary_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TheaterTagBadge(
                                text = stringResource(Res.string.theater_summary_covered_turns, summary.coveredMessageIds.size),
                                accent = scheme.primary,
                            )
                        }
                        Text(
                            text = summary.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = if (summaryExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (summary.text.length > 110) {
                            InfinityButton(
                                text = stringResource(
                                    if (summaryExpanded) Res.string.theater_summary_collapse else Res.string.theater_summary_expand,
                                ),
                                onClick = { summaryExpanded = !summaryExpanded },
                                variant = InfinityButtonVariant.Subtle,
                                size = InfinityButtonSize.Compact,
                            )
                        }
                    }
                }
            }
        }

        if (config.graphEnabled) {
            if (graph.nodes.isEmpty() && graph.edges.isEmpty()) {
                item(key = "graph-empty") {
                    Text(
                        text = stringResource(Res.string.theater_graph_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                if (graph.nodes.isNotEmpty()) {
                    item(key = "graph-entities-title") {
                        Text(
                            text = stringResource(Res.string.theater_graph_entities_section),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    item(key = "graph-entities") {
                        val entitiesScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalFadingEdges(entitiesScroll)
                                .horizontalScroll(entitiesScroll),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            graph.nodes.forEach { node ->
                                TheaterTagBadge(
                                    text = node.name,
                                    accent = androidx.compose.ui.graphics.lerp(theaterActorAccent(node.name), scheme.onSurface, 0.54f),
                                )
                            }
                        }
                    }
                }
                if (graph.edges.isNotEmpty()) {
                    item(key = "graph-edges-title") {
                        Text(
                            text = stringResource(Res.string.theater_graph_edges_section),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    items(graph.edges.size, key = { "graph-edge-$it" }) { index ->
                        val edge = graph.edges[index]
                        InfinityScrollingLine(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            InspectorLedgerNumber(index + 1, Modifier.padding(end = 12.dp))
                            Text(edge.source, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface, maxLines = 1, softWrap = false)
                            InspectorGraphArrow()
                            Text(edge.relation, style = MaterialTheme.typography.labelMedium, color = scheme.primary, maxLines = 1, softWrap = false)
                            InspectorGraphArrow()
                            Text(edge.target, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }

    val activeRelationPair = editingRelationPair
    if (activeRelationPair != null) {
        val (fromId, toId) = activeRelationPair
        TheaterRelationEditorSheet(
            actors = relationActors,
            edges = snapshot.relations,
            initialFromId = fromId,
            initialToId = toId,
            isDirectorView = isDirectorView,
            palette = palette,
            onDismiss = { editingRelationPair = null },
            onSave = { update ->
                editingRelationPair = null
                onUpdateRelations(update)
            },
        )
    }
}
