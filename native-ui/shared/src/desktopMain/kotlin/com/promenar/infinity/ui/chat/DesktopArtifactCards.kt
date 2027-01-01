package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.common.FullscreenExitButton
import com.promenar.infinity.ui.common.desktopFullscreenPadding
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import coil3.compose.AsyncImage
import com.promenar.infinity.data.artifact.ArtifactFileSnapshot
import com.promenar.infinity.data.artifact.ArtifactKind
import com.promenar.infinity.data.artifact.SessionArtifactRepository
import com.promenar.infinity.data.canvas.CanvasWorkspaceSync
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_card_not_synced_version
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import org.jetbrains.compose.resources.stringResource
import com.promenar.infinity.ui.canvas.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class OutputPreview(val text: String? = null, val image: File? = null, val web: Boolean = false)

private suspend fun fileContents(snapshot: ArtifactFileSnapshot): OutputPreview? {
    val file = snapshot.file
    return when (fileArtifactPreview(snapshot.summary.kind, snapshot.summary.fileName.orEmpty(), file.length())) {
        FileArtifactPreview.IMAGE -> OutputPreview(image = file)
        FileArtifactPreview.PAGE -> OutputPreview(text = desktopViewportSource(file.readText()), web = true)
        FileArtifactPreview.MARKDOWN, FileArtifactPreview.TEXT -> {
            val sample = file.bufferedReader().use { it.readTextPrefix() }
            OutputPreview(text = sample)
        }
        else -> null
    }
}

private fun java.io.Reader.readTextPrefix(): String {
    val chars = CharArray(768)
    return String(chars, 0, read(chars).coerceAtLeast(0)).trim()
}

/** 只读取产物仓库中指定版本的快照，不自动同步工作区或调用模型。 */
@Composable
internal fun DesktopPageCard(access: CanvasSessionAccess, page: CanvasInvocation) {
    val meta = access.canvases.find { it.id == page.id }
    val versions = pageVersions(page.version, meta?.currentVersion, meta?.versions.orEmpty())
    val reveal = meta?.let { canvasRevealPath(it, access.primaryWorkspaceId) }
    VersionedOutput(
        sessionId = access.sessionId, id = page.id, title = meta?.title ?: page.title,
        version = page.version, versions = versions, kind = ArtifactKind.PAGE,
        source = meta?.workspacePath, warning = meta?.workspaceSync == CanvasWorkspaceSync.FAILED,
        onReveal = reveal?.let { { access.revealInWorkspace(it) } },
        onCopy = { access.copySource(page.id, it) },
        onOpen = { access.openVersion(page.id, it) },
    ) { version ->
        access.store.readPreviewHtml(access.sessionId, page.id, version)?.takeIf { it.version == version }
            ?.let { OutputPreview(desktopViewportSource(it.html), web = true) }
    }
}

@Composable
internal fun DesktopFileCard(repo: SessionArtifactRepository, access: CanvasSessionAccess, item: ArtifactInvocation) {
    val meta = access.artifacts.firstOrNull { it.id == item.id }
    val format = meta?.let { fileArtifactPreview(it.kind, it.fileName.orEmpty(), it.sizeBytes ?: Long.MAX_VALUE) }
    if (format == null || format == FileArtifactPreview.EXTERNAL || format == FileArtifactPreview.AUDIO) {
        FileArtifactCard(item) { access.openFile(item.id, item.version) }
        return
    }
    var retained by remember(access.sessionId, item.id, meta.currentVersion) { mutableStateOf(emptyList<Int>()) }
    LaunchedEffect(access.sessionId, item.id, meta.currentVersion) {
        if (meta.currentVersion > 1) {
            retained = withContext(Dispatchers.IO) {
                retainedFileVersions(meta.currentVersion) { version ->
                    try {
                        repo.readFile(access.sessionId, item.id, version) != null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) { false }
                }
            }
        }
    }
    VersionedOutput(
        sessionId = access.sessionId, id = item.id, title = item.title, version = item.version,
        versions = pageVersions(item.version, meta.currentVersion, retained),
        kind = when (format) {
            FileArtifactPreview.PAGE -> ArtifactKind.PAGE
            FileArtifactPreview.IMAGE -> ArtifactKind.IMAGE
            else -> ArtifactKind.DOCUMENT
        },
        source = meta.fileName, onOpen = { access.openFile(item.id, it) },
    ) { version ->
        repo.readFile(access.sessionId, item.id, version)?.takeIf { it.version == version }?.let { fileContents(it) }
    }
}

@Composable
private fun VersionedOutput(
    sessionId: String, id: String, title: String, version: Int, versions: List<Int>, kind: ArtifactKind,
    source: String?, warning: Boolean = false, onReveal: (() -> Unit)? = null,
    onCopy: ((Int) -> Unit)? = null, onOpen: (Int) -> Unit, load: suspend (Int) -> OutputPreview?,
) {
    var selected by rememberSaveable(sessionId, id, version) { mutableIntStateOf(version) }
    val choices = if (selected in versions) versions else (versions + selected).sorted()
    var narrow by rememberSaveable(sessionId, id) { mutableStateOf(false) }
    var focused by remember(sessionId, id) { mutableStateOf(false) }
    var expanded by remember(sessionId, id) { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(Rect.Zero) }
    var snapshot by remember(sessionId, id, selected) { mutableStateOf<OutputPreview?>(null) }
    var loaded by remember(sessionId, id, selected) { mutableStateOf(false) }
    val isPage = kind == ArtifactKind.PAGE
    val content = snapshot
    val save = if (isPage) rememberPageSave() else null
    val duration = if (rememberAnimationsEnabled()) 180 else 0
    LaunchedEffect(sessionId, id, selected) {
        snapshot = try {
            withContext(Dispatchers.IO) { load(selected) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { null }
        loaded = true
    }
    val displayTitle = title.ifBlank { source ?: deckLabel("产物", "Output") }
    val saveAction: (() -> Unit)? = if (content?.text != null && content.web && save != null) {
        { save(displayTitle, selected, content.text) }
    } else null
    val actions = OutputActions(
        select = { selected = it },
        open = { focused = false; onOpen(selected) },
        copy = onCopy?.let { { it(selected) } },
        reveal = onReveal?.let { { focused = false; it() } },
        save = saveAction,
        changeWidth = { narrow = !narrow },
        activate = { expanded = false; focused = true },
        expand = { expanded = !focused || !expanded; focused = true },
        close = { focused = false },
    )
    val state = OutputState(displayTitle, source, warning, kind, choices, selected, narrow, loaded, content)
    val height = when (kind) {
        ArtifactKind.PAGE -> 366.dp
        ArtifactKind.IMAGE -> 248.dp
        else -> 132.dp
    }
    OutputSurface(state, actions, false, false,
        Modifier.fillMaxWidth().height(height).onGloballyPositioned {
            anchor = Rect(it.positionInWindow(), it.size.toSize())
        }.testTag(if (onCopy != null) UiTags.CANVAS_CARD else UiTags.artifactItem(id)),
    )
    val foreground = LocalConversationForeground.current && !LocalMotionPaused.current
    LaunchedEffect(foreground) { if (!foreground) focused = false }
    var visible by remember(sessionId, id) { mutableStateOf(false) }
    val opacity by animateFloatAsState(if (focused && visible) 1f else 0f, tween(duration), label = "page_focus")
    LaunchedEffect(focused) { visible = focused }
    if ((focused || opacity > 0f) && isPage && foreground) {
        // 活动网页单独接收指针。滚动列表里仅保留静态画面，避免原生视图覆盖浮岛和其他行。
        InfinityFullscreenDialog(onDismissRequest = actions.close) {
            BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = opacity }
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = .24f))) {
                Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = deckLabel("返回对话", "Back to conversation"), onClick = actions.close))
                val density = LocalDensity.current
                val bounds = pageFocusFrame(anchor, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
                    with(density) { 12.dp.toPx() })
                val left by animateDpAsState(if (expanded) 0.dp else with(density) { bounds.left.toDp() }, tween(duration))
                val top by animateDpAsState(if (expanded) 0.dp else with(density) { bounds.top.toDp() }, tween(duration))
                val width by animateDpAsState(if (expanded) maxWidth else with(density) { bounds.width.toDp() }, tween(duration))
                val heightDp by animateDpAsState(if (expanded) maxHeight else with(density) { bounds.height.toDp() }, tween(duration))
                OutputSurface(state, actions, true, expanded,
                    Modifier.offset(left, top).size(width, heightDp).testTag("desktop_page_focus"))
            }
        }
    }
}

private data class OutputState(
    val title: String, val source: String?, val warning: Boolean, val kind: ArtifactKind, val choices: List<Int>,
    val selected: Int, val narrow: Boolean, val loaded: Boolean, val content: OutputPreview?,
)
private data class OutputActions(
    val select: (Int) -> Unit, val open: () -> Unit, val copy: (() -> Unit)?, val reveal: (() -> Unit)?,
    val save: (() -> Unit)?, val changeWidth: () -> Unit, val activate: () -> Unit,
    val expand: () -> Unit, val close: () -> Unit,
)

@Composable
private fun OutputSurface(s: OutputState, a: OutputActions, live: Boolean, expanded: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val isPage = s.kind == ArtifactKind.PAGE
    val open = deckLabel("打开产物", "Open output")
    val interact = deckLabel("交互预览", "Interact")
    val ms = if (rememberAnimationsEnabled()) 160 else 0
    Surface(modifier, shape = InfinityShapeTokens.Large, color = colors.surfaceContainerLow,
        border = BorderStroke(.5.dp, colors.outlineVariant.copy(alpha = .68f))) {
        Column {
            val header = Modifier.fillMaxWidth().height(48.dp)
            Row(if (expanded && live) header.desktopFullscreenPadding() else header.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.weight(1f).fillMaxHeight().infinityPointerHand()
                    .clickable(role = Role.Button, onClickLabel = open, onClick = a.open).padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArtifactKindIcon(s.kind, 26.dp)
                    Text(s.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                VersionControls(s, a)
                if (isPage) {
                    OutputButton(if (expanded) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        if (expanded) deckLabel("还原大小", "Restore size") else deckLabel("放大", "Enlarge"),
                        "expand", a.expand)
                } else OutputButton(Icons.Rounded.OpenInFull, open, "open", a.open)
                if (live) {
                    FullscreenExitButton(
                        onClick = a.close,
                        modifier = Modifier.testTag("desktop_output_close"),
                        contentDescription = deckLabel("返回对话", "Back to conversation"),
                    )
                }
            }
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f).background(colors.surface)
                    .then(if (live) Modifier else Modifier.infinityPointerHand().clickable(role = Role.Button,
                        onClickLabel = if (isPage && s.content != null) interact else open,
                        onClick = if (isPage && s.content != null) a.activate else a.open))
                    .testTag(if (live) "desktop_page_active" else "desktop_output_preview"),
                contentAlignment = Alignment.Center,
            ) {
                val data = s.content
                val viewWidth by animateDpAsState(if (s.narrow) maxWidth.coerceAtMost(375.dp) else maxWidth,
                    tween(if (live) ms else 0), label = "page_width")
                when {
                    !s.loaded -> CanvasLoading()
                    data == null -> Text(deckLabel("此版本不可用", "Version unavailable"), color = colors.onSurfaceVariant)
                    data.web -> key(s.selected) {
                        CanvasWebView(data.text.orEmpty(), Modifier.width(viewWidth).fillMaxHeight(),
                            interactive = live, readOnly = true, showLoadingIndicator = true)
                    }
                    data.image != null -> AsyncImage(data.image, s.title, Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit)
                    else -> Text(data.text.orEmpty(), Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
            if (isPage) BoxWithConstraints(Modifier.fillMaxWidth()) {
                // 三栏小窗口里的正文有时已小于手机宽度，这时直接提供放大到桌面宽度的入口。
                val compact = maxWidth <= 375.dp
                val phone = compact || s.narrow
                val changeViewport: () -> Unit = if (compact && !expanded) {
                    { if (s.narrow) a.changeWidth(); a.expand() }
                } else a.changeWidth
                Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutputButton(if (phone) Icons.Rounded.DesktopMac else Icons.Rounded.PhoneIphone,
                        if (phone) deckLabel("切回桌面宽度", "Desktop width") else deckLabel("窄屏预览", "Narrow preview"),
                        "width", changeViewport, selected = phone, enabled = !compact || !expanded)
                    if (live) {
                        Text(if (phone) deckLabel("窄屏", "Narrow") else deckLabel("桌面", "Desktop"),
                            style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    } else {
                        InfinityButton(interact, a.activate, Modifier.height(32.dp).testTag("desktop_page_play"),
                            size = InfinityButtonSize.Compact, enabled = s.content != null)
                    }
                    if (s.warning) Icon(Icons.Rounded.SyncProblem, deckLabel("未同步到工作区", "Not in workspace"),
                        Modifier.size(16.dp), tint = colors.error)
                    Text(if (s.warning) stringResource(Res.string.canvas_card_not_synced_version, s.selected)
                        else s.source.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                        color = if (s.warning) colors.error else colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (a.reveal != null) OutputButton(Icons.Rounded.FolderOpen,
                        deckLabel("显示工作区中的当前文件", "Show current workspace file"), "reveal", a.reveal)
                    if (a.copy != null) OutputButton(Icons.Rounded.ContentCopy,
                        deckLabel("复制源码", "Copy source"), "copy", a.copy, enabled = s.content != null)
                    OutputButton(Icons.Rounded.FileDownload, deckLabel("保存网页", "Save HTML"), "save",
                        { a.save?.invoke() }, enabled = a.save != null)
                }
            }
        }
    }
}

@Composable
private fun VersionControls(s: OutputState, a: OutputActions) {
    val index = s.choices.indexOf(s.selected)
    if (s.choices.size == 2) {
        for (version in s.choices) {
            InfinityButton("V$version", { a.select(version) }, Modifier.height(32.dp).testTag("desktop_version_$version"),
                variant = if (version == s.selected) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Outline,
                size = InfinityButtonSize.Compact)
        }
    } else {
        if (s.choices.size > 1) OutputButton(Icons.Rounded.ChevronLeft, deckLabel("上一版", "Previous version"),
            "previous", { s.choices.getOrNull(index - 1)?.let(a.select) }, enabled = index > 0)
        Text("V${s.selected}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        if (s.choices.size > 1) OutputButton(Icons.Rounded.ChevronRight, deckLabel("下一版", "Next version"),
            "next", { s.choices.getOrNull(index + 1)?.let(a.select) }, enabled = index < s.choices.lastIndex)
    }
}

@Composable
private fun OutputButton(icon: ImageVector, label: String, tag: String, action: () -> Unit,
    enabled: Boolean = true, selected: Boolean = false) {
    InfinityIconButton(onClick = action, contentDescription = label, enabled = enabled,
        size = InfinityIconButtonSize.Compact, modifier = Modifier.size(32.dp).testTag("desktop_output_$tag"),
        variant = if (selected) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost) {
        Icon(icon, null, Modifier.size(17.dp), tint = if (selected) MaterialTheme.colorScheme.primary else LocalContentColor.current)
    }
}

@Composable
private fun rememberPageSave(): (String, Int, String) -> Unit {
    val platform = LocalPlatformUiActions.current
    val palette = rememberRichContentPalette()
    val notice = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    val saved = deckLabel("网页已保存", "Page saved")
    val failed = deckLabel("无法保存网页", "Could not save page")
    var busy by remember { mutableStateOf(false) }
    return { title, version, html ->
        if (!busy) {
            busy = true
            scope.launch {
                try {
                    val target = platform.saveFile(pageExportName(title, version), "text/html") ?: return@launch
                    val document = prepareCanvasDocument(html, palette, bridgeEnabled = false)
                    withContext(Dispatchers.IO) { File(target).writeText(document.materializeHtml("")) }
                    notice?.show(InfinityNoticeSeverity.SUCCESS, saved, source = InfinityNoticeSource.FILES)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    notice?.show(InfinityNoticeSeverity.ERROR, failed, source = InfinityNoticeSource.FILES)
                } finally { busy = false }
            }
        }
    }
}
