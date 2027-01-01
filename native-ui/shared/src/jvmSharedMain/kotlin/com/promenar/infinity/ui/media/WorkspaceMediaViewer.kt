package com.promenar.infinity.ui.media

import com.promenar.infinity.ui.common.rememberChildNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_failure_unavailable
import com.promenar.infinity.ui.annotation.LocalImageAnnotationLauncher
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityNoticeHost
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ReportInfinityNoticeTopOffset
import com.promenar.infinity.ui.renderer.ImageLightboxActions
import com.promenar.infinity.ui.renderer.ImageLightboxGallery
import com.promenar.infinity.ui.renderer.ImageLightboxPage
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

/** 多图查看器条目：包含工作区路径与可选的顶栏标题/说明。 */
data class WorkspaceImageItem(
    val path: String,
    val title: String? = null,
    val subtitle: String? = null,
)

/** 工作区图片查看器：沿用 [ImageLightboxGallery]，保存、分享与用其它应用打开均经工作区来源，提示显示在查看器窗口内。 */
@Composable
fun WorkspaceImageViewer(
    available: MediaResolution.Available,
    model: WorkspaceMediaModel,
    onDismiss: () -> Unit,
    title: String? = null,
    subtitle: String? = null,
) {
    val environment = LocalWorkspaceMedia.current ?: return
    // 全屏 Lightbox 运行在独立 Dialog 窗口内，自建顶栏悬浮微光胶囊宿主以免被窗口遮挡。
    val viewerNotice = rememberChildNoticeController()
    val messenger = remember(viewerNotice) {
        MediaMessenger { message, isError ->
            viewerNotice.show(
                severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                message = message,
                source = InfinityNoticeSource.MEDIA,
            )
        }
    }
    CompositionLocalProvider(
        LocalInfinityNoticeController provides viewerNotice,
        LocalMediaMessenger provides messenger,
    ) {
        val runner = rememberMediaActionRunner(environment)
        val annotate = LocalImageAnnotationLauncher.current
        val displayTitle = title?.takeIf(String::isNotBlank) ?: mediaDisplayName(model.path)
        val page = remember(model, displayTitle, subtitle) {
            ImageLightboxPage(
                imageUrl = model.toUri(),
                model = model,
                title = displayTitle,
                subtitle = subtitle,
            )
        }
        ImageLightboxGallery(
            pages = listOf(page),
            startIndex = 0,
            onDismiss = onDismiss,
            actionsForPage = {
                ImageLightboxActions(
                    onSave = { runner.save(available) },
                    onShare = { runner.share(available) },
                    onOpenWith = { runner.openWith(available) },
                    onAnnotate = annotate?.let { launch -> { onDismiss(); launch(model.path) } },
                )
            },
            overlay = {
                InfinityNoticeHost(
                    controller = viewerNotice,
                    backdrop = null,
                    respectStatusBarInset = true,
                )
            },
        )
    }
}

/**
 * 组内图片的全屏查看器：沿用 [ImageLightboxGallery]，支持左右手势滑动切换与双指/双击缩放（1×–5×）、底部 90° 旋转。
 * 当前项尚未解析或不可用时仍保留查看器窗口，保存与分享提示文件不可用。
 */
@Composable
fun WorkspaceImageGroupViewer(
    paths: List<String>,
    startIndex: Int,
    onDismiss: () -> Unit,
) {
    val items = remember(paths) { paths.map { WorkspaceImageItem(path = it) } }
    WorkspaceImageGroupViewer(items = items, startIndex = startIndex, onDismiss = onDismiss)
}

/** 带自定义标题与副标题的多图全屏工作区查看器。 */
@JvmName("WorkspaceImageGroupItemsViewer")
@Composable
fun WorkspaceImageGroupViewer(
    items: List<WorkspaceImageItem>,
    startIndex: Int,
    onDismiss: () -> Unit,
    filmState: FilmstripState? = null,
    filmIndex: (Int) -> Int = { it },
) {
    val environment = LocalWorkspaceMedia.current ?: return
    if (items.isEmpty()) return
    var currentIndex by rememberSaveable { mutableIntStateOf(startIndex.coerceIn(0, items.lastIndex)) }
    // 只有当前页需要解析保存、标注与分享目标。图片由 Coil 按可见页加载。
    val active = currentIndex.coerceIn(items.indices)
    val current = items[active]
    val resolved = rememberWorkspaceMediaResolution(environment, current.path)
    val initialPages = remember(items, environment.sessionId, environment.cache) {
        items.map { item ->
            val cached = environment.cache.get(environment.sessionId, item.path)
            val model = WorkspaceMediaModel(environment.sessionId, item.path, cached?.identity)
            ImageLightboxPage(
                imageUrl = model.toUri(),
                model = model,
                title = item.title?.takeIf(String::isNotBlank) ?: mediaDisplayName(item.path),
                subtitle = item.subtitle,
            )
        }
    }
    // 文件原地更新后，展示和操作必须同时切换到新版本，重复路径也需同步。
    val pages = remember(initialPages) { initialPages.toMutableStateList() }
    val identity = resolved?.identity
    LaunchedEffect(pages, current.path, resolved) {
        if (resolved == null) return@LaunchedEffect
        val previous = pages[active].model as WorkspaceMediaModel
        if (previous.identity == identity) return@LaunchedEffect
        val updated = previous.copy(identity = identity)
        items.forEachIndexed { i, item ->
            if (item.path == current.path) pages[i] = pages[i].copy(imageUrl = updated.toUri(), model = updated)
        }
    }
    val viewerNotice = rememberChildNoticeController()
    val messenger = remember(viewerNotice) {
        MediaMessenger { message, isError ->
            viewerNotice.show(
                severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                message = message,
                source = InfinityNoticeSource.MEDIA,
            )
        }
    }
    val unavailableText = stringResource(Res.string.media_failure_unavailable)
    CompositionLocalProvider(
        LocalInfinityNoticeController provides viewerNotice,
        LocalMediaMessenger provides messenger,
    ) {
        val runner = rememberMediaActionRunner(environment)
        val annotate = LocalImageAnnotationLauncher.current
        ImageLightboxGallery(
            pages = pages,
            filmState = filmState,
            filmIndex = filmIndex,
            startIndex = currentIndex,
            onDismiss = onDismiss,
            onPageChanged = { currentIndex = it },
            actionsForPage = { pageIndex ->
                val available = resolved?.available?.takeIf { pageIndex == active }
                fun withAvailable(action: (MediaResolution.Available) -> Unit): () -> Unit = {
                    if (available != null) action(available) else messenger.show(unavailableText, true)
                }
                ImageLightboxActions(
                    onSave = withAvailable(runner::save),
                    onShare = withAvailable(runner::share),
                    onOpenWith = withAvailable(runner::openWith),
                    onAnnotate = annotate?.let { launch ->
                        withAvailable { onDismiss(); launch(current.path) }
                    },
                )
            },
            overlay = {
                InfinityNoticeHost(
                    controller = viewerNotice,
                    backdrop = null,
                    respectStatusBarInset = true,
                )
            },
        )
    }
}

/** 按类别打开已解析媒体：图片进 Lightbox，视频按平台能力进全屏播放或缩略图外部播放面板，音频进全屏播放，其它文件进底部面板。 */
@Composable
fun WorkspaceMediaViewerFor(
    available: MediaResolution.Available,
    model: WorkspaceMediaModel,
    onDismiss: () -> Unit,
) {
    when (available.ref.kind) {
        MediaKind.IMAGE -> WorkspaceImageViewer(available = available, model = model, onDismiss = onDismiss)
        MediaKind.VIDEO -> {
            if (LocalPlatformCapabilities.current.supportsVideoEditingFfmpeg) {
                val session = rememberMediaPlayerSession(available)
                LaunchedEffect(session) { session.play() }
                FullscreenVideoDialog(session = session, onDismiss = onDismiss)
            } else {
                MediaPanelSheet(onDismiss = onDismiss) {
                    WorkspaceVideoCard(available = available, model = model, alt = null)
                }
            }
        }
        MediaKind.AUDIO -> WorkspaceAudioFullscreen(available, onDismiss)
        MediaKind.FILE -> MediaPanelSheet(onDismiss = onDismiss) {
            WorkspaceFileCard(available = available, model = model)
        }
    }
}

/** 按虚拟路径打开查看器（资源管理器、正文内链接）；解析完成前不显示，不可用时在面板中显示占位。 */
@Composable
fun WorkspaceMediaViewer(path: String, onDismiss: () -> Unit) {
    val environment = LocalWorkspaceMedia.current ?: return
    val resolved = rememberWorkspaceMediaResolution(environment, path) ?: return
    when (val resolution = resolved.resolution) {
        is MediaResolution.Available -> WorkspaceMediaViewerFor(
            available = resolution,
            model = WorkspaceMediaModel(environment.sessionId, path, resolved.identity),
            onDismiss = onDismiss,
        )
        is MediaResolution.Unavailable -> MediaPanelSheet(onDismiss = onDismiss) {
            WorkspaceMediaUnavailable(
                path = path,
                reason = resolution.reason,
                onLocate = environment.onLocate
                    ?.takeIf { canLocateInExplorer(path) }
                    ?.let { locate -> mediaParentPath(path)?.let { parent -> { onDismiss(); locate(parent) } } },
            )
        }
    }
}

/** 普通文件与不可用占位的面板；与全站上滑面板同一外壳，宽窗口居中显示。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaPanelSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val sheetNotice = rememberChildNoticeController()
    val messenger = remember(sheetNotice) {
        MediaMessenger { message, isError ->
            sheetNotice.show(
                severity = if (isError) InfinityNoticeSeverity.ERROR else InfinityNoticeSeverity.SUCCESS,
                message = message,
                source = InfinityNoticeSource.MEDIA,
            )
        }
    }
    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Content) {
        CompositionLocalProvider(
            LocalInfinityNoticeController provides sheetNotice,
            LocalMediaMessenger provides messenger,
        ) {
            ReportInfinityNoticeTopOffset(8.dp)
            Box {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.Large)
                        .padding(bottom = InfinitySpacing.Large)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    content()
                }
                InfinityNoticeHost(
                    controller = sheetNotice,
                    backdrop = null,
                    respectStatusBarInset = false,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}
