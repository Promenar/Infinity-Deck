package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.common.fullscreenBodyInsets
import com.promenar.infinity.platform.platformFullscreenDialogProperties
import com.promenar.infinity.platform.PlatformSystemBarEffect
import com.promenar.infinity.ui.common.FullscreenHeader
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryOpaquePortraitScenePolicy
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.StoryPortraitMediaKind
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityDarkDomainColors
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import java.io.File
import java.util.Locale
import coil3.compose.LocalPlatformContext
import com.promenar.infinity.platform.PlatformDialogWindowEffect
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_action_close
import com.promenar.infinity.resources.theater_mood_angry
import com.promenar.infinity.resources.theater_mood_happy
import com.promenar.infinity.resources.theater_mood_nervous
import com.promenar.infinity.resources.theater_mood_neutral
import com.promenar.infinity.resources.theater_mood_sad
import com.promenar.infinity.resources.theater_mood_serious
import com.promenar.infinity.resources.theater_mood_surprised
import com.promenar.infinity.resources.theater_opaque_policy_portrait_first
import com.promenar.infinity.resources.theater_opaque_policy_scene_first
import com.promenar.infinity.resources.theater_portrait_badge_dynamic
import com.promenar.infinity.resources.theater_portrait_clear_view_cd
import com.promenar.infinity.resources.theater_portrait_current_mood
import com.promenar.infinity.resources.theater_portrait_kind_animated
import com.promenar.infinity.resources.theater_portrait_kind_static
import com.promenar.infinity.resources.theater_portrait_kind_video
import com.promenar.infinity.resources.theater_portrait_lightbox_cd
import com.promenar.infinity.resources.theater_portrait_lightbox_pack_badge
import com.promenar.infinity.resources.theater_portrait_lightbox_room_badge
import com.promenar.infinity.resources.theater_portrait_mode_ambient
import com.promenar.infinity.resources.theater_portrait_mode_ambient_desc
import com.promenar.infinity.resources.theater_portrait_mode_ambient_short
import com.promenar.infinity.resources.theater_portrait_mode_card_backdrop
import com.promenar.infinity.resources.theater_portrait_mode_card_backdrop_desc
import com.promenar.infinity.resources.theater_portrait_mode_card_backdrop_short
import com.promenar.infinity.resources.theater_portrait_mode_follow_default
import com.promenar.infinity.resources.theater_portrait_mode_inline
import com.promenar.infinity.resources.theater_portrait_mode_inline_desc
import com.promenar.infinity.resources.theater_portrait_mode_inline_short
import com.promenar.infinity.resources.theater_portrait_mode_off
import com.promenar.infinity.resources.theater_portrait_mode_off_desc
import com.promenar.infinity.resources.theater_portrait_override_slot_default
import com.promenar.infinity.resources.theater_portrait_pause_cd
import com.promenar.infinity.resources.theater_portrait_play_cd
import com.promenar.infinity.resources.theater_portrait_present_short
import com.promenar.infinity.resources.theater_portrait_primary_tag
import com.promenar.infinity.resources.theater_portrait_room_override_tag
import com.promenar.infinity.resources.theater_portrait_tap_switch
import com.promenar.infinity.resources.theater_scene_backdrop_fullscreen
import com.promenar.infinity.resources.theater_scene_backdrop_off
import com.promenar.infinity.resources.theater_scene_backdrop_top_ambient
import com.promenar.infinity.resources.theater_scene_scrim_balanced
import com.promenar.infinity.resources.theater_scene_scrim_immersive
import com.promenar.infinity.resources.theater_scene_scrim_readable
import com.promenar.infinity.resources.theater_stage_character_portrait_title
import com.promenar.infinity.resources.theater_stage_opaque_policy_title
import com.promenar.infinity.resources.theater_stage_presentation_section
import com.promenar.infinity.resources.theater_stage_scene_backdrop_title
import com.promenar.infinity.resources.theater_stage_scene_scrim_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val THEATER_PORTRAIT_MIME_TYPES = arrayOf(
    "image/png",
    "image/webp",
    "image/jpeg",
    "image/gif",
    "video/mp4",
    "video/webm",
)

internal fun storyMoodLabelRes(mood: String?): StringResource = when (StoryMood.fromKey(mood)) {
    StoryMood.HAPPY -> Res.string.theater_mood_happy
    StoryMood.SAD -> Res.string.theater_mood_sad
    StoryMood.ANGRY -> Res.string.theater_mood_angry
    StoryMood.SURPRISED -> Res.string.theater_mood_surprised
    StoryMood.NERVOUS -> Res.string.theater_mood_nervous
    StoryMood.SERIOUS -> Res.string.theater_mood_serious
    else -> Res.string.theater_mood_neutral
}

internal fun storyPortraitModeLabelRes(mode: StoryPortraitDisplayMode): StringResource = when (mode) {
    StoryPortraitDisplayMode.AMBIENT -> Res.string.theater_portrait_mode_ambient
    StoryPortraitDisplayMode.CARD_BACKDROP -> Res.string.theater_portrait_mode_card_backdrop
    StoryPortraitDisplayMode.INLINE_CARD -> Res.string.theater_portrait_mode_inline
    StoryPortraitDisplayMode.OFF -> Res.string.theater_portrait_mode_off
}

internal fun storyPortraitModeShortLabelRes(mode: StoryPortraitDisplayMode): StringResource = when (mode) {
    StoryPortraitDisplayMode.AMBIENT -> Res.string.theater_portrait_mode_ambient_short
    StoryPortraitDisplayMode.CARD_BACKDROP -> Res.string.theater_portrait_mode_card_backdrop_short
    StoryPortraitDisplayMode.INLINE_CARD -> Res.string.theater_portrait_mode_inline_short
    StoryPortraitDisplayMode.OFF -> Res.string.theater_portrait_mode_off
}

internal fun storyPortraitModeIcon(mode: StoryPortraitDisplayMode): ImageVector = when (mode) {
    StoryPortraitDisplayMode.AMBIENT -> Icons.Rounded.Wallpaper
    StoryPortraitDisplayMode.CARD_BACKDROP -> Icons.Rounded.PhotoLibrary
    StoryPortraitDisplayMode.INLINE_CARD -> Icons.Rounded.Portrait
    StoryPortraitDisplayMode.OFF -> Icons.Rounded.HideImage
}

internal fun storySceneBackdropModeLabelRes(mode: StorySceneBackdropMode): StringResource = when (mode) {
    StorySceneBackdropMode.FULLSCREEN -> Res.string.theater_scene_backdrop_fullscreen
    StorySceneBackdropMode.TOP_AMBIENT -> Res.string.theater_scene_backdrop_top_ambient
    StorySceneBackdropMode.OFF -> Res.string.theater_scene_backdrop_off
}

internal fun storySceneBackdropModeIcon(mode: StorySceneBackdropMode): ImageVector = when (mode) {
    StorySceneBackdropMode.FULLSCREEN -> Icons.Rounded.Wallpaper
    StorySceneBackdropMode.TOP_AMBIENT -> Icons.Rounded.Landscape
    StorySceneBackdropMode.OFF -> Icons.Rounded.HideImage
}

internal fun storySceneScrimLevelLabelRes(level: StorySceneScrimLevel): StringResource = when (level) {
    StorySceneScrimLevel.IMMERSIVE -> Res.string.theater_scene_scrim_immersive
    StorySceneScrimLevel.BALANCED -> Res.string.theater_scene_scrim_balanced
    StorySceneScrimLevel.READABLE -> Res.string.theater_scene_scrim_readable
}

internal fun storyOpaquePortraitPolicyLabelRes(policy: StoryOpaquePortraitScenePolicy): StringResource = when (policy) {
    StoryOpaquePortraitScenePolicy.SCENE_FIRST -> Res.string.theater_opaque_policy_scene_first
    StoryOpaquePortraitScenePolicy.PORTRAIT_FIRST -> Res.string.theater_opaque_policy_portrait_first
}

/**
 * 舞台呈现四项等高下拉设置组（严格对齐已确认原型 P6 与视觉宪法选择器克制阶梯）：
 * 全部为 2–4 项闭合枚举，统一使用紧贴行尾展开的 InfinityDropdownMenu，零底弹层、零冗余脚注。
 */
@Composable
internal fun TheaterStagePresentationSection(
    portraitModeOverride: StoryPortraitDisplayMode?,
    defaultPortraitMode: StoryPortraitDisplayMode,
    sceneBackdropModeOverride: StorySceneBackdropMode?,
    defaultSceneBackdropMode: StorySceneBackdropMode,
    sceneScrimLevelOverride: StorySceneScrimLevel?,
    defaultSceneScrimLevel: StorySceneScrimLevel,
    opaquePolicyOverride: StoryOpaquePortraitScenePolicy?,
    defaultOpaquePolicy: StoryOpaquePortraitScenePolicy,
    allowFollowDefault: Boolean,
    onSelectPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onSelectSceneBackdropMode: (StorySceneBackdropMode?) -> Unit,
    onSelectSceneScrimLevel: (StorySceneScrimLevel?) -> Unit,
    onSelectOpaquePolicy: (StoryOpaquePortraitScenePolicy?) -> Unit,
    showHeader: Boolean = true,
    useSettingsSection: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    var portraitMenuOpen by remember { mutableStateOf(false) }
    var sceneModeMenuOpen by remember { mutableStateOf(false) }
    var scrimMenuOpen by remember { mutableStateOf(false) }
    var opaqueMenuOpen by remember { mutableStateOf(false) }

    val portraitLabel = if (allowFollowDefault && portraitModeOverride == null) {
        stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storyPortraitModeLabelRes(defaultPortraitMode)))
    } else {
        stringResource(storyPortraitModeLabelRes(portraitModeOverride ?: defaultPortraitMode))
    }
    val sceneModeLabel = if (allowFollowDefault && sceneBackdropModeOverride == null) {
        stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storySceneBackdropModeLabelRes(defaultSceneBackdropMode)))
    } else {
        stringResource(storySceneBackdropModeLabelRes(sceneBackdropModeOverride ?: defaultSceneBackdropMode))
    }
    val scrimLabel = if (allowFollowDefault && sceneScrimLevelOverride == null) {
        stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storySceneScrimLevelLabelRes(defaultSceneScrimLevel)))
    } else {
        stringResource(storySceneScrimLevelLabelRes(sceneScrimLevelOverride ?: defaultSceneScrimLevel))
    }
    val opaqueLabel = if (allowFollowDefault && opaquePolicyOverride == null) {
        stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storyOpaquePortraitPolicyLabelRes(defaultOpaquePolicy)))
    } else {
        stringResource(storyOpaquePortraitPolicyLabelRes(opaquePolicyOverride ?: defaultOpaquePolicy))
    }

    @Composable
    fun ValueSlot(text: String, expanded: Boolean) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (expanded) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = if (expanded) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    val presentationItems: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        // 1. 角色立绘
        Box(modifier = Modifier.infinityMenuHost(active = portraitMenuOpen)) {
            InfinitySettingsItem(
                title = stringResource(Res.string.theater_stage_character_portrait_title),
                subtitle = null,
                icon = Icons.Rounded.Portrait,
                trailingContent = { ValueSlot(portraitLabel, portraitMenuOpen) },
                onClick = { portraitMenuOpen = true },
            )
            InfinityDropdownMenu(
                expanded = portraitMenuOpen,
                onDismissRequest = { portraitMenuOpen = false },
                alignToAnchorEnd = true,
                minWidth = 196.dp,
            ) {
                if (allowFollowDefault) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(storyPortraitModeIcon(defaultPortraitMode), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = {
                            Text(
                                stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storyPortraitModeLabelRes(defaultPortraitMode))),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        selected = portraitModeOverride == null,
                        onClick = {
                            portraitMenuOpen = false
                            onSelectPortraitMode(null)
                        },
                    )
                }
                StoryPortraitDisplayMode.entries.forEach { mode ->
                    InfinityMenuItem(
                        leadingIcon = { Icon(storyPortraitModeIcon(mode), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text(stringResource(storyPortraitModeLabelRes(mode)), maxLines = 1, softWrap = false) },
                        selected = if (allowFollowDefault) portraitModeOverride == mode else defaultPortraitMode == mode,
                        onClick = {
                            portraitMenuOpen = false
                            onSelectPortraitMode(mode)
                        },
                    )
                }
            }
        }
        InfinityGroupDivider()
        // 2. 场景立绘
        Box(modifier = Modifier.infinityMenuHost(active = sceneModeMenuOpen)) {
            InfinitySettingsItem(
                title = stringResource(Res.string.theater_stage_scene_backdrop_title),
                subtitle = null,
                icon = Icons.Rounded.Landscape,
                trailingContent = { ValueSlot(sceneModeLabel, sceneModeMenuOpen) },
                onClick = { sceneModeMenuOpen = true },
            )
            InfinityDropdownMenu(
                expanded = sceneModeMenuOpen,
                onDismissRequest = { sceneModeMenuOpen = false },
                alignToAnchorEnd = true,
                minWidth = 188.dp,
            ) {
                if (allowFollowDefault) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(storySceneBackdropModeIcon(defaultSceneBackdropMode), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = {
                            Text(
                                stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storySceneBackdropModeLabelRes(defaultSceneBackdropMode))),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        selected = sceneBackdropModeOverride == null,
                        onClick = {
                            sceneModeMenuOpen = false
                            onSelectSceneBackdropMode(null)
                        },
                    )
                }
                StorySceneBackdropMode.entries.forEach { mode ->
                    InfinityMenuItem(
                        leadingIcon = { Icon(storySceneBackdropModeIcon(mode), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text(stringResource(storySceneBackdropModeLabelRes(mode)), maxLines = 1, softWrap = false) },
                        selected = if (allowFollowDefault) sceneBackdropModeOverride == mode else defaultSceneBackdropMode == mode,
                        onClick = {
                            sceneModeMenuOpen = false
                            onSelectSceneBackdropMode(mode)
                        },
                    )
                }
            }
        }
        InfinityGroupDivider()
        // 3. 场景遮罩浓度
        Box(modifier = Modifier.infinityMenuHost(active = scrimMenuOpen)) {
            InfinitySettingsItem(
                title = stringResource(Res.string.theater_stage_scene_scrim_title),
                subtitle = null,
                icon = Icons.Rounded.Contrast,
                trailingContent = { ValueSlot(scrimLabel, scrimMenuOpen) },
                onClick = { scrimMenuOpen = true },
            )
            InfinityDropdownMenu(
                expanded = scrimMenuOpen,
                onDismissRequest = { scrimMenuOpen = false },
                alignToAnchorEnd = true,
                minWidth = 176.dp,
            ) {
                if (allowFollowDefault) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Contrast, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = {
                            Text(
                                stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storySceneScrimLevelLabelRes(defaultSceneScrimLevel))),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        selected = sceneScrimLevelOverride == null,
                        onClick = {
                            scrimMenuOpen = false
                            onSelectSceneScrimLevel(null)
                        },
                    )
                }
                StorySceneScrimLevel.entries.forEach { level ->
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Contrast, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text(stringResource(storySceneScrimLevelLabelRes(level)), maxLines = 1, softWrap = false) },
                        selected = if (allowFollowDefault) sceneScrimLevelOverride == level else defaultSceneScrimLevel == level,
                        onClick = {
                            scrimMenuOpen = false
                            onSelectSceneScrimLevel(level)
                        },
                    )
                }
            }
        }
        InfinityGroupDivider()
        // 4. 实底立绘同屏
        Box(modifier = Modifier.infinityMenuHost(active = opaqueMenuOpen)) {
            InfinitySettingsItem(
                title = stringResource(Res.string.theater_stage_opaque_policy_title),
                subtitle = null,
                icon = Icons.Rounded.Layers,
                trailingContent = { ValueSlot(opaqueLabel, opaqueMenuOpen) },
                onClick = { opaqueMenuOpen = true },
            )
            InfinityDropdownMenu(
                expanded = opaqueMenuOpen,
                onDismissRequest = { opaqueMenuOpen = false },
                alignToAnchorEnd = true,
                minWidth = 184.dp,
            ) {
                if (allowFollowDefault) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = {
                            Text(
                                stringResource(Res.string.theater_portrait_mode_follow_default, stringResource(storyOpaquePortraitPolicyLabelRes(defaultOpaquePolicy))),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        selected = opaquePolicyOverride == null,
                        onClick = {
                            opaqueMenuOpen = false
                            onSelectOpaquePolicy(null)
                        },
                    )
                }
                StoryOpaquePortraitScenePolicy.entries.forEach { policy ->
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text(stringResource(storyOpaquePortraitPolicyLabelRes(policy)), maxLines = 1, softWrap = false) },
                        selected = if (allowFollowDefault) opaquePolicyOverride == policy else defaultOpaquePolicy == policy,
                        onClick = {
                            opaqueMenuOpen = false
                            onSelectOpaquePolicy(policy)
                        },
                    )
                }
            }
        }
    }

    if (useSettingsSection) {
        InfinitySettingsSection(
            title = stringResource(Res.string.theater_stage_presentation_section),
            bottomSpacing = 0.dp,
            content = presentationItems,
        )
    } else {
        if (showHeader) {
            Text(
                text = stringResource(Res.string.theater_stage_presentation_section),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        BettboxListGroup(modifier = Modifier.fillMaxWidth(), content = presentationItems)
    }
}

internal fun storyPortraitMediaKindLabelRes(kind: StoryPortraitMediaKind): StringResource = when (kind) {
    StoryPortraitMediaKind.STATIC_IMAGE -> Res.string.theater_portrait_kind_static
    StoryPortraitMediaKind.ANIMATED_IMAGE -> Res.string.theater_portrait_kind_animated
    StoryPortraitMediaKind.LOOP_VIDEO -> Res.string.theater_portrait_kind_video
}

internal fun StoryPortraitAsset.isDynamicMotion(): Boolean =
    mediaKind == StoryPortraitMediaKind.ANIMATED_IMAGE || mediaKind == StoryPortraitMediaKind.LOOP_VIDEO

internal fun matchMoodFromFileName(rawName: String?): StoryMood? {
    val name = rawName?.substringBeforeLast('.')?.lowercase(Locale.ROOT)?.trim().orEmpty()
    if (name.isEmpty()) return null
    return when {
        listOf("happy", "smile", "joy", "开心", "微笑", "高兴", "喜悦").any(name::contains) -> StoryMood.HAPPY
        listOf("sad", "cry", "sorrow", "难过", "悲伤", "哭", "失落").any(name::contains) -> StoryMood.SAD
        listOf("angry", "mad", "fury", "愤怒", "生气", "怒").any(name::contains) -> StoryMood.ANGRY
        listOf("surprised", "shock", "wow", "惊讶", "吃惊", "震惊").any(name::contains) -> StoryMood.SURPRISED
        listOf("nervous", "shy", "blush", "anxious", "紧张", "害羞", "慌张").any(name::contains) -> StoryMood.NERVOUS
        listOf("serious", "stern", "calm_focus", "严肃", "认真", "冷峻").any(name::contains) -> StoryMood.SERIOUS
        listOf("neutral", "default", "normal", "idle", "平静", "默认", "常规").any(name::contains) -> StoryMood.NEUTRAL
        else -> null
    }
}

@Composable
private fun rememberLifecycleResumed(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return resumed
}

internal expect val theaterSupportsLoopVideoPlayback: Boolean

@Composable
internal expect fun TheaterAnimatedPortraitSurface(
    path: String,
    contentDescription: String?,
    playAnimation: Boolean,
    contentScaleFit: Boolean,
    cropAlignment: Alignment,
    modifier: Modifier,
)

@Composable
internal expect fun TheaterLoopVideoPortraitSurface(
    path: String,
    posterAvailable: Boolean,
    playVideo: Boolean,
    contentScaleFit: Boolean,
    modifier: Modifier,
)

@Composable
internal fun TheaterPortraitMediaSurface(
    asset: StoryPortraitAsset,
    contentDescription: String?,
    playMotion: Boolean,
    contentScaleFit: Boolean = false,
    cropAlignment: Alignment = Alignment.TopCenter,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val lifecycleResumed = rememberLifecycleResumed()
    val shouldAnimate = playMotion && animationsEnabled && lifecycleResumed

    when (asset.mediaKind) {
        StoryPortraitMediaKind.STATIC_IMAGE -> {
            StaticPortraitImage(
                path = asset.path,
                contentDescription = contentDescription,
                contentScaleFit = contentScaleFit,
                cropAlignment = cropAlignment,
                crossfade = animationsEnabled,
                modifier = modifier,
            )
        }

        StoryPortraitMediaKind.ANIMATED_IMAGE -> {
            TheaterAnimatedPortraitSurface(
                path = asset.path,
                contentDescription = contentDescription,
                playAnimation = shouldAnimate,
                contentScaleFit = contentScaleFit,
                cropAlignment = cropAlignment,
                modifier = modifier,
            )
        }

        StoryPortraitMediaKind.LOOP_VIDEO -> {
            Box(modifier = modifier) {
                val poster = asset.posterPath?.takeIf { File(it).isFile }
                if (poster != null) {
                    StaticPortraitImage(
                        path = poster,
                        contentDescription = contentDescription,
                        contentScaleFit = contentScaleFit,
                        cropAlignment = cropAlignment,
                        crossfade = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                TheaterLoopVideoPortraitSurface(
                    path = asset.path,
                    posterAvailable = poster != null,
                    playVideo = shouldAnimate,
                    contentScaleFit = contentScaleFit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
internal fun StaticPortraitImage(
    path: String,
    contentDescription: String?,
    contentScaleFit: Boolean,
    cropAlignment: Alignment = Alignment.TopCenter,
    crossfade: Boolean,
    modifier: Modifier = Modifier,
) {
    val platformContext = LocalPlatformContext.current
    val request = remember(path, crossfade, platformContext) {
        ImageRequest.Builder(platformContext)
            .data(File(path))
            .crossfade(crossfade)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = if (contentScaleFit) ContentScale.Fit else ContentScale.Crop,
        alignment = if (contentScaleFit) Alignment.Center else cropAlignment,
        modifier = modifier,
    )
}

@Composable
internal fun TheaterAmbientPortraitBackdrop(
    actorName: String,
    actorAvatarPath: String?,
    actorSeed: String,
    actorColor: String?,
    isGm: Boolean,
    asset: StoryPortraitAsset,
    moodKey: String?,
    presentPortraitCount: Int,
    selectedPortraitIndex: Int,
    wideLayout: Boolean,
    clearViewMode: Boolean,
    palette: TheaterObsidianPalette,
    onCycleActor: () -> Unit,
    onOpenLightbox: () -> Unit,
    onToggleClearView: () -> Unit,
    hasFullSceneBackdrop: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()
    val accent = theaterActorAccent(actorSeed, actorColor, isGm)
    val activeMoodKey = moodKey?.takeIf { it != StoryMood.NEUTRAL.key }
    val moodLabel = if (activeMoodKey != null) stringResource(storyMoodLabelRes(activeMoodKey)) else null
    val pillBg = if (palette.isDark) {
        InfinityObsidianDialogContainer.copy(alpha = 0.76f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = 0.86f)
    }
    val pillInk = if (palette.isDark) InfinityPureWhite else scheme.onSurface
    val pillMuted = if (palette.isDark) InfinityPureWhite.copy(alpha = 0.64f) else scheme.onSurfaceVariant
    val pillBorder = if (palette.isDark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.55f)

    if (wideLayout) {
        Box(modifier = modifier.fillMaxSize()) {
            // Right-anchored full-height editorial portrait bleeding seamlessly into reading canvas
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(if (clearViewMode) 1f else 0.56f)
                    .fillMaxHeight(),
            ) {
                if (asset.hasAlpha) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(size.width * 0.58f, size.height * 0.36f),
                                radius = minOf(size.width, size.height) * 0.72f,
                            ),
                            radius = minOf(size.width, size.height) * 0.72f,
                            center = Offset(size.width * 0.58f, size.height * 0.36f),
                        )
                    }
                }
                Crossfade(
                    targetState = asset,
                    animationSpec = tween(if (animationsEnabled) 260 else 0),
                    label = "ambient-wide-portrait",
                ) { targetAsset ->
                    TheaterPortraitMediaSurface(
                        asset = targetAsset,
                        contentDescription = actorName,
                        playMotion = true,
                        contentScaleFit = clearViewMode && targetAsset.hasAlpha,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (!clearViewMode && !(hasFullSceneBackdrop && asset.hasAlpha)) {
                    // Wide silky horizontal feathering dissolve into canvas (ZERO vertical border!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.00f to palette.canvas,
                                    0.20f to palette.canvas.copy(alpha = 0.96f),
                                    0.42f to palette.canvas.copy(alpha = 0.60f),
                                    0.64f to palette.canvas.copy(alpha = 0.14f),
                                    1.00f to Color.Transparent,
                                ),
                            ),
                    )
                }
                // Gentle top & bottom vignettes (skip opaque top/bottom mask when compositing alpha portrait over full scene)
                if (!(hasFullSceneBackdrop && asset.hasAlpha)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(palette.canvas.copy(alpha = 0.62f), Color.Transparent),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, palette.canvas.copy(alpha = 0.78f)),
                                ),
                            ),
                    )
                }
            }

            // Whisper-quiet Floating Glass Nameplate tucked softly at bottom-right
            if (!clearViewMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 18.dp, bottom = 16.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .clickable(enabled = presentPortraitCount > 1, role = Role.Button, onClick = onCycleActor)
                            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TheaterActorAvatar(
                            name = actorName,
                            avatarPath = actorAvatarPath,
                            avatarColor = actorColor,
                            seed = actorSeed,
                            isGm = isGm,
                            size = 26.dp,
                            highlighted = true,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = actorName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (moodLabel != null) {
                                    TheaterTagBadge(text = moodLabel, accent = accent)
                                }
                                if (asset.isDynamicMotion()) {
                                    Icon(
                                        imageVector = Icons.Rounded.MotionPhotosOn,
                                        contentDescription = stringResource(Res.string.theater_portrait_badge_dynamic),
                                        tint = scheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            if (presentPortraitCount > 1) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    repeat(minOf(presentPortraitCount, 5)) { idx ->
                                        val active = idx == (selectedPortraitIndex % presentPortraitCount)
                                        Box(
                                            modifier = Modifier
                                                .size(width = if (active) 12.dp else 4.dp, height = 4.dp)
                                                .clip(CircleShape)
                                                .background(if (active) scheme.primary else pillMuted.copy(alpha = 0.45f)),
                                        )
                                    }
                                    InfinityMetaLine(
                                        segments = listOf(
                                            stringResource(Res.string.theater_portrait_present_short, presentPortraitCount),
                                            stringResource(Res.string.theater_portrait_tap_switch),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pillMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        InfinityIconButton(
                            onClick = onOpenLightbox,
                            variant = InfinityIconButtonVariant.Surface,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(Res.string.theater_portrait_lightbox_cd),
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    } else {
        // Folded compact outer screen: full-bleed top portrait dissolving seamlessly into canvas
        Box(
            modifier = modifier
                .fillMaxWidth()
                .then(if (clearViewMode) Modifier.fillMaxHeight() else Modifier.height(424.dp)),
        ) {
            if (asset.hasAlpha) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.width * 0.68f,
                        ),
                        radius = size.width * 0.68f,
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                    )
                }
            }
            Crossfade(
                targetState = asset,
                animationSpec = tween(if (animationsEnabled) 260 else 0),
                label = "ambient-compact-portrait",
            ) { targetAsset ->
                TheaterPortraitMediaSurface(
                    asset = targetAsset,
                    contentDescription = actorName,
                    playMotion = true,
                    contentScaleFit = clearViewMode && targetAsset.hasAlpha,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Top legibility protection under translucent top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.canvas.copy(alpha = 0.68f),
                                palette.canvas.copy(alpha = 0.24f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            if (!clearViewMode && !(hasFullSceneBackdrop && asset.hasAlpha)) {
                // Zero-seam bottom dissolve into canvas (NO hard divider!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color.Transparent,
                                0.32f to palette.canvas.copy(alpha = 0.34f),
                                0.66f to palette.canvas.copy(alpha = 0.84f),
                                0.88f to palette.canvas.copy(alpha = 0.98f),
                                1.00f to palette.canvas,
                            ),
                        ),
                )
            }
            if (!clearViewMode) {
                // Whisper-quiet floating actor badge + clear-view button cleanly positioned above chat
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable(role = Role.Button) {
                                    if (presentPortraitCount > 1) onCycleActor() else onOpenLightbox()
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = actorName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = pillInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (moodLabel != null) {
                                Text(
                                    text = moodLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (asset.isDynamicMotion()) {
                                Icon(
                                    imageVector = Icons.Rounded.MotionPhotosOn,
                                    contentDescription = stringResource(Res.string.theater_portrait_badge_dynamic),
                                    tint = scheme.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            if (presentPortraitCount > 1) {
                                Text(
                                    text = stringResource(Res.string.theater_portrait_present_short, presentPortraitCount),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = pillMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    InfinityIconButton(
                        onClick = onToggleClearView,
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(Res.string.theater_portrait_clear_view_cd),
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun TheaterInlinePortraitCard(
    asset: StoryPortraitAsset,
    actorName: String,
    actorSeed: String,
    actorColor: String?,
    isGm: Boolean,
    cardWidth: Dp,
    cardHeight: Dp,
    allowAnimatedGif: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = theaterActorAccent(actorSeed, actorColor, isGm)
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(shape)
            .background(
                if (asset.hasAlpha) {
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), scheme.surfaceContainerLow))
                } else {
                    Brush.verticalGradient(listOf(scheme.surfaceContainer, scheme.surfaceContainerLow))
                },
            )
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        // Keep scrolling 120fps: video loops show poster in list & play live on tap in Lightbox
        val playMotion = allowAnimatedGif && asset.mediaKind == StoryPortraitMediaKind.ANIMATED_IMAGE
        TheaterPortraitMediaSurface(
            asset = asset,
            contentDescription = actorName,
            playMotion = playMotion,
            modifier = Modifier.fillMaxSize(),
        )
        if (asset.isDynamicMotion()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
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
}

@Composable
internal fun TheaterPortraitLightbox(
    actorName: String,
    subtitle: String?,
    avatarPath: String?,
    actorSeed: String,
    actorColor: String?,
    isGm: Boolean,
    manifest: StoryPortraitManifest,
    roomOverride: StoryPortraitAsset?,
    roomOverrideLabel: String?,
    initialMood: String?,
    onDismiss: () -> Unit,
    roomOverrideManifest: StoryPortraitManifest? = roomOverride?.let { StoryPortraitManifest(default = it) },
) {
    val accent = theaterActorAccent(actorSeed, actorColor, isGm)
    val effectiveOverride = remember(roomOverrideManifest, roomOverride) {
        roomOverrideManifest?.takeIf { it.default != null || it.expressions.isNotEmpty() }
            ?: roomOverride?.let { StoryPortraitManifest(default = it) }
    }
    val deck = remember(manifest, effectiveOverride) {
        buildLightboxPortraitDeck(libraryManifest = manifest, overrideManifest = effectiveOverride)
    }
    if (deck.slots.isEmpty()) return

    var selectedKey by remember(initialMood, deck) {
        mutableStateOf(resolveInitialLightboxSlotKey(deck, initialMood) ?: deck.slots.first().key)
    }
    var motionPlaying by remember { mutableStateOf(true) }
    val currentSlot = deck.slots.firstOrNull { it.key == selectedKey } ?: deck.slots.first()
    val currentAsset = currentSlot.asset
    val currentSlotLabel = if (currentSlot.mood == null) {
        stringResource(Res.string.theater_portrait_override_slot_default)
    } else {
        stringResource(storyMoodLabelRes(currentSlot.mood.key))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = platformFullscreenDialogProperties(),
    ) {
        PlatformDialogWindowEffect(dimAmount = 0f, fullscreen = true)
        PlatformSystemBarEffect(darkTheme = true)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack.copy(alpha = 0.96f))
                .windowInsetsPadding(WindowInsets.statusBars)
                .fullscreenBodyInsets(),
        ) {
            // Top bar
            FullscreenHeader(
                onClose = onDismiss,
                closeLabel = stringResource(Res.string.theater_action_close),
                modifier = Modifier.align(Alignment.TopCenter),
                desktopGap = 10.dp,
                immersive = true,
            ) {
                TheaterActorAvatar(
                    name = actorName,
                    avatarPath = avatarPath,
                    avatarColor = actorColor,
                    seed = actorSeed,
                    isGm = isGm,
                    size = 34.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = actorName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = InfinityPureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (deck.isRoomOverride) {
                            TheaterTagBadge(
                                text = stringResource(Res.string.theater_portrait_lightbox_room_badge),
                                accent = InfinityDarkDomainColors.warning,
                            )
                        }
                    }
                    val tag = when {
                        deck.isRoomOverride && !roomOverrideLabel.isNullOrBlank() -> roomOverrideLabel
                        deck.isRoomOverride -> stringResource(Res.string.theater_portrait_room_override_tag)
                        else -> stringResource(Res.string.theater_portrait_primary_tag)
                    }
                    InfinityMetaLine(
                        segments = listOf(
                            tag,
                            stringResource(Res.string.theater_portrait_current_mood, currentSlotLabel),
                            stringResource(storyPortraitMediaKindLabelRes(currentAsset.mediaKind)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = InfinityPureWhite.copy(alpha = 0.68f),
                        maxLines = 1,
                    )
                }
                if (currentAsset.mediaKind == StoryPortraitMediaKind.ANIMATED_IMAGE || (currentAsset.mediaKind == StoryPortraitMediaKind.LOOP_VIDEO && theaterSupportsLoopVideoPlayback)) {
                    InfinityIconButton(
                        onClick = { motionPlaying = !motionPlaying },
                        variant = InfinityIconButtonVariant.Surface,
                        contentDescription = stringResource(
                            if (motionPlaying) Res.string.theater_portrait_pause_cd
                            else Res.string.theater_portrait_play_cd,
                        ),
                    ) {
                        Icon(
                            imageVector = if (motionPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                    }
                }

            }

            // Center high-res portrait showcase
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp, vertical = 82.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .aspectRatio(0.68f),
                contentAlignment = Alignment.Center,
            ) {
                if (currentAsset.hasAlpha) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.45f),
                                radius = size.width * 0.72f,
                            ),
                            radius = size.width * 0.72f,
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                        )
                    }
                    TheaterPortraitMediaSurface(
                        asset = currentAsset,
                        contentDescription = actorName,
                        playMotion = motionPlaying,
                        contentScaleFit = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val frameShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(frameShape)
                            .background(InfinityObsidianSolidContainer)
                            .border(1.dp, InfinityPureWhite.copy(alpha = 0.14f), frameShape),
                    ) {
                        TheaterPortraitMediaSurface(
                            asset = currentAsset,
                            contentDescription = actorName,
                            playMotion = motionPlaying,
                            contentScaleFit = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, InfinityPureBlack.copy(alpha = 0.82f)),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = actorName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InfinityPureWhite,
                                )
                                TheaterTagBadge(
                                    text = currentSlotLabel,
                                    accent = accent,
                                )
                            }
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InfinityPureWhite.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Bottom mood switcher (strictly scoped to room override pack when active, zero library leakage)
            if (deck.slots.size > 1 || deck.isRoomOverride) {
                val moodsScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .horizontalFadingEdges(moodsScroll)
                        .horizontalScroll(moodsScroll)
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    deck.slots.forEach { slot ->
                        val slotText = if (slot.mood == null) {
                            stringResource(Res.string.theater_portrait_override_slot_default)
                        } else {
                            stringResource(storyMoodLabelRes(slot.mood.key))
                        }
                        InfinityFilterChip(
                            selected = selectedKey == slot.key,
                            onClick = { selectedKey = slot.key },
                            label = { Text(slotText, maxLines = 1, softWrap = false) },
                        )
                    }
                    if (deck.isRoomOverride) {
                        TheaterTagBadge(
                            text = stringResource(Res.string.theater_portrait_lightbox_pack_badge, deck.slots.size),
                            accent = InfinityDarkDomainColors.warning,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TheaterPortraitModePickerSheet(
    show: Boolean,
    title: String,
    selectedMode: StoryPortraitDisplayMode?,
    followDefaultMode: StoryPortraitDisplayMode?,
    onSelect: (StoryPortraitDisplayMode?) -> Unit,
    onDismiss: () -> Unit,
) {
    TheaterCompactOptionSheet(
        show = show,
        onDismiss = onDismiss,
        title = title,
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            var itemIndex = 0
            if (followDefaultMode != null) {
                TheaterPickerOptionRow(
                    label = stringResource(
                        Res.string.theater_portrait_mode_follow_default,
                        stringResource(storyPortraitModeLabelRes(followDefaultMode)),
                    ),
                    selected = selectedMode == null,
                    leadingIcon = storyPortraitModeIcon(followDefaultMode),
                    onClick = {
                        onSelect(null)
                        onDismiss()
                    },
                )
                itemIndex++
            }
            val options = listOf(
                Triple(
                    StoryPortraitDisplayMode.AMBIENT,
                    Res.string.theater_portrait_mode_ambient,
                    Res.string.theater_portrait_mode_ambient_desc,
                ),
                Triple(
                    StoryPortraitDisplayMode.CARD_BACKDROP,
                    Res.string.theater_portrait_mode_card_backdrop,
                    Res.string.theater_portrait_mode_card_backdrop_desc,
                ),
                Triple(
                    StoryPortraitDisplayMode.INLINE_CARD,
                    Res.string.theater_portrait_mode_inline,
                    Res.string.theater_portrait_mode_inline_desc,
                ),
                Triple(
                    StoryPortraitDisplayMode.OFF,
                    Res.string.theater_portrait_mode_off,
                    Res.string.theater_portrait_mode_off_desc,
                ),
            )
            options.forEach { (mode, labelRes, descRes) ->
                if (itemIndex > 0) InfinityGroupDivider()
                TheaterPickerOptionRow(
                    label = stringResource(labelRes),
                    subtitle = stringResource(descRes),
                    selected = selectedMode == mode,
                    leadingIcon = storyPortraitModeIcon(mode),
                    onClick = {
                        onSelect(mode)
                        onDismiss()
                    },
                )
                itemIndex++
            }
        }
    }
}

/**
 * 卡片映影立绘背景层：在消息卡右侧智能偏上取景（保留角色脸部、视线与肩颈比例，宽屏约束最大视口宽度防止过裁），
 * 并叠加左深右透的定向阅读遮罩与底部微压暗，确保正文对比度的同时呈现每条气泡对应的角色氛围。
 */
@Composable
internal fun TheaterCardBackdropLayer(
    asset: StoryPortraitAsset,
    actorName: String,
    accent: Color,
    allowAnimatedGif: Boolean,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scrimBase = if (palette.isDark) palette.card else MaterialTheme.colorScheme.surfaceContainerLowest
    val upperFaceAlignment = remember { BiasAlignment(horizontalBias = 0f, verticalBias = -0.78f) }

    Box(modifier = modifier.background(scrimBase)) {
        // 角色主题微氛围光晕
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (palette.isDark) 0.20f else 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.36f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
        }
        // 右侧受控高度的贴顶偏上取景立绘：封顶 300dp 并底部柔和羽化融入卡片底色，长消息绝不纵向拉伸变形
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(0.60f)
                .widthIn(max = 260.dp)
                .heightIn(max = 300.dp),
        ) {
            TheaterPortraitMediaSurface(
                asset = asset,
                contentDescription = actorName,
                playMotion = asset.mediaKind == StoryPortraitMediaKind.ANIMATED_IMAGE && allowAnimatedGif,
                contentScaleFit = false,
                cropAlignment = upperFaceAlignment,
                modifier = Modifier.fillMaxSize(),
            )
            // 立绘左缘水平羽化 + 底部垂直羽化自然过渡到卡片基底
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to scrimBase,
                        0.32f to scrimBase.copy(alpha = if (palette.isDark) 0.72f else 0.78f),
                        0.68f to scrimBase.copy(alpha = if (palette.isDark) 0.24f else 0.34f),
                        1.0f to Color.Transparent,
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.58f to scrimBase.copy(alpha = if (palette.isDark) 0.14f else 0.18f),
                        0.86f to scrimBase.copy(alpha = if (palette.isDark) 0.78f else 0.84f),
                        1.0f to scrimBase,
                    ),
                )
            }
        }
        // 全卡左深右透阅读渐变 + 底部操作栏压暗，保障文字与按钮稳定清晰
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to scrimBase.copy(alpha = if (palette.isDark) 0.94f else 0.96f),
                    0.44f to scrimBase.copy(alpha = if (palette.isDark) 0.84f else 0.88f),
                    0.74f to scrimBase.copy(alpha = if (palette.isDark) 0.42f else 0.50f),
                    1.0f to scrimBase.copy(alpha = if (palette.isDark) 0.16f else 0.24f),
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to scrimBase.copy(alpha = if (palette.isDark) 0.14f else 0.18f),
                    0.70f to Color.Transparent,
                    1.0f to scrimBase.copy(alpha = if (palette.isDark) 0.56f else 0.62f),
                ),
            )
        }
    }
}
