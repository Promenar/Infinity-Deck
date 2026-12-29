package com.promenar.infinity.ui.canvas

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.promenar.infinity.data.artifact.ArtifactOrigin
import com.promenar.infinity.ui.chat.ArtifactInvocation
import com.promenar.infinity.ui.chat.CanvasInvocation
import com.promenar.infinity.ui.chat.LocalConversationExtras
import com.promenar.infinity.ui.chat.TouchConversationTools
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.artifact.ArtifactCandidate
import com.promenar.infinity.data.artifact.ArtifactKind
import com.promenar.infinity.data.artifact.ArtifactSummary
import com.promenar.infinity.platform.formatPlatformShortFileSize
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.artifact_candidate_claim
import com.promenar.infinity.resources.artifact_candidate_claim_cd
import com.promenar.infinity.resources.artifact_candidate_ignore
import com.promenar.infinity.resources.artifact_candidate_ignore_cd
import com.promenar.infinity.resources.artifact_candidates_claim_all
import com.promenar.infinity.resources.artifact_candidates_ignore_all
import com.promenar.infinity.resources.artifact_candidates_title
import com.promenar.infinity.resources.artifact_category_empty
import com.promenar.infinity.resources.artifact_filter_all
import com.promenar.infinity.resources.artifact_kind_document
import com.promenar.infinity.resources.artifact_kind_image
import com.promenar.infinity.resources.artifact_kind_other
import com.promenar.infinity.resources.artifact_kind_page
import com.promenar.infinity.resources.artifact_kind_prototype
import com.promenar.infinity.resources.artifact_meta_version
import com.promenar.infinity.resources.artifact_screen_count
import com.promenar.infinity.resources.artifact_section_document
import com.promenar.infinity.resources.artifact_section_image
import com.promenar.infinity.resources.artifact_section_other
import com.promenar.infinity.resources.artifact_section_page
import com.promenar.infinity.resources.artifact_section_prototype
import com.promenar.infinity.resources.canvas_empty_title
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InspectorPanelTopGap
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.rememberPanelTabPagerState
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 产物页正文：A 档纯吸顶分类页签（[InfinityPanelTabs] + [HorizontalPager]，与远程/Git/任务/制作完全同款同坐标），
 * 原型以卡片网格在前，页面、文档、图片、其它分组列出；“全部”视图末尾是工作区里未收录的新文件，可收录或忽略。
 */
@Composable
internal fun ArtifactsContent(
    artifacts: List<ArtifactSummary>,
    candidates: List<ArtifactCandidate>,
    onOpen: (ArtifactSummary) -> Unit,
    onClaim: (ArtifactCandidate) -> Unit,
    onIgnore: (ArtifactCandidate) -> Unit,
    modifier: Modifier = Modifier,
    onClaimAll: () -> Unit = {},
    onIgnoreAll: () -> Unit = {},
    batchBusy: Boolean = false,
    allowBatch: Boolean = true,
) {
    if (artifacts.isEmpty() && candidates.isEmpty()) {
        LazyColumn(
            modifier = modifier.fillMaxWidth().testTag(UiTags.CANVAS_LIST),
            contentPadding = PaddingValues(bottom = InfinitySpacing.XLarge),
        ) {
            item(key = "empty") { ArtifactsEmpty() }
        }
        return
    }
    if (artifacts.isEmpty()) {
        LazyColumn(
            modifier = modifier.fillMaxWidth().testTag(UiTags.CANVAS_LIST),
            contentPadding = PaddingValues(top = 14.dp, bottom = InfinitySpacing.XLarge),
        ) {
            item(key = "candidates") {
                CandidatesSection(
                    candidates = candidates,
                    onClaim = onClaim,
                    onIgnore = onIgnore,
                    onClaimAll = onClaimAll,
                    onIgnoreAll = onIgnoreAll,
                    batchBusy = batchBusy, allowBatch = allowBatch,
                )
            }
        }
        return
    }
    var selected by rememberSaveable { mutableStateOf(ArtifactFilter.ALL) }
    val filter = effectiveArtifactFilter(selected, artifacts)
    val filters = artifactFilters(artifacts)
    val filterValues = filters.map { it.first }
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    val pagerState = rememberPanelTabPagerState(tabs = filterValues, selected = filter, onSelect = { selected = it })

    Column(modifier.fillMaxSize()) {
        InfinityPanelTabs(
            tabs = filters.map { (option, count) ->
                InfinityPanelTab(
                    value = option,
                    label = stringResource(option.labelResource),
                    count = count.toString(),
                    testTag = UiTags.artifactFilter(option.name),
                )
            },
            selected = filter,
            onSelect = { selected = it },
            contentInset = InfinitySpacing.ScreenHorizontal,
            // A 档纯吸顶 TAB 根页：顶部固定 4dp（y=4..52dp），与远程页完全对齐。
            modifier = Modifier.padding(top = if (inInspector) InspectorPanelTopGap else 0.dp),
            pagerState = pagerState,
        )
        HorizontalPager(
            state = pagerState,
            key = { filterValues[it].name },
            verticalAlignment = Alignment.Top,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIndex ->
            val pageFilter = filterValues[pageIndex]
            val tools = LocalConversationExtras.current as? TouchConversationTools
            val session = LocalCanvasSession.current?.takeIf { it.sessionId == tools?.sessionId }
            val view = artifactSections(artifacts, pageFilter, candidates.size)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (pageFilter == filter) Modifier.testTag(UiTags.CANVAS_LIST) else Modifier),
                contentPadding = PaddingValues(top = 14.dp, bottom = InfinitySpacing.XLarge),
            ) {
                if (view.prototypes.isNotEmpty()) {
                    item(key = "prototype-header") {
                        SectionHeader(stringResource(Res.string.artifact_section_prototype), view.prototypes.size.toString())
                    }
                    view.prototypes.chunked(2).forEachIndexed { row, pair ->
                        item(key = "prototype-row-$row-${pair.first().id}") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.XSmall),
                                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                            ) {
                                pair.forEach { prototype ->
                                    PrototypeCard(prototype, onClick = { onOpen(prototype) }, modifier = Modifier.weight(1f))
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                view.sections.forEach { section ->
                    item(key = "section-${section.kind}") {
                        SectionHeader(stringResource(section.kind.sectionResource), section.items.size.toString())
                    }
                    if (tools != null && session != null) {
                        items(count = section.items.size, key = { "output-" + section.items[it].id }) { index ->
                            val artifact = section.items[index]
                            Box(Modifier.padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small)) {
                                if (artifact.origin == ArtifactOrigin.CANVAS) {
                                    tools.Page(session, CanvasInvocation(artifact.id, artifact.title, artifact.currentVersion))
                                } else {
                                    tools.FilePreview(session, ArtifactInvocation(
                                        artifact.id, artifact.title, artifact.kind, artifact.currentVersion,
                                    ))
                                }
                            }
                        }
                    } else item(key = "rows-${section.kind}") {
                        Surface(
                            shape = InfinityShapeTokens.Large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large),
                        ) {
                            Column {
                                section.items.forEach { artifact -> ArtifactRow(artifact, onClick = { onOpen(artifact) }) }
                            }
                        }
                    }
                }
                if (view.prototypes.isEmpty() && view.sections.isEmpty()) {
                    item(key = "category-empty") {
                        Text(
                            text = stringResource(Res.string.artifact_category_empty),
                            style = InfinityTypography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.XXLarge),
                        )
                    }
                }
                if (view.showCandidates) {
                    item(key = "candidates") {
                        CandidatesSection(
                            candidates = candidates,
                            onClaim = onClaim,
                            onIgnore = onIgnore,
                            onClaimAll = onClaimAll,
                            onIgnoreAll = onIgnoreAll,
                            batchBusy = batchBusy, allowBatch = allowBatch,
                        )
                    }
                }
            }
        }
    }
}

private val ArtifactFilter.labelResource: StringResource
    get() = kind?.sectionResource ?: Res.string.artifact_filter_all

internal val ArtifactKind.sectionResource: StringResource
    get() = when (this) {
        ArtifactKind.PROTOTYPE -> Res.string.artifact_section_prototype
        ArtifactKind.PAGE -> Res.string.artifact_section_page
        ArtifactKind.DOCUMENT -> Res.string.artifact_section_document
        ArtifactKind.IMAGE -> Res.string.artifact_section_image
        ArtifactKind.OTHER -> Res.string.artifact_section_other
    }

internal val ArtifactKind.labelResource: StringResource
    get() = when (this) {
        ArtifactKind.PROTOTYPE -> Res.string.artifact_kind_prototype
        ArtifactKind.PAGE -> Res.string.artifact_kind_page
        ArtifactKind.DOCUMENT -> Res.string.artifact_kind_document
        ArtifactKind.IMAGE -> Res.string.artifact_kind_image
        ArtifactKind.OTHER -> Res.string.artifact_kind_other
    }

internal val ArtifactKind.icon: ImageVector
    get() = when (this) {
        ArtifactKind.PROTOTYPE -> Icons.Rounded.Smartphone
        ArtifactKind.PAGE -> Icons.Rounded.Web
        ArtifactKind.DOCUMENT -> Icons.Rounded.Description
        ArtifactKind.IMAGE -> Icons.Rounded.Image
        ArtifactKind.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }

/** 各分类的图标底色与前景色，取自主题容器色，深浅色下都成对可读。 */
@Composable
internal fun ArtifactKind.tint(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        ArtifactKind.PROTOTYPE -> scheme.primaryContainer to scheme.onPrimaryContainer
        ArtifactKind.PAGE -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ArtifactKind.DOCUMENT -> scheme.secondaryContainer to scheme.onSecondaryContainer
        ArtifactKind.IMAGE -> scheme.surfaceContainerHighest to scheme.tertiary
        ArtifactKind.OTHER -> scheme.surfaceContainerHigh to scheme.onSurfaceVariant
    }
}

@Composable
internal fun ArtifactKindIcon(kind: ArtifactKind, size: Dp = 44.dp) {
    val (background, foreground) = kind.tint()
    Box(
        modifier = Modifier.size(size).clip(InfinityShapeTokens.Medium).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(kind.icon, contentDescription = null, tint = foreground, modifier = Modifier.size(size * 0.5f))
    }
}

/** 一行副标题：原型写屏数，文件写类型与大小，最后是版本。 */
@Composable
internal fun artifactMeta(artifact: ArtifactSummary): String {
    val version = stringResource(Res.string.artifact_meta_version, artifact.currentVersion)
    val screenCountText = if (artifact.kind == ArtifactKind.PROTOTYPE) {
        pluralStringResource(Res.plurals.artifact_screen_count, artifact.screenCount, artifact.screenCount)
    } else {
        null
    }
    val formattedSize = if (artifact.sizeBytes != null) formatPlatformShortFileSize(artifact.sizeBytes) else null
    val parts = buildList {
        if (screenCountText != null) add(screenCountText)
        artifact.fileName?.substringAfterLast('.', "")?.takeIf(String::isNotEmpty)?.let { add(it.uppercase()) }
        if (formattedSize != null) add(formattedSize)
        add(version)
    }
    return parts.joinToString(" · ")  // wrap-check: allow 调用处均为单行省略
}

@Composable
private fun ArtifactSectionTitleRow(
    title: String,
    count: String,
    titleColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = titleColor,
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics { heading() },
        )
        Text(
            text = count,
            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SectionHeader(title: String, detail: String) {
    ArtifactSectionTitleRow(
        title = title,
        count = detail,
        titleColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = InfinitySpacing.Large + InfinitySpacing.XSmall,
            end = InfinitySpacing.Large,
            top = InfinitySpacing.Large,
            bottom = InfinitySpacing.Small,
        ),
    )
}

@Composable
private fun PrototypeCard(prototype: ArtifactSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = InfinityShapeTokens.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag(UiTags.artifactItem(prototype.id)),
    ) {
        Column {
            PrototypeStackThumbnail(Modifier.fillMaxWidth().height(104.dp))
            Column(Modifier.padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small + InfinitySpacing.XSmall)) {
                Text(
                    text = prototype.title,
                    style = InfinityTypography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artifactMeta(prototype),
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 原型卡的示意图：三台错开的手机轮廓，不加载网页，列表滚动时不创建 WebView。 */
@Composable
internal fun PrototypeStackThumbnail(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.background(scheme.primaryContainer.copy(alpha = 0.55f)),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(-6f, 0f, 6f).forEach { angle ->
            val center = angle == 0f
            Column(
                modifier = Modifier
                    .padding(top = if (center) 0.dp else 8.dp)
                    .rotate(angle)
                    .size(width = if (center) 38.dp else 34.dp, height = if (center) 70.dp else 62.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(scheme.surface)
                    .border(1.dp, scheme.outlineVariant, RoundedCornerShape(7.dp))
                    .padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(if (center) 16.dp else 12.dp).clip(RoundedCornerShape(3.dp)).background(if (center) scheme.primary else scheme.primaryContainer))
                repeat(3) { Box(Modifier.fillMaxWidth().height(3.dp).background(scheme.surfaceContainerHighest)) }
            }
        }
    }
}

@Composable
private fun ArtifactRow(artifact: ArtifactSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small + InfinitySpacing.XSmall)
            .testTag(UiTags.artifactItem(artifact.id)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        ArtifactKindIcon(artifact.kind)
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(text = artifact.title, style = InfinityTypography.titleSmall, maxLines = 1, softWrap = false)
            }
            Text(
                text = artifactMeta(artifact),
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CandidatesSection(
    candidates: List<ArtifactCandidate>,
    onClaim: (ArtifactCandidate) -> Unit,
    onIgnore: (ArtifactCandidate) -> Unit,
    onClaimAll: () -> Unit,
    onIgnoreAll: () -> Unit,
    batchBusy: Boolean,
    allowBatch: Boolean,
) {
    Column(Modifier.fillMaxWidth().padding(top = InfinitySpacing.SectionGap)) {
        ArtifactSectionTitleRow(
            title = stringResource(Res.string.artifact_candidates_title),
            count = candidates.size.toString(),
            titleColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = InfinitySpacing.Large + InfinitySpacing.XSmall,
                end = InfinitySpacing.Large,
                bottom = InfinitySpacing.Small,
            ),
        )
        Surface(
            shape = InfinityShapeTokens.Large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.Large),
        ) {
            Column(Modifier.fillMaxWidth()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = allowBatch,
                    enter = com.promenar.infinity.ui.theme.InfinityMotion.expandIn,
                    exit = com.promenar.infinity.ui.theme.InfinityMotion.shrinkOut,
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)),
                        ) {
                            val batchScroll = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .horizontalFadingEdges(batchScroll)
                                    .horizontalScroll(batchScroll)
                                    .padding(
                                        start = InfinitySpacing.Medium,
                                        end = InfinitySpacing.Small,
                                        top = InfinitySpacing.XSmall,
                                        bottom = InfinitySpacing.XSmall,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfinityPillButton(
                                    text = stringResource(Res.string.artifact_candidates_ignore_all),
                                    onClick = onIgnoreAll,
                                    tone = InfinityPillTone.NEUTRAL,
                                    icon = Icons.Rounded.VisibilityOff,
                                    compact = true,
                                    enabled = allowBatch && !batchBusy && candidates.isNotEmpty(),
                                    modifier = Modifier.testTag(UiTags.ARTIFACT_CANDIDATES_IGNORE_ALL),
                                )
                                InfinityPillButton(
                                    text = stringResource(Res.string.artifact_candidates_claim_all),
                                    onClick = onClaimAll,
                                    tone = InfinityPillTone.PRIMARY,
                                    icon = Icons.Rounded.DoneAll,
                                    compact = true,
                                    enabled = allowBatch && !batchBusy && candidates.isNotEmpty(),
                                    modifier = Modifier.testTag(UiTags.ARTIFACT_CANDIDATES_CLAIM_ALL),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    }
                }
                candidates.forEachIndexed { index, candidate ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = InfinitySpacing.Medium),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = InfinitySpacing.Medium, end = InfinitySpacing.XSmall, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small)
                            .testTag(UiTags.artifactCandidate(candidate.path)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f).padding(start = InfinitySpacing.XSmall)) {
                            Text(text = candidate.fileName, style = InfinityTypography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = candidate.path,
                                style = InfinityTypography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val ignoreLabel = stringResource(Res.string.artifact_candidate_ignore_cd, candidate.fileName)
                        InfinityPillButton(
                            text = stringResource(Res.string.artifact_candidate_ignore),
                            onClick = { onIgnore(candidate) },
                            compact = true,
                            enabled = !batchBusy,
                            modifier = Modifier
                                .semantics { contentDescription = ignoreLabel }
                                .testTag(UiTags.artifactIgnore(candidate.path)),
                        )
                        val claimLabel = stringResource(Res.string.artifact_candidate_claim_cd, candidate.fileName)
                        InfinityPillButton(
                            text = stringResource(Res.string.artifact_candidate_claim),
                            onClick = { onClaim(candidate) },
                            tone = InfinityPillTone.PRIMARY,
                            compact = true,
                            enabled = !batchBusy,
                            modifier = Modifier
                                .padding(end = InfinitySpacing.XSmall)
                                .semantics { contentDescription = claimLabel }
                                .testTag(UiTags.artifactClaim(candidate.path)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtifactsEmpty() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.XLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Icon(Icons.Rounded.Dashboard, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        Text(text = stringResource(Res.string.canvas_empty_title), style = InfinityTypography.titleMedium, textAlign = TextAlign.Center)
    }
}
