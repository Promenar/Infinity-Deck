package com.promenar.infinity.ui.story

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.promenar.infinity.data.story.catalog.StorySceneAssetDraft
import com.promenar.infinity.data.story.catalog.StorySceneAssetPatch
import com.promenar.infinity.data.story.catalog.StorySceneViewSlot
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.storage.LorebookEntity
import com.promenar.infinity.data.story.storage.StorySceneAssetEntity
import com.promenar.infinity.data.story.studio.TheaterAssetGenerationRequest
import com.promenar.infinity.data.story.studio.TheaterAssetGenerationTarget
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_cd_back
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.resources.theater_asset_extend_view
import com.promenar.infinity.resources.theater_asset_import_local
import com.promenar.infinity.resources.theater_asset_menu_open_studio
import com.promenar.infinity.resources.theater_asset_menu_redraw_scene
import com.promenar.infinity.resources.theater_asset_menu_replace_local
import com.promenar.infinity.resources.theater_asset_refine_close_cd
import com.promenar.infinity.resources.theater_asset_refine_placeholder
import com.promenar.infinity.resources.theater_asset_refine_send
import com.promenar.infinity.resources.theater_asset_split_draw
import com.promenar.infinity.resources.theater_asset_split_more_cd
import com.promenar.infinity.resources.theater_asset_split_refine
import com.promenar.infinity.resources.theater_asset_split_refining
import com.promenar.infinity.resources.theater_asset_workshop_subtitle
import com.promenar.infinity.resources.theater_asset_workshop_title
import com.promenar.infinity.resources.theater_filter_all
import com.promenar.infinity.resources.theater_scene_add_view
import com.promenar.infinity.resources.theater_scene_atmosphere_label
import com.promenar.infinity.resources.theater_scene_bound_rooms
import com.promenar.infinity.resources.theater_scene_delete_confirm
import com.promenar.infinity.resources.theater_scene_desc_label
import com.promenar.infinity.resources.theater_scene_editor_edit_title
import com.promenar.infinity.resources.theater_scene_editor_new_title
import com.promenar.infinity.resources.theater_scene_empty_library
import com.promenar.infinity.resources.theater_scene_lorebook_label
import com.promenar.infinity.resources.theater_scene_lorebook_none
import com.promenar.infinity.resources.theater_scene_name_label
import com.promenar.infinity.resources.theater_scene_pick_image
import com.promenar.infinity.resources.theater_scene_primary_image
import com.promenar.infinity.resources.theater_scene_replace_image
import com.promenar.infinity.resources.theater_scene_unbound_rooms
import com.promenar.infinity.resources.theater_scene_view_count
import com.promenar.infinity.resources.theater_scene_view_label_hint
import com.promenar.infinity.resources.theater_scene_views_title
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySplitPillButton
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val MAX_SCENE_IMAGE_BYTES = 16 * 1024 * 1024

@Composable
internal fun TheaterScenesListPane(
    scenes: List<StorySceneAssetEntity>,
    lorebooks: List<LorebookEntity>,
    sceneRoomCounts: Map<String, Int>,
    selectedLorebookId: String?,
    onSelectLorebookId: (String?) -> Unit,
    selectedSceneId: String?,
    onEditScene: (String) -> Unit,
    onOpenAssetWorkshop: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val lorebookTitles = remember(lorebooks) { lorebooks.associate { it.id to it.name } }
    val filterLorebooks = remember(scenes, lorebooks) {
        val usedIds = scenes.mapNotNull { it.linkedLorebookId }.toSet()
        lorebooks.filter { it.id in usedIds }
    }

    Column(modifier = modifier) {
        if (filterLorebooks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityFilterChip(
                    selected = selectedLorebookId == null,
                    onClick = { onSelectLorebookId(null) },
                    label = { Text(stringResource(Res.string.theater_filter_all)) },
                )
                filterLorebooks.forEach { book ->
                    InfinityFilterChip(
                        selected = selectedLorebookId == book.id,
                        onClick = { onSelectLorebookId(book.id) },
                        label = { Text(book.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }

        if (scenes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Landscape,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = stringResource(Res.string.theater_scene_empty_library),
                        style = InfinityTypography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = InfinitySpacing.ScreenHorizontal,
                    vertical = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(scenes, key = { it.id }) { scene ->
                    TheaterSceneAssetCard(
                        scene = scene,
                        lorebookTitle = scene.linkedLorebookId?.let(lorebookTitles::get),
                        boundRoomCount = sceneRoomCounts[scene.id] ?: 0,
                        selected = selectedSceneId == scene.id,
                        onClick = { onEditScene(scene.id) },
                    )
                }
            }
        }
        if (onOpenAssetWorkshop != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 10.dp)
                    .clip(InfinityShapeTokens.Medium)
                    .infinityPointerHand()
                    .clickable(onClick = onOpenAssetWorkshop),
                shape = InfinityShapeTokens.Medium,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.40f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Theaters, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.theater_asset_workshop_title),
                            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(Res.string.theater_asset_workshop_subtitle),
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TheaterSceneAssetCard(
    scene: StorySceneAssetEntity,
    lorebookTitle: String?,
    boundRoomCount: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val manifest = remember(scene.manifestJson) { scene.manifest() }
    val primaryPath = manifest.primaryImagePath()
    val viewCount = manifest.allAssets().size

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(InfinityShapeTokens.Large)
            .infinityPointerHand()
            .clickable(onClick = onClick),
        shape = InfinityShapeTokens.Large,
        color = when {
            selected -> scheme.primary.copy(alpha = if (dark) 0.14f else 0.09f)
            dark -> scheme.surfaceContainerLow
            else -> scheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (selected) 1.dp else 0.6.dp,
            color = if (selected) {
                scheme.primary.copy(alpha = 0.48f)
            } else {
                scheme.outlineVariant.copy(alpha = if (dark) 0.24f else 0.45f)
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TheaterSceneThumbnail(
                imagePath = primaryPath,
                viewCount = viewCount,
                modifier = Modifier
                    .width(108.dp)
                    .fillMaxHeight(),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = scene.name,
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = scene.atmosphere.ifBlank { scene.description }.ifBlank { "—" },
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!lorebookTitle.isNullOrBlank()) {
                        Surface(
                            shape = InfinityShapeTokens.XSmall,
                            color = scheme.secondary.copy(alpha = if (dark) 0.16f else 0.10f),
                            border = BorderStroke(0.5.dp, scheme.secondary.copy(alpha = if (dark) 0.30f else 0.22f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = scheme.secondary,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = lorebookTitle,
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    InfinityMetaLine(
                        segments = listOf(
                            if (boundRoomCount > 0) {
                                stringResource(Res.string.theater_scene_bound_rooms, boundRoomCount)
                            } else {
                                stringResource(Res.string.theater_scene_unbound_rooms)
                            },
                        ),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun TheaterSceneThumbnail(
    imagePath: String?,
    viewCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val file = remember(imagePath) { imagePath?.takeIf(String::isNotBlank)?.let(::File)?.takeIf(File::isFile) }
    Box(
        modifier = modifier
            .clip(InfinityShapeTokens.Medium)
            .background(scheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Landscape,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(24.dp),
            )
        }
        if (viewCount > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp),
                shape = InfinityShapeTokens.XSmall,
                color = InfinityPureBlack.copy(alpha = 0.62f),
            ) {
                Text(
                    text = stringResource(Res.string.theater_scene_view_count, viewCount),
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = InfinityPureWhite,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TheaterSceneEditorScreen(
    sceneId: String?,
    onNavigateBack: () -> Unit,
    embeddedInWidePane: Boolean = false,
) {
    val host = rememberPlatformTheaterHost()
    val catalog = host.catalog
    val notice = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val lorebooks by catalog.observeLorebooks().collectAsState(initial = emptyList())

    var activeSceneId by remember(sceneId) { mutableStateOf(sceneId) }
    var existingScene by remember(sceneId) { mutableStateOf<StorySceneAssetEntity?>(null) }
    var name by remember(sceneId) { mutableStateOf("") }
    var atmosphere by remember(sceneId) { mutableStateOf("") }
    var description by remember(sceneId) { mutableStateOf("") }
    var linkedLorebookId by remember(sceneId) { mutableStateOf<String?>(null) }
    var pendingViewLabel by remember(sceneId) { mutableStateOf("") }
    var lorebookMenuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var refineBarExpanded by remember(sceneId) { mutableStateOf(false) }
    var refineNote by remember(sceneId) { mutableStateOf("") }
    var assetBusy by remember(sceneId) { mutableStateOf(false) }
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

    LaunchedEffect(activeSceneId) {
        val id = activeSceneId ?: return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) { catalog.getScene(id) }
        if (loaded != null) {
            existingScene = loaded
            if (name.isBlank()) name = loaded.name
            if (atmosphere.isBlank()) atmosphere = loaded.atmosphere
            if (description.isBlank()) description = loaded.description
            if (linkedLorebookId == null) linkedLorebookId = loaded.linkedLorebookId
        }
    }

    suspend fun ensureSceneCreated(): StorySceneAssetEntity? {
        val currentId = activeSceneId
        if (currentId != null) {
            val saved = catalog.updateSceneAsset(
                id = currentId,
                patch = StorySceneAssetPatch(
                    name = name.trim().ifBlank { existingScene?.name ?: "未命名场景" },
                    atmosphere = atmosphere.trim(),
                    description = description.trim(),
                    linkedLorebookId = linkedLorebookId,
                    updateLinkedLorebookId = true,
                ),
            )
            existingScene = saved
            return saved
        }
        val title = name.trim().ifBlank { "未命名场景" }
        val created = catalog.createSceneAsset(
            StorySceneAssetDraft(
                name = title,
                atmosphere = atmosphere.trim(),
                description = description.trim(),
                linkedLorebookId = linkedLorebookId,
            ),
        )
        activeSceneId = created.id
        existingScene = created
        return created
    }

    val pickPrimaryImage = rememberTheaterSingleFilePicker(
        mimeTypes = listOf("image/*"),
        maxBytes = MAX_SCENE_IMAGE_BYTES,
        onPicked = { bytes ->
            scope.launch {
                saving = true
                runCatching {
                    withContext(Dispatchers.IO) {
                        val target = ensureSceneCreated() ?: return@withContext
                        val updated = catalog.importSceneImage(target.id, bytes)
                        existingScene = updated
                    }
                }.onFailure { err ->
                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "导入主图失败")
                }
                saving = false
            }
        },
        onError = { msg -> notice?.show(InfinityNoticeSeverity.ERROR, msg) },
    )

    val pickVariantImage = rememberTheaterSingleFilePicker(
        mimeTypes = listOf("image/*"),
        maxBytes = MAX_SCENE_IMAGE_BYTES,
        onPicked = { bytes ->
            scope.launch {
                saving = true
                runCatching {
                    withContext(Dispatchers.IO) {
                        val target = ensureSceneCreated() ?: return@withContext
                        val slotId = "view_${UUID.randomUUID().toString().take(8)}"
                        val label = pendingViewLabel.trim().ifBlank { "视角 ${target.manifest().views.size + 1}" }
                        val updated = catalog.importSceneImage(target.id, bytes, viewId = slotId, label = label)
                        existingScene = updated
                    }
                    pendingViewLabel = ""
                }.onFailure { err ->
                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "导入视角图失败")
                }
                saving = false
            }
        },
        onError = { msg -> notice?.show(InfinityNoticeSeverity.ERROR, msg) },
    )

    fun triggerSceneAssetGeneration(targetBuilder: (String) -> TheaterAssetGenerationTarget, note: String = "") {
        if (assetBusy || saving) return
        scope.launch {
            assetBusy = true
            runCatching {
                val target = withContext(Dispatchers.IO) { ensureSceneCreated() }
                    ?: error("无法创建场景资产")
                val res = withContext(Dispatchers.IO) {
                    host.studioActions.dispatchAssetGeneration(
                        TheaterAssetGenerationRequest(
                            target = targetBuilder(target.id),
                            feedbackNote = note.trim(),
                        ),
                    )
                }
                val refreshed = withContext(Dispatchers.IO) { catalog.getScene(target.id) }
                if (refreshed != null) existingScene = refreshed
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
                    )
                } else {
                    refineNote = ""
                    refineBarExpanded = false
                    if (pendingViewLabel.isNotBlank()) pendingViewLabel = ""
                    notice?.show(InfinityNoticeSeverity.SUCCESS, res.message)
                }
            }.onFailure { err ->
                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
            }
            assetBusy = false
        }
    }

    val manifest = remember(existingScene?.manifestJson) { existingScene?.manifest() }
    val primaryPath = manifest?.default?.path
    val views: List<StorySceneViewSlot> = manifest?.views.orEmpty()
    val linkedLorebookLabel = lorebooks.firstOrNull { it.id == linkedLorebookId }?.name
        ?: stringResource(Res.string.theater_scene_lorebook_none)

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = scheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!embeddedInWidePane) Modifier.statusBarsPadding() else Modifier)
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!embeddedInWidePane) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(Res.string.common_cd_back),
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                        onClick = onNavigateBack,
                    )
                }
                Text(
                    text = stringResource(
                        if (activeSceneId == null) Res.string.theater_scene_editor_new_title
                        else Res.string.theater_scene_editor_edit_title,
                    ),
                    style = InfinityTypography.titleLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (activeSceneId != null) {
                    InfinityIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(Res.string.shared_btn_delete),
                        variant = InfinityIconButtonVariant.DestructiveSurface,
                        size = InfinityIconButtonSize.Compact,
                        enabled = !saving,
                        onClick = { showDeleteConfirm = true },
                    )
                }
                InfinityButton(
                    text = stringResource(Res.string.shared_btn_save),
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    enabled = !saving && name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            saving = true
                            val result = runCatching { withContext(Dispatchers.IO) { ensureSceneCreated() } }
                            saving = false
                            result.onSuccess { onNavigateBack() }
                                .onFailure { err -> notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "保存失败") }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = InfinitySpacing.SettingsMaxWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.SectionGap),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    InfinityTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(Res.string.theater_scene_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = atmosphere,
                        onValueChange = { atmosphere = it },
                        label = { Text(stringResource(Res.string.theater_scene_atmosphere_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(Res.string.theater_scene_desc_label)) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.infinityMenuHost(lorebookMenuExpanded)) {
                            InfinitySettingsItem(
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                title = stringResource(Res.string.theater_scene_lorebook_label),
                                trailingContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = linkedLorebookLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                onClick = { lorebookMenuExpanded = true },
                            )
                            InfinityDropdownMenu(
                                expanded = lorebookMenuExpanded,
                                onDismissRequest = { lorebookMenuExpanded = false },
                                alignToAnchorEnd = true,
                            ) {
                                InfinityMenuItem(
                                    text = { Text(stringResource(Res.string.theater_scene_lorebook_none)) },
                                    selected = linkedLorebookId == null,
                                    onClick = {
                                        linkedLorebookId = null
                                        lorebookMenuExpanded = false
                                    },
                                )
                                lorebooks.forEach { book ->
                                    InfinityMenuItem(
                                        text = { Text(book.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        selected = linkedLorebookId == book.id,
                                        onClick = {
                                            linkedLorebookId = book.id
                                            lorebookMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // 场景主图 + 分裂微调按钮 + 原地轻展开单行微调意见条（对齐已确认原型 P5）
                InfinitySettingsSection(
                    title = stringResource(Res.string.theater_scene_primary_image),
                    footer = null,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (animationsEnabled) {
                                    Modifier.animateContentSize(
                                        tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                                    )
                                } else Modifier,
                            ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TheaterSceneThumbnail(
                            imagePath = primaryPath,
                            viewCount = 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                        )
                        InfinitySplitPillButton(
                            text = stringResource(
                                when {
                                    refineBarExpanded -> Res.string.theater_asset_split_refining
                                    primaryPath != null -> Res.string.theater_asset_split_refine
                                    else -> Res.string.theater_asset_split_draw
                                },
                            ),
                            icon = Icons.Rounded.AutoAwesome,
                            tone = if (refineBarExpanded) InfinityPillTone.NEUTRAL else InfinityPillTone.PRIMARY,
                            enabled = !saving && !assetBusy,
                            moreContentDescription = stringResource(Res.string.theater_asset_split_more_cd),
                            menuMinWidth = 204.dp,
                            onClick = {
                                if (primaryPath != null) {
                                    refineBarExpanded = !refineBarExpanded
                                } else {
                                    triggerSceneAssetGeneration({ TheaterAssetGenerationTarget.ScenePrimaryImage(it) })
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
                                                .onFailure { err -> notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "无法打开画室") }
                                        }
                                    },
                                )
                                InfinityMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = { Text(stringResource(Res.string.theater_asset_menu_redraw_scene)) },
                                    onClick = {
                                        dismiss()
                                        triggerSceneAssetGeneration({ TheaterAssetGenerationTarget.ScenePrimaryImage(it) })
                                    },
                                )
                                InfinityMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = {
                                        Text(
                                            stringResource(
                                                if (primaryPath == null) Res.string.theater_scene_pick_image
                                                else Res.string.theater_scene_replace_image,
                                            ),
                                        )
                                    },
                                    onClick = {
                                        dismiss()
                                        pickPrimaryImage()
                                    },
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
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
                                        triggerSceneAssetGeneration(
                                            { TheaterAssetGenerationTarget.ScenePrimaryImage(it) },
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
                    }
                }

                // 多视角变体（支持智能体同风延展 + 本地导入）
                InfinitySettingsSection(
                    title = stringResource(Res.string.theater_scene_views_title),
                    footer = null,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (views.isNotEmpty()) {
                            BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                                views.forEachIndexed { idx, slot ->
                                    if (idx > 0) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.25f))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        TheaterSceneThumbnail(
                                            imagePath = slot.asset.path,
                                            modifier = Modifier
                                                .width(72.dp)
                                                .height(44.dp),
                                        )
                                        Text(
                                            text = slot.label,
                                            style = InfinityTypography.titleSmall,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InfinityIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(Res.string.shared_btn_delete),
                                            variant = InfinityIconButtonVariant.Ghost,
                                            size = InfinityIconButtonSize.Compact,
                                            enabled = !saving && !assetBusy,
                                            onClick = {
                                                val id = activeSceneId ?: return@InfinityIconButton
                                                scope.launch {
                                                    saving = true
                                                    runCatching {
                                                        withContext(Dispatchers.IO) {
                                                            existingScene = catalog.deleteSceneView(id, slot.id)
                                                        }
                                                    }
                                                    saving = false
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        InfinityTextField(
                            value = pendingViewLabel,
                            onValueChange = { pendingViewLabel = it },
                            placeholder = { Text(stringResource(Res.string.theater_scene_view_label_hint)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityButton(
                                text = stringResource(Res.string.theater_asset_extend_view),
                                icon = Icons.Rounded.AutoAwesome,
                                variant = InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Standard,
                                enabled = !saving && !assetBusy,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val label = pendingViewLabel.trim()
                                    triggerSceneAssetGeneration({ TheaterAssetGenerationTarget.SceneViewVariant(it, label) })
                                },
                            )
                            InfinityButton(
                                text = stringResource(Res.string.theater_asset_import_local),
                                icon = Icons.Rounded.UploadFile,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Standard,
                                enabled = !saving && !assetBusy,
                                modifier = Modifier.weight(1f),
                                onClick = pickVariantImage,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showDeleteConfirm && activeSceneId != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.shared_btn_delete),
            message = stringResource(Res.string.theater_scene_delete_confirm),
            confirmText = stringResource(Res.string.shared_btn_delete),
            cancelText = stringResource(Res.string.common_btn_cancel),
            isDestructive = true,
            onConfirm = {
                val id = activeSceneId ?: return@InfinityConfirmDialog
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { catalog.deleteSceneAsset(id) }
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
        )
    }
}
