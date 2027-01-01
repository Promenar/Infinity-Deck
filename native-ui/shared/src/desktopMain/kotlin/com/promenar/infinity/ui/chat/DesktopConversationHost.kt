package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.files.LocationKey
import com.promenar.infinity.data.files.parseLocationId
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.ui.canvas.CanvasSessionAccess
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.library.DesktopLibraryRuntime
import com.promenar.infinity.ui.library.LocalDesktopLibraryRuntime
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Composable
internal fun deckLabel(zh: String, en: String) = if (Locale.current.language == "zh") zh else en

/** 主窗口保活多个工作区，隐藏聊天或弹出快速查找时要立即撤下原生网页。 */
val LocalConversationForeground = compositionLocalOf { true }

@Composable
internal fun DesktopConversationHost(graph: DesktopAppGraph, sessionId: String, content: @Composable () -> Unit) {
    val libraryRuntime = LocalDesktopLibraryRuntime.current?.takeIf { it.graph === graph }
    val extras = remember(graph, sessionId, libraryRuntime) {
        DesktopConversationTools(graph, sessionId, libraryRuntime)
    }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused, extras) { if (!focused) extras.cancelDrag() }
    Box(Modifier.fillMaxSize().onPreviewKeyEvent {
        if (it.key == Key.Escape && it.type == KeyEventType.KeyDown) extras.cancelDrag() else false
    }) {
        CompositionLocalProvider(LocalConversationExtras provides extras, content = content)
        extras.DragFeedback()
    }
}

/** 只处理同一会话内的落点。不向系统剪贴板、其他窗口或文件管理器发布文件。 */
private class DesktopConversationTools(
    private val graph: DesktopAppGraph,
    private val sessionId: String,
    private val libraryRuntime: DesktopLibraryRuntime? = null,
) : ConversationExtras {
    private val fallbackServices = DesktopSessionFileManagerServices(graph, sessionId)
    private var receiver: Any? = null
    private var target: LayoutCoordinates? = null
    private var dragging by mutableStateOf<FileItem?>(null)
    private var pending by mutableStateOf<FileItem?>(null)
    private var position by mutableStateOf(Offset.Zero)
    private var lastItem by mutableStateOf<FileItem?>(null)
    private var area by mutableStateOf(Rect.Zero)

    fun cancelDrag(): Boolean {
        val active = dragging != null
        dragging = null
        return active
    }

    @Composable
    override fun BindDrop(enabled: Boolean, workspace: File?, onDrop: (List<File>, File?) -> Boolean) {
        val active = enabled && LocalConversationForeground.current
        val binding = remember(active, workspace) { Any() }
        val receive by rememberUpdatedState(onDrop)
        val notice = LocalInfinityNoticeController.current
        val unavailable = deckLabel("文件或工作区已变化，请重新拖入", "File or workspace changed. Drag again.")
        DisposableEffect(binding) {
            if (active) receiver = binding
            onDispose {
                if (receiver === binding) {
                    receiver = null
                    cancelDrag()
                    pending = null
                }
            }
        }
        val item = pending
        LaunchedEffect(item, binding) {
            if (item == null || receiver !== binding) return@LaunchedEffect
            val resolved = try {
                resolveDesktopDraftFile(graph, sessionId, item.ref, libraryRuntime, fallbackServices)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) { null }
            if (receiver !== binding || pending !== item) return@LaunchedEffect
            pending = null
            if (resolved != null) receive(listOf(resolved.first), resolved.second)
            else notice?.show(InfinityNoticeSeverity.WARNING, unavailable, source = InfinityNoticeSource.CHAT)
        }
    }

    @Composable
    override fun composerTarget(): Modifier {
        var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        DisposableEffect(this) { onDispose {
            if (target === coordinates) {
                target = null
                cancelDrag()
            }
        } }
        return Modifier.onGloballyPositioned {
            coordinates = it
            target = it
            if (dragging != null) area = it.boundsInRoot()
        }
    }

    @Composable
    override fun fileSource(item: FileItem): Modifier {
        var source by remember(item.ref) { mutableStateOf<LayoutCoordinates?>(null) }
        return Modifier.onGloballyPositioned { source = it }.pointerInput(this, item.ref) {
            val threshold = 6.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (down.type != PointerType.Mouse || !currentEvent.buttons.isPrimaryPressed ||
                    receiver == null || target?.isAttached != true || pending != null
                ) return@awaitEachGesture
                var started = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed || receiver == null || event.type == PointerEventType.Exit && !change.pressed) break
                        if (!started) {
                            if (!change.pressed) break
                            if ((change.position - down.position).getDistance() < threshold) continue
                            started = true
                            lastItem = item
                            dragging = item
                        }
                        change.consume()
                        if (dragging == null) break
                        val from = source?.takeIf { it.isAttached } ?: break
                        val to = target?.takeIf { it.isAttached } ?: break
                        position = from.localToRoot(change.position)
                        area = to.boundsInRoot()
                        if (!change.pressed) {
                            if (event.type == PointerEventType.Release && acceptDraftDrop(area, position)) pending = item
                            break
                        }
                    }
                } finally {
                    if (started) cancelDrag()
                }
            }
        }
    }

    @Composable
    fun DragFeedback() {
        val duration = if (rememberAnimationsEnabled()) 150 else 0
        var origin by remember { mutableStateOf(Offset.Zero) }
        Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
            AnimatedVisibility(
                visible = dragging != null, enter = fadeIn(tween(duration)), exit = fadeOut(tween(duration)),
            ) {
                val density = LocalDensity.current
                val active by remember { derivedStateOf { acceptDraftDrop(area, position) } }
                val colors = MaterialTheme.colorScheme
                val bounds = area
                val islandShape = RoundedCornerShape(LocalComposerIslandStyle.current.corner)
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.offset { (bounds.topLeft - origin).intOffset() }
                        .size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() })
                        .background(colors.primary.copy(alpha = if (active) .14f else .035f), islandShape)
                        .border(if (active) 2.dp else 1.dp, colors.primary.copy(alpha = if (active) .9f else .5f), islandShape)
                        .testTag("desktop_draft_target"))
                    Surface(
                        modifier = Modifier.offset {
                            val p = position - origin
                            IntOffset(p.x.roundToInt() - 20.dp.roundToPx(), p.y.roundToInt() - 48.dp.roundToPx())
                        }.widthIn(max = 248.dp).testTag("desktop_file_drag"),
                        shape = InfinityShapeTokens.Large,
                        color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
                        border = BorderStroke(.5.dp, colors.primary.copy(alpha = .44f)),
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp))
                            Text(if (active) deckLabel("松开加入草稿", "Release to add to draft") else lastItem?.name.orEmpty(),
                                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    @Composable override fun Page(access: CanvasSessionAccess, page: CanvasInvocation) {
        DesktopPageCard(access, page)
    }

    @Composable override fun FilePreview(access: CanvasSessionAccess, item: ArtifactInvocation) {
        DesktopFileCard(graph.sessionArtifacts, access, item)
    }
}

private fun Offset.intOffset() = IntOffset(x.roundToInt(), y.roundToInt())

/**
 * 将会话资源管理器拖入输入框的 [FileRef] 复核为当前会话可达的本地文件与主工作区根。
 * 同时兼容同源 [DesktopLibraryRuntime] 的位置标识（`workspace:`、`session:`、`external:`）
 * 与孤立回退模式 [DesktopSessionFileManagerServices] 的位置标识（`desktop-*`）。
 */
internal suspend fun resolveDesktopDraftFile(
    graph: DesktopAppGraph,
    sessionId: String,
    ref: FileRef,
    libraryRuntime: DesktopLibraryRuntime? = null,
    fallbackServices: DesktopSessionFileManagerServices = DesktopSessionFileManagerServices(graph, sessionId),
): Pair<File, File?>? = withContext(Dispatchers.IO) {
    val session = graph.database.sessionDao().getById(sessionId) ?: return@withContext null
    val resolvedWorkspace = graph.resolveS2Workspace(sessionId)
    val primaryDirectory = resolvedWorkspace as? SessionWorkspace.Directory
    val privateRoot = if (resolvedWorkspace == SessionWorkspace.Private || session.workspaceRootUuid != null) {
        try {
            File(graph.ensurePrivateRoot(sessionId).physicalRootPath)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    } else null
    val primaryWorkspaceRoot = when (resolvedWorkspace) {
        is SessionWorkspace.Directory -> resolvedWorkspace.root
        SessionWorkspace.Private -> privateRoot
        is SessionWorkspace.Unavailable -> null
    }

    val targetRoot: File? = when (val key = parseLocationId(ref.locationId)) {
        is LocationKey.Workspace -> primaryDirectory?.takeIf { it.workspace.id == key.id }?.root
        is LocationKey.Session -> privateRoot?.takeIf { key.id == sessionId }
        is LocationKey.External -> {
            val mounts = libraryRuntime?.externalFolderManager?.observeMounts(sessionId)?.first()
                ?: graph.wave2S2.visibleMounts(sessionId)
            val mount = mounts.singleOrNull { it.id == key.id && it.unavailableReason == null }
            when (mount?.sourceType) {
                "real_path" -> runCatching { DesktopWorkspaceAccess.root(mount.sourceId) }.getOrNull()
                ExternalMountPaths.WORKSPACE_SOURCE ->
                    (graph.sessionWorkspaceResolver.resolveWorkspace(mount.sourceId) as? SessionWorkspace.Directory)?.root
                ExternalMountPaths.KNOWLEDGE_BASE_SOURCE, ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE -> {
                    val allowed = try {
                        graph.wave2S2.mounts.knowledgeBackend(sessionId, mount, ref.path, writing = false)
                        true
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                    if (allowed) {
                        graph.indexedWorkspace.getByUuid(mount.sourceId, mount.sourceId)?.physicalRootPath?.let(::File)
                    } else {
                        null
                    }
                }
                else -> null
            }
        }
        null -> {
            val fallback = fallbackServices.resolveDraftFile(ref) ?: return@withContext null
            val fallbackRoot = when {
                ref.locationId.startsWith("desktop-workspace:") -> primaryDirectory?.root
                ref.locationId.startsWith("desktop-private:") || ref.locationId.startsWith("desktop-session:") -> privateRoot
                else -> null
            } ?: return@withContext null
            val verified = resolveVerifiedDraftFileInRoot(fallbackRoot, ref.path) ?: return@withContext null
            return@withContext verified to fallback.second
        }
        else -> null
    }
    targetRoot?.let { root -> resolveVerifiedDraftFileInRoot(root, ref.path)?.let { it to primaryWorkspaceRoot } }
}

/**
 * 在真实根目录内逐段以 NOFOLLOW_LINKS 核验相对路径：
 * 拒绝任何 `.` / `..` / 越界绝对路径，拦截中间目录或叶节点符号链接（无论指向根内或根外），
 * 放行真实存在的普通可读文件与目录（兼容资源管理器拖入目录粘贴路径）。
 */
private fun resolveVerifiedDraftFileInRoot(root: File, rawPath: String): File? {
    if (rawPath.isEmpty() || rawPath.endsWith('/') || '\u0000' in rawPath || '\\' in rawPath) {
        return null
    }
    val segments = rawPath.split('/').filter { it.isNotEmpty() }
    if (segments.isEmpty() || segments.any { it == "." || it == ".." }) {
        return null
    }
    val rootReal = try {
        root.toPath().toRealPath()
    } catch (_: Exception) {
        return null
    }
    if (!Files.isDirectory(rootReal, NOFOLLOW_LINKS)) return null

    var cursor = rootReal
    for (index in segments.indices) {
        val next = try {
            cursor.resolve(segments[index])
        } catch (_: Exception) {
            return null
        }
        if (next.parent != cursor || !next.normalize().startsWith(rootReal)) return null
        val attrs = try {
            Files.readAttributes(next, java.nio.file.attribute.BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        } catch (_: Exception) {
            return null
        }
        if (attrs.isSymbolicLink) return null
        val isLeaf = index == segments.lastIndex
        if (isLeaf) {
            if (!attrs.isRegularFile && !attrs.isDirectory) return null
        } else {
            if (!attrs.isDirectory) return null
        }
        cursor = next
    }
    val normalized = cursor.normalize()
    if (normalized == rootReal || !normalized.startsWith(rootReal)) return null
    if (!Files.isReadable(normalized)) return null
    return normalized.toFile()
}
