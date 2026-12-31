package com.promenar.infinity.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.canvas.CanvasKind
import com.promenar.infinity.data.canvas.CanvasMetadata
import com.promenar.infinity.data.canvas.CanvasWorkspaceSync
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.artifact_meta_version
import com.promenar.infinity.resources.canvas_turn_artifacts
import com.promenar.infinity.ui.canvas.ArtifactKindIcon
import com.promenar.infinity.ui.canvas.CanvasCard
import com.promenar.infinity.ui.canvas.CanvasInlineCard
import com.promenar.infinity.ui.canvas.CanvasSessionAccess
import com.promenar.infinity.ui.canvas.LocalCanvasSession
import com.promenar.infinity.ui.canvas.LocalCanvasThumbnailController
import com.promenar.infinity.ui.canvas.canvasRevealPath
import com.promenar.infinity.ui.canvas.labelResource
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import org.jetbrains.compose.resources.stringResource

internal data class CanvasInvocation(val id: String, val title: String, val version: Int)

internal data class CanvasTurnInvocations(
    val references: List<CanvasInvocation> = emptyList(),
    val files: List<ArtifactInvocation> = emptyList(),
) {
    val isEmpty: Boolean get() = references.isEmpty() && files.isEmpty()

    companion object {
        val EMPTY = CanvasTurnInvocations()
    }
}

internal fun canvasTimelineReferences(invocations: List<ToolInvocationPresentation>): List<CanvasInvocation> =
    invocations.mapNotNull(::canvasInvocation).asReversed().distinctBy { it.id }.asReversed()

internal fun canvasInvocation(invocation: ToolInvocationPresentation): CanvasInvocation? {
    if (invocation.name !in setOf("canvas_create", "canvas_update") || invocation.failed) return null
    return invocation.results.filter { it.type == "tool_result" }.firstNotNullOfOrNull { result ->
        val value = runCatching { Json.parseToJsonElement(result.content.orEmpty()) as? JsonObject }.getOrNull() ?: return@firstNotNullOfOrNull null
        val id = (value["canvasId"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.takeIf(String::isNotBlank) ?: return@firstNotNullOfOrNull null
        val version = (value["version"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it > 0 } ?: return@firstNotNullOfOrNull null
        val title = (value["title"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull.orEmpty()
        CanvasInvocation(id, title, version)
    }
}

/** 快速判断步骤中是否存在可能包含画布或已声明文件产物的工具结果，避免对无关步骤触发 JSON 解析。 */
internal fun hasPotentialCanvasOrArtifactResult(steps: List<ExecutionStep>): Boolean =
    steps.any { step ->
        step.type == "tool_result" &&
            step.content?.let { content -> content.contains("canvasId") || content.contains("artifactId") } == true
    }

internal fun parseCanvasTurnInvocations(steps: List<ExecutionStep>): CanvasTurnInvocations {
    if (steps.isEmpty() || !hasPotentialCanvasOrArtifactResult(steps)) return CanvasTurnInvocations.EMPTY
    // 所有工具步骤都携带 callId 时，仅提取命中画布/产物结果的调用分组，跳过同轮其它命令输出的 JSON 解析。
    val hasLegacyBlankCallId = steps.any { step ->
        (step.type == "tool_call" || step.type == "tool_result" || step.type == "error") &&
            step.toolCallId.isNullOrBlank()
    }
    val relevantSteps = if (hasLegacyBlankCallId) {
        steps
    } else {
        val relevantCallIds = HashSet<String>()
        for (step in steps) {
            if (step.type == "tool_result") {
                val content = step.content
                if (content != null && (content.contains("canvasId") || content.contains("artifactId"))) {
                    step.toolCallId?.let(relevantCallIds::add)
                }
            }
        }
        if (relevantCallIds.isEmpty()) return CanvasTurnInvocations.EMPTY
        steps.filter { it.toolCallId in relevantCallIds }
    }
    val invocations = toolInvocations(relevantSteps)
    val references = canvasTimelineReferences(invocations)
    val files = invocations.mapNotNull(::artifactInvocation).asReversed().distinctBy { it.id }.asReversed()
    return if (references.isEmpty() && files.isEmpty()) {
        CanvasTurnInvocations.EMPTY
    } else {
        CanvasTurnInvocations(references = references, files = files)
    }
}

/**
 * 线程安全的轻量 LRU 缓存：按步骤内容摘要缓存画布与已声明文件产物解析结果（不保留大段原始文本），
 * 支持后台线程预热与界面首帧同步直出，避免滚动回收与反复进入会话时重复解析 JSON。
 */
internal class CanvasInvocationCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val parser: (List<ExecutionStep>) -> CanvasTurnInvocations = ::parseCanvasTurnInvocations,
) {
    private data class StepSignature(
        val id: String,
        val type: String,
        val toolName: String?,
        val toolCallId: String?,
        val contentLength: Int,
        val contentHash: Int,
        val dataLength: Int,
        val dataHash: Int,
        val argsLength: Int,
        val argsHash: Int,
    )

    private val lock = Any()
    private val entries = object : LinkedHashMap<List<StepSignature>, CanvasTurnInvocations>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<List<StepSignature>, CanvasTurnInvocations>?,
        ): Boolean = size > maxEntries
    }

    private fun keyOf(steps: List<ExecutionStep>): List<StepSignature> =
        steps.map { step ->
            StepSignature(
                id = step.id,
                type = step.type,
                toolName = step.toolName,
                toolCallId = step.toolCallId,
                contentLength = step.content?.length ?: -1,
                contentHash = step.content?.hashCode() ?: 0,
                dataLength = step.data?.length ?: -1,
                dataHash = step.data?.hashCode() ?: 0,
                argsLength = step.toolArgs?.length ?: -1,
                argsHash = step.toolArgs?.hashCode() ?: 0,
            )
        }

    fun get(steps: List<ExecutionStep>): CanvasTurnInvocations? {
        if (steps.isEmpty()) return CanvasTurnInvocations.EMPTY
        val key = keyOf(steps)
        return synchronized(lock) { entries[key] }
    }

    fun getOrPut(steps: List<ExecutionStep>): CanvasTurnInvocations {
        if (steps.isEmpty()) return CanvasTurnInvocations.EMPTY
        val key = keyOf(steps)
        synchronized(lock) {
            entries[key]?.let { return it }
        }
        val parsed = parser(steps)
        synchronized(lock) {
            entries[key] = parsed
        }
        return parsed
    }

    fun clear() = synchronized(lock) { entries.clear() }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 256
        val shared = CanvasInvocationCache()
    }
}

/** 进页滑入过渡期间延迟挂载内嵌 HTML 画布 WebView 的等待时长（毫秒）。 */
internal const val CANVAS_WEBVIEW_MOUNT_DEFER_MS = 220L

/**
 * 会话页运行态延迟挂载内嵌 HTML 画布 WebView 开关：
 * 默认关闭以保证静态预览与截图测试直接呈现；实际会话流经由 ChatScreen 提供 true。
 */
internal val LocalDeferCanvasWebViewMount = staticCompositionLocalOf { false }

/** 仅在允许挂载 WebView 后透传 HTML；延迟窗口内返回 null，复用卡片内置的“正在加载产物...”占位框。 */
internal fun resolveCanvasDisplayHtml(
    html: String?,
    allowWebViewMount: Boolean,
): String? = if (allowWebViewMount) html else null

/**
 * 画布入口有两种位置：生成中 [inline] 为 true，紧凑卡锚定在产生它的工具步骤下方；
 * 回合结束后在正文之后汇总为“本轮产物”，独立于执行过程折叠，避免已完成轮次把画布入口一同隐藏。
 * 未收录的工作区新文件仅在产物页候选区展示，不再插入消息流，避免候选异步到达引发布局跳变。
 */
@Composable
internal fun CanvasInvocationCards(
    steps: List<ExecutionStep>,
    inline: Boolean = false,
    /** 保留参数兼容既有调用方；消息流已不再展示未收录候选提示行。 */
    @Suppress("UNUSED_PARAMETER") messageIds: Set<String> = emptySet(),
    deferInteractiveMount: Boolean = LocalDeferCanvasWebViewMount.current,
) {
    val access = LocalCanvasSession.current ?: return
    val stableSteps = rememberStableExecutionSteps(steps)
    val parsed = remember(stableSteps) { CanvasInvocationCache.shared.getOrPut(stableSteps) }
    val references = parsed.references
    val files = if (inline) emptyList() else parsed.files
    if (references.isEmpty() && files.isEmpty()) return
    if (inline) {
        Column(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (index in references.indices) {
                val reference = references[index]
                key(index, reference.id) {
                    CanvasReferenceCard(access, reference, inline = true, deferInteractiveMount = deferInteractiveMount)
                }
            }
        }
        return
    }
    // 产物区跟在正文之后，与上方文字留出段落级间隔，避免顶边贴住最后一行。
    Column(
        modifier = Modifier.padding(top = 16.dp).testTag(UiTags.CANVAS_TURN_ARTIFACTS),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.canvas_turn_artifacts),
            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        for (index in references.indices) {
            val reference = references[index]
            key(index, reference.id) {
                CanvasReferenceCard(access, reference, inline = false, deferInteractiveMount = deferInteractiveMount)
            }
        }
        for (file in files) {
            key(file.id) {
                LocalConversationExtras.current?.FilePreview(access, file)
                    ?: FileArtifactCard(file, onOpen = { access.openFile(file.id, file.version) })
            }
        }
    }
}

@Composable
internal fun FileArtifactCard(file: ArtifactInvocation, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        shape = InfinityShapeTokens.Medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag(UiTags.artifactItem(file.id)),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ArtifactKindIcon(file.kind, size = 36.dp)
            Column(Modifier.weight(1f)) {
                Text(file.title, style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                InfinityMetaLine(
                    segments = listOf(stringResource(file.kind.labelResource), stringResource(Res.string.artifact_meta_version, file.version)),
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private object CanvasPresentedPathCache {
    private const val MAX_ENTRIES = 64
    private val lock = Any()
    private val entries = object : LinkedHashMap<Triple<String, String, Int>, String>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<Triple<String, String, Int>, String>?,
        ): Boolean = size > MAX_ENTRIES
    }

    fun get(sessionId: String, canvasId: String, version: Int): String? =
        synchronized(lock) { entries[Triple(sessionId, canvasId, version)] }

    fun put(sessionId: String, canvasId: String, version: Int, path: String) {
        synchronized(lock) { entries[Triple(sessionId, canvasId, version)] = path }
    }
}

@Composable
internal fun CanvasReferenceCard(
    access: CanvasSessionAccess,
    reference: CanvasInvocation,
    inline: Boolean,
    versioned: Boolean = true,
    deferInteractiveMount: Boolean = LocalDeferCanvasWebViewMount.current,
) {
    val metadata = access.canvases.find { it.id == reference.id }
    val extras = LocalConversationExtras.current
    if (versioned && !inline && extras != null && metadata?.kind == CanvasKind.PAGE) {
        extras.Page(access, reference)
        return
    }
    // 消息中的缩略图、版本标签和打开动作必须指向同一份快照。
    val targetVersion = reference.version
    val thumbnailController = LocalCanvasThumbnailController.current
    val palette = rememberRichContentPalette()
    val isDark = palette.isDark
    val shouldDeferWebViewMount = deferInteractiveMount && !LocalInspectionMode.current
    var allowWebViewMount by remember(access.sessionId, reference.id, targetVersion, shouldDeferWebViewMount) {
        mutableStateOf(!shouldDeferWebViewMount)
    }
    LaunchedEffect(access.sessionId, reference.id, targetVersion, shouldDeferWebViewMount) {
        if (shouldDeferWebViewMount && !allowWebViewMount) {
            delay(CANVAS_WEBVIEW_MOUNT_DEFER_MS)
            allowWebViewMount = true
        }
    }
    // 首帧优先命中内存缩略图 LRU，零 WebView、零读盘瞬时呈现。
    var thumbnailBitmap by remember(access.sessionId, reference.id, targetVersion, isDark, thumbnailController) {
        mutableStateOf<ImageBitmap?>(thumbnailController?.peekLatest(access.sessionId, reference.id, targetVersion, isDark))
    }
    var html by remember(access.sessionId, reference.id, targetVersion) { mutableStateOf<String?>(null) }
    var failed by remember(access.sessionId, reference.id, targetVersion, isDark) { mutableStateOf(false) }
    // 持久元数据保存逻辑路径；卡片显示按会话运行模式呈现的路径（Linux 会话为 /home/session 或 /workspace）。
    var presentedPath by remember(access.sessionId, reference.id, targetVersion) {
        mutableStateOf(CanvasPresentedPathCache.get(access.sessionId, reference.id, targetVersion))
    }
    LaunchedEffect(access.sessionId, reference.id, targetVersion, isDark, access.loaded, thumbnailController) {
        if (!access.loaded) return@LaunchedEffect
        try {
            if (thumbnailController != null) {
                var loadedSnapshotHtml: String? = null
                var loadedSnapshotMissing = false
                val bitmap = thumbnailController.loadOrRender(
                    sessionId = access.sessionId,
                    canvasId = reference.id,
                    version = targetVersion,
                    isDark = isDark,
                    htmlAndHashProvider = {
                        val snapshot = access.store.readPreviewHtml(access.sessionId, reference.id, targetVersion)
                        if (snapshot != null) {
                            snapshot.metadata.workspacePath?.let { path ->
                                CanvasPresentedPathCache.put(access.sessionId, reference.id, targetVersion, path)
                                presentedPath = path
                            }
                            loadedSnapshotHtml = snapshot.html
                            snapshot.html to snapshot.contentSha256
                        } else {
                            loadedSnapshotMissing = true
                            null
                        }
                    },
                )
                if (bitmap != null) {
                    thumbnailBitmap = bitmap
                    html = null
                    failed = false
                } else if (loadedSnapshotMissing) {
                    failed = true
                } else {
                    val fallbackHtml = loadedSnapshotHtml ?: access.store.readPreviewHtml(access.sessionId, reference.id, targetVersion)?.also { snap ->
                        snap.metadata.workspacePath?.let { path ->
                            CanvasPresentedPathCache.put(access.sessionId, reference.id, targetVersion, path)
                            presentedPath = path
                        }
                    }?.html
                    html = fallbackHtml
                    failed = fallbackHtml == null
                }
            } else {
                val snapshot = access.store.readPreviewHtml(access.sessionId, reference.id, targetVersion)
                html = snapshot?.html
                snapshot?.metadata?.workspacePath?.let { path ->
                    CanvasPresentedPathCache.put(access.sessionId, reference.id, targetVersion, path)
                    presentedPath = path
                }
                failed = html == null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    val fallback = CanvasMetadata(reference.id, reference.title, 0, 0, reference.version, "", listOf(reference.version))
    val displayHtml = resolveCanvasDisplayHtml(html, allowWebViewMount)
    if (inline) {
        CanvasInlineCard(
            metadata = metadata ?: fallback,
            version = reference.version,
            html = displayHtml,
            onOpen = { access.openVersion(reference.id, reference.version) },
            previewFailed = failed,
            thumbnailBitmap = thumbnailBitmap,
        )
        return
    }
    CanvasCard(
        metadata = metadata ?: fallback,
        version = reference.version,
        html = displayHtml,
        onOpen = { access.openVersion(reference.id, reference.version) },
        previewFailed = failed,
        workspacePath = metadata?.workspacePath?.let { presentedPath ?: it },
        workspaceWarning = metadata?.workspaceSync == CanvasWorkspaceSync.FAILED,
        onOpenLatest = { access.open(reference.id) },
        onCopySource = { access.copySource(reference.id, reference.version) },
        onRevealInWorkspace = metadata
            ?.let { canvasRevealPath(it, access.primaryWorkspaceId) }
            ?.let { path -> { access.revealInWorkspace(path) } },
        thumbnailBitmap = thumbnailBitmap,
    )
}
