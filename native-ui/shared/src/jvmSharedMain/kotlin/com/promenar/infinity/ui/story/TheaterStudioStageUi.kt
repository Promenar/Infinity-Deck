package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size as CoilSize
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.story.catalog.StoryRoomStudioConfig
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaPurpose
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
import com.promenar.infinity.data.story.catalog.StoryStudioTriggerMode
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionPayload
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.catalog.resolvePortrait
import com.promenar.infinity.data.story.catalog.roomPortraitOverride
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshot
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.storage.StorySceneAssetEntity
import com.promenar.infinity.data.story.studio.TheaterChapterCompileRequest
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_inspector_gallery_illustration
import com.promenar.infinity.resources.theater_inspector_gallery_video
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.resources.status_strip_ignore
import com.promenar.infinity.resources.theater_bookmarks_default_act
import com.promenar.infinity.resources.theater_chapter_compile_agent_hint
import com.promenar.infinity.resources.theater_chapter_compile_archive_library
import com.promenar.infinity.resources.theater_chapter_compile_dispatch_cta
import com.promenar.infinity.resources.theater_chapter_compile_include_state
import com.promenar.infinity.resources.theater_chapter_compile_range_all
import com.promenar.infinity.resources.theater_chapter_compile_range_bookmark_to_now
import com.promenar.infinity.resources.theater_chapter_compile_range_clean
import com.promenar.infinity.resources.theater_chapter_compile_range_filtered
import com.promenar.infinity.resources.theater_chapter_compile_range_recent_20
import com.promenar.infinity.resources.theater_chapter_compile_range_title
import com.promenar.infinity.resources.theater_chapter_compile_title
import com.promenar.infinity.resources.theater_chapter_compile_title_label
import com.promenar.infinity.resources.theater_scene_action_bind_cast
import com.promenar.infinity.resources.theater_scene_action_switch_bg_only
import com.promenar.infinity.resources.theater_scene_action_switch_sync
import com.promenar.infinity.resources.theater_scene_bind_room_action
import com.promenar.infinity.resources.theater_scene_cast_dialog_empty
import com.promenar.infinity.resources.theater_scene_cast_dialog_title
import com.promenar.infinity.resources.mount_more_actions
import com.promenar.infinity.resources.theater_scene_cast_unlinked
import com.promenar.infinity.resources.theater_scene_current_badge
import com.promenar.infinity.resources.theater_scene_draw_new_action
import com.promenar.infinity.resources.theater_scene_empty_room
import com.promenar.infinity.resources.theater_scene_name_label
import com.promenar.infinity.resources.theater_studio_action_animate
import com.promenar.infinity.resources.theater_studio_action_reroll
import com.promenar.infinity.resources.theater_studio_action_save_scene
import com.promenar.infinity.resources.theater_studio_action_send_production
import com.promenar.infinity.resources.theater_studio_action_set_backdrop
import com.promenar.infinity.resources.theater_studio_aspect_16_9
import com.promenar.infinity.resources.theater_studio_aspect_1_1
import com.promenar.infinity.resources.theater_studio_aspect_3_2
import com.promenar.infinity.resources.theater_studio_aspect_3_4
import com.promenar.infinity.resources.theater_studio_aspect_4_3
import com.promenar.infinity.resources.theater_studio_aspect_9_16
import com.promenar.infinity.resources.theater_studio_aspect_once_title
import com.promenar.infinity.resources.theater_studio_aspect_subtitle
import com.promenar.infinity.resources.theater_studio_aspect_title
import com.promenar.infinity.resources.theater_studio_badge
import com.promenar.infinity.resources.theater_studio_bind_action
import com.promenar.infinity.resources.theater_studio_bind_card_title
import com.promenar.infinity.resources.theater_studio_bind_title
import com.promenar.infinity.resources.theater_studio_create_action
import com.promenar.infinity.resources.theater_studio_create_default_action
import com.promenar.infinity.resources.theater_studio_create_with_other_agent
import com.promenar.infinity.resources.theater_studio_dispatch_image
import com.promenar.infinity.resources.theater_studio_dispatch_video
import com.promenar.infinity.resources.theater_studio_duration_sec
import com.promenar.infinity.resources.theater_studio_duration_title
import com.promenar.infinity.resources.theater_studio_exporting_production
import com.promenar.infinity.resources.theater_studio_failed_prefix
import com.promenar.infinity.resources.theater_studio_filter_all
import com.promenar.infinity.resources.theater_studio_filter_images
import com.promenar.infinity.resources.theater_studio_filter_videos
import com.promenar.infinity.resources.theater_studio_gallery_empty
import com.promenar.infinity.resources.theater_studio_generating_elapsed
import com.promenar.infinity.resources.theater_studio_generating_title
import com.promenar.infinity.resources.theater_studio_generating_video_title
import com.promenar.infinity.resources.theater_studio_handle_approval
import com.promenar.infinity.resources.theater_studio_mode_image
import com.promenar.infinity.resources.theater_studio_mode_video
import com.promenar.infinity.resources.theater_studio_open_action
import com.promenar.infinity.resources.theater_studio_pick_agent
import com.promenar.infinity.resources.theater_studio_pick_existing
import com.promenar.infinity.resources.theater_studio_prompt_label
import com.promenar.infinity.resources.theater_studio_prompt_placeholder
import com.promenar.infinity.resources.theater_studio_ref_role_character
import com.promenar.infinity.resources.theater_studio_ref_role_first_frame
import com.promenar.infinity.resources.theater_studio_ref_role_keyframe
import com.promenar.infinity.resources.theater_studio_ref_role_override
import com.promenar.infinity.resources.theater_studio_ref_role_scene
import com.promenar.infinity.resources.theater_studio_ref_role_scene_other
import com.promenar.infinity.resources.theater_studio_refs_selected
import com.promenar.infinity.resources.theater_studio_refs_title
import com.promenar.infinity.resources.theater_studio_replace_scene_toggle
import com.promenar.infinity.resources.theater_studio_section_title
import com.promenar.infinity.resources.theater_studio_send_production_cta
import com.promenar.infinity.resources.theater_studio_sheet_image_title
import com.promenar.infinity.resources.theater_studio_sheet_video_title
import com.promenar.infinity.resources.theater_studio_style_empty
import com.promenar.infinity.resources.theater_studio_style_hint
import com.promenar.infinity.resources.theater_studio_style_title
import com.promenar.infinity.resources.theater_studio_subtab_gallery
import com.promenar.infinity.resources.theater_studio_subtab_scenes
import com.promenar.infinity.resources.theater_studio_suggest_confirm
import com.promenar.infinity.resources.theater_studio_suggest_image
import com.promenar.infinity.resources.theater_studio_suggest_scene_confirm
import com.promenar.infinity.resources.theater_studio_suggest_scene_eyebrow
import com.promenar.infinity.resources.theater_studio_suggest_skip
import com.promenar.infinity.resources.theater_studio_suggest_tweak
import com.promenar.infinity.resources.theater_studio_suggest_video
import com.promenar.infinity.resources.theater_studio_sync_action
import com.promenar.infinity.resources.theater_studio_trigger_manual
import com.promenar.infinity.resources.theater_studio_trigger_subtitle
import com.promenar.infinity.resources.theater_studio_trigger_suggest
import com.promenar.infinity.resources.theater_studio_trigger_title
import com.promenar.infinity.resources.theater_studio_unbind_action
import com.promenar.infinity.resources.theater_studio_unbound
import com.promenar.infinity.resources.theater_studio_view_action
import com.promenar.infinity.resources.theater_studio_waiting_approval
import com.promenar.infinity.ui.chat.liveClockText
import com.promenar.infinity.ui.common.AgentAvatar
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionRow
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.infinitySheetContainerColor
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.media.FullscreenVideoDialog
import com.promenar.infinity.ui.media.rememberMediaPlayerSession
import com.promenar.infinity.ui.renderer.ImageLightboxGallery
import com.promenar.infinity.ui.renderer.ImageLightboxPage
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 舞台创作弹层的初始草稿参数（来自消息底栏、主持人建议条、图生视频或绘制新场景）。 */
internal data class TheaterGenerateMediaSheetDraft(
    val anchorMessageId: String,
    val initialKind: StoryStageMediaKind = StoryStageMediaKind.IMAGE,
    val initialPrompt: String = "",
    val initialParticipantIds: List<String>? = null,
    val initialSceneBindingIds: List<String>? = null,
    val firstFrameMediaId: String? = null,
    val suggestionId: String? = null,
    val initialPurpose: StoryStageMediaPurpose = StoryStageMediaPurpose.ILLUSTRATION,
    val initialReplaceActiveScene: Boolean = false,
    val initialTargetSceneName: String? = null,
)

internal enum class TheaterStudioSubTab { SCENES, GALLERY }
internal enum class TheaterGalleryFilter { ALL, IMAGE, VIDEO }

private val StudioAspectOptions: List<Pair<String, StringResource>> = listOf(
    "16:9" to Res.string.theater_studio_aspect_16_9,
    "3:2" to Res.string.theater_studio_aspect_3_2,
    "4:3" to Res.string.theater_studio_aspect_4_3,
    "1:1" to Res.string.theater_studio_aspect_1_1,
    "3:4" to Res.string.theater_studio_aspect_3_4,
    "9:16" to Res.string.theater_studio_aspect_9_16,
)

private val StudioDurationOptions: List<Int> = listOf(5, 6, 8, 10)

/**
 * 舞台场景立绘背景层（严格对齐已确认原型 P1 / P2）：
 * - FULLSCREEN：全画幅沉浸铺满舞台，桌面端居中阅读雾幕护航、两侧透出景深，手机端上部清晰合景、下部丝滑渐隐；
 * - TOP_AMBIENT：传统 260dp 顶部低饱和氛围渐隐带；
 * - OFF：不渲染场景立绘。
 */
@Composable
internal fun TheaterStageSceneBackdrop(
    activeScene: SessionSceneAssetEntity?,
    activeViewId: String? = null,
    backdropMode: StorySceneBackdropMode = StorySceneBackdropMode.FULLSCREEN,
    scrimLevel: StorySceneScrimLevel = StorySceneScrimLevel.BALANCED,
    wideLayout: Boolean = false,
    clearViewMode: Boolean = false,
    sceneImageExists: Boolean? = null,
    modifier: Modifier = Modifier,
) {
    if (backdropMode == StorySceneBackdropMode.OFF) return
    val imagePath = remember(activeScene?.manifestJson, activeViewId) {
        activeScene?.manifest()?.resolveImagePath(activeViewId)?.takeIf(String::isNotBlank)
    } ?: return
    val inspectionMode = LocalInspectionMode.current
    val file: File = when (sceneImageExists) {
        false -> return
        true -> remember(imagePath) { File(imagePath) }
        null -> if (inspectionMode) {
            remember(imagePath) { File(imagePath).takeIf(File::isFile) } ?: return
        } else {
            val resolved by produceState<File?>(null, imagePath) {
                value = withContext(Dispatchers.IO) { File(imagePath).takeIf(File::isFile) }
            }
            resolved ?: return
        }
    }
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val animationsEnabled = rememberAnimationsEnabled()
    val platformContext = LocalPlatformContext.current

    if (backdropMode == StorySceneBackdropMode.TOP_AMBIENT && !clearViewMode) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .height(260.dp)
                .clipToBounds(),
        ) {
            val targetW = constraints.maxWidth.coerceIn(1, 1920)
            val targetH = constraints.maxHeight.coerceIn(1, 1080)
            Crossfade(
                targetState = file,
                animationSpec = tween(if (animationsEnabled) 260 else 0),
                label = "scene-top-ambient",
            ) { targetFile ->
                val request = remember(targetFile, targetW, targetH, platformContext) {
                    ImageRequest.Builder(platformContext)
                        .data(targetFile)
                        .size(CoilSize(targetW, targetH))
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = activeScene?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to scheme.background.copy(alpha = if (dark) 0.56f else 0.72f),
                            0.55f to scheme.background.copy(alpha = if (dark) 0.84f else 0.90f),
                            1f to scheme.background,
                        ),
                    ),
            )
        }
        return
    }

    // FULLSCREEN 全画幅沉浸场景（支持桌面居中阅读雾幕与手机端上下双层融合）
    val scrimBoost = when (scrimLevel) {
        StorySceneScrimLevel.IMMERSIVE -> -0.10f
        StorySceneScrimLevel.BALANCED -> 0f
        StorySceneScrimLevel.READABLE -> 0.10f
    }
    fun alphaAt(baseDark: Float, baseLight: Float): Float =
        ((if (dark) baseDark else baseLight) + scrimBoost).coerceIn(0.08f, 0.97f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        val targetW = constraints.maxWidth.coerceIn(1, 1920)
        val targetH = constraints.maxHeight.coerceIn(1, 1920)
        Crossfade(
            targetState = file,
            animationSpec = tween(if (animationsEnabled) 280 else 0),
            label = "scene-fullscreen-backdrop",
        ) { targetFile ->
            val request = remember(targetFile, targetW, targetH, platformContext) {
                ImageRequest.Builder(platformContext)
                    .data(targetFile)
                    .size(CoilSize(targetW, targetH))
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = activeScene?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!clearViewMode) {
            if (wideLayout) {
                // 桌面端：中间阅读区稳固雾幕，左右自然透出环境细节
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.00f to scheme.background.copy(alpha = alphaAt(0.24f, 0.36f)),
                                0.18f to scheme.background.copy(alpha = alphaAt(0.72f, 0.80f)),
                                0.50f to scheme.background.copy(alpha = alphaAt(0.84f, 0.88f)),
                                0.82f to scheme.background.copy(alpha = alphaAt(0.72f, 0.80f)),
                                1.00f to scheme.background.copy(alpha = alphaAt(0.24f, 0.36f)),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(scheme.background.copy(alpha = alphaAt(0.78f, 0.84f)), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color.Transparent,
                                0.45f to scheme.background.copy(alpha = alphaAt(0.62f, 0.72f)),
                                0.80f to scheme.background.copy(alpha = alphaAt(0.92f, 0.94f)),
                                1.00f to scheme.background,
                            ),
                        ),
                )
            } else {
                // 手机端：顶部轻压护航，上部留出清晰视景呼吸区，中下部无痕溶入正文区
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(scheme.background.copy(alpha = alphaAt(0.72f, 0.80f)), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color.Transparent,
                                0.28f to Color.Transparent,
                                0.44f to scheme.background.copy(alpha = alphaAt(0.78f, 0.84f)),
                                0.58f to scheme.background.copy(alpha = alphaAt(0.91f, 0.94f)),
                                1.00f to scheme.background.copy(alpha = alphaAt(0.96f, 0.98f)),
                            ),
                        ),
                )
            }
        }
    }
}

/** 微型语义角标（对齐已确认原型 ProtoMicroBadge，严格使用设计系统色彩与圆角）。 */
@Composable
internal fun TheaterStudioMicroBadge(
    text: String,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.XSmall,
        color = accent.copy(alpha = if (dark) 0.16f else 0.10f),
        border = BorderStroke(0.5.dp, accent.copy(alpha = if (dark) 0.32f else 0.24f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = InfinityTypography.labelSmall,
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 单回合内嵌舞台电影画框块（严格遵循已确认原型 theater-studio-media-v1）：
 * 支持多候选切换 `< 1/N >`、生成中同比例 16:9 骨架、审批待确认轻提示条、失败重试条、
 * 图片大图查看与视频播放（Android 原生全屏 Media3 / macOS 外部播放器）。
 */
@Composable
internal fun TheaterTurnStageMediaBlock(
    items: List<StoryStageMediaPayload>,
    resolveFile: suspend (studioSessionId: String, virtualPath: String) -> File?,
    onSelectCandidate: (mediaId: String) -> Unit,
    onOpenStudio: (studioSessionId: String) -> Unit,
    onCancelTask: (mediaId: String) -> Unit,
    onSyncTask: (mediaId: String) -> Unit,
    onSetAsActiveScene: (StoryStageMediaPayload) -> Unit,
    onSaveToSceneLibrary: (StoryStageMediaPayload) -> Unit,
    onAnimateToVideo: (StoryStageMediaPayload) -> Unit,
    onRegenerate: (StoryStageMediaPayload) -> Unit,
    onExportToProduction: () -> Unit,
    onDeleteMedia: (mediaId: String) -> Unit,
    onOpenImageLightbox: (StoryStageMediaPayload) -> Unit,
    onPlayVideo: (StoryStageMediaPayload, File) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val activeIdx = remember(items) {
        items.indexOfFirst { it.selected }.takeIf { it >= 0 } ?: items.lastIndex
    }
    val current = items[activeIdx.coerceIn(0, items.lastIndex)]
    val candidateTotal = items.size

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (current.status) {
            StoryStageMediaStatus.QUEUED,
            StoryStageMediaStatus.RUNNING,
            StoryStageMediaStatus.WAITING_APPROVAL -> {
                StageGeneratingSkeletonCard(
                    media = current,
                    onOpenStudio = { onOpenStudio(current.studioSessionId) },
                    onCancel = { onCancelTask(current.id) },
                )
                if (current.status == StoryStageMediaStatus.WAITING_APPROVAL) {
                    StageWaitingApprovalStrip(
                        onOpenStudio = { onOpenStudio(current.studioSessionId) },
                        onSync = { onSyncTask(current.id) },
                    )
                }
            }

            StoryStageMediaStatus.FAILED,
            StoryStageMediaStatus.CANCELLED -> {
                StageMediaFailedStrip(
                    media = current,
                    onRetry = { onRegenerate(current) },
                    onDelete = { onDeleteMedia(current.id) },
                )
            }

            StoryStageMediaStatus.COMPLETED -> {
                val resolvedMediaFile by produceState<File?>(
                    initialValue = null,
                    current.studioSessionId,
                    current.mediaPath,
                ) {
                    val path = current.mediaPath?.takeIf(String::isNotBlank)
                    value = if (path != null) {
                        withContext(Dispatchers.IO) {
                            runCatching { resolveFile(current.studioSessionId, path)?.takeIf(File::isFile) }.getOrNull()
                        }
                    } else null
                }
                val resolvedPosterFile by produceState<File?>(
                    initialValue = null,
                    current.studioSessionId,
                    current.posterPath,
                ) {
                    val path = current.posterPath?.takeIf(String::isNotBlank)
                    value = if (path != null) {
                        withContext(Dispatchers.IO) {
                            runCatching { resolveFile(current.studioSessionId, path)?.takeIf(File::isFile) }.getOrNull()
                        }
                    } else null
                }

                StageCompletedCinemaFrame(
                    media = current,
                    mediaFile = resolvedMediaFile,
                    posterFile = resolvedPosterFile,
                    candidateIndex = activeIdx + 1,
                    candidateTotal = candidateTotal,
                    onPrevCandidate = {
                        if (candidateTotal > 1) {
                            val prev = items[(activeIdx - 1 + candidateTotal) % candidateTotal]
                            onSelectCandidate(prev.id)
                        }
                    },
                    onNextCandidate = {
                        if (candidateTotal > 1) {
                            val next = items[(activeIdx + 1) % candidateTotal]
                            onSelectCandidate(next.id)
                        }
                    },
                    onPrimaryTap = {
                        if (current.kind == StoryStageMediaKind.VIDEO) {
                            resolvedMediaFile?.let { onPlayVideo(current, it) }
                        } else {
                            onOpenImageLightbox(current)
                        }
                    },
                    onSetAsActiveScene = { onSetAsActiveScene(current) },
                    onSaveToSceneLibrary = { onSaveToSceneLibrary(current) },
                    onAnimateToVideo = { onAnimateToVideo(current) },
                    onRegenerate = { onRegenerate(current) },
                    onOpenStudio = { onOpenStudio(current.studioSessionId) },
                    onExportToProduction = onExportToProduction,
                    onDelete = { onDeleteMedia(current.id) },
                )
            }
        }
    }
}

@Composable
private fun StageCompletedCinemaFrame(
    media: StoryStageMediaPayload,
    mediaFile: File?,
    posterFile: File?,
    candidateIndex: Int,
    candidateTotal: Int,
    onPrevCandidate: () -> Unit,
    onNextCandidate: () -> Unit,
    onPrimaryTap: () -> Unit,
    onSetAsActiveScene: () -> Unit,
    onSaveToSceneLibrary: () -> Unit,
    onAnimateToVideo: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenStudio: () -> Unit,
    onExportToProduction: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isVideo = media.kind == StoryStageMediaKind.VIDEO
    val displayFile = if (isVideo) posterFile else mediaFile
    val aspectRatio = remember(media.aspectRatio, media.width, media.height) {
        resolveMediaFrameAspectRatio(media.aspectRatio, media.width, media.height)
    }
    var moreOpen by remember(media.id) { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(InfinityShapeTokens.Large)
            .background(scheme.surfaceContainerHigh)
            .border(0.75.dp, InfinityPureWhite.copy(alpha = 0.14f), InfinityShapeTokens.Large)
            .infinityPointerHand()
            .clickable(role = Role.Button, onClick = onPrimaryTap),
    ) {
        val platformContext = LocalPlatformContext.current
        if (displayFile != null) {
            val targetW = constraints.maxWidth.coerceIn(1, 1440)
            val targetH = constraints.maxHeight.coerceIn(1, 1440)
            val imageRequest = remember(displayFile, targetW, targetH, platformContext) {
                ImageRequest.Builder(platformContext)
                    .data(displayFile)
                    .size(CoilSize(targetW, targetH))
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = media.prompt.take(60),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                scheme.surfaceContainerHigh,
                                scheme.surfaceContainerHighest,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.Image,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        // 顶部/底部微暗压边，保证角标与右下角轻浮条清晰可读
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to InfinityPureBlack.copy(alpha = 0.28f),
                        0.32f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to InfinityPureBlack.copy(alpha = 0.56f),
                    ),
                ),
        )

        if (isVideo) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp),
                shape = CircleShape,
                color = InfinityPureBlack.copy(alpha = 0.58f),
                border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.28f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(Res.string.theater_studio_mode_video),
                        tint = InfinityPureWhite,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        // 左上角：视频时长角标 + 多候选切换 < 1/N >
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isVideo) {
                val sec = media.durationSeconds
                val badgeLabel = if (sec != null && sec > 0) {
                    String.format("0:%02d", sec)
                } else {
                    stringResource(Res.string.theater_studio_mode_video)
                }
                Surface(
                    shape = InfinityShapeTokens.Small,
                    color = InfinityPureBlack.copy(alpha = 0.62f),
                    border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.18f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = InfinityPureWhite,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = badgeLabel,
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = InfinityPureWhite,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (candidateTotal > 1) {
                Surface(
                    shape = InfinityShapeTokens.Small,
                    color = InfinityPureBlack.copy(alpha = 0.62f),
                    border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.18f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(InfinityShapeTokens.XSmall)
                                .clickable(role = Role.Button, onClick = onPrevCandidate),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = InfinityPureWhite, modifier = Modifier.size(15.dp))
                        }
                        Text(
                            text = "$candidateIndex/$candidateTotal",
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = InfinityPureWhite,
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(InfinityShapeTokens.XSmall)
                                .clickable(role = Role.Button, onClick = onNextCandidate),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InfinityPureWhite, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // 右下角：克制半透明 4 图标轻浮条
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
        ) {
            Surface(
                shape = InfinityShapeTokens.Small,
                color = InfinityPureBlack.copy(alpha = 0.62f),
                border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.16f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!isVideo) {
                        StageOverlayIconAction(
                            icon = Icons.Rounded.Wallpaper,
                            contentDescription = stringResource(Res.string.theater_studio_action_set_backdrop),
                            onClick = onSetAsActiveScene,
                        )
                        StageOverlayIconAction(
                            icon = Icons.Rounded.Animation,
                            contentDescription = stringResource(Res.string.theater_studio_action_animate),
                            onClick = onAnimateToVideo,
                        )
                    }
                    StageOverlayIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(Res.string.theater_studio_action_reroll),
                        onClick = onRegenerate,
                    )
                    StageOverlayIconAction(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(Res.string.theater_studio_view_action),
                        onClick = { moreOpen = true },
                    )
                }
            }
            InfinityDropdownMenu(
                expanded = moreOpen,
                onDismissRequest = { moreOpen = false },
                alignToAnchorEnd = true,
                minWidth = 188.dp,
            ) {
                if (!isVideo) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text(stringResource(Res.string.theater_studio_action_save_scene)) },
                        onClick = {
                            moreOpen = false
                            onSaveToSceneLibrary()
                        },
                    )
                }
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text(stringResource(Res.string.theater_studio_view_action)) },
                    onClick = {
                        moreOpen = false
                        onOpenStudio()
                    },
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Theaters, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text(stringResource(Res.string.theater_studio_action_send_production)) },
                    onClick = {
                        moreOpen = false
                        onExportToProduction()
                    },
                )
                InfinityMenuDivider()
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text(stringResource(Res.string.shared_btn_delete)) },
                    destructive = true,
                    onClick = {
                        moreOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun StageOverlayIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(InfinityShapeTokens.XSmall)
            .infinityPointerHand()
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = InfinityPureWhite.copy(alpha = 0.92f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun StageGeneratingSkeletonCard(
    media: StoryStageMediaPayload,
    onOpenStudio: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val startedAt = media.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
    val elapsedSec by produceState(initialValue = 0L, media.id, startedAt) {
        while (true) {
            value = ((System.currentTimeMillis() - startedAt).coerceAtLeast(0L)) / 1000L
            delay(1000L)
        }
    }
    val aspectRatio = remember(media.aspectRatio) { resolveMediaFrameAspectRatio(media.aspectRatio, null, null) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio),
        shape = InfinityShapeTokens.Large,
        color = if (dark) LocalDeckSurfaces.current.dialogContainer else scheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.24f)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(scheme.primary.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = size.width * 0.46f,
                    ),
                    radius = size.width * 0.46f,
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (media.kind == StoryStageMediaKind.VIDEO) Icons.Rounded.Movie else Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = stringResource(
                        if (media.kind == StoryStageMediaKind.VIDEO) Res.string.theater_studio_generating_video_title
                        else Res.string.theater_studio_generating_title,
                    ),
                    style = InfinityTypography.labelLarge,
                    color = scheme.onSurface,
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(scheme.surface.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.theater_studio_generating_elapsed, liveClockText(elapsedSec)),
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                InfinityStripActionButton(
                    text = stringResource(Res.string.theater_studio_view_action),
                    icon = Icons.Rounded.OpenInNew,
                    tone = InfinityStripActionTone.Secondary,
                    onClick = onOpenStudio,
                )
                InfinityStripActionButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    tone = InfinityStripActionTone.QuietDismiss,
                    onClick = onCancel,
                )
            }
        }
    }
}

@Composable
private fun StageWaitingApprovalStrip(
    onOpenStudio: () -> Unit,
    onSync: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    InfinityOpticalVeilContainer(accent = domain.warning) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = domain.warning,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Text(
                text = stringResource(Res.string.theater_studio_waiting_approval),
                style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            InfinityStripActionButton(
                text = stringResource(Res.string.theater_studio_handle_approval),
                tone = InfinityStripActionTone.Primary,
                onClick = onOpenStudio,
            )
            InfinityStripActionButton(
                text = stringResource(Res.string.theater_studio_sync_action),
                icon = Icons.Rounded.Sync,
                tone = InfinityStripActionTone.Secondary,
                onClick = onSync,
            )
        }
    }
}

@Composable
private fun StageMediaFailedStrip(
    media: StoryStageMediaPayload,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = if (domain.isDark) domain.ragError else scheme.error
    val detail = media.errorMessage?.takeIf(String::isNotBlank) ?: media.status.name.lowercase()
    InfinityOpticalVeilContainer(
        accent = accent,
        onSwipeDismiss = onDelete,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Text(
                text = stringResource(Res.string.theater_studio_failed_prefix, detail),
                style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            InfinityStripActionButton(
                text = stringResource(Res.string.theater_studio_action_reroll),
                icon = Icons.Rounded.Refresh,
                tone = InfinityStripActionTone.Primary,
                onClick = onRetry,
            )
            InfinityStripActionButton(
                text = stringResource(Res.string.status_strip_ignore),
                tone = InfinityStripActionTone.QuietDismiss,
                onClick = onDelete,
            )
        }
    }
}

/** 主持人可选绘制建议确认条（光学左渐隐雾带，支持普通插画与「新场景 · 绘制并换景」，绝不自动扣费）。 */
@Composable
internal fun TheaterMediaSuggestionStrip(
    suggestion: StoryMediaSuggestionPayload,
    onEdit: () -> Unit,
    onConfirmGenerate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestion.dismissed) return
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val isSceneBackdrop = suggestion.purpose == StoryStageMediaPurpose.SCENE_BACKDROP && suggestion.kind == StoryStageMediaKind.IMAGE
    val sceneTitle = suggestion.sceneName?.takeIf(String::isNotBlank) ?: suggestion.title
    InfinityOpticalVeilContainer(
        accent = scheme.primary,
        modifier = modifier,
        onSwipeDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = if (isSceneBackdrop) Icons.Rounded.Landscape else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (isSceneBackdrop) {
                    InfinityMetaLine(
                        segments = listOf(stringResource(Res.string.theater_studio_suggest_scene_eyebrow), sceneTitle),
                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.primary.copy(alpha = if (dark) 0.92f else 0.88f),
                        maxLines = 1,
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (suggestion.kind == StoryStageMediaKind.VIDEO) Res.string.theater_studio_suggest_video
                            else Res.string.theater_studio_suggest_image,
                        ),
                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.primary.copy(alpha = if (dark) 0.92f else 0.88f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (isSceneBackdrop) suggestion.prompt.ifBlank { suggestion.title } else suggestion.title,
                    style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            InfinityStripActionButton(
                text = stringResource(
                    if (isSceneBackdrop) Res.string.theater_studio_suggest_scene_confirm
                    else Res.string.theater_studio_suggest_confirm,
                ),
                icon = if (isSceneBackdrop) Icons.Rounded.AutoAwesome else null,
                tone = InfinityStripActionTone.Primary,
                onClick = onConfirmGenerate,
            )
            InfinityStripActionButton(
                text = stringResource(Res.string.theater_studio_suggest_tweak),
                tone = InfinityStripActionTone.Secondary,
                onClick = onEdit,
            )
            InfinityStripActionButton(
                text = stringResource(Res.string.theater_studio_suggest_skip),
                tone = InfinityStripActionTone.QuietDismiss,
                onClick = onDismiss,
            )
        }
    }
}

/**
 * 轻量「绘制画面 / 生成片段」创作弹层（严格对齐 P3：一键新建剧场画室 + 卡内平滑手风琴选会话 + 替换场景开关）。
 */
@Composable
internal fun TheaterGenerateMediaSheet(
    show: Boolean,
    draft: TheaterGenerateMediaSheetDraft?,
    snapshot: StoryRoomSnapshot,
    dailyAgents: List<AgentEntity>,
    loadOrdinarySessions: suspend () -> List<TheaterStudioSessionOption>,
    resolveFile: suspend (studioSessionId: String, virtualPath: String) -> File?,
    onCreateAndBindStudio: (agentId: String?, onDone: () -> Unit) -> Unit,
    onBindExistingStudio: (studioSessionId: String, onDone: () -> Unit) -> Unit,
    onDispatch: (TheaterStudioDispatchRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show || draft == null) return
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val animationsEnabled = rememberAnimationsEnabled()

    var kind by remember(draft) { mutableStateOf(draft.initialKind) }
    var prompt by remember(draft) { mutableStateOf(draft.initialPrompt) }
    var replaceActiveScene by remember(draft) { mutableStateOf(draft.initialReplaceActiveScene) }
    var aspectRatio by remember(draft, snapshot.studioConfig.defaultAspectRatio) {
        mutableStateOf(snapshot.studioConfig.defaultAspectRatio.ifBlank { "16:9" })
    }
    var durationSeconds by remember(draft, snapshot.studioConfig.defaultVideoDurationSeconds) {
        mutableIntStateOf(snapshot.studioConfig.defaultVideoDurationSeconds.coerceIn(5, 10))
    }

    val presentCharacters = remember(snapshot.participants) {
        snapshot.participants.filter { it.kind == "CHARACTER" && it.presence == "PRESENT" && it.isActiveOnBranch() }
    }
    val selectedParticipantIds = remember(draft, presentCharacters) {
        val initial = draft.initialParticipantIds
            ?: presentCharacters.filter { it.resolvePortrait(null) != null || !it.avatarPath.isNullOrBlank() }.map { it.id }
        mutableStateListOf<String>().apply { addAll(initial.distinct()) }
    }
    val selectedSceneIds = remember(draft, snapshot.activeSceneBindingId) {
        val initial = draft.initialSceneBindingIds ?: listOfNotNull(snapshot.activeSceneBindingId)
        mutableStateListOf<String>().apply { addAll(initial.distinct()) }
    }
    val completedImages = remember(snapshot.allStageMedia) {
        snapshot.allStageMedia.filter {
            it.kind == StoryStageMediaKind.IMAGE && it.status == StoryStageMediaStatus.COMPLETED && !it.mediaPath.isNullOrBlank()
        }
    }
    var firstFrameMediaId by remember(draft) { mutableStateOf(draft.firstFrameMediaId) }
    val selectedRefMediaIds = remember(draft) { mutableStateListOf<String>() }

    var aspectMenuOpen by remember { mutableStateOf(false) }
    var durationMenuOpen by remember { mutableStateOf(false) }
    var bindingBusy by remember { mutableStateOf(false) }
    var ordinarySessions by remember { mutableStateOf<List<TheaterStudioSessionOption>>(emptyList()) }
    var accordionExpanded by remember(draft) { mutableStateOf(false) }

    LaunchedEffect(show, snapshot.studioSessionId) {
        if (show && snapshot.studioSessionId == null) {
            ordinarySessions = withContext(Dispatchers.IO) { runCatching { loadOrdinarySessions() }.getOrDefault(emptyList()) }
        }
    }

    val titleText = stringResource(
        if (kind == StoryStageMediaKind.VIDEO) Res.string.theater_studio_sheet_video_title
        else Res.string.theater_studio_sheet_image_title,
    )
    val studioTitle = snapshot.studioSessionTitle?.takeIf(String::isNotBlank)
        ?: stringResource(Res.string.theater_studio_badge)

    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = titleText,
        titleTrailing = {
            if (snapshot.studioSessionId != null) {
                TheaterStudioMicroBadge(
                    text = studioTitle,
                    icon = Icons.Rounded.Palette,
                )
            }
        },
        scrollContent = false,
        dragGesturesEnabled = false,
    ) {
        val sheetScroll = rememberScrollState()
        val sheetFadeBg = infinitySheetContainerColor()
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(sheetScroll)
                    .padding(top = 8.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (snapshot.studioSessionId == null) {
                    // 未绑定画室快捷卡：左键一键新建「剧场助手」画室，右键卡内原地平滑手风琴展开已有会话
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (animationsEnabled) {
                                    Modifier.animateContentSize(
                                        tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                                    )
                                } else Modifier,
                            ),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = stringResource(Res.string.theater_studio_bind_card_title),
                                    style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityButton(
                                    text = stringResource(Res.string.theater_studio_create_default_action),
                                    icon = Icons.Rounded.Add,
                                    variant = if (accordionExpanded) InfinityButtonVariant.Surface else InfinityButtonVariant.Primary,
                                    size = InfinityButtonSize.Standard,
                                    enabled = !bindingBusy,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        bindingBusy = true
                                        onCreateAndBindStudio(null) { bindingBusy = false }
                                    },
                                )
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(InfinityShapeTokens.Capsule)
                                        .infinityPointerHand()
                                        .clickable(enabled = !bindingBusy, role = Role.Button) {
                                            accordionExpanded = !accordionExpanded
                                        },
                                    shape = InfinityShapeTokens.Capsule,
                                    color = if (accordionExpanded) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        width = if (accordionExpanded) 1.2.dp else 0.75.dp,
                                        color = if (accordionExpanded) scheme.primary else scheme.outlineVariant.copy(alpha = 0.55f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.theater_studio_pick_existing),
                                            style = InfinityTypography.labelLarge.copy(
                                                fontWeight = if (accordionExpanded) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (accordionExpanded) scheme.primary else scheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = if (accordionExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = if (accordionExpanded) scheme.primary else scheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = accordionExpanded,
                                enter = if (animationsEnabled) {
                                    expandVertically(
                                        animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                                        expandFrom = Alignment.Top,
                                    ) + fadeIn(tween(180))
                                } else EnterTransition.None,
                                exit = if (animationsEnabled) {
                                    shrinkVertically(
                                        animationSpec = tween(180, easing = InfinityMotion.EmphasizedAccelerate),
                                        shrinkTowards = Alignment.Top,
                                    ) + fadeOut(tween(140))
                                } else ExitTransition.None,
                            ) {
                                TheaterStudioAccordionPicker(
                                    sessions = ordinarySessions,
                                    dailyAgents = dailyAgents,
                                    selectedSessionId = snapshot.studioSessionId,
                                    enabled = !bindingBusy,
                                    onSelectSession = { sid ->
                                        accordionExpanded = false
                                        bindingBusy = true
                                        onBindExistingStudio(sid) { bindingBusy = false }
                                    },
                                    onCreateWithAgent = { agentId ->
                                        accordionExpanded = false
                                        bindingBusy = true
                                        onCreateAndBindStudio(agentId) { bindingBusy = false }
                                    },
                                )
                            }
                        }
                    }
                }

                // 顶部两段切换：插画 / 视频
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(StoryStageMediaKind.IMAGE, stringResource(Res.string.theater_studio_mode_image)),
                        InfinitySegment(StoryStageMediaKind.VIDEO, stringResource(Res.string.theater_studio_mode_video)),
                    ),
                    selected = kind,
                    onSelect = { kind = it },
                    fillWidth = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 画面意图输入框
                InfinityTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(stringResource(Res.string.theater_studio_prompt_label)) },
                    placeholder = { Text(stringResource(Res.string.theater_studio_prompt_placeholder)) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 参考资产勾选条
                val totalSelectedRefs = selectedParticipantIds.size +
                    selectedSceneIds.size +
                    (if (kind == StoryStageMediaKind.VIDEO && firstFrameMediaId != null) 1 else 0) +
                    (if (kind == StoryStageMediaKind.IMAGE) selectedRefMediaIds.size else 0)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.theater_studio_refs_title),
                            style = InfinityTypography.titleSmall,
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(Res.string.theater_studio_refs_selected, totalSelectedRefs),
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val bleedPx = 24.dp.roundToPx()
                                val expandedWidth = if (constraints.hasBoundedWidth) {
                                    constraints.maxWidth + bleedPx * 2
                                } else {
                                    constraints.maxWidth
                                }
                                val placeable = measurable.measure(
                                    constraints.copy(minWidth = expandedWidth, maxWidth = expandedWidth),
                                )
                                layout(constraints.maxWidth, placeable.height) {
                                    placeable.placeRelative(-bleedPx, 0)
                                }
                            }
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (kind == StoryStageMediaKind.VIDEO) {
                            completedImages.take(4).forEach { img ->
                                val isSelected = firstFrameMediaId == img.id
                                val imgFile by produceState<File?>(null, img.studioSessionId, img.mediaPath) {
                                    val p = img.mediaPath ?: return@produceState
                                    value = withContext(Dispatchers.IO) {
                                        runCatching { resolveFile(img.studioSessionId, p)?.takeIf(File::isFile) }.getOrNull()
                                    }
                                }
                                StudioReferenceAssetTile(
                                    title = img.prompt.take(8).ifBlank { stringResource(Res.string.theater_studio_mode_image) },
                                    roleTag = stringResource(Res.string.theater_studio_ref_role_first_frame),
                                    imageFile = imgFile,
                                    fallbackIcon = Icons.Rounded.Image,
                                    selected = isSelected,
                                    onClick = { firstFrameMediaId = if (isSelected) null else img.id },
                                )
                            }
                        }
                        presentCharacters.forEach { seat ->
                            val isSelected = seat.id in selectedParticipantIds
                            val hasOverride = seat.roomPortraitOverride() != null
                            val portraitPath = seat.resolvePortrait(null)?.path ?: seat.avatarPath
                            val imgFile by produceState<File?>(null, portraitPath) {
                                val p = portraitPath?.takeIf(String::isNotBlank) ?: return@produceState
                                value = withContext(Dispatchers.IO) { File(p).takeIf(File::isFile) }
                            }
                            StudioReferenceAssetTile(
                                title = seat.displayName,
                                roleTag = stringResource(
                                    if (hasOverride) Res.string.theater_studio_ref_role_override
                                    else Res.string.theater_studio_ref_role_character,
                                ),
                                imageFile = imgFile,
                                fallbackIcon = Icons.Rounded.Portrait,
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) selectedParticipantIds.remove(seat.id)
                                    else selectedParticipantIds.add(seat.id)
                                },
                            )
                        }
                        snapshot.scenes.forEach { scene ->
                            val isSelected = scene.id in selectedSceneIds
                            val isActiveScene = scene.id == snapshot.activeSceneBindingId
                            val scenePath = remember(scene.manifestJson) { scene.manifest().primaryImagePath() }
                            val imgFile by produceState<File?>(null, scenePath) {
                                val p = scenePath?.takeIf(String::isNotBlank) ?: return@produceState
                                value = withContext(Dispatchers.IO) { File(p).takeIf(File::isFile) }
                            }
                            StudioReferenceAssetTile(
                                title = scene.name,
                                roleTag = stringResource(
                                    if (isActiveScene) Res.string.theater_studio_ref_role_scene
                                    else Res.string.theater_studio_ref_role_scene_other,
                                ),
                                imageFile = imgFile,
                                fallbackIcon = Icons.Rounded.Landscape,
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) selectedSceneIds.remove(scene.id)
                                    else selectedSceneIds.add(scene.id)
                                },
                            )
                        }
                        if (kind == StoryStageMediaKind.IMAGE) {
                            completedImages.take(3).forEach { img ->
                                val isSelected = img.id in selectedRefMediaIds
                                val imgFile by produceState<File?>(null, img.studioSessionId, img.mediaPath) {
                                    val p = img.mediaPath ?: return@produceState
                                    value = withContext(Dispatchers.IO) {
                                        runCatching { resolveFile(img.studioSessionId, p)?.takeIf(File::isFile) }.getOrNull()
                                    }
                                }
                                StudioReferenceAssetTile(
                                    title = img.prompt.take(8).ifBlank { stringResource(Res.string.theater_studio_mode_image) },
                                    roleTag = stringResource(Res.string.theater_studio_ref_role_keyframe),
                                    imageFile = imgFile,
                                    fallbackIcon = Icons.Rounded.Image,
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) selectedRefMediaIds.remove(img.id)
                                        else selectedRefMediaIds.add(img.id)
                                    },
                                )
                            }
                        }
                    }
                }

                // 参数组（插画模式合入「生成后替换场景立绘」开关 + 贴合下拉选单，绝不套第二层弹层）
                BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                    if (kind == StoryStageMediaKind.IMAGE) {
                        InfinitySettingsItem(
                            title = stringResource(Res.string.theater_studio_replace_scene_toggle),
                            subtitle = null,
                            icon = Icons.Rounded.Landscape,
                            trailingContent = {
                                InfinitySwitch(
                                    checked = replaceActiveScene,
                                    onCheckedChange = { replaceActiveScene = it },
                                )
                            },
                            onClick = { replaceActiveScene = !replaceActiveScene },
                        )
                        InfinityGroupDivider()
                    }
                    Box(modifier = Modifier.infinityMenuHost(active = aspectMenuOpen)) {
                        InfinitySettingsItem(
                            title = stringResource(Res.string.theater_studio_aspect_once_title),
                            icon = Icons.Rounded.Image,
                            trailingContent = { StudioDropdownValueSlot(aspectRatio) },
                            onClick = { aspectMenuOpen = true },
                        )
                        InfinityDropdownMenu(
                            expanded = aspectMenuOpen,
                            onDismissRequest = { aspectMenuOpen = false },
                            alignToAnchorEnd = true,
                            minWidth = 192.dp,
                        ) {
                            StudioAspectOptions.forEach { (ratio, labelRes) ->
                                InfinityMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = { Text(stringResource(labelRes), maxLines = 1, softWrap = false) },
                                    selected = aspectRatio == ratio,
                                    onClick = {
                                        aspectRatio = ratio
                                        aspectMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    if (kind == StoryStageMediaKind.VIDEO) {
                        InfinityGroupDivider()
                        Box(modifier = Modifier.infinityMenuHost(active = durationMenuOpen)) {
                            InfinitySettingsItem(
                                title = stringResource(Res.string.theater_studio_duration_title),
                                icon = Icons.Rounded.Movie,
                                trailingContent = {
                                    StudioDropdownValueSlot(stringResource(Res.string.theater_studio_duration_sec, durationSeconds))
                                },
                                onClick = { durationMenuOpen = true },
                            )
                            InfinityDropdownMenu(
                                expanded = durationMenuOpen,
                                onDismissRequest = { durationMenuOpen = false },
                                alignToAnchorEnd = true,
                                minWidth = 160.dp,
                            ) {
                                StudioDurationOptions.forEach { sec ->
                                    InfinityMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        text = { Text(stringResource(Res.string.theater_studio_duration_sec, sec), maxLines = 1, softWrap = false) },
                                        selected = durationSeconds == sec,
                                        onClick = {
                                            durationSeconds = sec
                                            durationMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (sheetScroll.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, sheetFadeBg))),
                )
            }
            }

            // 吸底分隔线 + 底部唯一主按钮
            HorizontalDivider(
                modifier = Modifier.padding(bottom = 10.dp),
                color = scheme.outlineVariant.copy(alpha = 0.35f),
            )
            InfinityButton(
                text = stringResource(
                    if (kind == StoryStageMediaKind.VIDEO) Res.string.theater_studio_dispatch_video
                    else Res.string.theater_studio_dispatch_image,
                ),
                icon = if (kind == StoryStageMediaKind.VIDEO) Icons.Rounded.Movie else Icons.Rounded.AutoAwesome,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                enabled = snapshot.studioSessionId != null && !bindingBusy,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val effectiveReplaceScene = kind == StoryStageMediaKind.IMAGE && replaceActiveScene
                    scope.launch {
                        onDispatch(
                            TheaterStudioDispatchRequest(
                                anchorMessageId = draft.anchorMessageId,
                                kind = kind,
                                userPrompt = prompt.trim(),
                                aspectRatio = aspectRatio,
                                durationSeconds = if (kind == StoryStageMediaKind.VIDEO) durationSeconds else null,
                                selectedParticipantIds = selectedParticipantIds.toList(),
                                selectedSceneBindingIds = selectedSceneIds.toList(),
                                selectedReferenceMediaIds = if (kind == StoryStageMediaKind.IMAGE) selectedRefMediaIds.toList() else emptyList(),
                                firstFrameMediaId = if (kind == StoryStageMediaKind.VIDEO) firstFrameMediaId else null,
                                suggestionId = draft.suggestionId,
                                purpose = if (effectiveReplaceScene) StoryStageMediaPurpose.SCENE_BACKDROP else draft.initialPurpose,
                                replaceActiveScene = effectiveReplaceScene,
                                targetSceneName = draft.initialTargetSceneName,
                            ),
                        )
                        onDismiss()
                    }
                },
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun StudioReferenceAssetTile(
    title: String,
    roleTag: String,
    imageFile: File?,
    fallbackIcon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.35f)
    Surface(
        modifier = Modifier
            .width(86.dp)
            .height(98.dp)
            .infinityPointerHand()
            .clickable(role = Role.Checkbox, onClick = onClick),
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 1.5.dp else 0.6.dp, borderColor),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (imageFile != null) {
                    val platformContext = LocalPlatformContext.current
                    val density = LocalDensity.current
                    val targetW = with(density) { 86.dp.roundToPx() }.coerceAtLeast(1)
                    val targetH = with(density) { 54.dp.roundToPx() }.coerceAtLeast(1)
                    val request = remember(imageFile, targetW, targetH, platformContext) {
                        ImageRequest.Builder(platformContext)
                            .data(imageFile)
                            .size(CoilSize(targetW, targetH))
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = roleTag,
                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 检视器「画室」页签（第 3 页签）：
 * 顶部画室连接条 + 二级分段（场景 / 图集）+ 房间场景切换/绑定/绘制 + 按时间排列的舞台图集 + 一键送入影视制作面板。
 */
@Composable
internal fun TheaterInspectorStudioTab(
    snapshot: StoryRoomSnapshot,
    libraryScenes: List<StorySceneAssetEntity>,
    exportingProduction: Boolean,
    resolveFile: suspend (studioSessionId: String, virtualPath: String) -> File?,
    onOpenBindStudio: () -> Unit,
    onOpenStudioSession: (studioSessionId: String) -> Unit,
    onSetActiveScene: (bindingId: String?, syncCast: Boolean) -> Unit,
    onRequestEditSceneCast: (SessionSceneAssetEntity) -> Unit = {},
    onBindLibraryScene: (sceneId: String) -> Unit,
    onUnbindRoomScene: (bindingId: String) -> Unit,
    onRequestDrawNewScene: () -> Unit,
    onOpenImageLightbox: (StoryStageMediaPayload) -> Unit,
    onPlayVideo: (StoryStageMediaPayload, File) -> Unit,
    onExportToProduction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    var subTab by rememberSaveable(snapshot.room.sessionId) { mutableStateOf(TheaterStudioSubTab.SCENES) }
    val links = LocalTheaterStageLinks.current
    if (links?.scenes == true) {
        androidx.compose.runtime.SideEffect {
            subTab = TheaterStudioSubTab.SCENES
            links.scenes = false
        }
    }
    var galleryFilter by rememberSaveable(snapshot.room.sessionId) { mutableStateOf(TheaterGalleryFilter.ALL) }
    var bindSceneMenuOpen by remember { mutableStateOf(false) }

    val completedMedia = remember(snapshot.allStageMedia) {
        snapshot.allStageMedia.filter { it.status == StoryStageMediaStatus.COMPLETED }
    }
    val imageCount = remember(completedMedia) { completedMedia.count { it.kind == StoryStageMediaKind.IMAGE } }
    val videoCount = remember(completedMedia) { completedMedia.count { it.kind == StoryStageMediaKind.VIDEO } }
    val filteredGallery = remember(completedMedia, galleryFilter) {
        when (galleryFilter) {
            TheaterGalleryFilter.ALL -> completedMedia
            TheaterGalleryFilter.IMAGE -> completedMedia.filter { it.kind == StoryStageMediaKind.IMAGE }
            TheaterGalleryFilter.VIDEO -> completedMedia.filter { it.kind == StoryStageMediaKind.VIDEO }
        }
    }
    val boundSourceSceneIds = remember(snapshot.scenes) {
        snapshot.scenes.mapNotNullTo(hashSetOf()) { it.sourceSceneId }
    }
    val availableLibraryScenes = remember(libraryScenes, boundSourceSceneIds) {
        libraryScenes.filter { it.id !in boundSourceSceneIds }
    }

    val activeCharactersById = remember(snapshot.participants) {
        snapshot.participants
            .filter { it.kind == "CHARACTER" && it.isActiveOnBranch() }
            .associateBy { it.id }
    }
    val scenesById = remember(snapshot.scenes) { snapshot.scenes.associateBy { it.id } }

    val moving = rememberAnimationsEnabled()
    Column(modifier.fillMaxSize()) {
        Crossfade(
            targetState = subTab,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            animationSpec = tween(if (moving) 160 else 0),
            label = "theater_inspector_studio",
        ) { visibleTab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "studio-controls") {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // 顶部画室连接状态条
                        val studioId = snapshot.studioSessionId
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val light = if (studioId == null) scheme.outline else domain.signalOn
                            Box(Modifier.size(12.dp).background(light.copy(.14f), CircleShape)
                                .padding(3.dp).background(light, CircleShape))
                            InfinityScrollingLine(Modifier.weight(1f)) {
                                Text(
                                    text = if (studioId != null) {
                                        snapshot.studioSessionTitle?.takeIf(String::isNotBlank)
                                            ?: stringResource(Res.string.theater_studio_badge)
                                    } else stringResource(Res.string.theater_studio_unbound),
                                    style = InfinityTypography.titleSmall,
                                    color = scheme.onSurface,
                                    softWrap = false,
                                )
                            }
                            if (studioId != null) {
                                InfinityButton(
                                    text = stringResource(Res.string.theater_studio_open_action),
                                    icon = Icons.Rounded.OpenInNew,
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    onClick = { onOpenStudioSession(studioId) },
                                )
                            } else {
                                InfinityButton(
                                    text = stringResource(Res.string.theater_studio_bind_action),
                                    icon = Icons.Rounded.Palette,
                                    variant = InfinityButtonVariant.Primary,
                                    size = InfinityButtonSize.Compact,
                                    onClick = onOpenBindStudio,
                                )
                            }
                        }

                        // 二级分段：场景 / 图集
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment(
                                    TheaterStudioSubTab.SCENES,
                                    stringResource(Res.string.theater_studio_subtab_scenes),
                                    count = snapshot.scenes.size.takeIf { it > 0 },
                                ),
                                InfinitySegment(
                                    TheaterStudioSubTab.GALLERY,
                                    stringResource(Res.string.theater_studio_subtab_gallery),
                                    count = completedMedia.size.takeIf { it > 0 },
                                ),
                            ),
                            selected = subTab,
                            compact = true,
                            onSelect = { subTab = it },
                            fillWidth = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (visibleTab == TheaterStudioSubTab.SCENES) {
                            if (snapshot.scenes.isEmpty()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = InfinityShapeTokens.Medium,
                                    color = scheme.surfaceContainerLow.copy(alpha = 0.72f),
                                    border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.25f)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Landscape,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            modifier = Modifier.size(24.dp),
                                        )
                                        Text(
                                            text = stringResource(Res.string.theater_scene_empty_room),
                                            style = InfinityTypography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            // 图集筛选 + 可见行缩略图 + 一键送入影视制作面板
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                InfinityFilterChip(
                                    selected = galleryFilter == TheaterGalleryFilter.ALL,
                                    onClick = { galleryFilter = TheaterGalleryFilter.ALL },
                                    label = { Text(stringResource(Res.string.theater_studio_filter_all, completedMedia.size)) },
                                )
                                Spacer(Modifier.width(8.dp))
                                InfinityFilterChip(
                                    selected = galleryFilter == TheaterGalleryFilter.IMAGE,
                                    onClick = { galleryFilter = TheaterGalleryFilter.IMAGE },
                                    label = { Text(stringResource(Res.string.theater_studio_filter_images, imageCount)) },
                                )
                                Spacer(Modifier.width(8.dp))
                                InfinityFilterChip(
                                    selected = galleryFilter == TheaterGalleryFilter.VIDEO,
                                    onClick = { galleryFilter = TheaterGalleryFilter.VIDEO },
                                    label = { Text(stringResource(Res.string.theater_studio_filter_videos, videoCount)) },
                                )
                            }

                            if (filteredGallery.isEmpty()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = InfinityShapeTokens.Medium,
                                    color = scheme.surfaceContainerLow.copy(alpha = 0.72f),
                                    border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.25f)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            modifier = Modifier.size(24.dp),
                                        )
                                        Text(
                                            text = stringResource(Res.string.theater_studio_gallery_empty),
                                            style = InfinityTypography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (visibleTab == TheaterStudioSubTab.SCENES) {
                    items(count = snapshot.scenes.size, key = { "scene:" + snapshot.scenes[it].id }) { index ->
                        val scene = snapshot.scenes[index]
                        val isActive = scene.id == snapshot.activeSceneBindingId
                        val linkedActors = remember(snapshot.sceneCastMap, scene.id, activeCharactersById) {
                            snapshot.sceneCastMap[scene.id].orEmpty().mapNotNull { activeCharactersById[it] }
                        }
                        InspectorRoomSceneItemRow(
                            ordinal = index,
                            count = snapshot.scenes.size,
                            scene = scene,
                            active = isActive,
                            linkedActors = linkedActors,
                            onSelect = { onSetActiveScene(if (isActive) null else scene.id, true) },
                            onSwitchWithCastSync = { onSetActiveScene(scene.id, true) },
                            onSwitchBackgroundOnly = { onSetActiveScene(scene.id, false) },
                            onEditCastGroup = { onRequestEditSceneCast(scene) },
                            onUnbind = { onUnbindRoomScene(scene.id) },
                        )
                    }
                    item(key = "scene-actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f).infinityMenuHost(active = bindSceneMenuOpen)) {
                                InfinityButton(
                                    text = stringResource(Res.string.theater_scene_bind_room_action),
                                    icon = Icons.Rounded.Add,
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    enabled = availableLibraryScenes.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { bindSceneMenuOpen = true },
                                )
                                InfinityDropdownMenu(
                                    expanded = bindSceneMenuOpen,
                                    onDismissRequest = { bindSceneMenuOpen = false },
                                    minWidth = 216.dp,
                                ) {
                                    availableLibraryScenes.forEach { libScene ->
                                        InfinityMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Landscape, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text(libScene.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            onClick = {
                                                bindSceneMenuOpen = false
                                                onBindLibraryScene(libScene.id)
                                            },
                                        )
                                    }
                                }
                            }
                            InfinityButton(
                                text = stringResource(Res.string.theater_scene_draw_new_action),
                                icon = Icons.Rounded.AutoAwesome,
                                variant = InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Compact,
                                modifier = Modifier.weight(1f),
                                onClick = onRequestDrawNewScene,
                            )
                        }
                    }
                } else {
                    // 沿用房间快照的时间倒序，只为可见行解析缩略图和播放文件。
                    items(count = filteredGallery.size, key = { "media:" + filteredGallery[it].id }) { index ->
                        val item = filteredGallery[index]
                        key(item.studioSessionId, item.mediaPath, item.posterPath, item.kind) {
                            InspectorGalleryThumbCard(
                                media = item,
                                ordinal = index,
                                count = filteredGallery.size,
                                scene = item.sceneBindingId?.let(scenesById::get),
                                resolveFile = resolveFile,
                                onOpenImage = { onOpenImageLightbox(item) },
                                onPlayVideo = { file -> onPlayVideo(item, file) },
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = subTab == TheaterStudioSubTab.GALLERY,
            enter = if (moving) fadeIn(tween(160)) + expandVertically(tween(160)) else EnterTransition.None,
            exit = if (moving) fadeOut(tween(160)) + shrinkVertically(tween(160)) else ExitTransition.None,
        ) {
            InfinityButton(
                text = stringResource(
                    if (exportingProduction) Res.string.theater_studio_exporting_production
                    else Res.string.theater_studio_send_production_cta,
                ),
                icon = Icons.Rounded.Theaters,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                enabled = !exportingProduction && snapshot.studioSessionId != null,
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                onClick = onExportToProduction,
            )
        }
    }
}

@Composable
private fun InspectorRoomSceneItemRow(
    ordinal: Int,
    count: Int,
    scene: SessionSceneAssetEntity,
    active: Boolean,
    linkedActors: List<SessionParticipantEntity>,
    onSelect: () -> Unit,
    onSwitchWithCastSync: () -> Unit,
    onSwitchBackgroundOnly: () -> Unit,
    onEditCastGroup: () -> Unit,
    onUnbind: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = studioRailColor()
    val image = remember(scene.manifestJson) {
        scene.manifest().primaryImagePath()?.takeIf(String::isNotBlank)?.let(::File)
    }
    val caption = scene.atmosphere.ifBlank { scene.description }.lineSequence().firstOrNull().orEmpty()
    val cast = linkedActors.joinToString("、") { it.displayName }
        .ifBlank { stringResource(Res.string.theater_scene_cast_unlinked) }
    var menuOpen by remember(scene.id) { mutableStateOf(false) }
    val moving = rememberAnimationsEnabled()
    val focus by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(if (moving) 180 else 0),
        label = "theater_scene_focus",
    )
    StudioMediaRail(ordinal, count, active) {
        Column(
            Modifier.fillMaxWidth().clip(InfinityShapeTokens.Medium)
                .background(ink.copy(alpha = 0.07f * focus))
                .infinityPointerHand().clickable(role = Role.Button, onClick = onSelect),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                InfinityScrollingLine(Modifier.weight(1f)) {
                    Text(
                        text = scene.name,
                        style = InfinityTypography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        softWrap = false,
                    )
                }
                Crossfade(
                    targetState = active,
                    animationSpec = tween(if (moving) 150 else 0),
                    label = "theater_scene_active",
                ) { current ->
                    if (current) {
                        TheaterStudioMicroBadge(
                            text = stringResource(Res.string.theater_scene_current_badge),
                            icon = Icons.Rounded.Check,
                            accent = ink,
                        )
                    }
                }
                Box(modifier = Modifier.infinityMenuHost(active = menuOpen)) {
                    InfinityIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(Res.string.mount_more_actions, scene.name),
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        onClick = { menuOpen = true },
                    )
                    InfinityDropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        alignToAnchorEnd = true,
                        minWidth = 204.dp,
                    ) {
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text(stringResource(Res.string.theater_scene_action_switch_sync)) },
                            selected = active,
                            onClick = {
                                menuOpen = false
                                onSwitchWithCastSync()
                            },
                        )
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text(stringResource(Res.string.theater_scene_action_switch_bg_only)) },
                            onClick = {
                                menuOpen = false
                                onSwitchBackgroundOnly()
                            },
                        )
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text(stringResource(Res.string.theater_scene_action_bind_cast)) },
                            onClick = {
                                menuOpen = false
                                onEditCastGroup()
                            },
                        )
                        InfinityMenuDivider()
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text(stringResource(Res.string.theater_studio_unbind_action)) },
                            destructive = true,
                            onClick = {
                                menuOpen = false
                                onUnbind()
                            },
                        )
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().height(80.dp).clip(InfinityShapeTokens.Small)
                    .background(scheme.surfaceContainerHigh),
            ) {
                val placeholder: @Composable () -> Unit = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Landscape, null, tint = scheme.onSurfaceVariant.copy(alpha = 0.6f))
                    }
                }
                if (image == null) placeholder() else InspectorGalleryArt(image, scene.name, scene = null, fallback = placeholder)
                if (caption.isNotBlank()) {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0.2f to Color.Transparent, 1f to InfinityPureBlack.copy(alpha = 0.8f)),
                        ),
                    )
                    InfinityScrollingLine(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                        Text(caption, style = InfinityTypography.labelMedium, color = InfinityPureWhite, softWrap = false)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (linkedActors.isNotEmpty()) InspectorSceneFaces(linkedActors)
                InfinityScrollingLine(Modifier.weight(1f)) {
                    Text(cast, style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun InspectorGalleryThumbCard(
    media: StoryStageMediaPayload,
    ordinal: Int,
    count: Int,
    scene: SessionSceneAssetEntity?,
    resolveFile: suspend (studioSessionId: String, virtualPath: String) -> File?,
    onOpenImage: () -> Unit,
    onPlayVideo: (File) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isVideo = media.kind == StoryStageMediaKind.VIDEO
    val thumbnailPath = if (isVideo) media.posterPath else media.mediaPath
    val resolvedFile by produceState<File?>(null, media.studioSessionId, thumbnailPath) {
        if (!thumbnailPath.isNullOrBlank()) {
            value = withContext(Dispatchers.IO) {
                runCatching { resolveFile(media.studioSessionId, thumbnailPath)?.takeIf(File::isFile) }.getOrNull()
            }
        }
    }
    val playableFile by produceState<File?>(null, media.studioSessionId, media.mediaPath, isVideo) {
        if (!isVideo) return@produceState
        val path = media.mediaPath ?: return@produceState
        value = withContext(Dispatchers.IO) { runCatching { resolveFile(media.studioSessionId, path) }.getOrNull() }
    }
    val fallback = stringResource(
        if (isVideo) Res.string.theater_inspector_gallery_video else Res.string.theater_inspector_gallery_illustration,
    )

    val ink = studioRailColor()
    val caption = remember(media.prompt, fallback) {
        media.prompt.trim().lineSequence().firstOrNull().orEmpty().ifBlank { fallback }
    }
    val duration = media.durationSeconds?.takeIf { isVideo && it > 0 }?.let { stringResource(Res.string.theater_studio_duration_sec, it) }
    val stamp = remember(media.createdAt) {
        media.createdAt.takeIf { it > 0 }?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(StudioTimeFormatter)
        }
    }
    StudioMediaRail(ordinal, count, active = false) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(InfinityShapeTokens.Medium)
                .infinityPointerHand().clickable(role = Role.Button) {
                    if (isVideo) playableFile?.let(onPlayVideo) else onOpenImage()
                }.padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(92.dp, 78.dp).clip(InfinityShapeTokens.Small)
                    .background(scheme.surfaceContainerHigh),
            ) {
                val thumbnail = resolvedFile
                val placeholder: @Composable () -> Unit = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.Image,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (thumbnail != null) {
                    InspectorGalleryArt(thumbnail, caption, scene, placeholder)
                } else {
                    placeholder()
                }
                if (isVideo) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = InfinityPureWhite,
                        modifier = Modifier.align(Alignment.Center).size(32.dp)
                            .background(InfinityPureBlack.copy(alpha = 0.56f), CircleShape).padding(5.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.Image,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(14.dp),
                    )
                    InfinityMetaLine(
                        segments = listOfNotNull(fallback, stamp),
                        style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = ink,
                        maxLines = 1,
                    )
                }
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        segments = listOfNotNull(caption, duration),
                        style = InfinityTypography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                }
                InfinityMetaLine(
                    segments = listOfNotNull(scene?.name, media.aspectRatio.takeIf { it.isNotBlank() }),
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun studioRailColor(): Color =
    lerp(MaterialTheme.colorScheme.primary, MaterialTheme.infinityDomainColors.success, 0.55f)

@Composable
private fun StudioMediaNumber(ordinal: Int, tone: Color) {
    Text(
        text = (ordinal + 1).toString().padStart(2, '0'),
        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum", letterSpacing = 0.75.sp),
        color = tone,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
    )
}

/** 以筛选后的实际顺位标记，每行向两端延伸半个行距，首尾收束在节点。 */
@Composable
private fun StudioMediaRail(
    ordinal: Int,
    count: Int,
    active: Boolean,
    content: @Composable () -> Unit,
) {
    val ink = studioRailColor()
    val scheme = MaterialTheme.colorScheme
    val digits = count.toString().length.coerceAtLeast(2)
    val railWidth = with(LocalDensity.current) {
        (8.dp + 9.sp.toDp() * digits).coerceAtLeast(26.dp)
    }
    Box(
        Modifier.fillMaxWidth().drawWithContent {
            val inset = railWidth.toPx() / 2
            val node = Offset(if (layoutDirection == LayoutDirection.Ltr) inset else size.width - inset, 22.dp.toPx())
            val axis = ink.copy(alpha = 0.32f)
            val gap = 4.dp.toPx()
            val radius = 6.dp.toPx()
            if (ordinal > 0) drawLine(axis, Offset(node.x, -gap), node - Offset(0f, radius), 0.75.dp.toPx())
            if (ordinal + 1 < count) {
                drawLine(axis, node + Offset(0f, radius), Offset(node.x, size.height + gap), 0.75.dp.toPx())
            }
            drawCircle(ink.copy(alpha = if (active) 0.24f else 0.10f), radius, node)
            drawCircle(ink.copy(alpha = if (active) 1f else 0.65f), if (active) 3.dp.toPx() else 2.dp.toPx(), node)
            drawContent()
        },
    ) {
        Box(Modifier.width(railWidth).padding(top = 31.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.background(scheme.surface, InfinityShapeTokens.XSmall)) {
                StudioMediaNumber(ordinal, if (active) ink else scheme.onSurfaceVariant)
            }
        }
        Box(Modifier.fillMaxWidth().padding(start = railWidth + 6.dp)) { content() }
    }
}

/**
 * 房间设置中的「视觉画室」分段（无冗余灰字脚注，闭合枚举严格用贴合下拉选单）。
 */
@Composable
internal fun TheaterRoomSettingsStudioSection(
    snapshot: StoryRoomSnapshot,
    onOpenBindStudio: () -> Unit,
    onUpdateStudioConfig: (StoryRoomStudioConfig) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val config = snapshot.studioConfig
    var aspectMenuOpen by remember { mutableStateOf(false) }
    var triggerMenuOpen by remember { mutableStateOf(false) }
    var styleDialogOpen by remember { mutableStateOf(false) }
    var styleDraft by remember(config.styleAnchor) { mutableStateOf(config.styleAnchor) }

    Text(
        text = stringResource(Res.string.theater_studio_section_title),
        style = MaterialTheme.typography.labelMedium,
        color = scheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
        InfinitySettingsItem(
            title = stringResource(Res.string.theater_studio_bind_title),
            subtitle = null,
            icon = Icons.Rounded.Palette,
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = snapshot.studioSessionTitle?.takeIf(String::isNotBlank)
                            ?: stringResource(Res.string.theater_studio_unbound),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
            onClick = onOpenBindStudio,
        )
        InfinityGroupDivider()
        Box(modifier = Modifier.infinityMenuHost(active = aspectMenuOpen)) {
            InfinitySettingsItem(
                title = stringResource(Res.string.theater_studio_aspect_title),
                subtitle = null,
                icon = Icons.Rounded.Image,
                trailingContent = { StudioDropdownValueSlot(config.defaultAspectRatio) },
                onClick = { aspectMenuOpen = true },
            )
            InfinityDropdownMenu(
                expanded = aspectMenuOpen,
                onDismissRequest = { aspectMenuOpen = false },
                alignToAnchorEnd = true,
                minWidth = 192.dp,
            ) {
                StudioAspectOptions.forEach { (ratio, labelRes) ->
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text(stringResource(labelRes), maxLines = 1, softWrap = false) },
                        selected = config.defaultAspectRatio == ratio,
                        onClick = {
                            aspectMenuOpen = false
                            onUpdateStudioConfig(config.copy(defaultAspectRatio = ratio))
                        },
                    )
                }
            }
        }
        InfinityGroupDivider()
        InfinitySettingsItem(
            title = stringResource(Res.string.theater_studio_style_title),
            subtitle = null,
            icon = Icons.Rounded.Brush,
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = config.styleAnchor.ifBlank { stringResource(Res.string.theater_studio_style_empty) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
            onClick = {
                styleDraft = config.styleAnchor
                styleDialogOpen = true
            },
        )
        InfinityGroupDivider()
        Box(modifier = Modifier.infinityMenuHost(active = triggerMenuOpen)) {
            val triggerLabel = stringResource(
                when (config.triggerMode) {
                    StoryStudioTriggerMode.MANUAL_ONLY -> Res.string.theater_studio_trigger_manual
                    StoryStudioTriggerMode.HOST_SUGGEST -> Res.string.theater_studio_trigger_suggest
                },
            )
            InfinitySettingsItem(
                title = stringResource(Res.string.theater_studio_trigger_title),
                subtitle = null,
                icon = Icons.Rounded.Tune,
                trailingContent = { StudioDropdownValueSlot(triggerLabel) },
                onClick = { triggerMenuOpen = true },
            )
            InfinityDropdownMenu(
                expanded = triggerMenuOpen,
                onDismissRequest = { triggerMenuOpen = false },
                alignToAnchorEnd = true,
                minWidth = 220.dp,
            ) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text(stringResource(Res.string.theater_studio_trigger_manual), maxLines = 1, softWrap = false) },
                    selected = config.triggerMode == StoryStudioTriggerMode.MANUAL_ONLY,
                    onClick = {
                        triggerMenuOpen = false
                        onUpdateStudioConfig(config.copy(triggerMode = StoryStudioTriggerMode.MANUAL_ONLY))
                    },
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text(stringResource(Res.string.theater_studio_trigger_suggest), maxLines = 1, softWrap = false) },
                    selected = config.triggerMode == StoryStudioTriggerMode.HOST_SUGGEST,
                    onClick = {
                        triggerMenuOpen = false
                        onUpdateStudioConfig(config.copy(triggerMode = StoryStudioTriggerMode.HOST_SUGGEST))
                    },
                )
            }
        }
    }

    if (styleDialogOpen) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_studio_style_title),
            message = "",
            confirmText = stringResource(Res.string.shared_btn_save),
            cancelText = stringResource(Res.string.common_btn_cancel),
            onCancel = { styleDialogOpen = false },
            onConfirm = {
                onUpdateStudioConfig(config.copy(styleAnchor = styleDraft.trim()))
                styleDialogOpen = false
            },
            content = {
                InfinityTextField(
                    value = styleDraft,
                    onValueChange = { styleDraft = it },
                    placeholder = { Text(stringResource(Res.string.theater_studio_style_hint)) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }
}

private data class StudioAgentSessionGroup(
    val agentId: String,
    val agentName: String,
    val agentIcon: String,
    val agentColor: String,
    val agentAvatarPath: String?,
    val isTheaterAssistant: Boolean,
    val sessions: List<TheaterStudioSessionOption>,
)

/**
 * 卡内原地平滑展开的「智能体 → 会话」手风琴选择器（对齐已确认原型 P3，严禁跳变）：
 * - 置顶并默认展开内置「剧场助手」分组；
 * - 每个智能体分组使用 AnimatedVisibility(expandVertically + fadeIn) + animateContentSize 平滑过渡；
 * - 底部提供原地平滑展开的「用其他智能体新建」列表，绝不弹第二层弹层。
 */
@Composable
internal fun TheaterStudioAccordionPicker(
    sessions: List<TheaterStudioSessionOption>,
    dailyAgents: List<AgentEntity>,
    selectedSessionId: String?,
    enabled: Boolean = true,
    onSelectSession: (studioSessionId: String) -> Unit,
    onCreateWithAgent: (agentId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()
    val groups = remember(sessions, dailyAgents) {
        val agentsById = dailyAgents.associateBy { it.id }
        sessions
            .groupBy { it.agentId.ifBlank { "__unknown__" } }
            .entries
            .map { (agentId, items) ->
                val agent = agentsById[agentId]
                val first = items.first()
                StudioAgentSessionGroup(
                    agentId = agentId,
                    agentName = first.agentName?.takeIf(String::isNotBlank)
                        ?: agent?.name?.takeIf(String::isNotBlank)
                        ?: "AI",
                    agentIcon = first.agentIcon.ifBlank { agent?.icon.orEmpty() },
                    agentColor = first.agentColor.ifBlank { agent?.color.orEmpty() },
                    agentAvatarPath = first.agentAvatarPath ?: agent?.avatarPath,
                    isTheaterAssistant = PresetAgents.isTheaterAssistant(agentId),
                    sessions = items.sortedByDescending { it.updatedAt },
                )
            }
            .sortedWith(
                compareByDescending<StudioAgentSessionGroup> { it.isTheaterAssistant }
                    .thenByDescending { it.sessions.firstOrNull()?.updatedAt ?: 0L },
            )
    }
    val expandedAgentIds = remember(groups) {
        mutableStateListOf<String>().apply {
            val defaultExpanded = groups.firstOrNull { it.isTheaterAssistant }?.agentId ?: groups.firstOrNull()?.agentId
            if (defaultExpanded != null) add(defaultExpanded)
        }
    }
    var otherAgentsExpanded by remember { mutableStateOf(false) }
    val otherAgents = remember(dailyAgents) {
        dailyAgents.filterNot { PresetAgents.isTheaterAssistant(it.id) }
    }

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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (animationsEnabled) {
                    Modifier.animateContentSize(
                        tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                    )
                } else Modifier,
            ),
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainerLowest,
        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        val pickerScroll = rememberScrollState()
        val thumbColor = scheme.onSurfaceVariant.copy(alpha = 0.30f)
        val fadeColor = scheme.surfaceContainerLowest
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 194.dp)
                .drawWithContent {
                    drawContent()
                    val maxScroll = pickerScroll.maxValue
                    if (maxScroll > 0) {
                        val trackInset = 8.dp.toPx()
                        val trackHeight = (size.height - trackInset * 2f).coerceAtLeast(1f)
                        val contentHeight = size.height + maxScroll.toFloat()
                        val thumbHeight = (trackHeight * (size.height / contentHeight)).coerceIn(22.dp.toPx(), trackHeight)
                        val fraction = (pickerScroll.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
                        val thumbTop = trackInset + (trackHeight - thumbHeight) * fraction
                        val thumbWidth = 3.dp.toPx()
                        drawRoundRect(
                            color = thumbColor,
                            topLeft = Offset(size.width - thumbWidth - 3.dp.toPx(), thumbTop),
                            size = Size(thumbWidth, thumbHeight),
                            cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f),
                        )
                    }
                },
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(pickerScroll)
                .padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            groups.forEachIndexed { idx, group ->
                if (idx > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                    )
                }
                val isExpanded = group.agentId in expandedAgentIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .infinityPointerHand()
                        .clickable(enabled = enabled, role = Role.Button) {
                            if (isExpanded) expandedAgentIds.remove(group.agentId)
                            else expandedAgentIds.add(group.agentId)
                        }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (group.isTheaterAssistant && group.agentAvatarPath.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(scheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Theaters,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    } else {
                        AgentAvatar(
                            icon = group.agentIcon,
                            color = group.agentColor,
                            seed = group.agentId,
                            name = group.agentName,
                            photoUri = group.agentAvatarPath,
                            size = 22.dp,
                        )
                    }
                    Text(
                        text = group.agentName,
                        style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${group.sessions.size}",
                        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandEnter,
                    exit = collapseExit,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        group.sessions.forEach { opt ->
                            val selected = opt.sessionId == selectedSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) scheme.primary.copy(alpha = 0.10f) else Color.Transparent)
                                    .infinityPointerHand()
                                    .clickable(enabled = enabled, role = Role.Button) {
                                        onSelectSession(opt.sessionId)
                                    }
                                    .padding(start = 34.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = opt.title,
                                    style = InfinityTypography.bodySmall.copy(
                                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                    ),
                                    color = if (selected) scheme.primary else scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                val compactTime = remember(opt.updatedAt) { formatCompactStudioSessionTime(opt.updatedAt) }
                                if (compactTime.isNotEmpty() && !selected) {
                                    Text(
                                        text = compactTime,
                                        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (otherAgents.isNotEmpty()) {
                if (groups.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .infinityPointerHand()
                        .clickable(enabled = enabled, role = Role.Button) {
                            otherAgentsExpanded = !otherAgentsExpanded
                        }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(Res.string.theater_studio_create_with_other_agent),
                        style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = if (otherAgentsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                AnimatedVisibility(
                    visible = otherAgentsExpanded,
                    enter = expandEnter,
                    exit = collapseExit,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        otherAgents.forEach { agent ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .infinityPointerHand()
                                    .clickable(enabled = enabled, role = Role.Button) {
                                        otherAgentsExpanded = false
                                        onCreateWithAgent(agent.id)
                                    }
                                    .padding(start = 30.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AgentAvatar(
                                    icon = agent.icon,
                                    color = agent.color,
                                    seed = agent.id,
                                    name = agent.name,
                                    photoUri = agent.avatarPath,
                                    size = 20.dp,
                                )
                                Text(
                                    text = agent.name,
                                    style = InfinityTypography.bodySmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (pickerScroll.canScrollBackward) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(14.dp)
                    .background(Brush.verticalGradient(listOf(fadeColor, Color.Transparent))),
            )
        }
        if (pickerScroll.canScrollForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, fadeColor))),
            )
        }
        }
    }
}

private val StudioTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val StudioDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d")

private fun formatCompactStudioSessionTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return runCatching {
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zone)
        if (zdt.toLocalDate() == LocalDate.now(zone)) {
            zdt.format(StudioTimeFormatter)
        } else {
            zdt.format(StudioDateFormatter)
        }
    }.getOrDefault("")
}

/** 绑定 / 切换 / 新建房间画室会话的单层弹层（默认一键新建「剧场助手」画室 + 平滑手风琴按智能体选会话）。 */
@Composable
internal fun TheaterBindStudioSheet(
    show: Boolean,
    snapshot: StoryRoomSnapshot,
    dailyAgents: List<AgentEntity>,
    loadOrdinarySessions: suspend () -> List<TheaterStudioSessionOption>,
    onCreateAndBind: (agentId: String?) -> Unit,
    onBindExisting: (studioSessionId: String) -> Unit,
    onUnbind: () -> Unit,
    onOpenStudio: (studioSessionId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    val scheme = MaterialTheme.colorScheme
    var sessions by remember { mutableStateOf<List<TheaterStudioSessionOption>>(emptyList()) }

    LaunchedEffect(show) {
        if (show) {
            sessions = withContext(Dispatchers.IO) { runCatching { loadOrdinarySessions() }.getOrDefault(emptyList()) }
        }
    }

    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = stringResource(Res.string.theater_studio_bind_title),
        scrollContent = false,
        dragGesturesEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val currentStudioId = snapshot.studioSessionId
            if (currentStudioId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_studio_open_action),
                        icon = Icons.Rounded.OpenInNew,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onOpenStudio(currentStudioId)
                        },
                    )
                    InfinityButton(
                        text = stringResource(Res.string.theater_studio_unbind_action),
                        icon = Icons.Rounded.LinkOff,
                        variant = InfinityButtonVariant.AccentSurface,
                        accentOverride = scheme.error,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onUnbind()
                            onDismiss()
                        },
                    )
                }
            }

            InfinityButton(
                text = stringResource(Res.string.theater_studio_create_default_action),
                icon = Icons.Rounded.Add,
                variant = if (currentStudioId == null) InfinityButtonVariant.Primary else InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Standard,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onCreateAndBind(null)
                    onDismiss()
                },
            )

            Text(
                text = stringResource(Res.string.theater_studio_pick_existing),
                style = InfinityTypography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            TheaterStudioAccordionPicker(
                sessions = sessions,
                dailyAgents = dailyAgents,
                selectedSessionId = currentStudioId,
                onSelectSession = { sid ->
                    onBindExisting(sid)
                    onDismiss()
                },
                onCreateWithAgent = { agentId ->
                    onCreateAndBind(agentId)
                    onDismiss()
                },
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** 单层弹层：为单个房间场景勾选常驻演员组（切换场景时自动同步在场/暂离状态）。 */
@Composable
internal fun TheaterSceneCastPickerSheet(
    scene: SessionSceneAssetEntity?,
    participants: List<SessionParticipantEntity>,
    initialSelectedIds: List<String>,
    onSave: (sceneBindingId: String, participantIds: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    if (scene == null) return
    val scheme = MaterialTheme.colorScheme
    val characters = remember(participants) {
        participants.filter { it.kind == "CHARACTER" && it.isActiveOnBranch() }
    }
    val selectedIds = remember(scene.id, initialSelectedIds) {
        mutableStateListOf<String>().apply { addAll(initialSelectedIds) }
    }

    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.theater_scene_cast_dialog_title),
        scrollContent = false,
        dragGesturesEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Landscape,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = scene.name,
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (characters.isEmpty()) {
                Text(
                    text = stringResource(Res.string.theater_scene_cast_dialog_empty),
                    style = InfinityTypography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                    characters.forEachIndexed { idx, seat ->
                        if (idx > 0) InfinityGroupDivider()
                        val checked = seat.id in selectedIds
                        InfinitySettingsItem(
                            title = seat.displayName,
                            subtitle = null,
                            icon = Icons.Rounded.Groups,
                            trailingContent = {
                                InfinitySwitch(
                                    checked = checked,
                                    onCheckedChange = { on ->
                                        if (on) {
                                            if (seat.id !in selectedIds) selectedIds.add(seat.id)
                                        } else {
                                            selectedIds.remove(seat.id)
                                        }
                                    },
                                )
                            },
                            onClick = {
                                if (checked) selectedIds.remove(seat.id) else selectedIds.add(seat.id)
                            },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss,
                )
                InfinityButton(
                    text = stringResource(Res.string.shared_btn_save),
                    icon = Icons.Rounded.Check,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onSave(scene.id, selectedIds.toList())
                        onDismiss()
                    },
                )
            }
        }
    }
}

private data class ChapterCompileRangeChoice(
    val key: String,
    val label: String,
    val fromBookmarkId: String? = null,
    val recentLimit: Int? = null,
)

/**
 * 单层弹层：委派已绑定的协作者智能体会话整编小说章节（零黑盒，智能体调用 theater_query(export_transcript) 成稿）。
 * 严禁弹层套弹层：若尚未绑定协作者会话，点击「绑定」会先关闭本层再打开绑定会话层。
 */
@Composable
internal fun TheaterChapterCompileSheet(
    show: Boolean,
    snapshot: StoryRoomSnapshot,
    dispatching: Boolean,
    onOpenBindStudio: () -> Unit,
    onDispatch: (TheaterChapterCompileRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val activeBookmarks = remember(snapshot.bookmarks) {
        snapshot.bookmarks.filter { it.isOnActiveBranch }.sortedByDescending { it.createdAt }
    }
    val recent20Label = stringResource(Res.string.theater_chapter_compile_range_recent_20)
    val allActiveLabel = stringResource(Res.string.theater_chapter_compile_range_all)
    val bookmarkRanges = activeBookmarks.map { bm ->
        ChapterCompileRangeChoice(
            key = "bm:${bm.id}",
            label = stringResource(Res.string.theater_chapter_compile_range_bookmark_to_now, bm.title),
            fromBookmarkId = bm.id,
        )
    }
    val rangeChoices = remember(bookmarkRanges, recent20Label, allActiveLabel) {
        bookmarkRanges + listOf(
            ChapterCompileRangeChoice(key = "recent_20", label = recent20Label, recentLimit = 20),
            ChapterCompileRangeChoice(key = "all", label = allActiveLabel),
        )
    }
    var selectedRangeKey by remember(snapshot.room.sessionId, rangeChoices.firstOrNull()?.key) {
        mutableStateOf(rangeChoices.firstOrNull()?.key ?: "recent_20")
    }
    val selectedRange = rangeChoices.firstOrNull { it.key == selectedRangeKey } ?: rangeChoices.first()
    var rangeMenuOpen by remember { mutableStateOf(false) }

    val defaultActLabel = stringResource(Res.string.theater_bookmarks_default_act)
    val defaultChapterTitle = remember(snapshot.scenario.currentAct, snapshot.bookmarks.size, defaultActLabel) {
        snapshot.scenario.currentAct.trim().takeIf(String::isNotBlank)
            ?: "$defaultActLabel #${snapshot.bookmarks.size + 1}"
    }
    var chapterTitle by remember(snapshot.room.sessionId, defaultChapterTitle) {
        mutableStateOf(defaultChapterTitle)
    }
    var includeStateSummary by remember(snapshot.room.sessionId) { mutableStateOf(true) }
    var archiveToLibrary by remember(snapshot.room.sessionId) { mutableStateOf(false) }

    val visibleItems = remember(snapshot.timeline) {
        snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>()
    }
    val directorCueCount = remember(visibleItems) { visibleItems.count { it.authorKind == "DIRECTOR" } }
    val inStoryCount = remember(visibleItems, directorCueCount) { visibleItems.size - directorCueCount }
    val rangeSubtitle = if (directorCueCount > 0) {
        stringResource(Res.string.theater_chapter_compile_range_filtered, directorCueCount)
    } else {
        stringResource(Res.string.theater_chapter_compile_range_clean, inStoryCount)
    }

    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = stringResource(Res.string.theater_chapter_compile_title),
        scrollContent = false,
        dragGesturesEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val studioId = snapshot.studioSessionId
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Medium,
                color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
                border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.25f else 0.45f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (studioId != null) domain.signalOn else scheme.outlineVariant),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (studioId != null) {
                                snapshot.studioSessionTitle?.takeIf(String::isNotBlank)
                                    ?: stringResource(Res.string.theater_studio_badge)
                            } else {
                                stringResource(Res.string.theater_studio_unbound)
                            },
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(Res.string.theater_chapter_compile_agent_hint),
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (studioId == null) {
                        InfinityButton(
                            text = stringResource(Res.string.theater_studio_bind_action),
                            icon = Icons.Rounded.SmartToy,
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Compact,
                            onClick = {
                                onDismiss()
                                onOpenBindStudio()
                            },
                        )
                    }
                }
            }

            BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.infinityMenuHost(active = rangeMenuOpen)) {
                    InfinitySettingsItem(
                        title = stringResource(Res.string.theater_chapter_compile_range_title),
                        subtitle = rangeSubtitle,
                        icon = Icons.Rounded.History,
                        trailingContent = { StudioDropdownValueSlot(selectedRange.label) },
                        onClick = { rangeMenuOpen = true },
                    )
                    InfinityDropdownMenu(
                        expanded = rangeMenuOpen,
                        onDismissRequest = { rangeMenuOpen = false },
                        alignToAnchorEnd = true,
                        minWidth = 224.dp,
                    ) {
                        rangeChoices.forEach { choice ->
                            InfinityMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (choice.fromBookmarkId != null) Icons.Rounded.AutoStories else Icons.Rounded.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text(choice.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = choice.key == selectedRange.key,
                                onClick = {
                                    selectedRangeKey = choice.key
                                    rangeMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }

            InfinityTextField(
                value = chapterTitle,
                onValueChange = { chapterTitle = it },
                label = { Text(stringResource(Res.string.theater_chapter_compile_title_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                InfinitySettingsItem(
                    title = stringResource(Res.string.theater_chapter_compile_include_state),
                    icon = Icons.Rounded.Tune,
                    trailingContent = {
                        InfinitySwitch(
                            checked = includeStateSummary,
                            onCheckedChange = { includeStateSummary = it },
                        )
                    },
                    onClick = { includeStateSummary = !includeStateSummary },
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    title = stringResource(Res.string.theater_chapter_compile_archive_library),
                    icon = Icons.Rounded.Inventory2,
                    trailingContent = {
                        InfinitySwitch(
                            checked = archiveToLibrary,
                            onCheckedChange = { archiveToLibrary = it },
                        )
                    },
                    onClick = { archiveToLibrary = !archiveToLibrary },
                )
            }

            InfinityButton(
                text = stringResource(Res.string.theater_chapter_compile_dispatch_cta),
                icon = Icons.Rounded.AutoStories,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                enabled = studioId != null && !dispatching && chapterTitle.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onDispatch(
                        TheaterChapterCompileRequest(
                            roomSessionId = snapshot.room.sessionId,
                            chapterTitle = chapterTitle.trim(),
                            fromBookmarkId = selectedRange.fromBookmarkId,
                            recentLimit = selectedRange.recentLimit,
                            includeStateDelta = includeStateSummary,
                            archiveToLibrary = archiveToLibrary,
                        ),
                    )
                },
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** 将舞台插画保存/设为房间场景的简洁命名确认框。 */
@Composable
internal fun TheaterPromoteSceneDialog(
    target: StoryStageMediaPayload?,
    writeBackToLibrary: Boolean,
    defaultName: String,
    onConfirm: (name: String, writeBack: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    if (target == null) return
    var nameDraft by remember(target.id, defaultName) { mutableStateOf(defaultName) }
    InfinityConfirmDialog(
        title = stringResource(
            if (writeBackToLibrary) Res.string.theater_studio_action_save_scene
            else Res.string.theater_studio_action_set_backdrop,
        ),
        message = "",
        confirmText = stringResource(Res.string.shared_btn_save),
        cancelText = stringResource(Res.string.common_btn_cancel),
        confirmEnabled = nameDraft.trim().isNotEmpty(),
        onCancel = onDismiss,
        onConfirm = {
            onConfirm(nameDraft.trim(), writeBackToLibrary)
            onDismiss()
        },
        content = {
            InfinityTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                label = { Text(stringResource(Res.string.theater_scene_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

/** 舞台图片多图灯箱浮层（复用全站统一 ImageLightboxGallery）。 */
@Composable
internal fun TheaterStageMediaLightboxOverlay(
    images: List<StoryStageMediaPayload>,
    initialMediaId: String?,
    resolveFile: suspend (studioSessionId: String, virtualPath: String) -> File?,
    onDismiss: () -> Unit,
) {
    if (initialMediaId == null || images.isEmpty()) return
    val resolvedPages by produceState<List<ImageLightboxPage>>(initialValue = emptyList(), images) {
        value = withContext(Dispatchers.IO) {
            images.mapNotNull { item ->
                val path = item.mediaPath ?: return@mapNotNull null
                val file = runCatching { resolveFile(item.studioSessionId, path) }.getOrNull()
                    ?.takeIf(File::exists) ?: return@mapNotNull null
                ImageLightboxPage(
                    imageUrl = file.toURI().toString(),
                    model = file,
                )
            }
        }
    }
    if (resolvedPages.isEmpty()) return
    val startIndex = remember(images, initialMediaId) {
        images.indexOfFirst { it.id == initialMediaId }.coerceAtLeast(0)
    }.coerceAtMost(resolvedPages.lastIndex)

    ImageLightboxGallery(
        pages = resolvedPages,
        startIndex = startIndex,
        onDismiss = onDismiss,
    )
}

/** 舞台视频播放弹窗（Android 使用 Media3 全屏播放器；桌面端走系统外部播放器并在不可用时回退内置对话框）。 */
@Composable
internal fun TheaterStageVideoPlayerOverlay(
    target: Pair<StoryStageMediaPayload, File>?,
    onOpenExternalVideo: (File) -> Boolean,
    onDismiss: () -> Unit,
) {
    val pair = target ?: return
    val (media, file) = pair
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    LaunchedEffect(pair, isDesktop) {
        if (isDesktop && onOpenExternalVideo(file)) {
            onDismiss()
        }
    }
    if (isDesktop) return
    val available = remember(media.id, file.absolutePath) {
        MediaResolution.Available(
            ref = MediaRef(
                path = media.mediaPath ?: file.name,
                mimeType = media.mimeType ?: "video/mp4",
                kind = MediaKind.VIDEO,
                sizeBytes = file.length().coerceAtLeast(0L),
                width = media.width,
                height = media.height,
                durationMs = media.durationSeconds?.times(1000L),
            ),
            source = MediaSource.LocalFile(file),
        )
    }
    val playerSession = rememberMediaPlayerSession(available = available)
    LaunchedEffect(playerSession) {
        playerSession.play()
    }
    FullscreenVideoDialog(
        session = playerSession,
        onDismiss = onDismiss,
    )
}

@Composable
private fun StudioDropdownValueSlot(label: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun resolveMediaFrameAspectRatio(aspectRatio: String, width: Int?, height: Int?): Float {
    if (width != null && height != null && width > 0 && height > 0) {
        return (width.toFloat() / height.toFloat()).coerceIn(0.65f, 2.35f)
    }
    return when (aspectRatio.trim()) {
        "3:2" -> 3f / 2f
        "4:3" -> 4f / 3f
        "1:1" -> 1f
        "3:4" -> 3f / 4f
        "9:16" -> 0.72f
        "21:9" -> 21f / 9f
        else -> 16f / 9f
    }
}
