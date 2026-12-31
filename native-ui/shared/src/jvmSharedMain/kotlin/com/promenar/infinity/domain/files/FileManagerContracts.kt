package com.promenar.infinity.domain.files

import com.promenar.infinity.domain.library.PendingStage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/*
 * 统一资源管理器的数据契约。资料页、会话资源管理器与 Linux 文件页都通过这里访问文件，
 * 界面只面对“位置 + 位置内路径”，不关心底层是 Room 文件树、真实路径、SAF 还是 Linux 主目录。
 */

/** 位置类别；决定图标、默认能力与在导航中的分组。 */
enum class FileLocationKind {
    /** 全局存储空间（系统会话的 Room 文件树），内容默认建索引。 */
    KNOWLEDGE_BASE,

    /** 普通会话的私有工作区（Room 文件树）。 */
    SESSION_WORKSPACE,

    /** 自选项目工作区（真实目录）。 */
    PROJECT,

    /** 本机 Linux 环境主目录。 */
    LINUX_HOME,

    /** 经系统授权或所有文件访问挂载的外部文件夹。 */
    EXTERNAL_FOLDER,

    /** 分支 worktree 工作区。 */
    BRANCH_WORKTREE,
    USER_SKILLS,
    SFTP_REMOTE,
}

/** 位置的存储来源细分；用于资料页四分组归类、详情来源说明与删除语义区分。 */
enum class FileLocationStorageKind {
    /** 内置存储（存储空间 / 会话工作区）。 */
    BUILTIN,

    /** 应用内自建项目工作区（位于 filesDir/projects）。 */
    APP_PROJECT,

    /** 删除会话时选择保留文件生成的应用内工作区（位于 filesDir/projects/session-*）。 */
    RETAINED_SESSION,

    /** Git 分支 worktree 工作区。 */
    BRANCH_WORKTREE,

    /** 已登记的手机共享存储目录（KIND_SHARED）。 */
    SHARED_STORAGE,

    /** 外部授权或实路径挂载文件夹（ExternalMount）。 */
    EXTERNAL_MOUNT,

    /** 远程 SFTP 挂载目录（ExternalMount，sourceType = sftp_remote）。 */
    SFTP_REMOTE,

    /** 本机 Alpine Linux 主目录。 */
    LINUX_HOME,
    USER_SKILLS,
}

// 与 PrivateWorkspaceFileRetention 生成的时间戳目录和重名后缀保持一致，普通的 session-demo 仍是项目。
private val retainedFolderName = Regex("session-[0-9]{8}-[0-9]{4}(?:-[0-9]+)?")

/** 资料库和工作区选择器按同一项目目录名识别删除会话时保留的文件。 */
internal fun projectStorageKind(directoryName: String): FileLocationStorageKind =
    if (retainedFolderName.matches(directoryName)) FileLocationStorageKind.RETAINED_SESSION
    else FileLocationStorageKind.APP_PROJECT

internal fun defaultStorageKind(kind: FileLocationKind): FileLocationStorageKind = when (kind) {
    FileLocationKind.KNOWLEDGE_BASE, FileLocationKind.SESSION_WORKSPACE -> FileLocationStorageKind.BUILTIN
    FileLocationKind.PROJECT -> FileLocationStorageKind.APP_PROJECT
    FileLocationKind.LINUX_HOME -> FileLocationStorageKind.LINUX_HOME
    FileLocationKind.EXTERNAL_FOLDER -> FileLocationStorageKind.EXTERNAL_MOUNT
    FileLocationKind.BRANCH_WORKTREE -> FileLocationStorageKind.BRANCH_WORKTREE
    FileLocationKind.USER_SKILLS -> FileLocationStorageKind.USER_SKILLS
    FileLocationKind.SFTP_REMOTE -> FileLocationStorageKind.SFTP_REMOTE
}

/** 位置支持的操作；界面据此隐藏不可用的菜单项。 */
data class FileLocationCapabilities(
    val writable: Boolean,
    val deletable: Boolean,
    val archive: Boolean,
    val git: Boolean = false,
    val terminal: Boolean = false,
    val editable: Boolean = false,
    val supportsRootToggle: Boolean = false,
    val supportsStartSession: Boolean = false,
    val supportsAttachToSession: Boolean = false,
    val supportsArchiveToKnowledge: Boolean = false,
)

data class FileLocation(
    /** 稳定 id，用于固定文件夹、会话范围与状态恢复；跨进程重启不变。 */
    val id: String,
    val kind: FileLocationKind,
    val title: String,
    val capabilities: FileLocationCapabilities,
    /** 仅会话工作区：所属会话 id。 */
    val sessionId: String? = null,
    /** 有 Git 仓库时的当前分支与改动数，否则为 null。 */
    val gitBranch: String? = null,
    val gitChangeCount: Int? = null,
    /** 游离 HEAD：没有分支名，以 [gitHeadShortSha] 标识当前提交。 */
    val gitDetached: Boolean = false,
    val gitHeadShortSha: String? = null,
    /** 可用空间字节数，无法查询时为 null。 */
    val freeBytes: Long? = null,
    /** 外部文件夹授权已失效，需要重新授权。 */
    val accessLost: Boolean = false,
    /** 存储来源细分，决定分组、详情说明与删除语义。 */
    val storageKind: FileLocationStorageKind = defaultStorageKind(kind),
    /** 已登记工作区主键（仅 KIND_PROJECT / KIND_SHARED 非空，分支 worktree 为 null）。 */
    val workspaceId: String? = null,
    /** 外部挂载记录主键（仅 EXTERNAL_MOUNT 非空）。 */
    val mountId: String? = null,
    /** 紧凑目录标识（例如 session-20261115-0002 或 /Personal-Archive），用于列表副标题。 */
    val storageName: String? = null,
    /** 根目录的完整物理路径或授权 URI（无直接 POSIX 路径的虚拟存储为 null）。 */
    val displayPath: String? = null,
    /** 引用该工作区的会话数（仅工作区位置有效）。 */
    val referenceSessions: Int = 0,
    /** 引用该工作区的智能体数（仅工作区位置有效）。 */
    val referenceAgents: Int = 0,
    val remoteHostAlias: String? = null,
    val remoteRootPath: String? = null,
    val remoteReadOnly: Boolean = false,
    val remoteOnline: Boolean? = null,
    val rootUri: ResourceUri? = null,
    val traits: ResourceTraits? = null,
    val builtinExecutionPath: String? = null,
    val linuxExecutionPath: String? = null,
    /** 当前会话选择了其它主工作区时，标记单独暴露的私有空间。 */
    val isSecondarySessionPrivate: Boolean = false,
)

/** 拼接当前位置的完整物理路径；SAF content URI 保持原串或补相对段说明。 */
fun FileLocation.fullDisplayPath(relativePath: String): String? {
    val base = displayPath?.takeIf { it.isNotBlank() } ?: return null
    val clean = relativePath.trim().trim('/')
    if (clean.isEmpty()) return base
    if (base.startsWith("content://")) return "$base ($clean)"
    return base.trimEnd('/') + "/" + clean
}

/** 位置内的一个条目引用。[path] 为规范化绝对路径，根目录为 "/"。 */
data class FileRef(val locationId: String, val path: String)

enum class KnowledgeIndexState { NONE, QUEUED, INDEXING, INDEXED, FAILED, STALE, UNSUPPORTED }

/** 条目在资料（知识层）里的状态；不在资料范围内的条目为 null。 */
data class FileKnowledge(
    val state: KnowledgeIndexState,
    /** 存储空间文档 id，可打开文档页。 */
    val documentId: String? = null,
    /** 存储空间文件夹 id（工作区文件表主键），用于文件夹的图谱设置；文件为空。 */
    val folderId: String? = null,
    val chunkCount: Int? = null,
    /** 解析或索引失败的可读原因。 */
    val failureReason: String? = null,
    /** 索引中的阶段；其它状态为 null。 */
    val stage: PendingStage? = null,
    /** 当前阶段已处理 / 总数，只在向量化与抽取图谱阶段有值。 */
    val processed: Int? = null,
    val total: Int? = null,
    /** 存储空间文档的图谱抽取状态；文件夹、不能抽取的文件与其它位置为 null。 */
    val graph: FileGraphState? = null,
    /** 文档实际归入的合集与所在文件夹规则给出的合集不同时才有值，用作行内标签。 */
    val collectionTag: FileCollectionTag? = null,
    /** 存储空间文件夹：按文件夹规则归入的合集与抽取进度；没有可抽取文档或一篇都没抽取且不在抽取时为 null。 */
    val folderCollection: FolderCollectionSummary? = null,
)

/** 单篇文档的图谱抽取状态，判定与文档页“知识图谱”行一致。抽取进行中由索引状态（阶段为抽取图谱）表达。 */
enum class FileGraphState { NOT_EXTRACTED, EXTRACTED, PARTIAL, CONFIRMATION_REQUIRED, FAILED }

/** 文档单独设置的归属：独立合集、通用知识或其它作品合集。 */
enum class FileCollectionTagKind { STANDALONE, SHARED, COLLECTION }

/** [title] 只在 [kind] 为 [FileCollectionTagKind.COLLECTION] 时用于显示。 */
data class FileCollectionTag(val collectionId: String, val kind: FileCollectionTagKind, val title: String)

/** 文件夹合集的来源：自身成为作品、并入上级文件夹的作品或通用知识。 */
enum class FolderCollectionKind { WORK, MERGED, SHARED }

/**
 * 文件夹按自身规则归入的合集与抽取进度。[total] 与 [extracted] 只数这个文件夹（含子文件夹）里
 * 实际归入该合集的可抽取文档；单篇改到别处的文档不计入。[title] 为合集名（并入时是上级作品名）。
 */
data class FolderCollectionSummary(
    val collectionId: String,
    val kind: FolderCollectionKind,
    val title: String,
    val extracted: Int,
    val total: Int,
)

data class FileItem(
    val ref: FileRef,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String? = null,
    /** 目录的直接子项数，未知为 null。 */
    val childCount: Int? = null,
    val knowledge: FileKnowledge? = null,
)

enum class FileSortKey { NAME, MODIFIED, SIZE, TYPE }

data class FileSort(
    val key: FileSortKey = FileSortKey.MODIFIED,
    val ascending: Boolean = false,
    val foldersFirst: Boolean = true,
)

enum class FileTypeFilter { DOCUMENT, IMAGE, AUDIO, VIDEO, ARCHIVE, CODE, OTHER }

data class FileSearchQuery(
    val text: String,
    /** 为 null 时搜索整个位置，否则只搜该目录及其子目录。 */
    val withinPath: String? = null,
    val types: Set<FileTypeFilter> = emptySet(),
    /** 只保留该时间之后修改的条目，毫秒；null 表示不限。 */
    val modifiedAfter: Long? = null,
)

data class FileSearchHit(val item: FileItem, val parentPath: String)

/** 文件预览来源；图片、音频、PDF 由界面用 [uri] 加载。 */
sealed interface FilePreview {
    data class Text(
        val content: String, val truncated: Boolean, val markdown: Boolean,
        val sha256: String? = null,
    ) : FilePreview
    data class Image(val uri: String) : FilePreview
    data class Audio(val uri: String, val durationMs: Long?) : FilePreview
    data class Video(val uri: String, val durationMs: Long?) : FilePreview
    data class Pdf(val uri: String, val pageCount: Int?) : FilePreview
    data class Archive(val entries: List<String>, val totalEntries: Int) : FilePreview
    data class RemoteDetails(
        val mountId: String,
        val hostAlias: String,
        val remotePath: String,
        val virtualPath: String,
        val sizeBytes: Long,
        val lastModified: Long,
        val mimeType: String?,
        val cachedUri: String? = null,
        val cachedBytes: Long? = null,
        val activeTransferId: String? = null,
    ) : FilePreview
    data object Unsupported : FilePreview
}

enum class FileOpCode {
    NAME_EXISTS,
    INVALID_NAME,
    NOT_FOUND,
    READ_ONLY,
    PERMISSION_LOST,
    TOO_LARGE,
    NO_SPACE,
    UNSUPPORTED,
    CONFLICT,
    IO,
}

class FileOpException(val code: FileOpCode, message: String? = null, cause: Throwable? = null) :
    Exception(message ?: code.name, cause)

data class FileOpFailure(val ref: FileRef, val code: FileOpCode)

/** 批量操作的结果：[succeeded] 为操作后的新位置（复制、移动）或原位置（删除）。 */
data class FileOpOutcome(
    val succeeded: List<FileRef>,
    val failed: List<FileOpFailure>,
)

/** 需要收尾或核查的持久文件操作。 */
data class PendingResourceFileOperation(
    val id: String, val type: String, val phase: String, val sourceUri: String, val targetUri: String,
    val sessionId: String?, val updatedAt: Long,
)

/** 可访问的位置集合。 */
interface FileLocationsSource {
    /** 资料页：全部位置（存储空间、会话工作区汇总、项目、Linux 主目录、外部文件夹、分支 worktree）。 */
    fun observeLibraryLocations(): Flow<List<FileLocation>>

    /** 会话资源管理器：该会话可访问的工作区与挂载。 */
    fun observeSessionLocations(sessionId: String): Flow<List<FileLocation>>

    /** 文件候选与日志只需本次主目录身份，不应触发 Git 状态刷新。 */
    suspend fun currentSessionLocations(sessionId: String): List<FileLocation> =
        observeSessionLocations(sessionId).first()

    /** Linux 文件页：本机 Linux 主目录；环境不可用时为 null。 */
    fun observeLinuxHome(): Flow<FileLocation?>

    /** 重新读取各位置的 Git 状态（例如关闭 Git 页、手动刷新后）；位置流随后补发新结果。 */
    fun refreshGitStatus() {}
}

/** 文件操作；所有方法在 IO 线程执行，失败抛出 [FileOpException]，批量操作按项汇总到 [FileOpOutcome]。 */
interface FileOperations {
    suspend fun list(locationId: String, path: String): List<FileItem>
    suspend fun stat(ref: FileRef): FileItem?

    /** 按文件名搜索，最多返回 [limit] 条。 */
    suspend fun search(locationId: String, query: FileSearchQuery, limit: Int = 200): List<FileSearchHit>

    suspend fun createFolder(parent: FileRef, name: String): FileItem
    suspend fun createTextFile(parent: FileRef, name: String, content: String = ""): FileItem
    /** 使用预览返回的字节摘要保存整份 UTF-8 文本。版本变化返回 CONFLICT。 */
    suspend fun saveTextFile(ref: FileRef, content: String, expectedSha256: String): FileItem =
        throw FileOpException(FileOpCode.UNSUPPORTED, "当前位置不支持保存文本")

    suspend fun writeText(ref: FileRef, content: String, expectedSha256: String): FileItem =
        saveTextFile(ref, content, expectedSha256)

    suspend fun rename(ref: FileRef, newName: String): FileItem

    /** 复制到 [targetDirectory]，可跨位置；同名时自动改为“名称 (2)”。 */
    suspend fun copy(sources: List<FileRef>, targetDirectory: FileRef): FileOpOutcome

    /** 移动到 [targetDirectory]，可跨位置；同名时该项以 [FileOpCode.NAME_EXISTS] 失败。 */
    suspend fun move(sources: List<FileRef>, targetDirectory: FileRef): FileOpOutcome

    /** 将文件或目录复制进知识库并排队建立索引，保留来源。 */
    suspend fun archiveToKnowledge(sources: List<FileRef>, targetSubdirectory: String = "/"): FileOpOutcome =
        throw FileOpException(FileOpCode.UNSUPPORTED, "当前位置不支持归档")

    /** 永久删除指定条目，受保护位置与根目录不可删除。 */
    suspend fun delete(sources: List<FileRef>): FileOpOutcome

    /** 在 [targetDirectory] 生成 ZIP，返回新建的压缩包。 */
    suspend fun compress(sources: List<FileRef>, targetDirectory: FileRef, archiveName: String): FileItem

    /** 解压到 [targetDirectory] 下与压缩包同名（自动避让重名）的新文件夹。 */
    suspend fun extract(archive: FileRef, targetDirectory: FileRef): FileItem

    /** 把系统选择器或分享得到的 content URI 导入 [targetDirectory]。 */
    suspend fun importUris(uris: List<String>, targetDirectory: FileRef): FileOpOutcome

    /** 把文本写成新文件（“粘贴剪贴板为文件”）。 */
    suspend fun importText(text: String, targetDirectory: FileRef, name: String): FileItem

    suspend fun preview(ref: FileRef, maxTextBytes: Int = 256 * 1024): FilePreview

    /** 供“打开方式”“分享”使用的 content URI（经 FileProvider 授权）。 */
    suspend fun shareUri(ref: FileRef): String

}

/** 固定到资料页侧栏的文件夹，最多 [MAX_PINS] 个。 */
interface PinnedFolderStore {
    fun observePins(): Flow<List<FileRef>>

    /** 已满或已固定时返回 false。 */
    suspend fun pin(ref: FileRef): Boolean
    suspend fun unpin(ref: FileRef)
    /** 移除指定位置下的全部快捷固定（例如工作区被删除或外部文件夹被卸载时）。 */
    suspend fun unpinLocation(locationId: String) {}

    companion object {
        const val MAX_PINS = 6
    }
}

/** 三项服务的组合入口，由应用容器提供。 */
interface FileManagerServices {
    val locations: FileLocationsSource
    val operations: FileOperations
    val pins: PinnedFolderStore
    val explorerSearch: ExplorerSearch? get() = null
    /** 远端实时同步落盘文件/工作区变更后的静默刷新信号。 */
    val remoteInvalidations: Flow<Unit> get() = kotlinx.coroutines.flow.emptyFlow()
}
