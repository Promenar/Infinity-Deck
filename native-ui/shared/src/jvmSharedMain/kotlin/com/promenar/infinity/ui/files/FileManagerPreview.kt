package com.promenar.infinity.ui.files

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.promenar.infinity.data.ssh.RemoteSha256Receipt
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.RemotePreviewCacheStats
import com.promenar.infinity.domain.files.FileGraphState
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileKnowledge
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FilePreview
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.KnowledgeIndexState
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.domain.storage.RemoteOverwritePolicy
import com.promenar.infinity.domain.storage.RemoteTransferRequest
import com.promenar.infinity.domain.storage.RemoteTransferState
import com.promenar.infinity.domain.storage.RemoteTransferTask
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.explorer_action_edit_text
import com.promenar.infinity.resources.explorer_group_env_remote
import com.promenar.infinity.resources.explorer_group_local_spaces
import com.promenar.infinity.resources.fm_archive_entries
import com.promenar.infinity.resources.fm_archive_more
import com.promenar.infinity.resources.fm_file_count
import com.promenar.infinity.resources.fm_folder_count
import com.promenar.infinity.resources.fm_info_free
import com.promenar.infinity.resources.fm_info_knowledge
import com.promenar.infinity.resources.fm_info_location
import com.promenar.infinity.resources.fm_info_modified
import com.promenar.infinity.resources.fm_info_size
import com.promenar.infinity.resources.fm_info_title
import com.promenar.infinity.resources.fm_item_actions
import com.promenar.infinity.resources.fm_knowledge_chunks
import com.promenar.infinity.resources.fm_open_with
import com.promenar.infinity.resources.fm_pdf_pages
import com.promenar.infinity.resources.fm_preview_back
import com.promenar.infinity.resources.fm_preview_pdf
import com.promenar.infinity.resources.fm_preview_truncated
import com.promenar.infinity.resources.fm_preview_unsupported
import com.promenar.infinity.resources.fm_preview_video
import com.promenar.infinity.resources.fm_recent_changes
import com.promenar.infinity.resources.media_action_open_with
import com.promenar.infinity.resources.sftp_mount_notice_download_queued
import com.promenar.infinity.resources.sftp_mount_notice_preview_cache_queued
import com.promenar.infinity.resources.sftp_remote_action_cache_preview
import com.promenar.infinity.resources.sftp_remote_action_download_workspace
import com.promenar.infinity.resources.sftp_remote_action_view_transfer
import com.promenar.infinity.resources.sftp_remote_cached_badge
import com.promenar.infinity.resources.sftp_remote_cached_no_preview_hint
import com.promenar.infinity.resources.sftp_remote_download_no_targets
import com.promenar.infinity.resources.sftp_remote_download_pick_title
import com.promenar.infinity.resources.sftp_remote_large_badge
import com.promenar.infinity.resources.sftp_remote_large_hint
import com.promenar.infinity.resources.sftp_remote_prop_host
import com.promenar.infinity.resources.sftp_remote_prop_host_value
import com.promenar.infinity.resources.sftp_remote_prop_remote_path
import com.promenar.infinity.resources.sftp_remote_prop_sha256
import com.promenar.infinity.resources.sftp_remote_prop_virtual_path
import com.promenar.infinity.resources.sftp_remote_props_title
import com.promenar.infinity.resources.sftp_remote_sha256_checking
import com.promenar.infinity.resources.sftp_remote_sha256_failed
import com.promenar.infinity.resources.sftp_remote_sha256_tap
import com.promenar.infinity.resources.sftp_remote_small_badge
import com.promenar.infinity.resources.sftp_remote_unsupported_hint
import com.promenar.infinity.resources.sftp_transfers_sha_copied
import com.promenar.infinity.resources.sftp_transfers_state_failed
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPaneHeaderTitle
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.InspectorPanelHeaderHeight
import com.promenar.infinity.ui.common.InspectorPanelTopGap
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.files.state.FileCrumb
import com.promenar.infinity.ui.files.state.FileManagerUiState
import com.promenar.infinity.ui.media.InlineAudioPlayerCard
import com.promenar.infinity.ui.media.formatMediaDuration
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.breakableIdentifier
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * 文件预览：双栏布局的右栏与单列布局推入的预览页共用同一份内容。
 * 头部左侧为标题与元信息、右侧为宿主页头动作与更多菜单；面包屑或元信息下方按需呈现紧凑资料状态条，
 * 正文区直接阅读或针对不可内联文件在占位卡内置入“打开方式”，底部保留完整信息卡。
 */

private val CardShape = InfinityShapeTokens.ListGroup
private val KnowledgeStripShape = InfinityShapeTokens.Field
private const val ArchiveEntryLimit = 100
private const val REMOTE_AUTO_PREVIEW_THRESHOLD_BYTES = 8L * 1024L * 1024L

/** 远端大文件预览卡的传输与校验端口；Android 由应用图提供，桌面端由宿主通过 [LocalFileManagerRemoteActions] 注入。 */
@Stable
interface FileManagerRemoteActions {
    val tasks: Flow<List<RemoteTransferTask>>
    val cacheStats: Flow<RemotePreviewCacheStats?>
    suspend fun enqueuePreviewCache(request: RemoteTransferRequest)
    suspend fun computeRemoteFileSha256(mountId: String, scopeKey: String, relativePath: String): RemoteSha256Receipt
    suspend fun enqueueResourceDownload(request: RemoteTransferRequest, targetDirectory: FileRef, name: String)
}

val LocalFileManagerRemoteActions = staticCompositionLocalOf<FileManagerRemoteActions?> { null }

@Composable
internal expect fun rememberPlatformFileManagerRemoteActions(): FileManagerRemoteActions?

/** 纯数据判断：远端传输任务是否处于活跃态（不依赖 Wave 3 ui.library）。 */
private fun RemoteTransferState.isActiveRemoteTransfer(): Boolean = this in setOf(
    RemoteTransferState.QUEUED,
    RemoteTransferState.PREFLIGHT,
    RemoteTransferState.TRANSFERRING,
    RemoteTransferState.VERIFYING,
    RemoteTransferState.COMMITTING,
    RemoteTransferState.PAUSING,
    RemoteTransferState.CANCELLING,
    RemoteTransferState.RECONCILING,
)

/** 纯数据换算：远端传输进度比例，总大小未知或非正数时返回 null。 */
private fun remoteTransferProgressFraction(bytesTransferred: Long, bytesTotal: Long): Float? {
    if (bytesTotal <= 0L) return null
    return (bytesTransferred.toDouble() / bytesTotal.toDouble()).toFloat().coerceIn(0f, 1f)
}

/** 将后端校验方法标识格式化为面向用户的简洁工具名（不依赖 Wave 3 ui.library）。 */
private fun formatRemoteShaMethod(raw: String): String = when (raw.trim()) {
    "ssh_exec_sha256sum" -> "sha256sum"
    "ssh_exec_python3" -> "python3"
    "ssh_exec_shasum" -> "shasum"
    else -> raw.trim().removePrefix("ssh_exec_")
}

/** 双栏右栏：有预览条目时显示预览，否则显示当前文件夹概要。 */
@Composable
internal fun FilePreviewPane(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier = Modifier) {
    val item = state.previewItem
    Column(modifier.testTag(UiTags.FM_PREVIEW)) {
        if (item == null || item.isDirectory) {
            FolderSummary(state, actions)
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = InfinitySpacing.Large, end = InfinitySpacing.XSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = InfinitySpacing.Small)) {
                    InfinityHeaderTitle(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        InfinityMetaLine(
                            segments = fileMetaSegments(item),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                PreviewHeaderActions(item, state, actions)
            }
            FilePreviewContent(item, state, actions, showMeta = false, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * 单列布局推入的预览页。
 * 内屏宿主（展开 / 还原）左侧仍是展开按钮，标题单行居中，与左列标题同高；页头下方是与列表相同位置的路径条，
 * 末级为本文件，点上级回到对应文件夹；大小与修改时间在“信息”卡里。
 * 其它宿主左侧是返回键，标题下方显示所在路径。
 */
@Composable
internal fun FileCompactPreviewPage(
    item: FileItem,
    state: FileManagerUiState,
    actions: FileManagerUiActions,
    modifier: Modifier = Modifier,
) {
    val controller = actions.controller
    val inner = actions.host.leading.isInnerScreen
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    Column(modifier.testTag(UiTags.FM_PREVIEW)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (inInspector) Modifier
                        .padding(top = InspectorPanelTopGap)
                        .heightIn(min = InspectorPanelHeaderHeight)
                        .padding(horizontal = InfinitySpacing.XSmall)
                    else Modifier
                        .heightIn(min = 64.dp)
                        .padding(horizontal = InfinitySpacing.XSmall, vertical = InfinitySpacing.XSmall),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (inner) {
                FileManagerLeadingButton(actions.host.leading)
            } else {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(Res.string.fm_preview_back),
                    onClick = controller::closePreview,
                    modifier = Modifier.testTag(UiTags.FM_PREVIEW_BACK),
                )
            }
            if (inner || inInspector) {
                // 内屏右列与会话检视器：统一 16sp 标题，下面是大小与修改时间或所在路径。
                InfinityPaneHeaderTitle(
                    title = item.name,
                    modifier = Modifier.weight(1f).padding(horizontal = InfinitySpacing.XSmall),
                    meta = {
                        if (inner) InfinityMetaLine(fileMetaSegments(item), maxLines = 1)
                        else Text(locationPathText(state), maxLines = 1, softWrap = false)
                    },
                )
            } else Column(Modifier.weight(1f).padding(horizontal = InfinitySpacing.Small)) {
                InfinityHeaderTitle(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityHeaderTitle(
                    text = locationPathText(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    alignEnd = true,
                    heading = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            PreviewHeaderActions(item, state, actions)
        }
        if (inner) {
            FileBreadcrumbs(
                crumbs = state.fullCrumbs() + FileCrumb(item.name, item.ref.path),
                onGo = { path ->
                    controller.closePreview()
                    if (path != state.path) controller.goTo(path)
                },
                modifier = Modifier.fillMaxWidth().padding(start = InfinitySpacing.Small, end = InfinitySpacing.XSmall),
                tagPrefix = UiTags.FM_PREVIEW_CRUMB,
            )
        }
        FilePreviewContent(item, state, actions, showMeta = !inner, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PreviewHeaderActions(item: FileItem, state: FileManagerUiState, actions: FileManagerUiActions) {
    val headerActions = actions.host.actionsFor(listOf(item)).filter { it.headerAction }
    val hasHostEdit = headerActions.any { it.id == "library-file-edit" || it.id == "library-linux-edit" }
    val textPreview = state.preview as? FilePreview.Text
    if (!hasHostEdit && state.location?.capabilities?.editable == true &&
        textPreview != null && !textPreview.truncated && textPreview.sha256 != null
    ) {
        InfinityIconButton(
            icon = Icons.Rounded.Edit,
            contentDescription = stringResource(Res.string.explorer_action_edit_text),
            onClick = { actions.openDialog(FileManagerDialog.EditText(item, textPreview.content, textPreview.sha256)) },
            modifier = Modifier.testTag("fm_preview_edit_text"),
        )
    }
    headerActions.forEach { action ->
        InfinityIconButton(
            icon = action.icon,
            contentDescription = action.label,
            onClick = { action.onInvoke(listOf(item)) },
            modifier = Modifier.testTag(UiTags.fmHostAction(action.id)),
        )
    }
    PreviewItemMenu(item, state, actions)
}

@Composable
private fun PreviewItemMenu(item: FileItem, state: FileManagerUiState, actions: FileManagerUiActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        InfinityIconButton(
            icon = Icons.Rounded.MoreVert,
            contentDescription = stringResource(Res.string.fm_item_actions, item.name),
            onClick = { open = true },
            modifier = Modifier.testTag(UiTags.FM_PREVIEW_MORE),
        )
        InfinityDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            minWidth = FileItemMenuWidth,
            maxWidth = FileItemMenuWidth,
        ) {
            FileItemMenu(item, state, actions) { open = false }
        }
    }
}

@Composable
private fun FilePreviewContent(
    item: FileItem,
    state: FileManagerUiState,
    actions: FileManagerUiActions,
    showMeta: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = InfinitySpacing.Large)
            .padding(top = InfinitySpacing.XSmall, bottom = InfinitySpacing.XLarge),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        if (showMeta) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = fileMetaSegments(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        val itemKnowledge = item.knowledge
        if (itemKnowledge != null) {
            PreviewKnowledgeStatusStrip(itemKnowledge)
        }
        PreviewActions(item, actions)
        PreviewBody(item, state, state.preview, state.previewLoading, actions) { actions.openWith(item) }
        val currentLocation = state.location
        if (currentLocation != null) {
            DualLayerPathTruthCard(location = currentLocation, relativePath = item.ref.path)
        }
        if (state.preview !is FilePreview.RemoteDetails) {
            PreviewInfoCard(item, state)
        }
    }
}

/** 紧凑资料状态条：仅呈现索引状态、分块数、图谱与失败原因，不重复路径/大小/修改时间。 */
@Composable
private fun PreviewKnowledgeStatusStrip(knowledge: FileKnowledge, modifier: Modifier = Modifier) {
    val stateColor = knowledgeStateColor(knowledge.state)
    val stateLabel = stringResource(knowledgeStateLabelResource(knowledge.state))
    val chunkCount = knowledge.chunkCount
    val chunksLabel = if (chunkCount != null) pluralStringResource(Res.plurals.fm_knowledge_chunks, chunkCount, chunkCount) else null
    val graphResource = knowledge.graph?.let(::graphStatusLabelResource)
    val graphLabel = if (graphResource != null) stringResource(graphResource) else null
    val graphExtracted = knowledge.graph == FileGraphState.EXTRACTED
    val dark = MaterialTheme.infinityDomainColors.isDark
    val container = if (knowledge.state == KnowledgeIndexState.FAILED) {
        MaterialTheme.colorScheme.error.copy(alpha = if (dark) 0.11f else 0.07f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (knowledge.state == KnowledgeIndexState.FAILED) {
        MaterialTheme.colorScheme.error.copy(alpha = if (dark) 0.28f else 0.24f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }
    Surface(
        shape = KnowledgeStripShape,
        color = container,
        modifier = modifier.fillMaxWidth().border(0.5.dp, border, KnowledgeStripShape),
    ) {
        Column(
            Modifier.padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                Box(Modifier.size(8.dp).background(stateColor, CircleShape))
                InfinityScrollingLine(Modifier.weight(1f)) {
                    InfinityMetaLine(
                        segments = listOfNotNull(stateLabel, chunksLabel, graphLabel.takeUnless { graphExtracted }),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
                if (graphExtracted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Hub,
                            contentDescription = graphLabel,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(15.dp),
                        )
                        if (graphLabel != null) {
                            Text(
                                text = graphLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                val collectionTag = knowledge.collectionTag
                if (collectionTag != null) {
                    FileCollectionTagChip(collectionTag)
                }
            }
            val failureReason = knowledge.failureReason
            if (failureReason != null) {
                Text(
                    text = knowledgeFailureText(failureReason),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** 宿主主动作（第一个为主色）；“打开方式”由不可内联占位卡与更多菜单承载，不再占正文顶部空间。 */
@Composable
private fun PreviewActions(item: FileItem, actions: FileManagerUiActions) {
    val hostActions = actions.host.actionsFor(listOf(item)).filter { it.prominent && !it.headerAction }
    if (hostActions.isEmpty()) return
    InfinityPillRow(reverseWhenStacked = false) {
        hostActions.forEachIndexed { index, action ->
            InfinityPillButton(
                text = action.label,
                onClick = { action.onInvoke(listOf(item)) },
                tone = if (index == 0) InfinityPillTone.PRIMARY else InfinityPillTone.NEUTRAL,
                icon = action.icon,
                modifier = Modifier.testTag(UiTags.fmHostAction(action.id)),
            )
        }
    }
}

@Composable
private fun PreviewCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(InfinitySpacing.Large), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small), content = content)
    }
}

@Composable
private fun PreviewBody(
    item: FileItem,
    state: FileManagerUiState,
    preview: FilePreview?,
    loading: Boolean,
    actions: FileManagerUiActions,
    onOpenWith: () -> Unit,
) {
    if (loading) {
        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            InfinityLoadingIndicator()
        }
        return
    }
    when (preview) {
        null -> Unit
        is FilePreview.Text -> PreviewCard {
            if (preview.markdown) {
                MarkdownText(markdown = preview.content)
            } else {
                Text(
                    text = preview.content,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (preview.truncated) {
                Text(
                    text = stringResource(Res.string.fm_preview_truncated),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        is FilePreview.Image -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 420.dp)
                .clip(CardShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = preview.uri,
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        is FilePreview.Audio -> {
            val available = remember(item.ref.path, preview.uri, preview.durationMs, item.sizeBytes) {
                val source = if (preview.uri.startsWith("file:", ignoreCase = true)) {
                    runCatching { File(URI(preview.uri)) }.getOrNull()?.let { MediaSource.LocalFile(it) }
                        ?: MediaSource.ContentUri(preview.uri)
                } else {
                    MediaSource.ContentUri(preview.uri)
                }
                MediaResolution.Available(
                    ref = MediaRef(
                        path = item.name,
                        mimeType = item.mimeType?.takeIf(String::isNotBlank) ?: "audio/*",
                        kind = MediaKind.AUDIO,
                        sizeBytes = item.sizeBytes,
                        durationMs = preview.durationMs,
                    ),
                    source = source,
                )
            }
            InlineAudioPlayerCard(
                available = available,
                title = item.name,
                trailingActions = {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(Res.string.media_action_open_with),
                        onClick = onOpenWith,
                        size = InfinityIconButtonSize.Compact,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                },
            )
        }
        is FilePreview.Video -> PreviewPlaceholder(
            icon = Icons.Rounded.Movie,
            title = formatMediaDuration(preview.durationMs) ?: stringResource(Res.string.fm_preview_video),
            onOpenWith = onOpenWith,
        )
        is FilePreview.Pdf -> {
            val pageCount = preview.pageCount
            val pdfTitle = if (pageCount != null) {
                pluralStringResource(Res.plurals.fm_pdf_pages, pageCount, pageCount)
            } else {
                stringResource(Res.string.fm_preview_pdf)
            }
            PreviewPlaceholder(
                icon = Icons.Rounded.PictureAsPdf,
                title = pdfTitle,
                onOpenWith = onOpenWith,
            )
        }
        is FilePreview.Archive -> PreviewCard {
            Text(
                text = pluralStringResource(Res.plurals.fm_archive_entries, preview.totalEntries, preview.totalEntries),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            preview.entries.take(ArchiveEntryLimit).forEach { entry ->
                Text(
                    text = entry,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val hidden = preview.totalEntries - preview.entries.take(ArchiveEntryLimit).size
            if (hidden > 0) {
                Text(
                    text = pluralStringResource(Res.plurals.fm_archive_more, hidden, hidden),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        is FilePreview.RemoteDetails -> RemoteLargeFileDetailSection(
            item = item,
            details = preview,
            state = state,
            actions = actions,
        )
        FilePreview.Unsupported -> PreviewPlaceholder(
            icon = Icons.Rounded.VisibilityOff,
            title = stringResource(Res.string.fm_preview_unsupported),
            onOpenWith = onOpenWith,
        )
    }
}

/** 超过 8 MB 阈值的远端 SFTP 文件轻量详情卡：零自动下载，支持按需缓存预览、下载到本机工作区、服务端 SHA-256 校验与 256 MB 缓存治理。 */
@Composable
private fun RemoteLargeFileDetailSection(
    item: FileItem,
    details: FilePreview.RemoteDetails,
    state: FileManagerUiState,
    actions: FileManagerUiActions,
) {
    val remoteActions = LocalFileManagerRemoteActions.current ?: rememberPlatformFileManagerRemoteActions()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val scope = rememberCoroutineScope()
    val platformUiActions = LocalPlatformUiActions.current
    val clipboard = LocalClipboardManager.current
    val noticeController = LocalInfinityNoticeController.current

    val tasks by remember(remoteActions) {
        remoteActions?.tasks ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val cacheStats by remember(remoteActions) {
        remoteActions?.cacheStats ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)

    val matchingTask = remember(tasks, details.mountId, details.remotePath) {
        tasks.firstOrNull {
            it.mountId == details.mountId &&
                it.remoteFullPath == details.remotePath &&
                (it.state.isActiveRemoteTransfer() || it.state == RemoteTransferState.PAUSED)
        }
    }

    var shaState by remember(details.mountId, details.remotePath) { mutableStateOf<RemoteShaCheckState>(RemoteShaCheckState.Idle) }
    var downloadPickerOpen by remember(details.mountId, details.remotePath) { mutableStateOf(false) }

    val cacheQueuedText = stringResource(Res.string.sftp_mount_notice_preview_cache_queued)
    val downloadQueuedText = stringResource(Res.string.sftp_mount_notice_download_queued)
    val shaCopiedText = stringResource(Res.string.sftp_transfers_sha_copied)
    val cachePreviewLabel = stringResource(Res.string.sftp_remote_action_cache_preview)
    val transferFailedLabel = stringResource(Res.string.sftp_transfers_state_failed)

    val scopeKey = state.location?.sessionId ?: ExternalMountPaths.LIBRARY_SCOPE

    // 1. 主详情与按需动作卡（紧凑左图右文头 + 精简状态标签与说明）
    Surface(
        shape = CardShape,
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("remote_large_file_card"),
    ) {
        val exceedsAutoPreview = details.sizeBytes > REMOTE_AUTO_PREVIEW_THRESHOLD_BYTES
        val currentCacheStats = cacheStats
        val isCachedLocally = details.cachedBytes != null && (currentCacheStats == null || currentCacheStats.usedBytes > 0L)
        Column(
            modifier = Modifier.padding(InfinitySpacing.Large),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(InfinityShapeTokens.Field)
                        .background(domain.infoContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = fileKindIcon(fileKindOf(item)),
                        contentDescription = null,
                        tint = domain.onInfoContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    InfinityTagScrollRow(spacing = 6.dp) {
                        ProductionStatusChip(formatFileSize(details.sizeBytes), ProductionTone.NEUTRAL)
                        ProductionStatusChip(
                            text = stringResource(
                                when {
                                    isCachedLocally -> Res.string.sftp_remote_cached_badge
                                    exceedsAutoPreview -> Res.string.sftp_remote_large_badge
                                    else -> Res.string.sftp_remote_small_badge
                                },
                            ),
                            tone = if (isCachedLocally) ProductionTone.SUCCESS else ProductionTone.INFO,
                        )
                    }
                }
            }
            Text(
                text = stringResource(
                    when {
                        isCachedLocally -> Res.string.sftp_remote_cached_no_preview_hint
                        exceedsAutoPreview -> Res.string.sftp_remote_large_hint
                        else -> Res.string.sftp_remote_unsupported_hint
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            if (matchingTask != null) {
                val progress = remoteTransferProgressFraction(matchingTask.bytesTransferred, matchingTask.bytesTotal)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (progress != null) {
                        InfinityLinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        )
                    } else {
                        InfinityLinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        )
                    }
                    val openTransfers = actions.host.onOpenTransfers
                    if (openTransfers != null) {
                        InfinityPillButton(
                            text = stringResource(Res.string.sftp_remote_action_view_transfer),
                            icon = Icons.Rounded.SwapVert,
                            onClick = openTransfers,
                            tone = InfinityPillTone.NEUTRAL,
                            compact = true,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
            InfinityPillRow(reverseWhenStacked = true) {
                InfinityPillButton(
                    text = stringResource(Res.string.sftp_remote_action_cache_preview),
                    icon = Icons.Rounded.CloudDownload,
                    enabled = remoteActions != null,
                    onClick = {
                        val targetRemote = remoteActions ?: return@InfinityPillButton
                        scope.launch {
                            runCatching {
                                targetRemote.enqueuePreviewCache(
                                    RemoteTransferRequest(
                                        mountId = details.mountId,
                                        hostAlias = details.hostAlias,
                                        mountVirtualPath = details.virtualPath,
                                        remoteFullPath = details.remotePath,
                                        sourceLabel = "${details.hostAlias}:${details.remotePath}",
                                        targetLabel = cachePreviewLabel,
                                        sessionId = state.location?.sessionId,
                                    ),
                                )
                            }.onSuccess {
                                noticeController?.show(InfinityNoticeSeverity.INFO, cacheQueuedText, source = InfinityNoticeSource.FILES)
                            }.onFailure { failure ->
                                noticeController?.show(
                                    InfinityNoticeSeverity.ERROR,
                                    failure.message ?: transferFailedLabel,
                                    source = InfinityNoticeSource.FILES,
                                )
                            }
                        }
                    },
                    tone = InfinityPillTone.NEUTRAL,
                    modifier = Modifier.testTag("remote_detail_cache_preview"),
                )
                InfinityPillButton(
                    text = stringResource(Res.string.sftp_remote_action_download_workspace),
                    icon = Icons.Rounded.Download,
                    enabled = remoteActions != null,
                    onClick = { downloadPickerOpen = true },
                    tone = InfinityPillTone.PRIMARY,
                    modifier = Modifier.testTag("remote_detail_download_workspace"),
                )
            }
        }
    }

    // 2. 远端属性卡（含按需服务端 SHA-256 校验，零回传流量）
    PreviewCard {
        Text(
            text = stringResource(Res.string.sftp_remote_props_title),
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
        )
        FileInfoDetailRows(
            listOf(
                FileInfoRow(
                    stringResource(Res.string.sftp_remote_prop_host),
                    stringResource(Res.string.sftp_remote_prop_host_value, details.hostAlias),
                ),
                FileInfoRow(
                    stringResource(Res.string.sftp_remote_prop_remote_path),
                    details.remotePath,
                    monospace = true,
                ),
                FileInfoRow(
                    stringResource(Res.string.sftp_remote_prop_virtual_path),
                    details.virtualPath,
                    monospace = true,
                ),
                FileInfoRow(
                    stringResource(Res.string.fm_info_modified),
                    formatFileTime(details.lastModified),
                ),
            ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(InfinityShapeTokens.Chip)
                .clickable(role = Role.Button, enabled = remoteActions != null && shaState !is RemoteShaCheckState.Checking) {
                    val ready = shaState as? RemoteShaCheckState.Verified
                    if (ready != null) {
                        if (platformUiActions !== NoopPlatformUiActions) {
                            platformUiActions.copyToClipboard(ready.sha256)
                        } else {
                            clipboard.setText(AnnotatedString(ready.sha256))
                        }
                        noticeController?.show(InfinityNoticeSeverity.SUCCESS, shaCopiedText, source = InfinityNoticeSource.FILES)
                    } else {
                        val targetRemote = remoteActions ?: return@clickable
                        shaState = RemoteShaCheckState.Checking
                        scope.launch {
                            shaState = try {
                                val receipt = targetRemote.computeRemoteFileSha256(details.mountId, scopeKey, item.ref.path)
                                RemoteShaCheckState.Verified(receipt.sha256, receipt.verificationMethod)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                RemoteShaCheckState.Failed(error.message)
                            }
                        }
                    }
                }
                .padding(vertical = 4.dp)
                .testTag("remote_detail_sha256_row"),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = stringResource(Res.string.sftp_remote_prop_sha256),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.width(96.dp),
            )
            when (val currentSha = shaState) {
                RemoteShaCheckState.Idle -> Text(
                    text = stringResource(Res.string.sftp_remote_sha256_tap),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
                RemoteShaCheckState.Checking -> Text(
                    text = stringResource(Res.string.sftp_remote_sha256_checking),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                is RemoteShaCheckState.Verified -> Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = domain.success, modifier = Modifier.size(14.dp))
                        Text(
                            formatRemoteShaMethod(currentSha.method),
                            style = MaterialTheme.typography.labelSmall,
                            color = domain.success,
                        )
                    }
                    Text(
                        text = currentSha.sha256.breakableIdentifier(),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                        color = scheme.onSurface,
                    )
                }
                is RemoteShaCheckState.Failed -> Text(
                    text = currentSha.reason ?: stringResource(Res.string.sftp_remote_sha256_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (downloadPickerOpen && remoteActions != null) {
        RemoteDownloadDestinationSheet(
            locations = state.locations,
            fileName = item.name,
            onDismiss = { downloadPickerOpen = false },
            onSelectDestination = { targetLocation ->
                downloadPickerOpen = false
                scope.launch {
                    runCatching {
                        remoteActions.enqueueResourceDownload(
                            request = RemoteTransferRequest(
                                mountId = details.mountId,
                                hostAlias = details.hostAlias,
                                mountVirtualPath = details.virtualPath,
                                remoteFullPath = details.remotePath,
                                localPath = null,
                                sourceLabel = "${details.hostAlias}:${details.remotePath}",
                                targetLabel = "${targetLocation.title}/${item.name}",
                                overwritePolicy = RemoteOverwritePolicy.REFUSE_DIFFERING,
                                sessionId = targetLocation.sessionId ?: state.location?.sessionId,
                            ),
                            targetDirectory = FileRef(targetLocation.id, "/"),
                            name = item.name,
                        )
                    }.onSuccess {
                        noticeController?.show(InfinityNoticeSeverity.SUCCESS, downloadQueuedText, source = InfinityNoticeSource.FILES)
                    }.onFailure { failure ->
                        noticeController?.show(
                            InfinityNoticeSeverity.ERROR,
                            failure.message ?: transferFailedLabel,
                            source = InfinityNoticeSource.FILES,
                        )
                    }
                }
            },
        )
    }
}

private sealed interface RemoteShaCheckState {
    data object Idle : RemoteShaCheckState
    data object Checking : RemoteShaCheckState
    data class Verified(val sha256: String, val method: String) : RemoteShaCheckState
    data class Failed(val reason: String?) : RemoteShaCheckState
}

@Composable
private fun RemoteDownloadDestinationSheet(
    locations: List<FileLocation>,
    fileName: String,
    onDismiss: () -> Unit,
    onSelectDestination: (FileLocation) -> Unit,
) {
    val targets = remember(locations) {
        locations.filter { loc ->
            loc.capabilities.writable &&
                !loc.accessLost &&
                loc.id != SESSIONS_LOCATION_ID &&
                loc.id != LINUX_ROOT_LOCATION_ID &&
                loc.storageKind != FileLocationStorageKind.SFTP_REMOTE &&
                loc.storageKind != FileLocationStorageKind.USER_SKILLS
        }
    }
    val localTargets = remember(targets) {
        targets.filter { it.storageKind != FileLocationStorageKind.LINUX_HOME }
    }
    val envTargets = remember(targets) {
        targets.filter { it.storageKind == FileLocationStorageKind.LINUX_HOME }
    }
    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.sftp_remote_download_pick_title),
        scrollContent = true,
    ) {
        if (targets.isEmpty()) {
            Text(
                text = stringResource(Res.string.sftp_remote_download_no_targets),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(InfinitySpacing.Large),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
                if (localTargets.isNotEmpty()) {
                    InfinitySettingsSection(title = stringResource(Res.string.explorer_group_local_spaces)) {
                        InfinitySettingsGroup {
                            localTargets.forEach { loc ->
                                RemoteDownloadTargetRow(loc = loc, fileName = fileName, onClick = { onSelectDestination(loc) })
                            }
                        }
                    }
                }
                if (envTargets.isNotEmpty()) {
                    InfinitySettingsSection(title = stringResource(Res.string.explorer_group_env_remote)) {
                        InfinitySettingsGroup {
                            envTargets.forEach { loc ->
                                RemoteDownloadTargetRow(loc = loc, fileName = fileName, onClick = { onSelectDestination(loc) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteDownloadTargetRow(
    loc: FileLocation,
    fileName: String,
    onClick: () -> Unit,
) {
    val destinationPath = loc.displayPath?.let { "$it/$fileName" }
        ?: formatItemLogicalUri(loc, "/$fileName")
        ?: "${loc.title}/$fileName"
    InfinitySettingsItem(
        icon = locationKindIcon(loc.kind),
        title = loc.title,
        singleLineTitle = true,
        subtitleContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                InfinityScrollingLine(Modifier.fillMaxWidth(), alignEnd = true) {
                    Text(
                        text = destinationPath,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                SpaceTruthStrip(loc, modifier = Modifier.padding(horizontal = 0.dp))
            }
        },
        onClick = onClick,
        showChevron = true,
    )
}

@Composable
private fun PreviewPlaceholder(icon: ImageVector, title: String, onOpenWith: () -> Unit) {
    PreviewCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.Large),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            InfinityPillButton(
                text = stringResource(Res.string.fm_open_with),
                onClick = onOpenWith,
                tone = InfinityPillTone.PRIMARY,
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                modifier = Modifier.testTag(UiTags.FM_PREVIEW_OPEN_WITH),
            )
        }
    }
}

/** 信息卡：位置、大小、修改时间与资料状态。 */
@Composable
private fun PreviewInfoCard(item: FileItem, state: FileManagerUiState) {
    val rows = mutableListOf(
        stringResource(Res.string.fm_info_location) to locationPathText(state),
        stringResource(Res.string.fm_info_size) to formatFileSize(item.sizeBytes),
        stringResource(Res.string.fm_info_modified) to formatFileTime(item.lastModified),
    )
    val knowledge = item.knowledge
    if (knowledge != null) {
        val status = stringResource(knowledgeStateLabelResource(knowledge.state))
        val chunkCount = knowledge.chunkCount
        val chunks = if (chunkCount != null) pluralStringResource(Res.plurals.fm_knowledge_chunks, chunkCount, chunkCount) else null
        val failureReason = knowledge.failureReason
        val failure = if (failureReason != null) knowledgeFailureText(failureReason) else null
        rows += stringResource(Res.string.fm_info_knowledge) to listOfNotNull(status, chunks, failure).joinToString("\n")
    }
    PreviewCard {
        Text(
            text = stringResource(Res.string.fm_info_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FileInfoRows(rows)
    }
}

/** 双栏右栏的文件夹概要：文件夹与文件数、位置、可用空间、最近改动的文件。 */
@Composable
private fun FolderSummary(state: FileManagerUiState, actions: FileManagerUiActions) {
    val folders = state.items.count { it.isDirectory }
    val files = state.items.size - folders
    val recent = remember(state.items) { state.items.filterNot { it.isDirectory }.sortedByDescending { it.lastModified }.take(4) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = InfinitySpacing.Large)
            .padding(bottom = InfinitySpacing.XLarge),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Column(Modifier.heightIn(min = 56.dp).padding(top = InfinitySpacing.Small), verticalArrangement = Arrangement.Center) {
            InfinityHeaderTitle(
                text = state.currentFolderTitle(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = listOf(
                        pluralStringResource(Res.plurals.fm_folder_count, folders, folders),
                        pluralStringResource(Res.plurals.fm_file_count, files, files),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        val rows = mutableListOf(stringResource(Res.string.fm_info_location) to locationPathText(state))
        val freeBytes = state.location?.freeBytes
        if (freeBytes != null) {
            rows += stringResource(Res.string.fm_info_free) to formatFileSize(freeBytes)
        }
        PreviewCard { FileInfoRows(rows) }
        if (recent.isNotEmpty()) {
            PreviewCard {
                Text(
                    text = stringResource(Res.string.fm_recent_changes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                recent.forEach { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Medium)
                            .clickable(role = Role.Button) { actions.controller.showPreview(file) }
                            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                            .padding(vertical = InfinitySpacing.XSmall),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FileTypeBadge(file, size = 32.dp)
                        Spacer(Modifier.width(InfinitySpacing.Medium))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatFileTime(file.lastModified),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
