package com.promenar.infinity.ui.production

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.production.Asset
import com.promenar.infinity.data.production.AssetKind
import com.promenar.infinity.data.production.AssetStatus
import com.promenar.infinity.data.production.DialogueAudioSource
import com.promenar.infinity.data.production.Episode
import com.promenar.infinity.data.production.Production
import com.promenar.infinity.data.production.ProductionStage
import com.promenar.infinity.data.production.ProductionUserAction
import com.promenar.infinity.data.production.ReferenceInputMode
import com.promenar.infinity.data.production.ReviewTarget
import com.promenar.infinity.data.production.Shot
import com.promenar.infinity.data.production.ShotMode
import com.promenar.infinity.data.production.StageStatus
import com.promenar.infinity.data.production.coverPreviewPath
import com.promenar.infinity.data.production.effectiveReferenceInputMode
import com.promenar.infinity.domain.mediagen.MediaChannel
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.media.LocalWorkspaceMedia
import com.promenar.infinity.ui.media.MediaActionRunner
import com.promenar.infinity.ui.media.WorkspaceMediaEnvironment
import com.promenar.infinity.ui.media.rememberMediaActionRunner
import com.promenar.infinity.ui.media.rememberWorkspaceMediaResolution
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_add_shot
import com.promenar.infinity.resources.p2_all_episodes
import com.promenar.infinity.resources.p2_composite
import com.promenar.infinity.resources.p2_edited
import com.promenar.infinity.resources.p2_field_camera_short
import com.promenar.infinity.resources.p2_field_dialogue
import com.promenar.infinity.resources.p2_field_movement_short
import com.promenar.infinity.resources.p2_field_visual
import com.promenar.infinity.resources.p2_file_read_failed
import com.promenar.infinity.resources.p2_logline
import com.promenar.infinity.resources.p2_look_count
import com.promenar.infinity.resources.p2_no_shots_split
import com.promenar.infinity.resources.p2_open_external
import com.promenar.infinity.resources.p2_open_in_files
import com.promenar.infinity.resources.p2_outline
import com.promenar.infinity.resources.p2_progress_compact
import com.promenar.infinity.resources.p2_ref_count_compact
import com.promenar.infinity.resources.p2_scene_shots_duration
import com.promenar.infinity.resources.p2_scenes
import com.promenar.infinity.resources.p2_separate
import com.promenar.infinity.resources.p2_sound_bound_character
import com.promenar.infinity.resources.p2_views_count
import com.promenar.infinity.resources.p2_voice_badge
import com.promenar.infinity.resources.p2_waiting_channel
import com.promenar.infinity.resources.production_panel_asset_usage
import com.promenar.infinity.resources.production_panel_episode_count
import com.promenar.infinity.resources.production_panel_episode_number
import com.promenar.infinity.resources.production_panel_no_assets
import com.promenar.infinity.resources.production_panel_no_script
import com.promenar.infinity.resources.production_panel_no_shots
import com.promenar.infinity.resources.production_panel_scene_number
import com.promenar.infinity.resources.production_panel_section_bible
import com.promenar.infinity.resources.production_panel_shot_count
import com.promenar.infinity.resources.production_panel_stage_not_started
import com.promenar.infinity.resources.production_panel_stage_script
import com.promenar.infinity.resources.production_panel_version
import com.promenar.infinity.resources.production_script_char_count
import com.promenar.infinity.resources.production_script_collapse
import com.promenar.infinity.resources.production_script_expand_full
import com.promenar.infinity.resources.production_script_fullscreen
import com.promenar.infinity.resources.production_script_loading
import com.promenar.infinity.resources.production_script_unavailable
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

@Composable
internal fun episodeName(episode: Episode): List<String> {
    val number = stringResource(Res.string.production_panel_episode_number, episode.number)
    return listOf(number, episode.title).filter(String::isNotBlank).distinctBy { it.filterNot(Char::isWhitespace).lowercase() }
}

/** 剧集与多集项目保留集数，电影单集只展示标题。 */
@Composable
internal fun episodeDisplayName(production: Production, episode: Episode): List<String> =
    if (production.showEpisodeNumbers()) episodeName(episode)
    else listOf(episode.title.ifBlank { production.title }).filter(String::isNotBlank)

// ---------- 总览辅助 ----------

/** 阶段可选状态：分镜预演与后处理可跳过。 */
internal fun stageChoices(stage: ProductionStage): List<StageStatus> =
    if (stage == ProductionStage.ANIMATIC || stage == ProductionStage.POST_PROCESS) StageStatus.entries
    else StageStatus.entries - StageStatus.SKIPPED

@Composable
internal fun EpisodeProgressRow(episode: Episode, onClick: () -> Unit) {
    val stats = remember(episode) { episode.shotStats() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = InfinitySpacing.RowSingleLineHeight).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Text(episodeName(episode).joinToString(" "), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
        ProductionProgressBar(stats.progress, Modifier.weight(1f))
        Text(
            when {
                stats.total > 0 -> stringResource(Res.string.p2_progress_compact, stats.locked, stats.total)
                episode.scriptPath != null -> stringResource(Res.string.production_panel_stage_script)
                else -> stringResource(Res.string.p2_outline)
            },
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private const val MAX_PREVIEW_BYTES = 128 * 1024

private fun isTextPreviewPath(path: String, mimeType: String?): Boolean {
    if (mimeType?.startsWith("text/") == true) return true
    val lower = path.lowercase()
    return lower.endsWith(".md") || lower.endsWith(".markdown") || lower.endsWith(".txt") ||
        lower.endsWith(".json") || lower.endsWith(".yaml") || lower.endsWith(".yml") || lower.endsWith(".fountain")
}

/** 工作区文件行：文本与 Markdown 支持应用内快速阅读，其余格式或回退目录使用外部/文件定位。 */
@Composable
internal fun ProductionFileRow(
    path: String,
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    value: String? = null,
    chip: ProductionChipSpec? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    ProductionFileRowHost(path = path, title = title, subtitle = subtitle) { onOpen ->
        ProductionRow(
            title = title,
            icon = icon,
            subtitle = subtitle,
            subtitleMaxLines = 1,
            value = value,
            chip = chip,
            chevron = trailing == null && onOpen != null,
            trailing = trailing,
            enabled = true,
            onClick = onOpen,
        )
    }
}

@Composable
private fun rememberWorkspaceTextLoaded(
    environment: WorkspaceMediaEnvironment?,
    available: MediaResolution.Available?,
): Result<String>? {
    val activeEnv = environment ?: return null
    val activeRes = available ?: return null
    val loaded by produceState<Result<String>?>(null, activeRes, activeEnv) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                activeEnv.resolver.open(activeRes).use { stream ->
                    val buffer = ByteArray(MAX_PREVIEW_BYTES + 1)
                    var read = 0
                    while (read < buffer.size) {
                        val n = stream.read(buffer, read, buffer.size - read)
                        if (n <= 0) break
                        read += n
                    }
                    val truncated = read > MAX_PREVIEW_BYTES
                    val text = String(buffer, 0, minOf(read, MAX_PREVIEW_BYTES), Charsets.UTF_8)
                    if (truncated) "$text\n\n..." else text
                }
            }
        }
    }
    return loaded
}

@Composable
private fun ProductionTextPreviewSheet(
    path: String,
    title: String,
    subtitle: String?,
    locateDir: String,
    loaded: Result<String>?,
    environment: WorkspaceMediaEnvironment,
    available: MediaResolution.Available,
    runner: MediaActionRunner?,
    onDismiss: () -> Unit,
) {
    InfinityBottomSheet(show = true, onDismiss = onDismiss, title = title, scrollContent = true) {
        Column(Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Medium), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            subtitle?.takeIf(String::isNotBlank)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                environment.onLocate?.let { locate ->
                    InfinityPillButton(
                        text = stringResource(Res.string.p2_open_in_files),
                        onClick = { onDismiss(); locate(locateDir) },
                        tone = InfinityPillTone.NEUTRAL,
                        icon = Icons.Rounded.FolderOpen,
                        compact = true,
                    )
                }
                runner?.let { r ->
                    InfinityPillButton(
                        text = stringResource(Res.string.p2_open_external),
                        onClick = { onDismiss(); r.openWith(available) },
                        tone = InfinityPillTone.NEUTRAL,
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        compact = true,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            when (loaded) {
                null -> Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { InfinityLoadingIndicator() }
                else -> loaded.fold(
                    onSuccess = { text ->
                        val lower = path.lowercase()
                        if (lower.endsWith(".md") || lower.endsWith(".markdown")) {
                            MarkdownText(markdown = text, isStreaming = false, showCursor = false, fontSize = 14)
                        } else {
                            Text(text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace))
                        }
                    },
                    onFailure = {
                        Text(stringResource(Res.string.p2_file_read_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    },
                )
            }
        }
    }
}

/** 复用工作区文件解析与应用内文本/Markdown 预览弹层。 */
@Composable
private fun ProductionFileRowHost(
    path: String,
    title: String,
    subtitle: String? = null,
    content: @Composable (onOpen: (() -> Unit)?) -> Unit,
) {
    val environment = LocalWorkspaceMedia.current
    val mapped = environment?.let { rememberProductionPath(it, path) as? ProductionPathState.Ready }
    val resolution = if (environment != null && mapped != null) rememberWorkspaceMediaResolution(environment, mapped.path)?.resolution else null
    val runner = environment?.let { rememberMediaActionRunner(it) }
    val available = resolution as? MediaResolution.Available
    val isText = isTextPreviewPath(path, available?.ref?.mimeType)
    val locateDir = mapped?.path?.substringBeforeLast('/')?.ifBlank { "/" } ?: "/${path.trimStart('/').substringBeforeLast('/', "")}".ifBlank { "/" }
    var previewOpen by remember(path) { mutableStateOf(false) }

    val onOpen: (() -> Unit)? = when {
        available != null && isText -> ({ previewOpen = true })
        available != null && runner != null -> ({ runner.openWith(available) })
        environment?.onLocate != null -> ({ environment.onLocate.invoke(locateDir) })
        else -> null
    }
    content(onOpen)
    if (previewOpen && available != null && environment != null) {
        val loaded = rememberWorkspaceTextLoaded(environment, available)
        ProductionTextPreviewSheet(
            path = path,
            title = title,
            subtitle = subtitle,
            locateDir = locateDir,
            loaded = loaded,
            environment = environment,
            available = available,
            runner = runner,
            onDismiss = { previewOpen = false },
        )
    }
}

// ---------- 剧本 ----------

@Composable
internal fun ProductionScriptTab(production: Production, busy: Boolean, onRun: (ProductionUserAction) -> Unit, onSubmit: suspend (ProductionUserAction) -> String? = { null }, onOpenEpisode: (String) -> Unit = {}) {
    val episodes = production.episodes()
    var selectedEpisodeId by rememberSaveable(production.id) { mutableStateOf<String?>(null) }
    val visibleEpisodes = remember(episodes, selectedEpisodeId) { filterEpisodes(episodes, selectedEpisodeId) }
    val visibleShotCount = remember(visibleEpisodes) { visibleEpisodes.sumOf { ep -> ep.scenes.sumOf { it.shots.size } } }
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 展开态视口上限按当前窗体可用高度缩放并钳制，确保审批区与下方「场次」始终就近可达。
        val expandedReadingMaxHeight = if (constraints.hasBoundedHeight) {
            if (inInspector) (maxHeight * 0.38f).coerceIn(240.dp, 360.dp)
            else (maxHeight * 0.44f).coerceIn(300.dp, 400.dp)
        } else {
            if (inInspector) 320.dp else 360.dp
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = ProductionPagePadding,
            verticalArrangement = Arrangement.spacedBy(ProductionSectionGap),
        ) {
            if (episodes.size > 1) {
                item("episode-filter") {
                    EpisodeFilterPicker(
                        episodes = episodes,
                        selectedEpisodeId = selectedEpisodeId,
                        onSelect = { selectedEpisodeId = it },
                        trailingSummary = listOfNotNull(
                            pluralStringResource(Res.plurals.production_panel_episode_count, episodes.size, episodes.size),
                            pluralStringResource(Res.plurals.production_panel_shot_count, visibleShotCount, visibleShotCount).takeIf { visibleShotCount > 0 },
                        ),
                    )
                }
            }
            production.logline?.takeIf(String::isNotBlank)?.let { logline ->
                item("logline") {
                    ProductionSection(stringResource(Res.string.p2_logline)) {
                        Text(logline, style = MaterialTheme.typography.bodyMedium, modifier = ProductionCardInset)
                    }
                }
            }
            item("scripts") {
                if (visibleEpisodes.isEmpty()) {
                    ProductionSection(if (production.logline.isNullOrBlank()) null else stringResource(Res.string.production_panel_stage_script)) {
                        ProductionMutedRow(stringResource(Res.string.production_panel_no_script))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!production.logline.isNullOrBlank()) {
                            ProductionSectionHeader(stringResource(Res.string.production_panel_stage_script))
                        }
                        visibleEpisodes.forEach { episode ->
                            val title = episodeDisplayName(production, episode).joinToString(" ")
                            val path = episode.scriptPath
                            if (path == null) {
                                BettboxListGroup {
                                    ProductionRow(title, icon = Icons.Rounded.Description, subtitle = stringResource(Res.string.production_panel_no_script), chevron = false)
                                }
                            } else {
                                ScriptInlineReadingCard(
                                    episode = episode,
                                    title = title,
                                    path = path,
                                    production = production,
                                    busy = busy,
                                    onRun = onRun,
                                    onSubmit = onSubmit,
                                    expandedReadingMaxHeight = expandedReadingMaxHeight,
                                )
                            }
                        }
                    }
                }
            }
            visibleEpisodes.forEach { episode ->
                item("scenes-${episode.id}") {
                    val scenes = stringResource(Res.string.p2_scenes)
                    val titleSegments = if (production.showEpisodeNumbers()) listOf(episodeDisplayName(production, episode).joinToString(" "), scenes) else null
                    ProductionSection(scenes, titleSegments = titleSegments) {
                        if (episode.scenes.isEmpty()) ProductionMutedRow(stringResource(Res.string.production_panel_no_shots))
                        episode.scenes.forEach { scene ->
                            val chip = if (scene.shots.isEmpty()) ProductionChipSpec(stringResource(Res.string.production_panel_stage_not_started), ProductionTone.NEUTRAL)
                            else production.reviewChipSpec(ReviewTarget.scene(episode.id, scene.code), settled = scene.storyboardLocked)
                            ProductionRow(
                                title = scene.heading,
                                subtitle = if (scene.shots.isEmpty()) stringResource(Res.string.p2_no_shots_split) else stringResource(Res.string.p2_scene_shots_duration, scene.shots.size, formatShotSeconds(scene.shots.sumOf { it.durationSeconds })),
                                leading = { Text(scene.number.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                chip = chip,
                                chevron = false,
                                onClick = { onOpenEpisode(episode.id) },
                            )
                        }
                    }
                }
            }
            if (production.bible.isNotEmpty()) {
                item("bible") {
                    ProductionSection(stringResource(Res.string.production_panel_section_bible)) {
                        production.bible.forEach { document -> ProductionFileRow(document.path, document.title, Icons.AutoMirrored.Rounded.MenuBook, subtitle = document.path) }
                    }
                }
            }
        }
    }
}

/** 剧本内嵌阅读卡：内嵌限高滚动 Markdown 正文、全屏查看与统一单入口「审批 / 修改审批」闭环。 */
@Composable
private fun ScriptInlineReadingCard(
    episode: Episode,
    title: String,
    path: String,
    production: Production,
    busy: Boolean,
    onRun: (ProductionUserAction) -> Unit,
    onSubmit: suspend (ProductionUserAction) -> String?,
    expandedReadingMaxHeight: Dp = 360.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val chrome = LocalFrostedChromeMaterial.current
    val dark = MaterialTheme.infinityDomainColors.isDark
    val animate = rememberAnimationsEnabled() && !LocalInspectionMode.current

    val environment = LocalWorkspaceMedia.current
    val mapped = environment?.let { rememberProductionPath(it, path) }
    val readyPath = (mapped as? ProductionPathState.Ready)?.path
    val resolution = if (environment != null && readyPath != null) rememberWorkspaceMediaResolution(environment, readyPath)?.resolution else null
    val runner = environment?.let { rememberMediaActionRunner(it) }
    val available = resolution as? MediaResolution.Available
    val isText = isTextPreviewPath(path, available?.ref?.mimeType)
    val locateDir = readyPath?.substringBeforeLast('/')?.ifBlank { "/" } ?: "/${path.trimStart('/').substringBeforeLast('/', "")}".ifBlank { "/" }
    val loaded = rememberWorkspaceTextLoaded(environment, available.takeIf { isText })

    var fullscreenOpen by remember(episode.id, path) { mutableStateOf(false) }
    var expanded by rememberSaveable(episode.id, path) { mutableStateOf(false) }
    val bodyScrollState = rememberScrollState()
    LaunchedEffect(expanded) {
        if (!expanded) bodyScrollState.scrollTo(0)
    }
    val canScrollUp by remember(bodyScrollState, expanded) {
        derivedStateOf { expanded && bodyScrollState.value > 2 }
    }
    val canScrollDown by remember(bodyScrollState, expanded) {
        derivedStateOf {
            val max = bodyScrollState.maxValue
            expanded && max in 1 until Int.MAX_VALUE && bodyScrollState.value < max - 2
        }
    }
    val hasScrollableOverflow by remember(bodyScrollState, expanded) {
        derivedStateOf { expanded && bodyScrollState.maxValue in 1 until Int.MAX_VALUE }
    }
    val fadeAnimSpec = if (animate) tween<Float>(InfinityMotion.DurationShort) else snap()
    val topFadeAlpha by animateFloatAsState(if (canScrollUp) 1f else 0f, animationSpec = fadeAnimSpec, label = "scriptTopFade")
    val bottomFadeAlpha by animateFloatAsState(if (!expanded || canScrollDown) 1f else 0f, animationSpec = fadeAnimSpec, label = "scriptBottomFade")

    val onFullscreen: (() -> Unit)? = when {
        available != null && isText -> ({ fullscreenOpen = true })
        available != null && runner != null -> ({ runner.openWith(available) })
        environment?.onLocate != null -> ({ environment.onLocate.invoke(locateDir) })
        else -> null
    }

    val target = ReviewTarget.script(episode.id)
    val chip = production.reviewChipSpec(target, settled = episode.scriptLocked)
    val readingBg = if (chrome != null) {
        scheme.onSurface.copy(alpha = if (dark) 0.05f else 0.035f)
    } else {
        scheme.surfaceContainer
    }
    // 将渐隐目标色按实际容器背景像素合成，确保深浅主题及熏黑毛玻璃下边缘渐隐不出现色阶或暗带。
    val effectiveCardBg = if (chrome != null) {
        chrome.innerCard.compositeOver(chrome.frostedTint ?: chrome.container)
    } else {
        scheme.surfaceContainerLow
    }
    val fadeTarget = readingBg.compositeOver(effectiveCardBg)

    BettboxListGroup(Modifier.testTag(ProductionUiTags.SCRIPT_CARD)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                chip?.let { ProductionStatusChip(it.text, it.tone) }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = path,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onFullscreen != null) {
                    InfinityPillButton(
                        text = stringResource(Res.string.production_script_fullscreen),
                        onClick = onFullscreen,
                        tone = InfinityPillTone.NEUTRAL,
                        icon = Icons.Rounded.OpenInFull,
                        compact = true,
                    )
                }
            }
            Surface(
                shape = InfinityShapeTokens.Field,
                color = readingBg,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.40f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = if (animate) tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate) else snap(),
                        ),
                ) {
                    val isWaitingPath = environment != null && isText && (mapped is ProductionPathState.Loading || (readyPath != null && resolution == null) || (available != null && loaded == null))
                    val textBody = loaded?.getOrNull()
                    when {
                        textBody != null -> {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = if (expanded) expandedReadingMaxHeight else 220.dp)
                                    .clipToBounds(),
                            ) {
                                // 收起态不挂 verticalScroll，避免日常扫览页面时抢占外层 LazyColumn 滚动手势。
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .then(if (expanded) Modifier.verticalScroll(bodyScrollState) else Modifier)
                                        .padding(
                                            start = 12.dp,
                                            end = if (hasScrollableOverflow) 16.dp else 12.dp,
                                            top = 12.dp,
                                            bottom = 12.dp,
                                        ),
                                ) {
                                    MarkdownText(markdown = textBody, isStreaming = false, showCursor = false, fontSize = 14)
                                }
                                // 上下渐隐与细滚动条绘制在外层固定视口内，不随正文滚动且不撑高短剧本。
                                Box(Modifier.matchParentSize()) {
                                    if (topFadeAlpha > 0.01f) {
                                        Box(
                                            Modifier
                                                .align(Alignment.TopCenter)
                                                .fillMaxWidth()
                                                .height(20.dp)
                                                .alpha(topFadeAlpha)
                                                .background(Brush.verticalGradient(listOf(fadeTarget, Color.Transparent))),
                                        )
                                    }
                                    if (bottomFadeAlpha > 0.01f) {
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .height(if (expanded) 28.dp else 30.dp)
                                                .alpha(bottomFadeAlpha)
                                                .background(Brush.verticalGradient(listOf(Color.Transparent, fadeTarget))),
                                        )
                                    }
                                    if (hasScrollableOverflow) {
                                        val thumbColor = scheme.onSurfaceVariant.copy(alpha = 0.30f)
                                        Canvas(Modifier.matchParentSize()) {
                                            val maxScroll = bodyScrollState.maxValue
                                            if (maxScroll in 1 until Int.MAX_VALUE) {
                                                val edgePad = 8.dp.toPx()
                                                val trackHeight = (size.height - edgePad * 2f).coerceAtLeast(0f)
                                                if (trackHeight > 0f) {
                                                    val totalContentPx = size.height + maxScroll.toFloat()
                                                    val viewportProportion = (size.height / totalContentPx).coerceIn(0.10f, 1f)
                                                    val minThumb = 28.dp.toPx()
                                                    val thumbHeight = (trackHeight * viewportProportion).coerceIn(minThumb, trackHeight)
                                                    val progress = (bodyScrollState.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
                                                    val thumbTop = edgePad + (trackHeight - thumbHeight) * progress
                                                    val thumbWidth = 3.dp.toPx()
                                                    val thumbLeft = size.width - thumbWidth - 4.dp.toPx()
                                                    drawRoundRect(
                                                        color = thumbColor,
                                                        topLeft = Offset(thumbLeft, thumbTop),
                                                        size = Size(thumbWidth, thumbHeight),
                                                        cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val charCountText = stringResource(Res.string.production_script_char_count, textBody.length)
                                Text(
                                    text = charCountText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityPillButton(
                                    text = stringResource(if (expanded) Res.string.production_script_collapse else Res.string.production_script_expand_full),
                                    onClick = { expanded = !expanded },
                                    tone = InfinityPillTone.NEUTRAL,
                                    icon = if (expanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                                    compact = true,
                                )
                            }
                        }
                        isWaitingPath -> {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                InfinityLoadingIndicator(modifier = Modifier.size(16.dp))
                                Text(
                                    text = stringResource(Res.string.production_script_loading),
                                    style = MaterialTheme.typography.bodySmall.forReading(),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = stringResource(Res.string.production_script_unavailable),
                                style = MaterialTheme.typography.bodySmall.forReading(),
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
            ProductionReviewNotes(production, target)
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
            ProductionReviewActions(
                production = production,
                target = target,
                label = listOf(title, path),
                busy = busy,
                onRun = onRun,
                onSubmit = onSubmit,
                settled = episode.scriptLocked,
            )
        }
    }

    if (fullscreenOpen && available != null && environment != null) {
        ProductionTextPreviewSheet(
            path = path,
            title = title,
            subtitle = path,
            locateDir = locateDir,
            loaded = loaded,
            environment = environment,
            available = available,
            runner = runner,
            onDismiss = { fullscreenOpen = false },
        )
    }
}

// ---------- 分镜 ----------

@Composable
internal fun ProductionStoryboardTab(
    production: Production,
    episodeId: String?,
    onSelectEpisode: (String) -> Unit,
    busy: Boolean,
    onOpenShot: (episodeId: String, shotCode: String) -> Unit,
    onRun: (ProductionUserAction) -> Unit,
    services: ProductionPanelServices = ProductionPanelServices(),
    channels: List<MediaChannel> = emptyList(),
    channelOrder: List<String> = emptyList(),
    onSubmit: suspend (ProductionUserAction) -> String? = { null },
) {
    val episodes = production.episodes()
    val episode = episodes.firstOrNull { it.id == episodeId } ?: episodes.firstOrNull()
    LazyColumn(contentPadding = ProductionPagePadding, verticalArrangement = Arrangement.spacedBy(ProductionSectionGap)) {
        if (episode == null || episode.scenes.isEmpty()) {
            item("empty") { ProductionSection(null) { ProductionMutedRow(stringResource(Res.string.production_panel_no_shots)) } }
        }
        if (episode != null && episodes.size > 1) {
            item("episode") { EpisodePicker(episodes, episode, onSelectEpisode) }
        }
        episode?.scenes?.forEach { scene ->
            item(key = "scene-${scene.code}") {
                val sceneTarget = ReviewTarget.scene(episode.id, scene.code)
                val chip = production.reviewChipSpec(sceneTarget, settled = scene.storyboardLocked)
                val sceneLabel = listOf(stringResource(Res.string.production_panel_scene_number, scene.number), scene.heading)
                var reviewOpen by remember(sceneTarget) { mutableStateOf(false) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProductionSceneHeader(
                        scene = scene,
                        meta = listOf(stringResource(Res.string.p2_scene_shots_duration, scene.shots.size, formatShotSeconds(scene.shots.sumOf { it.durationSeconds }))),
                        statusChip = chip,
                        action = if (scene.shots.isEmpty()) null else ({
                            ProductionReviewActions(
                                production = production,
                                target = sceneTarget,
                                label = sceneLabel,
                                busy = busy,
                                onRun = onRun,
                                onSubmit = onSubmit,
                                settled = scene.storyboardLocked,
                                compact = true,
                                externalExpanded = reviewOpen,
                                onExternalExpandedChange = { reviewOpen = it },
                            )
                        }),
                    )
                    if (scene.shots.isNotEmpty()) {
                        ProductionInlineReviewSlot(
                            visible = reviewOpen,
                            production = production,
                            target = sceneTarget,
                            label = sceneLabel,
                            busy = busy,
                            onDismiss = { reviewOpen = false },
                            onSubmit = onSubmit,
                            settled = scene.storyboardLocked,
                        )
                    }
                    ProductionReviewNotes(production, sceneTarget)
                    if (scene.shots.isEmpty()) {
                        BettboxListGroup {
                            ProductionRow(stringResource(Res.string.p2_no_shots_split), titleColor = MaterialTheme.colorScheme.onSurfaceVariant, chip = ProductionChipSpec(stringResource(Res.string.production_panel_stage_not_started), ProductionTone.NEUTRAL))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            scene.shots.forEach { shot ->
                                StoryboardShotRow(shot, production, services, channels, channelOrder) { onOpenShot(episode.id, shot.code) }
                            }
                        }
                    }
                    if (!scene.storyboardLocked && services.onAddShot != null) {
                        BettboxListGroup {
                            ProductionRow(
                                stringResource(Res.string.p2_add_shot),
                                icon = Icons.Rounded.Add,
                                titleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                chevron = false,
                                enabled = !busy,
                                onClick = { services.onAddShot.invoke(episode.id, scene.code) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 分镜一级卡片：与详情页字段层级对齐，保留高效扫描与生成规划摘要。 */
@Composable
private fun StoryboardShotRow(shot: Shot, production: Production, services: ProductionPanelServices, channels: List<MediaChannel>, channelOrder: List<String>, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    Surface(
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(ProductionUiTags.SHOT_ROW),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(7.dp), color = scheme.surfaceContainerHighest) {
                    Text(
                        shot.code,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Text(
                    shot.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                shot.size?.takeIf(String::isNotBlank)?.let { ShotCompactTag(it, Modifier.widthIn(max = 104.dp)) }
                ShotCompactTag(secondsLabel(shot.durationSeconds))
            }

            val visual = listOfNotNull(shot.visual, shot.performance).filter(String::isNotBlank).joinToString("")
            if (listOfNotNull(shot.camera, shot.cameraMovement, visual.takeIf(String::isNotBlank)).isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    shot.camera?.takeIf(String::isNotBlank)?.let { ShotCardFieldLine(stringResource(Res.string.p2_field_camera_short), it) }
                    shot.cameraMovement?.takeIf(String::isNotBlank)?.let { ShotCardFieldLine(stringResource(Res.string.p2_field_movement_short), it, maxLines = 2) }
                    visual.takeIf(String::isNotBlank)?.let { ShotCardFieldLine(stringResource(Res.string.p2_field_visual), it, maxLines = 3, primaryTone = true) }
                }
            }

            if (shot.dialogue.isNotEmpty()) {
                Surface(
                    shape = InfinityShapeTokens.Chip,
                    color = scheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(Res.string.p2_field_dialogue),
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            shot.dialogue.forEach { line ->
                                DialogueLine(
                                    name = production.findAsset(line.characterAssetId)?.name ?: line.characterAssetId,
                                    text = line.text,
                                    tone = line.tone,
                                )
                            }
                        }
                    }
                }
            }

            if (!shot.sound.isNullOrBlank() || !shot.transition.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    shot.sound?.takeIf(String::isNotBlank)?.let { sound ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.GraphicEq, null, Modifier.size(14.dp), muted)
                            Text(sound, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    shot.transition?.takeIf(String::isNotBlank)?.let { transition ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, null, Modifier.size(14.dp), muted)
                            Text(transition, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
            PlanLine(shot, production, services, channels, channelOrder)
        }
    }
}

@Composable
private fun ShotCompactTag(text: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ShotCardFieldLine(label: String, value: String, maxLines: Int = 2, primaryTone: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 36.dp).padding(top = 1.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = if (primaryTone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 对白一行：角色名用强调色，台词用直角引号，语气弱化。 */
@Composable
internal fun DialogueLine(name: String, text: String, tone: String?, modifier: Modifier = Modifier, textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodySmall) {
    val accent = MaterialTheme.colorScheme.tertiary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = accent)) { append(name) }
            append("「$text」")
            tone?.takeIf(String::isNotBlank)?.let { withStyle(SpanStyle(color = muted)) { append(" $it") } }
        },
        style = textStyle,
        modifier = modifier,
    )
}

/** 生成规划摘要：导入资产小图、参考语音、通道、模式与入参方式。 */
@Composable
private fun PlanLine(shot: Shot, production: Production, services: ProductionPanelServices, channels: List<MediaChannel>, channelOrder: List<String>) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val channel = resolvedShotChannel(shot, channels, channelOrder, production.defaultVideoChannelId)
    val channelName = when {
        shot.channelId != null -> services.channelLabelSegments(shot.channelId)
        channel != null -> services.channelLabelSegments(channel.id)
        else -> listOf(stringResource(Res.string.p2_waiting_channel))
    }
    val packing = if (shot.mode == ShotMode.REFERENCE && channel != null) stringResource(
        if (production.effectiveReferenceInputMode(channel) == ReferenceInputMode.SHEET) Res.string.p2_composite else Res.string.p2_separate,
    ) else null
    val allPaths = production.importedReferencePaths(shot)
    val previewPaths = allPaths.take(4)
    val voice = shot.dialogue.any { it.audioSource == DialogueAudioSource.NATIVE }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            previewPaths.forEach { ProductionThumbnail(it, Modifier.size(22.dp)) }
            if (voice) Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.GraphicEq, null, Modifier.size(13.dp), MaterialTheme.colorScheme.onTertiaryContainer)
            }
            if (allPaths.isNotEmpty()) {
                Spacer(Modifier.width(2.dp))
                Text(
                    stringResource(Res.string.p2_ref_count_compact, allPaths.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = muted,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        val summary = if (channel == null && shot.channelId == null) {
            listOfNotNull(shot.mode.label(), stringResource(Res.string.p2_waiting_channel), stringResource(Res.string.p2_edited).takeIf { shot.promptUserEdited })
        } else {
            planSummarySegments(channelName, shot.mode.label(), packing, shot.promptUserEdited, stringResource(Res.string.p2_edited))
        }
        Text(
            summary.joinToString(" · "), // wrap-check: allow 分镜规划摘要与缩略图同排，固定单行省略
            style = MaterialTheme.typography.labelSmall,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), muted)
    }
}

@Composable
internal fun EpisodePicker(episodes: List<Episode>, current: Episode, onSelect: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.DropdownList) { menu = true }
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
        ) {
            InfinityMetaLine(segments = episodeName(current), style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        InfinityDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            episodes.forEach { episode ->
                InfinityMenuItem(
                    text = { InfinityMetaLine(segments = episodeName(episode), maxLines = 1) },
                    selected = episode.id == current.id,
                    onClick = { menu = false; onSelect(episode.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

/** 按选中的集筛选剧集列表；selectedEpisodeId 为空或已不存在时返回全部剧集。 */
internal fun filterEpisodes(episodes: List<Episode>, selectedEpisodeId: String?): List<Episode> {
    if (selectedEpisodeId == null) return episodes
    val matched = episodes.firstOrNull { it.id == selectedEpisodeId }
    return if (matched != null) listOf(matched) else episodes
}

/**
 * 多集筛选器：用于「剧本」「出片」等跨集页签，在剧集数大于 1 时支持查看「全部剧集」或切至指定单集。
 * [selectedEpisodeId] 为 null 表示查看全部剧集。
 */
@Composable
internal fun EpisodeFilterPicker(
    episodes: List<Episode>,
    selectedEpisodeId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    trailingSummary: List<String> = emptyList(),
) {
    if (episodes.size <= 1) return
    val current = selectedEpisodeId?.let { id -> episodes.firstOrNull { it.id == id } }
    var menu by remember { mutableStateOf(false) }
    val allLabel = stringResource(Res.string.p2_all_episodes)
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth()) {
        Surface(
            shape = InfinityShapeTokens.Medium,
            color = scheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .clip(InfinityShapeTokens.Medium)
                .clickable(role = Role.DropdownList) { menu = true },
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (current != null) {
                        InfinityMetaLine(
                            segments = episodeName(current),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    } else {
                        Text(
                            text = allLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Icon(
                        Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (trailingSummary.isNotEmpty()) {
                    InfinityMetaLine(
                        segments = trailingSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        InfinityDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            InfinityMenuItem(
                text = { Text(allLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                selected = current == null,
                onClick = { menu = false; onSelect(null) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            episodes.forEach { episode ->
                InfinityMenuItem(
                    text = { InfinityMetaLine(segments = episodeName(episode), maxLines = 1) },
                    selected = episode.id == current?.id,
                    onClick = { menu = false; onSelect(episode.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

// ---------- 资产 ----------

@Composable
internal fun ProductionAssetsTab(
    production: Production,
    busy: Boolean,
    onRun: (ProductionUserAction) -> Unit,
    onSubmit: suspend (ProductionUserAction) -> String?,
    onOpenCharacter: (String) -> Unit = {},
    requestedKind: AssetKind? = null,
    onRequestedKindHandled: () -> Unit = {},
) {
    val initialKind = AssetKind.entries.firstOrNull { kind -> production.assets.any { it.kind == kind } } ?: AssetKind.CHARACTER
    var kind by rememberSaveable(production.id) { mutableStateOf(initialKind) }
    LaunchedEffect(requestedKind) {
        if (requestedKind != null) {
            kind = requestedKind
            onRequestedKindHandled()
        }
    }
    var openAssetId by rememberSaveable { mutableStateOf<String?>(null) }
    val assets = production.assets.filter { it.kind == kind }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = ProductionPagePadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("kind", span = { GridItemSpan(maxLineSpan) }) {
            InfinitySegmentedControl(
                segments = AssetKind.entries.map { itemKind ->
                    InfinitySegment(itemKind, itemKind.label(), count = production.assets.count { it.kind == itemKind })
                },
                selected = kind,
                onSelect = { kind = it },
                compact = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            )
        }
        if (assets.isEmpty()) {
            item("empty", span = { GridItemSpan(maxLineSpan) }) { ProductionSection(null) { ProductionMutedRow(stringResource(Res.string.production_panel_no_assets)) } }
        }
        items(assets, key = { it.id }) { asset ->
            AssetCard(asset, production, usageCount = production.shotsUsingAsset(asset.id), modifier = Modifier.animateItem(), onClick = {
                if (asset.kind != AssetKind.SOUND) onOpenCharacter(asset.id) else openAssetId = asset.id
            })
        }
    }
    openAssetId?.let { id ->
        val asset = production.findAsset(id)
        if (asset == null) {
            // 资产被智能体移除时关闭详情。
            LaunchedEffect(id) { openAssetId = null }
        } else {
            ProductionAssetSheet(
                asset = asset,
                production = production,
                busy = busy,
                onDismiss = { openAssetId = null },
                onRun = onRun,
                onSubmit = onSubmit,
            )
        }
    }
}

private fun isImagePreviewPath(path: String): Boolean {
    val ext = path.substringAfterLast('/', path).substringAfterLast('.', "").lowercase()
    return ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif")
}

private fun Production.normalizedProjectRelativePath(raw: String): String {
    val clean = raw.trim().trimStart('/')
    val root = rootPath.trim().trimStart('/').trimEnd('/')
    return if (root.isNotEmpty() && clean.startsWith("$root/")) clean.removePrefix("$root/") else clean
}

/** 查找将当前声音资产任一版本路径绑定为参考语音的角色资产。 */
internal fun Production.boundCharacterForSound(sound: Asset): Asset? {
    if (sound.kind != AssetKind.SOUND) return null
    val soundPaths = buildSet {
        sound.versions.forEach { version ->
            val normalized = normalizedProjectRelativePath(version.path)
            if (normalized.isNotEmpty()) add(normalized)
        }
        sound.currentPath()?.let { path ->
            val normalized = normalizedProjectRelativePath(path)
            if (normalized.isNotEmpty()) add(normalized)
        }
    }
    if (soundPaths.isEmpty()) return null
    return assets.firstOrNull { candidate ->
        if (candidate.kind != AssetKind.CHARACTER) return@firstOrNull false
        val voicePath = candidate.referenceVoice?.path?.takeIf(String::isNotBlank) ?: return@firstOrNull false
        normalizedProjectRelativePath(voicePath) in soundPaths
    }
}

/** 提取声音资产激活版本的时长与格式标签（如 `["13.6s", "WAV"]`）；两者均无时返回空列表。 */
internal fun soundAssetMetaSegments(asset: Asset): List<String> {
    if (asset.kind != AssetKind.SOUND) return emptyList()
    val activeVersion = asset.versions.firstOrNull { it.number == asset.currentVersion }
        ?: asset.versions.maxByOrNull { it.number }
        ?: return emptyList()
    val duration = activeVersion.durationSeconds
        ?.takeIf { it > 0.0 }
        ?.let { "${formatShotSeconds(it)}s" }
    val ext = activeVersion.path
        .substringAfterLast('/')
        .substringAfterLast('.', "")
        .trim()
        .takeIf { it.isNotEmpty() && it.length <= 6 && it.all(Char::isLetterOrDigit) }
        ?.uppercase()
    return listOfNotNull(duration, ext)
}

@Composable
private fun AssetCard(asset: Asset, production: Production, usageCount: Int = 0, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val versionNumber = asset.currentVersion ?: asset.versions.maxByOrNull { it.number }?.number
    val boundCharacter = remember(asset, production.assets, production.rootPath) {
        if (asset.kind == AssetKind.SOUND) production.boundCharacterForSound(asset) else null
    }
    val soundMeta = remember(asset) {
        if (asset.kind == AssetKind.SOUND) soundAssetMetaSegments(asset) else emptyList()
    }
    val chip = when {
        asset.kind == AssetKind.CHARACTER && asset.looks.isNotEmpty() -> {
            val primaryLook = asset.looks.first()
            production.reviewChipSpec(
                ReviewTarget.assetLook(asset.id, primaryLook.id),
                settled = primaryLook.locked || asset.status == AssetStatus.LOCKED,
            )
        }
        asset.kind != AssetKind.SOUND && asset.referenceViews.isNotEmpty() && versionNumber == null ->
            production.reviewChipSpec(
                ReviewTarget.assetViews(asset.id),
                settled = asset.viewsLocked || asset.status == AssetStatus.LOCKED,
            )
        versionNumber != null -> production.reviewChipSpec(
            ReviewTarget.assetVersion(asset.id, versionNumber),
            settled = asset.status == AssetStatus.LOCKED && versionNumber == asset.currentVersion,
        )
        else -> null
    } ?: ProductionChipSpec(asset.status.label(), asset.status.tone())
    Surface(
        shape = InfinityShapeTokens.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().testTag(ProductionUiTags.ASSET_CARD),
        onClick = onClick,
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1.35f).clip(InfinityShapeTokens.Medium)) {
                val path = asset.coverPreviewPath()
                if (asset.kind == AssetKind.SOUND && (path == null || !isImagePreviewPath(path))) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(top = if (boundCharacter != null) 14.dp else 0.dp)
                                .size(if (boundCharacter != null) 34.dp else 44.dp),
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                } else {
                    ProductionThumbnail(path, Modifier.fillMaxSize(), contentDescription = asset.name)
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (boundCharacter != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.infinityDomainColors.overlayContent,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = stringResource(Res.string.p2_sound_bound_character, boundCharacter.name),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.infinityDomainColors.overlayContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    ProductionStatusChip(
                        chip.text,
                        chip.tone,
                        overlay = true,
                    )
                }
                if (asset.kind == AssetKind.CHARACTER) Row(Modifier.align(Alignment.BottomStart).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (asset.looks.isNotEmpty()) ClipBadge(stringResource(Res.string.p2_look_count, asset.looks.size))
                    if (asset.referenceVoice?.path != null) ClipBadge(stringResource(Res.string.p2_voice_badge))
                } else if (asset.kind != AssetKind.SOUND && asset.referenceViews.isNotEmpty()) {
                    Row(Modifier.align(Alignment.BottomStart).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        ClipBadge(stringResource(Res.string.p2_views_count, asset.referenceViews.size))
                    }
                }
            }
            InfinityScrollingLine(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(
                    asset.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            val subtitle = if (asset.kind == AssetKind.SOUND) {
                val soundParts = soundMeta + listOfNotNull(
                    versionNumber?.takeIf { asset.versions.size > 1 }?.let { stringResource(Res.string.production_panel_version, it) },
                    usageCount.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.production_panel_asset_usage, it, it) },
                )
                if (soundParts.isNotEmpty()) soundParts.joinToString(" · ") // wrap-check: allow 声音资产卡片底栏时长与格式固定单行横滑
                else asset.kind.label()
            } else {
                val metaParts = listOfNotNull(
                    versionNumber?.let { stringResource(Res.string.production_panel_version, it) },
                    stringResource(Res.string.p2_views_count, asset.referenceViews.size).takeIf { versionNumber == null && asset.referenceViews.isNotEmpty() },
                    usageCount.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.production_panel_asset_usage, it, it) },
                )
                if (metaParts.isNotEmpty()) metaParts.joinToString(" · ") // wrap-check: allow 资产卡片底栏版本号与引用数固定单行横滑
                else if (asset.kind == AssetKind.CHARACTER && asset.looks.isNotEmpty()) asset.looks.joinToString(" · ") { it.name } // wrap-check: allow 素材网格说明固定单行横滑，右侧为状态
                else asset.kind.label()
            }
            InfinityScrollingLine(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 4.dp)) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
