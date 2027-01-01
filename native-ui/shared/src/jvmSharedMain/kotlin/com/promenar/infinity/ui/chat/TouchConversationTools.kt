package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.artifact.SessionArtifactRepository
import com.promenar.infinity.data.document.AGENT_INLINE_DOCUMENT_BYTES
import com.promenar.infinity.data.document.MAX_CONTEXT_DOCUMENT_BYTES
import com.promenar.infinity.data.document.MAX_RAW_WORKSPACE_ATTACHMENT_BYTES
import com.promenar.infinity.data.document.DocumentReadResult
import com.promenar.infinity.data.document.DocumentReadRejectReason
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.ui.canvas.CanvasSessionAccess
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.files.joinExecutionPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal enum class DraftSource { IMAGE, DOCUMENT, IMPORT, PATH }

internal fun draftSource(item: FileItem, tools: Boolean, path: String?): DraftSource? {
    if (item.ref.path.split('/').any { it == ".." || it == "." }) return null
    if (item.isDirectory) return DraftSource.PATH.takeUnless { path.isNullOrBlank() }
    val extension = item.name.substringAfterLast('.', "").lowercase()
    val image = item.mimeType?.startsWith("image/") == true ||
        extension in setOf("jpg", "jpeg", "webp", "gif", "png", "bmp", "heic", "avif")
    return when {
        image && item.sizeBytes <= 25L * 1024 * 1024 -> DraftSource.IMAGE
        extension in setOf("txt", "md", "markdown") &&
            item.sizeBytes in 1..(if (tools) AGENT_INLINE_DOCUMENT_BYTES else MAX_CONTEXT_DOCUMENT_BYTES) -> DraftSource.DOCUMENT
        tools && !path.isNullOrBlank() -> DraftSource.PATH
        tools && item.sizeBytes in 1..MAX_RAW_WORKSPACE_ATTACHMENT_BYTES -> DraftSource.IMPORT
        else -> null
    }
}

/** 文本编码不兼容时保留工具可用的文件路径。读取失败或内容变化仍中止本次添加。 */
internal fun rejectedDocumentPath(reason: DocumentReadRejectReason, tools: Boolean, path: String?): String? =
    if (tools && (reason == DocumentReadRejectReason.InvalidTextEncoding || reason == DocumentReadRejectReason.BinaryContent))
        path?.takeIf { it.isNotBlank() } else null

internal data class DraftSelection(
    val images: List<String>, val documents: List<MessageDocumentAttachment>,
    val imports: List<String>, val paths: List<String>,
)

/** 只传稳定的工作区引用。提交时重查可达目录、文件类型及修改时间。 */
internal class TouchConversationTools(
    val sessionId: String,
    private val services: FileManagerServices,
    private val repo: SessionArtifactRepository,
    private val readDocument: suspend (String) -> DocumentReadResult,
) : ConversationExtras {
    private var target: LayoutCoordinates? = null
    private var dragging by mutableStateOf(false)
    private var inside by mutableStateOf(false)
    private var pending by mutableStateOf<List<FileItem>?>(null)
    private var enabled = false
    private val imageUris = mutableMapOf<FileRef, Pair<FileItem, String>>()
    private var selected: () -> List<FileItem> = { emptyList() }

    fun add(items: List<FileItem>) {
        if (enabled && pending == null && items.isNotEmpty()) pending = items.distinctBy { it.ref }
    }

    @Composable fun BindSelection(items: () -> List<FileItem>) {
        val latest by rememberUpdatedState(items)
        DisposableEffect(this) {
            val provider = { latest() }
            selected = provider
            onDispose { if (selected === provider) selected = { emptyList() } }
        }
    }

    private suspend fun resolve(items: List<FileItem>, linux: Boolean, tools: Boolean, existing: Map<FileRef, Pair<FileItem, String>>): DraftSelection {
        val locations = services.locations.observeSessionLocations(sessionId).first().associateBy { it.id }
        val images = mutableListOf<String>()
        val docs = mutableListOf<MessageDocumentAttachment>()
        val imports = mutableListOf<String>()
        val paths = mutableListOf<String>()
        for (requested in items) {
            val location = checkNotNull(locations[requested.ref.locationId])
            check(!location.accessLost)
            val item = checkNotNull(services.operations.stat(requested.ref))
            check(item.ref == requested.ref && item.isDirectory == requested.isDirectory)
            if (!item.isDirectory) check(item.sizeBytes == requested.sizeBytes && item.lastModified == requested.lastModified)
            val base = if (linux) location.linuxExecutionPath else location.builtinExecutionPath
            val path = joinExecutionPath(base, item.ref.path)
            when (draftSource(item, tools, path)) {
                DraftSource.PATH -> paths += checkNotNull(path)
                DraftSource.IMAGE -> images += existing[item.ref]?.takeIf { it.first == item }?.second
                    ?: services.operations.shareUri(item.ref)
                DraftSource.DOCUMENT -> {
                    // 复用选取文档的解码与校验，附件卡片显示原始文件名。
                    when (val result = readDocument(services.operations.shareUri(item.ref))) {
                        is DocumentReadResult.Success -> {
                            check(result.attachment.sizeBytes == item.sizeBytes)
                            docs += result.attachment.copy(name = item.name)
                        }
                        is DocumentReadResult.Rejected -> paths += checkNotNull(rejectedDocumentPath(result.reason, tools, path))
                    }
                }
                DraftSource.IMPORT -> imports += services.operations.shareUri(item.ref)
                null -> error("无可用的草稿引用")
            }
        }
        return DraftSelection(images, docs, imports, paths)
    }

    @Composable fun BindDraft(active: Boolean, workspace: String?, refresh: Any?, linux: Boolean, tools: Boolean,
        draftImages: List<String>, receive: (DraftSelection) -> Unit) {
        val current by rememberUpdatedState(receive)
        val notice = LocalInfinityNoticeController.current
        val warning = inspectorWords("文件不可用，请检查格式、大小和工作区权限", "Check the file type, size and workspace permissions")
        val added = inspectorWords("已加入草稿", "Added to draft")
        DisposableEffect(this, active, workspace, refresh, linux, tools) {
            enabled = active
            onDispose {
                enabled = false
                pending = null
                endDrag()
            }
        }
        val batch = pending
        LaunchedEffect(this, batch, active, workspace, refresh, linux, tools) {
            if (batch == null || !active || pending !== batch) return@LaunchedEffect
            imageUris.entries.removeAll { it.value.second !in draftImages }
            val existing = imageUris.toMap()
            val result = try {
                withContext(Dispatchers.IO) { resolve(batch, linux, tools, existing) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) { null }
            if (pending !== batch || !enabled) return@LaunchedEffect
            pending = null
            if (result == null) notice?.show(InfinityNoticeSeverity.WARNING, warning, source = InfinityNoticeSource.CHAT)
            else {
                batch.filter { draftSource(it, tools, null) == DraftSource.IMAGE }
                    .zip(result.images).forEach { (file, uri) -> imageUris[file.ref] = file to uri }
                current(result)
                // 文档由原有异步导入流程给出结果，避免导入失败前先报成功。
                if (result.imports.isEmpty()) notice?.show(InfinityNoticeSeverity.SUCCESS, added, source = InfinityNoticeSource.CHAT)
            }
        }
    }

    private fun endDrag() { dragging = false; inside = false }

    @Composable override fun composerTarget(): Modifier {
        val tint = androidx.compose.material3.MaterialTheme.colorScheme.primary
        var own by remember { mutableStateOf<LayoutCoordinates?>(null) }
        DisposableEffect(this) {
            onDispose { if (target === own) { target = null; endDrag() } }
        }
        return Modifier.onGloballyPositioned { own = it; target = it }.drawWithContent {
            drawContent()
            if (dragging) {
                val corner = CornerRadius(24.dp.toPx())
                drawRoundRect(tint.copy(alpha = if (inside) .18f else .06f), cornerRadius = corner)
                drawRoundRect(tint.copy(alpha = if (inside) .95f else .45f), cornerRadius = corner, style = Stroke(2.dp.toPx()))
            }
        }
    }

    @Composable fun dragHandle(item: FileItem, onLongClick: () -> Unit): Modifier {
        var source by remember(item.ref) { mutableStateOf<LayoutCoordinates?>(null) }
        val latest by rememberUpdatedState(onLongClick)
        return Modifier.onGloballyPositioned { source = it }.pointerInput(this, item) {
            var moved = false
            detectDragGesturesAfterLongPress(
                onDragStart = { moved = false; dragging = enabled },
                onDragCancel = { endDrag() },
                onDragEnd = {
                    if (!moved) latest()
                    else if (inside && dragging && enabled && target?.isAttached == true) {
                        val selection = selected()
                        add(if (selection.any { it.ref == item.ref }) selection else listOf(item))
                    }
                    endDrag()
                },
            ) { change, _ ->
                moved = true
                val pointer = source?.takeIf { it.isAttached }?.localToRoot(change.position)
                inside = pointer != null && acceptDraftDrop(target?.takeIf { it.isAttached }?.boundsInRoot(), pointer)
                change.consume()
            }
        }
    }

    @Composable override fun Page(access: CanvasSessionAccess, page: CanvasInvocation) = TouchPageCard(access, page)
    @Composable override fun FilePreview(access: CanvasSessionAccess, item: ArtifactInvocation) = TouchFileCard(repo, access, item)
}
