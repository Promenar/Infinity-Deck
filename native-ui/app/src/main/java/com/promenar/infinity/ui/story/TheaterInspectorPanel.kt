package com.promenar.infinity.ui.story

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.story.catalog.StoryAvatarStore
import com.promenar.infinity.data.story.catalog.StoryDefaultModels
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.external.StoryExternalChapterItem
import com.promenar.infinity.data.story.external.StoryExternalCollectionCandidate
import com.promenar.infinity.data.story.external.StoryExternalFileCandidate
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.playerProfile
import com.promenar.infinity.data.story.catalog.portraitDisplayModeOverride
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.catalog.roomPortraitOverride
import com.promenar.infinity.data.story.catalog.roomPortraitOverrideLabel
import com.promenar.infinity.ui.avatar.AvatarCropFiles
import com.promenar.infinity.ui.avatar.rememberAvatarCropFromUriLauncher
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.promenar.infinity.data.story.graph.StoryGraphProjection
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomLorebookInfo
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshot
import com.promenar.infinity.data.story.state.StoryProjectedField
import com.promenar.infinity.data.story.state.StoryProjectedPartition
import com.promenar.infinity.data.story.state.StoryProjectedStateBoard
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.LorebookEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.common.InfinityStepperSetting
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

internal data class TheaterRoomConfigPatch(
    val ragEnabled: Boolean? = null,
    val graphEnabled: Boolean? = null,
    val quickChoicesEnabled: Boolean? = null,
    val presenceIsolationEnabled: Boolean? = null,
    val ragTopK: Int? = null,
    val autoCompactionThreshold: Double? = null,
    val keepRecentMessages: Int? = null,
    val characterWordTarget: Int? = null,
    val narratorWordTarget: Int? = null,
    val narratorModelId: String? = null,
    val clearNarratorModel: Boolean = false,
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
    onAddManualStateField: (ownerId: String?, key: String, label: String, type: String, rawValue: String, meterMax: Double?, secret: Boolean) -> Unit,
    onUpdateRoomModel: (String?) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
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
    modifier: Modifier = Modifier,
) {
    val palette = rememberTheaterObsidianPalette()
    val providerModelsFlow = remember { runCatching { ProviderManager.getInstance().providerModels }.getOrNull() }
    val providerModels = providerModelsFlow?.collectAsState()?.value.orEmpty()
    val activeCast = remember(snapshot.participants) {
        snapshot.participants.filterNot { it.profile().retired }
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
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            TheaterInspectorPanePage.Tabs -> {
                when (tab) {
                    TheaterInspectorTab.STATE -> TheaterStateBoardTab(
                        stateBoard = snapshot.stateBoard,
                        participants = activeCast,
                        isDirectorView = isDirectorView,
                        palette = palette,
                        onAddManualStateField = onAddManualStateField,
                        modifier = Modifier.fillMaxSize(),
                    )
                    TheaterInspectorTab.CAST -> TheaterCastTab(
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
                        onAddCharacter = onAddCharacter,
                        onAddGuestAgent = onAddGuestAgent,
                        modifier = Modifier.fillMaxSize(),
                    )
                    TheaterInspectorTab.GRAPH -> TheaterGraphTab(
                        snapshot = snapshot,
                        backgroundStatus = backgroundStatus,
                        palette = palette,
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
                        onTogglePerspective = onTogglePerspective,
                        onRequestUnlock = onRequestUnlock,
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
    libraryPersonas: List<PlayerPersonaEntity>,
    libraryLorebooks: List<LorebookEntity>,
    theaterDefaultModels: StoryDefaultModels,
    dailyAgents: List<AgentEntity>,
    onTogglePresence: (participantId: String, present: Boolean, note: String) -> Unit,
    onUpdateParticipantInRoom: (participantId: String, patch: StoryParticipantPatch, writeBackToLibrary: Boolean, onDone: () -> Unit) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    onAddManualStateField: (ownerId: String?, key: String, label: String, type: String, rawValue: String, meterMax: Double?, secret: Boolean) -> Unit,
    onUpdateRoomModel: (String?) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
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
    docked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = rememberTheaterObsidianPalette()
    val providerModelsFlow = remember { runCatching { ProviderManager.getInstance().providerModels }.getOrNull() }
    val providerModels = providerModelsFlow?.collectAsState()?.value.orEmpty()
    val activeCast = remember(snapshot.participants) {
        snapshot.participants.filterNot { it.profile().retired }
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
                                InfinitySegment(TheaterInspectorTab.STATE, stringResource(R.string.theater_inspector_tab_state)),
                                InfinitySegment(TheaterInspectorTab.CAST, stringResource(R.string.theater_inspector_tab_cast)),
                                InfinitySegment(TheaterInspectorTab.GRAPH, stringResource(R.string.theater_inspector_tab_graph)),
                                InfinitySegment(TheaterInspectorTab.SETTINGS, stringResource(R.string.theater_inspector_tab_settings)),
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
                            TheaterInspectorTab.STATE -> TheaterStateBoardTab(
                                stateBoard = snapshot.stateBoard,
                                participants = activeCast,
                                isDirectorView = isDirectorView,
                                palette = palette,
                                onAddManualStateField = onAddManualStateField,
                                modifier = Modifier.fillMaxSize(),
                            )
                            TheaterInspectorTab.CAST -> TheaterCastTab(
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
                                onAddCharacter = onAddCharacter,
                                onAddGuestAgent = onAddGuestAgent,
                                modifier = Modifier.fillMaxSize(),
                            )
                            TheaterInspectorTab.GRAPH -> TheaterGraphTab(
                                snapshot = snapshot,
                                backgroundStatus = backgroundStatus,
                                palette = palette,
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

@Composable
private fun TheaterStateBoardTab(
    stateBoard: StoryProjectedStateBoard,
    participants: List<SessionParticipantEntity>,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onAddManualStateField: (ownerId: String?, key: String, label: String, type: String, rawValue: String, meterMax: Double?, secret: Boolean) -> Unit,
    docked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val participantsById = remember(participants) { participants.associateBy { it.id } }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.theater_state_board_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            TheaterTagBadge(
                text = if (isDirectorView) {
                    stringResource(R.string.theater_state_director_badge)
                } else {
                    stringResource(R.string.theater_state_player_badge)
                },
                accent = if (isDirectorView) scheme.primary else domain.warning,
                icon = if (isDirectorView) Icons.Rounded.Shield else Icons.Rounded.Lock,
            )
        }

        val filterScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(filterScroll)
                .horizontalScroll(filterScroll)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityFilterChip(
                selected = selectedFilter == "ALL",
                onClick = { selectedFilter = "ALL" },
                label = { Text(stringResource(R.string.theater_state_filter_all)) },
            )
            InfinityFilterChip(
                selected = selectedFilter == "SCENE",
                onClick = { selectedFilter = "SCENE" },
                label = { Text(stringResource(R.string.theater_state_filter_scene)) },
            )
            stateBoard.cards.forEach { card ->
                val title = participantsById[card.ownerId]?.displayName ?: card.partition.title
                InfinityFilterChip(
                    selected = selectedFilter == card.ownerId,
                    onClick = { selectedFilter = card.ownerId },
                    label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val showShared = selectedFilter == "ALL" || selectedFilter == "SCENE"
            val filteredCards = when (selectedFilter) {
                "ALL" -> stateBoard.cards
                "SCENE" -> emptyList()
                else -> stateBoard.cards.filter { it.ownerId == selectedFilter }
            }

            if (showShared) {
                item(key = "shared-board") {
                    StatePartitionCard(
                        title = stateBoard.shared.title.ifBlank { stringResource(R.string.theater_state_shared_title) },
                        badge = stringResource(R.string.theater_badge_public),
                        accent = scheme.primary,
                        participant = null,
                        partition = stateBoard.shared,
                        isDirectorView = isDirectorView,
                        palette = palette,
                    )
                }
            }

            items(filteredCards, key = { it.id }) { card ->
                val seat = participantsById[card.ownerId]
                val isGm = seat?.kind == "GM"
                StatePartitionCard(
                    title = seat?.displayName ?: card.partition.title,
                    badge = if (isGm) stringResource(R.string.theater_badge_gm) else stringResource(R.string.theater_badge_npc),
                    accent = theaterActorAccent(card.ownerId, isGm = isGm),
                    participant = seat,
                    partition = card.partition,
                    isDirectorView = isDirectorView,
                    palette = palette,
                )
            }

            if (stateBoard.shared.fields.isEmpty() &&
                stateBoard.shared.hiddenFieldCount == 0 &&
                stateBoard.cards.all { it.partition.fields.isEmpty() && it.partition.hiddenFieldCount == 0 }
            ) {
                item(key = "state-empty") {
                    Text(
                        text = stringResource(
                            if (isDirectorView) R.string.theater_state_empty
                            else R.string.theater_state_empty_player,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            if (isDirectorView) {
                item(key = "add-state-btn") {
                    InfinityButton(
                        text = stringResource(R.string.theater_state_add_field),
                        onClick = { showAddDialog = true },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Add,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddManualStateFieldDialog(
            participants = participants,
            onDismiss = { showAddDialog = false },
            onConfirm = { ownerId, key, label, type, value, maxVal, secret ->
                onAddManualStateField(ownerId, key, label, type, value, maxVal, secret)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun StatePartitionCard(
    title: String,
    badge: String,
    accent: Color,
    participant: SessionParticipantEntity?,
    partition: StoryProjectedPartition,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val publicFields = partition.fields.filter { it.acl.visibility == StoryVisibility.PUBLIC }
    val secretFields = partition.fields.filter { it.acl.visibility == StoryVisibility.SECRET }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (participant != null) {
                    TheaterActorAvatar(
                        name = participant.displayName,
                        avatarPath = participant.avatarPath,
                        seed = participant.id,
                        isGm = participant.kind == "GM",
                        size = 26.dp,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TheaterTagBadge(text = badge, accent = accent)
            }

            if (publicFields.isEmpty() && secretFields.isEmpty() && partition.hiddenFieldCount == 0) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            publicFields.forEach { field ->
                ProjectedStateFieldRow(field = field, accent = accent)
            }

            if (isDirectorView && secretFields.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(domain.warning.copy(alpha = 0.10f))
                        .border(0.75.dp, domain.warning.copy(alpha = 0.32f), InfinityShapeTokens.Medium)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(12.dp))
                        Text(
                            text = stringResource(R.string.theater_state_secret_section),
                            style = MaterialTheme.typography.labelSmall,
                            color = domain.warning,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    secretFields.forEach { field ->
                        ProjectedStateFieldRow(field = field, accent = domain.warning)
                    }
                }
            }

            if (partition.hiddenFieldCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(palette.chip)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.theater_state_hidden_count, partition.hiddenFieldCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectedStateFieldRow(field: StoryProjectedField, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    when (field.type) {
        "meter" -> {
            val obj = field.value as? JsonObject
            val cur = obj?.get("current")?.jsonPrimitive?.doubleOrNull ?: 0.0
            val max = (obj?.get("max")?.jsonPrimitive?.doubleOrNull ?: 100.0).coerceAtLeast(1.0)
            val ratio = (cur / max).toFloat().coerceIn(0f, 1f)
            val unit = field.unit.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${formatCompactNumber(cur)} / ${formatCompactNumber(max)}$unit",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityLinearProgressIndicator(
                    progress = { ratio },
                    color = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
            }
        }
        "list" -> {
            val items = (field.value as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(field.label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                val listScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(listScroll)
                        .horizontalScroll(listScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items.forEach { item ->
                        TheaterTagBadge(text = item, accent = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        else -> {
            val valueStr = when (val v = field.value) {
                is JsonPrimitive -> v.contentOrNull.orEmpty()
                else -> v.toString()
            } + field.unit.orEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 120.dp).padding(end = 8.dp),
                )
                Text(
                    text = valueStr,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

private fun formatCompactNumber(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format("%.1f", v)

@Composable
private fun AddManualStateFieldDialog(
    participants: List<SessionParticipantEntity>,
    onDismiss: () -> Unit,
    onConfirm: (ownerId: String?, key: String, label: String, type: String, rawValue: String, meterMax: Double?, secret: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var ownerId by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("text") }
    var rawValue by remember { mutableStateOf("") }
    var maxValue by remember { mutableStateOf("100") }
    var secret by remember { mutableStateOf(false) }

    val typeOptions = listOf(
        "text" to R.string.theater_state_type_text,
        "number" to R.string.theater_state_type_number,
        "meter" to R.string.theater_state_type_meter,
        "list" to R.string.theater_state_type_list,
    )

    InfinityConfirmDialog(
        title = stringResource(R.string.theater_state_add_field),
        message = "",
        confirmText = stringResource(R.string.theater_action_save),
        onConfirm = {
            val trimmedLabel = label.trim()
            if (trimmedLabel.isNotEmpty()) {
                val generatedKey = generateStateFieldKey(trimmedLabel)
                onConfirm(ownerId, generatedKey, trimmedLabel, type, rawValue.trim(), maxValue.toDoubleOrNull(), secret)
            }
        },
        onCancel = onDismiss,
        confirmEnabled = label.isNotBlank(),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.theater_state_owner_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    val ownerScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(ownerScroll)
                            .horizontalScroll(ownerScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfinityFilterChip(
                            selected = ownerId == null,
                            onClick = { ownerId = null },
                            label = { Text(stringResource(R.string.theater_state_filter_scene)) },
                        )
                        participants.forEach { seat ->
                            InfinityFilterChip(
                                selected = ownerId == seat.id,
                                onClick = { ownerId = seat.id },
                                label = { Text(seat.displayName, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.theater_state_type_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    val typeScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(typeScroll)
                            .horizontalScroll(typeScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        typeOptions.forEach { (keyType, labelRes) ->
                            InfinityFilterChip(
                                selected = type == keyType,
                                onClick = { type = keyType },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }
                InfinityTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.theater_state_field_name_label)) },
                    placeholder = { Text(stringResource(R.string.theater_state_field_name_placeholder)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (type == "meter") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityTextField(
                            value = rawValue,
                            onValueChange = { rawValue = it },
                            label = { Text(stringResource(R.string.theater_state_value_label)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityTextField(
                            value = maxValue,
                            onValueChange = { maxValue = it },
                            label = { Text(stringResource(R.string.theater_state_meter_max_label)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    InfinityTextField(
                        value = rawValue,
                        onValueChange = { rawValue = it },
                        label = {
                            Text(
                                stringResource(
                                    if (type == "list") R.string.theater_state_list_value_label
                                    else R.string.theater_state_value_label,
                                ),
                            )
                        },
                        placeholder = if (type == "list") {
                            { Text(stringResource(R.string.theater_state_list_value_placeholder)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.theater_state_secret_section),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.theater_state_secret_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinitySwitch(checked = secret, onCheckedChange = { secret = it })
                }
            }
        },
    )
}

/** 依据用户输入的中文/英文显示名静默生成合规的状态字段内部键，用户无需手填英文 Key。 */
private fun generateStateFieldKey(label: String): String {
    val ascii = label.lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(24)
    if (ascii.length >= 2 && ascii.first().isLetter()) return ascii
    val hash = label.hashCode().toUInt().toString(16).padStart(6, '0').take(8)
    return "field_$hash"
}

@Composable
private fun TheaterCastTab(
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
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    var pickerMode by remember { mutableStateOf<String?>(null) }
    var absentPromptSeat by remember { mutableStateOf<SessionParticipantEntity?>(null) }
    var absentNoteDraft by remember { mutableStateOf("") }

    val presentActors = remember(participants) { participants.filter { it.presence == "PRESENT" } }
    val absentActors = remember(participants) { participants.filter { it.presence != "PRESENT" } }

    val roomModelDisplay = roomModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val theaterModelDisplay = theaterDefaultModels.chatModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityButton(
                text = stringResource(R.string.theater_cast_add_character),
                onClick = { pickerMode = "CHAR" },
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Group,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = stringResource(R.string.theater_cast_add_guest),
                onClick = { pickerMode = "AGENT" },
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.SmartToy,
                modifier = Modifier.weight(1f),
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (presentActors.isNotEmpty()) {
                item(key = "cast-header-present") {
                    Text(
                        text = stringResource(R.string.theater_cast_present_section, presentActors.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                items(presentActors, key = { it.id }) { seat ->
                    TheaterCastActorCard(
                        seat = seat,
                        roomModelDisplay = roomModelDisplay,
                        theaterModelDisplay = theaterModelDisplay,
                        providerModels = providerModels,
                        canMarkAbsent = seat.kind != "GM" && presentActors.size > 1,
                        canRemove = !hasStoryTurns && participants.size > 1 && presentActors.size > 1,
                        palette = palette,
                        onEdit = { onEditSeat(seat.id) },
                        onMarkAbsent = {
                            absentNoteDraft = ""
                            absentPromptSeat = seat
                        },
                        onMarkPresent = { onTogglePresence(seat.id, true, "") },
                        onRemove = { onRemoveParticipant(seat.id) },
                    )
                }
            }

            if (absentActors.isNotEmpty()) {
                item(key = "cast-header-absent") {
                    Text(
                        text = stringResource(R.string.theater_cast_absent_section, absentActors.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = domain.warning,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(absentActors, key = { it.id }) { seat ->
                    TheaterCastActorCard(
                        seat = seat,
                        roomModelDisplay = roomModelDisplay,
                        theaterModelDisplay = theaterModelDisplay,
                        providerModels = providerModels,
                        canMarkAbsent = false,
                        canRemove = !hasStoryTurns && participants.size > 1,
                        palette = palette,
                        onEdit = { onEditSeat(seat.id) },
                        onMarkAbsent = {},
                        onMarkPresent = { onTogglePresence(seat.id, true, "") },
                        onRemove = { onRemoveParticipant(seat.id) },
                    )
                }
            }

            if (hasStoryTurns) {
                item(key = "cast-started-hint") {
                    Text(
                        text = stringResource(R.string.theater_cast_started_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                }
            } else {
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    // Add Character or Guest Agent Sheet (compact 460dp grouped picker)
    TheaterCompactOptionSheet(
        show = pickerMode != null,
        onDismiss = { pickerMode = null },
        title = if (pickerMode == "CHAR") {
            stringResource(R.string.theater_cast_add_character)
        } else {
            stringResource(R.string.theater_cast_add_guest)
        },
        centeredMaxWidth = 460.dp,
    ) {
        if (pickerMode == "CHAR") {
            if (libraryCharacters.isEmpty()) {
                Text(
                    text = stringResource(R.string.theater_empty_characters_desc),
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
                                pickerMode = null
                            },
                        )
                    }
                }
            }
        } else if (pickerMode == "AGENT") {
            BettboxListGroup {
                dailyAgents.forEachIndexed { idx, agent ->
                    if (idx > 0) InfinityGroupDivider()
                    TheaterPickerOptionRow(
                        label = agent.name,
                        subtitle = agent.description.takeIf(String::isNotBlank),
                        leadingIcon = Icons.Rounded.SmartToy,
                        onClick = {
                            onAddGuestAgent(agent)
                            pickerMode = null
                        },
                    )
                }
            }
        }
    }

    val seatToMarkAbsent = absentPromptSeat
    if (seatToMarkAbsent != null) {
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_cast_absence_dialog_title, seatToMarkAbsent.displayName),
            message = stringResource(R.string.theater_cast_absence_dialog_message),
            confirmText = stringResource(R.string.theater_cast_set_absent),
            onConfirm = {
                onTogglePresence(seatToMarkAbsent.id, false, absentNoteDraft.trim())
                absentPromptSeat = null
            },
            onCancel = { absentPromptSeat = null },
            content = {
                InfinityTextField(
                    value = absentNoteDraft,
                    onValueChange = { absentNoteDraft = it.take(160) },
                    label = { Text(stringResource(R.string.theater_seat_absence_note_label)) },
                    placeholder = { Text(stringResource(R.string.theater_seat_absence_note_placeholder)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }
}

@Composable
private fun TheaterCastActorCard(
    seat: SessionParticipantEntity,
    roomModelDisplay: String?,
    theaterModelDisplay: String?,
    providerModels: List<ModelInfo>,
    canMarkAbsent: Boolean,
    canRemove: Boolean,
    palette: TheaterObsidianPalette,
    onEdit: () -> Unit,
    onMarkAbsent: () -> Unit,
    onMarkPresent: () -> Unit,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val profile = remember(seat.characterSnapshotJson) { seat.profile() }
    val isGm = seat.kind == "GM"
    val isAbsent = seat.presence != "PRESENT"
    val seatModelDisplay = seat.modelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    val modelBadgeText = when {
        seatModelDisplay != null -> stringResource(R.string.theater_seat_model_override_badge, seatModelDisplay)
        roomModelDisplay != null -> stringResource(R.string.theater_follow_room_model, roomModelDisplay)
        theaterModelDisplay != null -> stringResource(R.string.theater_follow_theater_model_badge, theaterModelDisplay)
        else -> stringResource(R.string.theater_follow_room_model_plain)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isAbsent) 0.86f else 1f)
            .clickable(role = Role.Button, onClick = onEdit),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, if (isAbsent) domain.warning.copy(alpha = 0.42f) else palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TheaterActorAvatar(
                    name = seat.displayName,
                    avatarPath = seat.avatarPath,
                    avatarColor = profile.avatarColor,
                    seed = seat.id,
                    isGm = isGm,
                    size = 34.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                            text = when {
                                isAbsent -> stringResource(R.string.theater_cast_absent_short)
                                isGm -> stringResource(R.string.theater_badge_gm)
                                else -> stringResource(R.string.theater_badge_npc)
                            },
                            accent = when {
                                isAbsent -> domain.warning
                                isGm -> scheme.primary
                                else -> theaterActorAccent(seat.id, profile.avatarColor, isGm = false)
                            },
                        )
                    }
                    TheaterTagBadge(
                        text = modelBadgeText,
                        accent = if (seatModelDisplay != null) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                InfinityIconButton(
                    onClick = onEdit,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = if (isGm) {
                        stringResource(R.string.theater_cast_edit_host_cd)
                    } else {
                        stringResource(R.string.theater_cast_edit_seat_cd, seat.displayName)
                    },
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (isAbsent && profile.absenceNote.isNotBlank()) {
                val noteLine = if (profile.absenceUpdatedBy == "GM") {
                    stringResource(R.string.theater_cast_absence_note_gm_line, profile.absenceNote)
                } else {
                    stringResource(R.string.theater_cast_absence_note_line, profile.absenceNote)
                }
                Text(
                    text = noteLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = domain.warning,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!isGm) {
                    InfinityButton(
                        text = if (isAbsent) {
                            stringResource(R.string.theater_cast_set_present)
                        } else {
                            stringResource(R.string.theater_cast_set_absent)
                        },
                        onClick = if (isAbsent) onMarkPresent else onMarkAbsent,
                        enabled = isAbsent || canMarkAbsent,
                        variant = if (isAbsent) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Subtle,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        modifier = Modifier.weight(1f),
                    )
                }
                InfinityButton(
                    text = stringResource(
                        if (isGm) R.string.theater_cast_edit_host_btn
                        else R.string.theater_cast_edit_seat_btn,
                    ),
                    onClick = onEdit,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
                if (canRemove) {
                    InfinityButton(
                        text = stringResource(R.string.theater_cast_remove),
                        onClick = onRemove,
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
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.applicationContext as InfinityApplication
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val avatarStore = remember(app) { StoryAvatarStore(File(app.filesDir, "avatars")) }
    val profile = remember(seat.id, seat.characterSnapshotJson) { seat.profile() }
    val manifest = remember(seat.id, seat.characterSnapshotJson) { seat.effectivePortraitManifest() }
    val initialOverride = remember(seat.id, seat.characterSnapshotJson) { seat.roomPortraitOverride() }
    val initialOverrideLabel = remember(seat.id, seat.characterSnapshotJson) { seat.roomPortraitOverrideLabel().orEmpty() }
    val isGm = seat.kind == "GM"
    val libraryAvatarPath by produceState<String?>(initialValue = null, seat.characterCardId) {
        value = seat.characterCardId?.let { cardId ->
            withContext(Dispatchers.IO) {
                runCatching { app.storyCatalogRepository.getCharacter(cardId)?.avatarPath }.getOrNull()
            }
        }
    }

    var displayName by remember(seat.id) { mutableStateOf(seat.displayName) }
    var isPresent by remember(seat.id) { mutableStateOf(seat.presence == "PRESENT") }
    var absenceNote by remember(seat.id) { mutableStateOf(profile.absenceNote) }
    var avatarPath by remember(seat.id) { mutableStateOf(seat.avatarPath) }
    var avatarDirty by remember(seat.id) { mutableStateOf(false) }
    val stagedAvatars = remember(seat.id) { mutableStateListOf<String>() }
    var portraitOverride by remember(seat.id) { mutableStateOf<StoryPortraitAsset?>(initialOverride) }
    var portraitOverrideLabel by remember(seat.id) { mutableStateOf(initialOverrideLabel) }
    var portraitOverrideDirty by remember(seat.id) { mutableStateOf(false) }
    var importingPortrait by remember(seat.id) { mutableStateOf(false) }
    var showPortraitLightbox by remember(seat.id) { mutableStateOf(false) }
    val stagedPortraits = remember(seat.id) { mutableStateListOf<StoryPortraitAsset>() }
    var modelId by remember(seat.id) { mutableStateOf(seat.modelId) }
    var speechModelId by remember(seat.id) { mutableStateOf(seat.speechModelId) }
    var voiceId by remember(seat.id) { mutableStateOf(seat.voiceId.orEmpty()) }
    var description by remember(seat.id) { mutableStateOf(profile.description) }
    var personality by remember(seat.id) { mutableStateOf(profile.personality) }
    var scenario by remember(seat.id) { mutableStateOf(profile.scenario) }
    var systemPrompt by remember(seat.id) { mutableStateOf(seat.promptOverride ?: profile.systemPrompt) }
    var postHistory by remember(seat.id) { mutableStateOf(profile.postHistoryInstructions) }
    var secretNotes by remember(seat.id) { mutableStateOf(seat.secretNotes) }
    var writeBackToLibrary by remember(seat.id) { mutableStateOf(false) }

    val saveCroppedAvatar: (Uri) -> Unit = { croppedUri ->
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(croppedUri)?.use { it.readBytes() }
                        ?: error("无法读取裁切后的头像")
                    avatarStore.saveImage(bytes)
                }
            }.onSuccess { savedPath ->
                AvatarCropFiles.deleteIfOwned(context.cacheDir, croppedUri)
                stagedAvatars += savedPath
                avatarPath = savedPath
                avatarDirty = true
            }.onFailure { err ->
                AvatarCropFiles.deleteIfOwned(context.cacheDir, croppedUri)
                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
            }
        }
    }

    val avatarCropLauncher = rememberAvatarCropLauncher(
        onCropped = saveCroppedAvatar,
        onFailure = {
            notice?.show(InfinityNoticeSeverity.ERROR, resources.getString(R.string.avatar_editor_replace_failed))
        },
    )

    val avatarFromPortraitCropLauncher = rememberAvatarCropFromUriLauncher(
        onCropped = saveCroppedAvatar,
        onFailure = {
            notice?.show(InfinityNoticeSeverity.ERROR, resources.getString(R.string.avatar_editor_replace_failed))
        },
    )

    val portraitCropLauncher = rememberTheaterPortraitCropLauncher(
        onImported = { imported ->
            stagedPortraits += imported
            portraitOverride = imported
            portraitOverrideDirty = true
        },
        onError = { err ->
            notice?.show(InfinityNoticeSeverity.ERROR, err)
        },
    )

    val discardStagedAndBack: () -> Unit = {
        val toClean = stagedPortraits.toList()
        stagedPortraits.clear()
        val avatarsToClean = stagedAvatars.toList()
        stagedAvatars.clear()
        if (toClean.isNotEmpty() || avatarsToClean.isNotEmpty()) {
            scope.launch {
                toClean.forEach { runCatching { app.storyCatalogRepository.discardUnreferencedPortrait(it) } }
                avatarsToClean.forEach { runCatching { app.storyCatalogRepository.discardUnreferencedAvatar(it) } }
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
    val defaultChatLabel = when {
        roomModelDisplay != null -> stringResource(R.string.theater_follow_room_model, roomModelDisplay)
        theaterChatDisplay != null -> stringResource(R.string.theater_follow_theater_model_badge, theaterChatDisplay)
        else -> stringResource(R.string.theater_follow_room_model_plain)
    }
    val seatChatValue = modelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: defaultChatLabel
    val seatSpeechValue = speechModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: stringResource(R.string.theater_field_speech_default)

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
                .then(if (docked) Modifier.heightIn(min = 64.dp) else Modifier)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InfinityIconButton(
                onClick = discardStagedAndBack,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(R.string.theater_seat_editor_back_cd),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (isGm) R.string.theater_host_editor_title else R.string.theater_seat_editor_title,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                InfinityMetaLine(
                    segments = listOf(
                        if (isGm) stringResource(R.string.theater_host_display_name) else seat.displayName,
                        stringResource(if (isGm) R.string.theater_badge_gm else R.string.theater_badge_npc),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        HorizontalDivider(color = palette.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.theater_seat_presence_section),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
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
                            text = stringResource(R.string.theater_seat_gm_always_present),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(true, stringResource(R.string.theater_cast_present)),
                        InfinitySegment(false, stringResource(R.string.theater_cast_absent_short)),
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
                        label = { Text(stringResource(R.string.theater_seat_absence_note_label)) },
                        placeholder = { Text(stringResource(R.string.theater_seat_absence_note_placeholder)) },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 角色头像与房内临时立绘（非主持人席位）
            if (!isGm) {
                val previewAsset = portraitOverride ?: manifest.default ?: manifest.expressions.values.firstOrNull()
                val exprCount = manifest.configuredExpressionMoods().size
                val isRoomAvatarOverride = !avatarPath.isNullOrBlank() &&
                    !libraryAvatarPath.isNullOrBlank() &&
                    avatarPath != libraryAvatarPath

                Text(
                    text = stringResource(R.string.theater_seat_avatar_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                when {
                                    isRoomAvatarOverride -> {
                                        TheaterTagBadge(
                                            text = stringResource(R.string.theater_seat_avatar_override_badge),
                                            accent = domain.warning,
                                        )
                                    }
                                    !avatarPath.isNullOrBlank() -> {
                                        TheaterTagBadge(
                                            text = stringResource(R.string.theater_seat_avatar_set_badge),
                                            accent = scheme.primary,
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = stringResource(R.string.theater_seat_avatar_none),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.theater_seat_avatar_hint),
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
                            if (previewAsset != null) {
                                val portraitImageSource = previewAsset.posterPath ?: previewAsset.path
                                InfinityButton(
                                    text = stringResource(R.string.theater_portrait_avatar_from_portrait),
                                    onClick = {
                                        val file = File(portraitImageSource)
                                        if (file.isFile) {
                                            avatarFromPortraitCropLauncher.launch(Uri.fromFile(file))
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
                                        R.string.theater_portrait_avatar_change
                                    } else {
                                        R.string.theater_portrait_avatar_choose_new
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
                                    contentDescription = stringResource(R.string.theater_portrait_avatar_clear),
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

                Text(
                    text = stringResource(R.string.theater_seat_portrait_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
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
                            val thumbShape = RoundedCornerShape(10.dp)
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(82.dp)
                                    .clip(thumbShape)
                                    .background(palette.chip)
                                    .border(0.85.dp, palette.hairline, thumbShape)
                                    .clickable(enabled = previewAsset != null, role = Role.Button) {
                                        showPortraitLightbox = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (previewAsset != null) {
                                    TheaterPortraitMediaSurface(
                                        asset = previewAsset,
                                        contentDescription = seat.displayName,
                                        playMotion = false,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Portrait,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                when {
                                    portraitOverride != null -> {
                                        TheaterTagBadge(
                                            text = stringResource(
                                                if (portraitOverride!!.isDynamicMotion()) {
                                                    R.string.theater_seat_portrait_override_badge_dynamic
                                                } else {
                                                    R.string.theater_seat_portrait_override_badge
                                                },
                                            ),
                                            accent = domain.warning,
                                        )
                                        if (portraitOverrideLabel.isNotBlank()) {
                                            Text(
                                                text = portraitOverrideLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    previewAsset != null -> {
                                        TheaterTagBadge(
                                            text = stringResource(R.string.theater_seat_portrait_default_badge),
                                            accent = scheme.primary,
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = stringResource(R.string.theater_seat_portrait_none),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (exprCount > 0) {
                                    Text(
                                        text = stringResource(R.string.theater_seat_portrait_inherit_expr, exprCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (portraitOverride != null) {
                            InfinityTextField(
                                value = portraitOverrideLabel,
                                onValueChange = {
                                    portraitOverrideLabel = it.take(40)
                                    portraitOverrideDirty = true
                                },
                                label = { Text(stringResource(R.string.theater_seat_portrait_label_field)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfinityButton(
                                text = stringResource(R.string.theater_seat_portrait_swap),
                                onClick = { portraitCropLauncher.launch() },
                                enabled = !importingPortrait,
                                variant = InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Image,
                                modifier = Modifier.weight(1f),
                            )
                            if (portraitOverride != null) {
                                InfinityButton(
                                    text = stringResource(R.string.theater_seat_portrait_restore),
                                    onClick = {
                                        portraitOverride = null
                                        portraitOverrideLabel = ""
                                        portraitOverrideDirty = true
                                    },
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Refresh,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.theater_seat_model_section),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            BettboxListGroup {
                TheaterSelectRow(
                    icon = Icons.Rounded.SmartToy,
                    title = stringResource(R.string.theater_seat_chat_model),
                    value = seatChatValue,
                    onClick = { showChatModelPicker = true },
                )
                InfinityGroupDivider()
                TheaterSelectRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = stringResource(R.string.theater_seat_speech_model),
                    value = seatSpeechValue,
                    onClick = { showSpeechModelPicker = true },
                )
            }
            InfinityTextField(
                value = voiceId,
                onValueChange = { voiceId = it },
                label = { Text(stringResource(R.string.theater_field_voice_id)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!isGm) {
                Text(
                    text = stringResource(R.string.theater_seat_persona_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                InfinityTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(stringResource(R.string.theater_seat_display_name)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.theater_seat_profile_changes)) },
                    minLines = 2,
                    maxLines = 4,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = personality,
                    onValueChange = { personality = it },
                    label = { Text(stringResource(R.string.theater_field_personality)) },
                    minLines = 2,
                    maxLines = 4,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = scenario,
                    onValueChange = { scenario = it },
                    label = { Text(stringResource(R.string.theater_field_scenario)) },
                    minLines = 2,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isDirectorView) {
                    InfinityTextField(
                        value = systemPrompt,
                        onValueChange = { systemPrompt = it },
                        label = { Text(stringResource(R.string.theater_field_system_prompt)) },
                        minLines = 2,
                        maxLines = 4,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = postHistory,
                        onValueChange = { postHistory = it },
                        label = { Text(stringResource(R.string.theater_field_post_history)) },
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
                                    text = stringResource(R.string.theater_seat_secret_director_label),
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
                                    text = stringResource(R.string.theater_seat_writeback_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.theater_seat_writeback_avatar_desc),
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
                    if (isGm) R.string.theater_host_save_btn else R.string.theater_seat_save_btn,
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
                            personality = personality,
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
                            roomPortraitOverride = portraitOverride,
                            roomPortraitOverrideLabel = portraitOverrideLabel.trim().takeIf(String::isNotBlank),
                            updateRoomPortraitOverride = portraitOverrideDirty,
                            avatarPath = avatarPath,
                            updateAvatarPath = avatarDirty,
                        )
                    }
                    val unusedStaged = stagedPortraits.filter { it != portraitOverride }
                    stagedPortraits.clear()
                    val unusedAvatars = stagedAvatars.filter { it != avatarPath }
                    stagedAvatars.clear()
                    if (unusedStaged.isNotEmpty() || unusedAvatars.isNotEmpty()) {
                        scope.launch {
                            unusedStaged.forEach { runCatching { app.storyCatalogRepository.discardUnreferencedPortrait(it) } }
                            unusedAvatars.forEach { runCatching { app.storyCatalogRepository.discardUnreferencedAvatar(it) } }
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
        title = stringResource(R.string.theater_seat_chat_model),
        defaultLabel = defaultChatLabel,
        selectedModelId = modelId,
        models = chatModels,
        onSelect = { modelId = it },
        onDismiss = { showChatModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showSpeechModelPicker,
        title = stringResource(R.string.theater_seat_speech_model),
        defaultLabel = stringResource(R.string.theater_field_speech_default),
        selectedModelId = speechModelId,
        models = speechModels,
        onSelect = { speechModelId = it },
        onDismiss = { showSpeechModelPicker = false },
    )

    if (showPortraitLightbox && !isGm) {
        TheaterPortraitLightbox(
            actorName = displayName.ifBlank { seat.displayName },
            subtitle = null,
            avatarPath = seat.avatarPath,
            actorSeed = seat.id,
            actorColor = profile.avatarColor,
            isGm = isGm,
            manifest = manifest,
            roomOverride = portraitOverride,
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
    onTogglePerspective: () -> Unit = {},
    onRequestUnlock: () -> Unit = {},
    onUpdateRoomModel: (String?) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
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
    val followTheaterLabel = if (theaterDefaultChatName != null) {
        stringResource(R.string.theater_follow_theater_chat_model_named, theaterDefaultChatName)
    } else {
        stringResource(R.string.theater_follow_theater_chat_model)
    }
    val roomModelLabel = snapshot.session.modelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: followTheaterLabel
    val followRoomLabel = stringResource(R.string.theater_follow_room_model, roomModelLabel)
    val narratorModelLabel = config.narratorModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: followRoomLabel

    var showRoomModelPicker by remember { mutableStateOf(false) }
    var showNarratorModelPicker by remember { mutableStateOf(false) }
    var showRoomPortraitModePicker by remember { mutableStateOf(false) }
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

    val lorebooksBringIntoView = remember { BringIntoViewRequester() }
    val externalBringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(settingsSectionTarget, settingsSectionNonce) {
        if (settingsSectionNonce <= 0) return@LaunchedEffect
        when (settingsSectionTarget) {
            TheaterSettingsSectionTarget.LOREBOOKS -> lorebooksBringIntoView.bringIntoView()
            TheaterSettingsSectionTarget.EXTERNAL_KNOWLEDGE -> externalBringIntoView.bringIntoView()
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 0. 阅读视角（从输入浮岛迁入房间设置，低频设置更克制）
        Text(
            text = stringResource(R.string.theater_settings_perspective_section),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(StoryPerspective.PLAYER, stringResource(R.string.theater_badge_player)),
                InfinitySegment(StoryPerspective.DIRECTOR, stringResource(R.string.theater_badge_director)),
            ),
            selected = if (isDirectorView) StoryPerspective.DIRECTOR else StoryPerspective.PLAYER,
            onSelect = { chosen ->
                val wantDirector = chosen == StoryPerspective.DIRECTOR
                if (wantDirector != isDirectorView) {
                    onTogglePerspective()
                }
            },
            fillWidth = true,
            compact = true,
        )
        if (isSpoilerLocked && !isDirectorView) {
            InfinityButton(
                text = stringResource(R.string.theater_menu_conclude_unlock),
                onClick = onRequestUnlock,
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.LockOpen,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // 0.25 剧本大纲
        Text(
            text = stringResource(R.string.theater_room_scenario_section),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        val hasGmSecret = isDirectorView && (
            scenario.hiddenTruth.isNotBlank() ||
                scenario.worldTimeline.isNotBlank() ||
                scenario.privateObjective.isNotBlank()
            )
        val scenarioTitle = scenario.currentAct.ifBlank { stringResource(R.string.theater_room_scenario_empty_title) }
        val scenarioPreview = scenario.publicObjective
            .ifBlank { scenario.premise }
            .ifBlank { stringResource(R.string.theater_room_scenario_empty_desc) }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Large,
            color = palette.card,
            border = BorderStroke(
                0.75.dp,
                if (hasGmSecret) domain.warning.copy(alpha = 0.42f) else palette.hairline,
            ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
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
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasGmSecret) {
                        TheaterTagBadge(
                            text = stringResource(R.string.theater_room_scenario_has_secret),
                            accent = domain.warning,
                            icon = Icons.Rounded.Lock,
                        )
                    }
                }
                Text(
                    text = scenarioPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                InfinityButton(
                    text = stringResource(
                        if (isDirectorView) R.string.theater_room_scenario_edit_btn
                        else R.string.theater_room_scenario_edit_public_btn,
                    ),
                    onClick = { showScenarioEditor = true },
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Edit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 0.5 记忆、RAG 与自动压缩（取消 4K/16K/40K 强控，统一 RAG 召回条数与模型窗口占比自动压缩）
        Text(
            text = stringResource(R.string.theater_settings_memory_section_v3),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        val ragTopK = config.ragTopK.coerceIn(0, 20)
        val thresholdPct = (config.autoCompactionThreshold * 100.0).roundToInt().coerceIn(50, 95)
        val keepRecent = config.keepRecentMessages.coerceIn(6, 30)
        BettboxListGroup {
            InfinityStepperSetting(
                title = stringResource(R.string.theater_settings_rag_top_k_title),
                description = stringResource(R.string.theater_settings_rag_top_k_desc),
                value = if (ragTopK == 0) {
                    stringResource(R.string.theater_settings_count_off)
                } else {
                    stringResource(R.string.theater_settings_count_items, ragTopK)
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
                title = stringResource(R.string.theater_settings_compaction_threshold_title),
                description = stringResource(R.string.theater_settings_compaction_threshold_desc),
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
                title = stringResource(R.string.theater_settings_keep_recent_title),
                description = stringResource(R.string.theater_settings_keep_recent_desc),
                value = stringResource(R.string.theater_settings_count_items, keepRecent),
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
                title = stringResource(R.string.theater_toggle_rag_title),
                subtitle = stringResource(R.string.theater_toggle_rag_desc),
                checked = config.ragEnabled,
                onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(ragEnabled = it)) },
            )
            InfinityGroupDivider()
            TheaterRoomConfigSwitchRow(
                title = stringResource(R.string.theater_toggle_graph_title),
                subtitle = stringResource(R.string.theater_toggle_graph_desc),
                checked = config.graphEnabled,
                onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(graphEnabled = it)) },
            )
            InfinityGroupDivider()
            TheaterRoomConfigSwitchRow(
                title = stringResource(R.string.theater_toggle_choices_title),
                subtitle = stringResource(R.string.theater_toggle_choices_desc),
                checked = config.quickChoicesEnabled,
                onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(quickChoicesEnabled = it)) },
            )
            InfinityGroupDivider()
            TheaterRoomConfigSwitchRow(
                title = stringResource(R.string.theater_toggle_presence_iso_title),
                subtitle = stringResource(R.string.theater_toggle_presence_iso_desc),
                checked = config.presenceIsolationEnabled,
                onCheckedChange = { onUpdateRoomConfig(TheaterRoomConfigPatch(presenceIsolationEnabled = it)) },
            )
        }

        // 0.65 发言篇幅引导（软约束，宽范围滑块，角色与旁白独立可配）
        Text(
            text = stringResource(R.string.theater_settings_word_target_section),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        BettboxListGroup {
            TheaterWordTargetSliderRow(
                title = stringResource(R.string.theater_settings_char_word_target),
                savedValue = config.characterWordTarget,
                maxWords = 2000,
                stepWords = 50,
                onCommit = { target ->
                    onUpdateRoomConfig(TheaterRoomConfigPatch(characterWordTarget = target))
                },
            )
            InfinityGroupDivider()
            TheaterWordTargetSliderRow(
                title = stringResource(R.string.theater_settings_narrator_word_target),
                savedValue = config.narratorWordTarget,
                maxWords = 3000,
                stepWords = 100,
                onCommit = { target ->
                    onUpdateRoomConfig(TheaterRoomConfigPatch(narratorWordTarget = target))
                },
            )
        }

        // 0.75 Phase B: Read-Only External Library & Canon Mounts
        Box(modifier = Modifier.bringIntoViewRequester(externalBringIntoView)) {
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

        // 1. 模型与立绘（含内置旁白独立模型）
        Text(
            text = stringResource(R.string.theater_room_model_section),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        val roomPortraitOverride = room.portraitDisplayModeOverride()
        val roomPortraitValue = if (roomPortraitOverride != null) {
            stringResource(storyPortraitModeLabelRes(roomPortraitOverride))
        } else {
            stringResource(
                R.string.theater_portrait_mode_follow_default,
                stringResource(storyPortraitModeLabelRes(theaterDefaultModels.portraitDisplayMode)),
            )
        }
        BettboxListGroup {
            TheaterSelectRow(
                icon = Icons.Rounded.SmartToy,
                title = stringResource(R.string.theater_room_chat_model),
                value = roomModelLabel,
                onClick = { showRoomModelPicker = true },
            )
            InfinityGroupDivider()
            TheaterSelectRow(
                icon = Icons.Rounded.Campaign,
                title = stringResource(R.string.theater_settings_narrator_model),
                value = narratorModelLabel,
                onClick = { showNarratorModelPicker = true },
            )
            InfinityGroupDivider()
            TheaterSelectRow(
                icon = storyPortraitModeIcon(snapshot.effectivePortraitDisplayMode),
                title = stringResource(R.string.theater_room_portrait_mode),
                value = roomPortraitValue,
                onClick = { showRoomPortraitModePicker = true },
            )
        }

        // 2. Bound Lorebooks
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(lorebooksBringIntoView),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.theater_room_lorebooks_section, snapshot.lorebookInfos.size),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            InfinityButton(
                text = stringResource(R.string.theater_room_lorebooks_bind),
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
                    text = stringResource(R.string.theater_room_lorebooks_empty),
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

        // 3. In-room Player Persona (switch + inline hot-edit)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.theater_room_player_persona_section),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            InfinityButton(
                text = stringResource(R.string.theater_room_player_persona_switch),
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
                            if (editingPersonaInline) R.string.theater_room_player_persona_collapse
                            else R.string.theater_room_player_persona_edit,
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
                            label = { Text(stringResource(R.string.theater_room_player_name_label)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = playerDescDraft,
                            onValueChange = { playerDescDraft = it },
                            label = { Text(stringResource(R.string.theater_room_player_desc_label)) },
                            minLines = 2,
                            maxLines = 4,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (isDirectorView) {
                            InfinityTextField(
                                value = playerSecretDraft,
                                onValueChange = { playerSecretDraft = it },
                                label = { Text(stringResource(R.string.theater_seat_secret_director_label)) },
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
                                    text = stringResource(R.string.theater_room_player_writeback),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinitySwitch(checked = writeBackPersona, onCheckedChange = { writeBackPersona = it })
                            }
                        }
                        InfinityButton(
                            text = stringResource(R.string.theater_room_player_apply),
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

        // 4. Scheduling & Rules
        Text(
            text = stringResource(R.string.theater_room_pacing_section),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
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
                        text = stringResource(R.string.theater_max_auto_replies_label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityInlineStepper(
                    title = stringResource(R.string.theater_max_auto_replies_label),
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
                title = stringResource(R.string.theater_allow_backstage_title),
                subtitle = stringResource(R.string.theater_allow_backstage_desc),
                checked = room.allowBackstageActions,
                onCheckedChange = { onUpdateRoomSettings(null, null, it, null) },
            )
            InfinityGroupDivider()
            TheaterRoomConfigSwitchRow(
                title = stringResource(R.string.theater_allow_self_state_title),
                subtitle = stringResource(R.string.theater_allow_self_state_desc),
                checked = room.allowSelfStateWrite,
                onCheckedChange = { onUpdateRoomSettings(null, null, null, it) },
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    TheaterModelPickerSheet(
        show = showRoomModelPicker,
        title = stringResource(R.string.theater_room_chat_model),
        defaultLabel = followTheaterLabel,
        selectedModelId = snapshot.session.modelId,
        models = chatModels,
        onSelect = onUpdateRoomModel,
        onDismiss = { showRoomModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showNarratorModelPicker,
        title = stringResource(R.string.theater_settings_narrator_model),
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

    TheaterCompactOptionSheet(
        show = showLorebookPicker,
        onDismiss = { showLorebookPicker = false },
        title = stringResource(R.string.theater_room_lorebooks_bind),
        centeredMaxWidth = 460.dp,
    ) {
        if (availableLorebooks.isEmpty()) {
            Text(
                text = stringResource(R.string.theater_no_available_lorebooks),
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
                        subtitle = book.description.ifBlank { stringResource(R.string.theater_lorebook_meta, book.scanDepth) },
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
        title = stringResource(R.string.theater_room_player_persona_switch),
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            TheaterPickerOptionRow(
                label = stringResource(R.string.theater_player_persona_default),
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

    TheaterPortraitModePickerSheet(
        show = showRoomPortraitModePicker,
        title = stringResource(R.string.theater_room_portrait_mode),
        selectedMode = room.portraitDisplayModeOverride(),
        followDefaultMode = theaterDefaultModels.portraitDisplayMode,
        onSelect = onUpdateRoomPortraitMode,
        onDismiss = { showRoomPortraitModePicker = false },
    )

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

    cutoffPickerTarget?.let { (collectionId, currentDocId) ->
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
private fun TheaterWordTargetSliderRow(
    title: String,
    savedValue: Int,
    maxWords: Int,
    stepWords: Int,
    onCommit: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var draft by remember(savedValue) { mutableIntStateOf(savedValue.coerceIn(0, maxWords)) }
    val valueText = if (draft <= 0) {
        stringResource(R.string.theater_settings_word_target_unlimited)
    } else {
        stringResource(R.string.theater_settings_word_target_approx, draft)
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
                text = stringResource(R.string.theater_settings_word_target_unlimited),
                style = InfinityTypography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = stringResource(R.string.theater_settings_word_target_max, maxWords),
                style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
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
                R.string.theater_lore_sem_running,
                info.indexedEntryCount,
                info.entryCount,
            )
            StoryBackgroundStageState.SUCCESS -> stringResource(
                R.string.theater_lore_sem_ready,
                info.indexedEntryCount,
                info.entryCount,
            )
            StoryBackgroundStageState.UNCONFIGURED -> stringResource(R.string.theater_lore_sem_unconfigured)
            StoryBackgroundStageState.FAILED -> info.semanticError?.takeIf(String::isNotBlank)
                ?: stringResource(R.string.theater_lore_sem_failed)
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
                        stringResource(R.string.theater_room_lorebook_entries_count, info.entryCount),
                        if (info.sourceExists) {
                            stringResource(R.string.theater_room_lorebook_snapshot_rev, info.bindingRevision)
                        } else {
                            stringResource(R.string.theater_room_lorebook_source_removed)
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
            contentDescription = stringResource(R.string.theater_room_lorebook_refresh_cd),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        InfinityIconButton(
            onClick = onUnbind,
            size = InfinityIconButtonSize.Compact,
            contentDescription = stringResource(R.string.theater_room_lorebook_unbind_cd),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TheaterGraphTab(
    snapshot: StoryRoomSnapshot,
    backgroundStatus: StoryRoomBackgroundStatus,
    palette: TheaterObsidianPalette,
    onOpenSettings: () -> Unit,
    onRetryBackgroundTasks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val graph = snapshot.graph
    val config = snapshot.roomConfig
    val summary = snapshot.activeSummary
    var summaryExpanded by remember(summary?.text) { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!config.graphEnabled) {
            item(key = "graph-disabled") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Hub, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.theater_graph_disabled_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.theater_graph_disabled_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        InfinityButton(
                            text = stringResource(R.string.theater_graph_go_settings),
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
                    StoryBackgroundStageState.RUNNING -> stringResource(R.string.theater_graph_sync_running_title)
                    StoryBackgroundStageState.FAILED -> stringResource(R.string.theater_graph_sync_failed_title)
                    StoryBackgroundStageState.UNCONFIGURED -> stringResource(R.string.theater_graph_sync_unconfigured_title)
                    StoryBackgroundStageState.SUCCESS -> stringResource(R.string.theater_graph_sync_ok_title)
                    StoryBackgroundStageState.IDLE -> if (graph.edges.isNotEmpty()) {
                        stringResource(R.string.theater_graph_sync_ok_title)
                    } else {
                        stringResource(R.string.theater_graph_sync_idle_title)
                    }
                }
                val subtitle = when {
                    stage.state == StoryBackgroundStageState.FAILED && !stage.lastError.isNullOrBlank() -> stage.lastError
                    config.ragEnabled && backgroundStatus.memoryEmbedding.totalCount > 0 -> stringResource(
                        R.string.theater_graph_sync_counts_with_mem,
                        graph.nodes.size,
                        graph.edges.size,
                        "${backgroundStatus.memoryEmbedding.completedCount}/${backgroundStatus.memoryEmbedding.totalCount}",
                    )
                    else -> stringResource(R.string.theater_graph_sync_counts, graph.nodes.size, graph.edges.size)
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
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Summarize, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                            Text(
                                text = stringResource(R.string.theater_summary_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TheaterTagBadge(
                                text = stringResource(R.string.theater_summary_covered_turns, summary.coveredMessageIds.size),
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
                                    if (summaryExpanded) R.string.theater_summary_collapse else R.string.theater_summary_expand,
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
                        text = stringResource(R.string.theater_graph_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                if (graph.nodes.isNotEmpty()) {
                    item(key = "graph-entities-title") {
                        Text(
                            text = stringResource(R.string.theater_graph_entities_section),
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
                                TheaterTagBadge(text = node.name, accent = theaterActorAccent(node.name))
                            }
                        }
                    }
                }
                if (graph.edges.isNotEmpty()) {
                    item(key = "graph-edges-title") {
                        Text(
                            text = stringResource(R.string.theater_graph_edges_section),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    item(key = "graph-edges-group") {
                        BettboxListGroup {
                            graph.edges.forEachIndexed { idx, edge ->
                                if (idx > 0) InfinityGroupDivider()
                                InfinityScrollingLine(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Text(
                                        text = "${edge.source} → ${edge.relation} → ${edge.target}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
