package com.promenar.infinity.ui.canvas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.promenar.infinity.data.artifact.ArtifactCandidate
import com.promenar.infinity.data.artifact.ArtifactKind
import com.promenar.infinity.data.artifact.ArtifactOrigin
import com.promenar.infinity.data.artifact.ArtifactSummary
import com.promenar.infinity.data.artifact.SessionArtifactRepository
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.artifact_candidate_claim
import com.promenar.infinity.resources.artifact_candidate_ignore
import com.promenar.infinity.resources.resource_shelf_pending
import com.promenar.infinity.resources.resource_shelf_title
import com.promenar.infinity.resources.resource_shelf_view_all
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.media.LocalWorkspaceMedia
import com.promenar.infinity.ui.media.WorkspaceMediaModel
import com.promenar.infinity.ui.media.WorkspaceMediaViewer
import com.promenar.infinity.ui.media.mediaKindForFileName
import com.promenar.infinity.ui.media.rememberWorkspaceMediaResolution
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

internal val LocalShelfArtifacts = staticCompositionLocalOf<SessionArtifactRepository?> { null }

private const val MAX_SHELF_CARDS = 8

internal sealed interface ShelfItem {
    val key: String

    data class Saved(val artifact: ArtifactSummary) : ShelfItem {
        override val key = "artifact:${artifact.id}"
    }

    data class Pending(val candidate: ArtifactCandidate) : ShelfItem {
        override val key = "pending:${candidate.path}"
    }
}

internal data class ResourceShelfModel(val total: Int, val cards: List<ShelfItem>)

/** 两份列表均由会话仓库按时间倒序提供。首位留给最新候选，余位优先展示已收录产物。 */
internal fun resourceShelfModel(
    sessionId: String?,
    sourceSessionId: String,
    artifacts: List<ArtifactSummary>,
    candidates: List<ArtifactCandidate>,
): ResourceShelfModel? {
    if (sessionId.isNullOrBlank() || sessionId != sourceSessionId) return null
    if (artifacts.isEmpty() && candidates.isEmpty()) return null
    val cards = buildList<ShelfItem>(MAX_SHELF_CARDS) {
        candidates.firstOrNull()?.let { add(ShelfItem.Pending(it)) }
        for (index in 0 until minOf(artifacts.size, MAX_SHELF_CARDS - size)) {
            add(ShelfItem.Saved(artifacts[index]))
        }
        for (index in 1 until minOf(candidates.size, 1 + MAX_SHELF_CARDS - size)) {
            add(ShelfItem.Pending(candidates[index]))
        }
    }
    return ResourceShelfModel(artifacts.size + candidates.size, cards)
}

@Composable
internal fun ResourceShelf(sessionId: String?, onViewAll: () -> Unit, modifier: Modifier = Modifier) {
    val session = LocalCanvasSession.current?.takeIf { it.sessionId == sessionId } ?: return
    key(session) {
        val artifacts = session.artifacts
        val candidates = session.candidates
        val model = remember(artifacts, candidates) {
            resourceShelfModel(sessionId, session.sessionId, artifacts, candidates)
        }
        val animate = rememberAnimationsEnabled()
        AnimatedContent(
            targetState = model,
            contentKey = { it != null },
            transitionSpec = {
                if (animate) (InfinityMotion.expandIn togetherWith InfinityMotion.shrinkOut) using null
                else (EnterTransition.None togetherWith ExitTransition.None) using null
            },
            label = "resource_shelf",
            modifier = modifier,
        ) { shown ->
            if (shown != null) ShelfContent(shown, session, onViewAll, enabled = model != null)
        }
    }
}

@Composable
private fun ShelfContent(model: ResourceShelfModel, session: CanvasSessionAccess, onViewAll: () -> Unit, enabled: Boolean) {
    val tones = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("resource_shelf")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.resource_shelf_title), Modifier.weight(1f),
                fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
                color = tones.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            InfinityButton(
                text = stringResource(Res.string.resource_shelf_view_all, model.total),
                onClick = onViewAll, enabled = enabled, modifier = Modifier.testTag("resource_shelf_all"),
                size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.AccentSurface,
            )
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            items(model.cards, key = { it.key }) { item ->
                when (item) {
                    is ShelfItem.Saved -> {
                        val artifact = item.artifact
                        ShelfCard(artifact.fileName ?: artifact.title, enabled, { session.openArtifact(artifact) }) {
                            key(artifact.currentVersion) { SavedPreview(session, artifact) }
                        }
                    }
                    is ShelfItem.Pending -> PendingCard(session, item.candidate, enabled)
                }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 14.dp), .55.dp, tones.outlineVariant.copy(alpha = .58f))
    }
}

@Composable
private fun ShelfCard(name: String, enabled: Boolean, onClick: () -> Unit, preview: @Composable () -> Unit) {
    val tones = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.width(128.dp).infinityPointerHand(),
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(14.dp),
        color = tones.surfaceContainerLow, border = BorderStroke(.6.dp, tones.outlineVariant.copy(alpha = .75f)),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(74.dp), contentAlignment = Alignment.Center) { preview() }
            Text(
                name, Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp),
                fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold,
                color = tones.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private sealed interface ShelfPreview {
    data class Page(val bitmap: ImageBitmap) : ShelfPreview
    data class Media(val file: File, val video: Boolean) : ShelfPreview
    data class Excerpt(val text: String) : ShelfPreview
}

/** 仅使用会话的指定版本快照，不从来源路径回读可能已经变化的工作区原件。 */
private suspend fun SessionArtifactRepository.shelfPreview(sessionId: String, item: ArtifactSummary): ShelfPreview? =
    withContext(Dispatchers.IO) {
        val name = item.fileName ?: return@withContext null
        val video = mediaKindForFileName(name) == MediaKind.VIDEO
        val type = fileArtifactPreview(item.kind, name, item.sizeBytes ?: Long.MAX_VALUE)
        if (!video && type != FileArtifactPreview.IMAGE && type != FileArtifactPreview.TEXT &&
            type != FileArtifactPreview.MARKDOWN
        ) return@withContext null
        val snapshot = readFile(sessionId, item.id, item.currentVersion)
            ?.takeIf { it.summary.id == item.id && it.version == item.currentVersion } ?: return@withContext null
        if (video || type == FileArtifactPreview.IMAGE) return@withContext ShelfPreview.Media(snapshot.file, video)
        val excerpt = snapshot.file.bufferedReader().use { reader ->
            val chars = CharArray(256)
            String(chars, 0, reader.read(chars).coerceAtLeast(0)).replace('\n', ' ').replace('\r', ' ').trim()
        }
        excerpt.takeIf { it.isNotEmpty() }?.let { ShelfPreview.Excerpt(it) }
    }

@Composable
private fun SavedPreview(session: CanvasSessionAccess, item: ArtifactSummary) {
    if (item.kind == ArtifactKind.PROTOTYPE) {
        PrototypeStackThumbnail(Modifier.fillMaxSize())
        return
    }
    val controller = LocalCanvasThumbnailController.current
    val repository = LocalShelfArtifacts.current
    val dark = rememberRichContentPalette().isDark
    val canvas = item.origin == ArtifactOrigin.CANVAS
    val preview by produceState<ShelfPreview?>(null, controller, repository, dark, item) {
        value = try {
            if (canvas) {
                controller?.loadOrRender(
                    sessionId = session.sessionId, canvasId = item.id,
                    version = item.currentVersion, isDark = dark,
                    htmlAndHashProvider = {
                        session.store.readPreviewHtml(session.sessionId, item.id, item.currentVersion)
                            ?.takeIf { it.version == item.currentVersion && it.metadata.id == item.id }
                            ?.let { it.html to it.contentSha256 }
                    },
                )?.let { ShelfPreview.Page(it) }
            } else repository?.shelfPreview(session.sessionId, item)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    Crossfade(
        targetState = preview, label = "resource_shelf_preview",
        animationSpec = if (rememberAnimationsEnabled()) tween(InfinityMotion.effectiveDurationShort) else snap(),
    ) { shown ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (shown) {
                is ShelfPreview.Page -> Image(
                    shown.bitmap, contentDescription = null, contentScale = ContentScale.FillWidth,
                    alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize(),
                )
                is ShelfPreview.Media -> MediaCover(shown.file, shown.video, item.kind)
                is ShelfPreview.Excerpt -> Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        item.title, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        shown.text, fontSize = 9.sp, lineHeight = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
                null -> ArtifactKindIcon(item.kind, 36.dp)
            }
        }
    }
}

@Composable
private fun MediaCover(model: Any, video: Boolean, kind: ArtifactKind) {
    var ready by remember(model) { mutableStateOf(false) }
    AsyncImage(
        model = model, contentDescription = null, modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop, onState = { ready = it is AsyncImagePainter.State.Success },
    )
    if (!ready) ArtifactKindIcon(kind, 36.dp)
    else if (video) Icon(Icons.Rounded.PlayCircle, null, Modifier.size(23.dp), InfinityPureWhite)
}

@Composable
private fun PendingCard(session: CanvasSessionAccess, candidate: ArtifactCandidate, enabled: Boolean) {
    val media = LocalWorkspaceMedia.current?.takeIf { it.sessionId == session.sessionId }
    var preview by remember(candidate) { mutableStateOf(false) }
    val busy = session.batchActionInProgress
    var menu by remember(candidate, busy, enabled) { mutableStateOf(false) }
    ShelfCard(candidate.fileName, enabled && (media != null || !busy), {
        if (media != null) preview = true else menu = true
    }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val kind = mediaKindForFileName(candidate.fileName)
            val resolved = if (media != null && (kind == MediaKind.IMAGE || kind == MediaKind.VIDEO)) {
                rememberWorkspaceMediaResolution(media, candidate.path)
            } else null
            val actual = resolved?.ref?.kind
            if (resolved != null && (actual == MediaKind.IMAGE || actual == MediaKind.VIDEO)) {
                MediaCover(
                    WorkspaceMediaModel(session.sessionId, candidate.path, resolved.identity),
                    actual == MediaKind.VIDEO, candidate.kind,
                )
            } else ArtifactKindIcon(candidate.kind, 36.dp)
            Box(Modifier.align(Alignment.BottomStart).padding(5.dp)) {
                Row(
                    Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.tertiaryContainer)
                        .infinityMenuHost(menu).infinityPointerHand()
                        .clickable(enabled = enabled && !busy, role = Role.Button) { menu = true }
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val color = MaterialTheme.colorScheme.onTertiaryContainer
                    Text(
                        stringResource(Res.string.resource_shelf_pending), fontSize = 10.sp, lineHeight = 15.sp,
                        color = color, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.ExpandMore, null, Modifier.size(12.dp), tint = color)
                }
                InfinityDropdownMenu(expanded = menu && enabled && !busy, onDismissRequest = { menu = false }) {
                    InfinityMenuItem(
                        text = { Text(stringResource(Res.string.artifact_candidate_claim)) },
                        onClick = {
                            menu = false
                            session.claimCandidate(candidate)
                        },
                        enabled = enabled && !busy,
                    )
                    InfinityMenuItem(
                        text = { Text(stringResource(Res.string.artifact_candidate_ignore)) },
                        onClick = {
                            menu = false
                            session.ignoreCandidate(candidate)
                        },
                        enabled = enabled && !busy,
                    )
                }
            }
        }
    }
    if (enabled && preview && media != null) WorkspaceMediaViewer(candidate.path) { preview = false }
}
