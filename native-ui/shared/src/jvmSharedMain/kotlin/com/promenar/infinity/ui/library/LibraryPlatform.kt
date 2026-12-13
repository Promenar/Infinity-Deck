package com.promenar.infinity.ui.library

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.rag.KgBatchExtraction
import com.promenar.infinity.data.rag.KgEntityResolutionStore
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.platform.LegacyApplication

/**
 * 资料库知识图谱批量抽取、合集设置与实体合并的跨端动作宿主。
 * Android 端由宿主应用容器提供；Desktop 端由桌面应用图提供。
 */
interface LibraryKgActionsHost {
    val database: InfinityDatabase
    fun createBatchExtraction(): KgBatchExtraction
    fun createEntityResolution(): KgEntityResolutionStore
    fun kgModelId(): String?
    fun kgModelLabel(): String?
    fun kgRequestMaxOutputTokens(): Int
}

internal expect fun legacyLibraryViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory

internal expect fun legacyLibraryAskViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory

/** 分钟级相对时间（Android 保留 DateUtils 像素一致性；Desktop 使用 PlatformFormatters）。 */
@Composable
internal expect fun formatLibraryRelativeMinuteTime(timeMs: Long, nowMs: Long): String

/** 日期+时间绝对格式（文档详情、对话片段时间戳）。 */
@Composable
internal expect fun formatLibraryDateTime(timeMs: Long): String

/** 文件短大小格式（Android 保留 Formatter.formatShortFileSize 截图一致性；Desktop 使用 PlatformFormatters）。 */
@Composable
internal expect fun formatLibraryFileSize(bytes: Long): String

/** 文档页顶栏录音回放按钮：当文档对应一条有效录音时显示并触发 [onOpenRecording] 或平台默认录音入口。 */
@Composable
internal expect fun LibraryRecordingPlaybackButton(
    documentId: String,
    onOpenRecording: ((String?) -> Unit)?,
)

/** 资料库导入多文件选择器：Android 走 SAF `OpenMultipleDocuments`；Desktop 走原生文件对话框。 */
@Composable
internal expect fun rememberLibraryImportPicker(
    onPickedUris: (List<String>) -> Unit,
): () -> Unit

/** SFTP 远程目录归档上传单文件选择器：返回 null 表示当前上下文不支持文件选择。 */
@Composable
internal expect fun rememberSftpUploadPicker(
    onPicked: (fileName: String, localFilePath: String) -> Unit,
    onFailed: (String?) -> Unit,
): (() -> Unit)?

/** 仅在 `supportsLocalLinuxRuntime` 为真时将 Linux 位置路径转为绝对路径；Desktop 永远返回 null。 */
internal expect fun resolveLinuxHostAbsolutePath(locationId: String, relativePath: String): String?

/** 当调用方未显式传入服务（如视觉实验室场景）时的平台默认文件服务兜底。 */
@Composable
internal expect fun resolveDefaultLibraryFileServices(): FileManagerServices?

/** 当调用方未显式传入图谱动作宿主时的平台默认兜底。 */
@Composable
internal expect fun resolveDefaultLibraryKgHost(): LibraryKgActionsHost?

/** 当调用方未显式传入传输控制器时的平台默认兜底。 */
@Composable
internal expect fun resolveDefaultRemoteTransferController(): RemoteTransferController?

/** 当调用方未显式传入清理远程预览缓存回调时的平台默认兜底。 */
@Composable
internal expect fun resolveDefaultClearRemotePreviewCache(): (suspend () -> Unit)?

/** 当调用方未显式传入“在当前工作区发起对话”回调时的平台默认兜底。 */
@Composable
internal expect fun resolveDefaultStartChatInWorkspace(): (suspend (workspaceId: String, title: String) -> String?)?

/** 资料库内嵌长期记忆页的默认 ViewModel 工厂。 */
@Composable
internal expect fun defaultLibraryMemoryViewModelFactory(): ViewModelProvider.Factory

/** 资料库内嵌知识图谱页的默认 ViewModel 工厂。 */
@Composable
internal expect fun defaultLibraryKnowledgeGraphViewModelFactory(): ViewModelProvider.Factory
