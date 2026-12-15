package com.promenar.infinity.ui.library

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.files.DefaultPinnedFolderStore
import com.promenar.infinity.data.files.PinPersistence
import com.promenar.infinity.data.files.compactSharedDisplayPath
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationCapabilities
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.fullDisplayPath
import com.promenar.infinity.ui.files.shouldShowPinAction
import com.promenar.infinity.ui.files.state.FileManagerUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class LibraryLocationManagementTest {
    private val writable = FileLocationCapabilities(writable = true, deletable = true, archive = true)

    @Test
    fun `资料页位置按方案AFinder语义归类为知识库项目空间会话空间本机存储环境与远程`() {
        val kb = FileLocation("kb", FileLocationKind.KNOWLEDGE_BASE, "知识库", writable, storageKind = FileLocationStorageKind.BUILTIN)
        val sessions = FileLocation("sessions", FileLocationKind.SESSION_WORKSPACE, "会话空间", writable, storageKind = FileLocationStorageKind.BUILTIN)
        val linux = FileLocation("linux:home", FileLocationKind.LINUX_HOME, "Linux", writable, storageKind = FileLocationStorageKind.LINUX_HOME, displayPath = "/root")
        val retained = FileLocation("workspace:w1", FileLocationKind.PROJECT, "执行测试文件操作", writable, storageKind = FileLocationStorageKind.RETAINED_SESSION, workspaceId = "w1")
        val branch = FileLocation("workspace:branch:s1", FileLocationKind.BRANCH_WORKTREE, "分支", writable, storageKind = FileLocationStorageKind.BRANCH_WORKTREE)
        val shared = FileLocation("workspace:w2", FileLocationKind.PROJECT, "Personal-Archive", writable, storageKind = FileLocationStorageKind.SHARED_STORAGE, workspaceId = "w2")
        val ext = FileLocation("external:m1", FileLocationKind.EXTERNAL_FOLDER, "文档", writable, storageKind = FileLocationStorageKind.EXTERNAL_MOUNT, mountId = "m1")
        val sftp = FileLocation(
            id = "external:sftp1",
            kind = FileLocationKind.SFTP_REMOTE,
            title = "personal-archive-assets",
            capabilities = writable,
            storageKind = FileLocationStorageKind.SFTP_REMOTE,
            mountId = "sftp1",
            remoteHostAlias = "fnos",
            remoteRootPath = "/vol1/1000/Codex-Assets",
        )
        val skills = FileLocation("skills:user", FileLocationKind.USER_SKILLS, "技能库", writable.copy(writable = false))

        val withLinux = categorizeLibraryLocations(listOf(kb, sessions, retained, branch, shared, linux, ext, sftp, skills))
        assertThat(withLinux.knowledgeDocs?.id).isEqualTo("kb")
        assertThat(withLinux.projects.map { it.id }).containsExactly("workspace:branch:s1").inOrder()
        assertThat(withLinux.retainedSessions.map { it.id }).containsExactly("workspace:w1").inOrder()
        assertThat(withLinux.sessions?.id).isEqualTo("sessions")
        assertThat(withLinux.deviceStorage.map { it.id }).containsExactly("workspace:w2", "external:m1").inOrder()
        assertThat(withLinux.linux?.id).isEqualTo("linux:home")
        assertThat(withLinux.skills?.id).isEqualTo("skills:user")
        assertThat(withLinux.retainedSessionCount).isEqualTo(1)
        assertThat(withLinux.remoteSftpMounts.map { it.id }).containsExactly("external:sftp1")

        val withoutLinux = categorizeLibraryLocations(listOf(kb, sessions, shared))
        assertThat(withoutLinux.knowledgeDocs?.id).isEqualTo("kb")
        assertThat(withoutLinux.projects).isEmpty()
        assertThat(withoutLinux.retainedSessions).isEmpty()
        assertThat(withoutLinux.sessions?.id).isEqualTo("sessions")
        assertThat(withoutLinux.deviceStorage.map { it.id }).containsExactly("workspace:w2")
        assertThat(withoutLinux.linux).isNull()
        assertThat(withoutLinux.skills).isNull()
        assertThat(withoutLinux.retainedSessionCount).isEqualTo(0)
        assertThat(withoutLinux.remoteSftpMounts).isEmpty()
    }

    @Test
    fun `支持固定任意非汇总位置的根目录与子目录并屏蔽会话汇总根`() {
        val wsRoot = FileLocation("workspace:w1", FileLocationKind.PROJECT, "执行测试文件操作", writable, storageKind = FileLocationStorageKind.RETAINED_SESSION, workspaceId = "w1")
        val sessionRoot = FileLocation("session:s1", FileLocationKind.SESSION_WORKSPACE, "对话1", writable, sessionId = "s1")
        val sessionsAggregate = FileLocation("sessions", FileLocationKind.SESSION_WORKSPACE, "会话空间", writable)

        // 工作区根目录与子目录均可固定
        assertThat(shouldShowPinAction(true, FileManagerUiState(location = wsRoot, path = "/", pinned = false))).isTrue()
        assertThat(shouldShowPinAction(true, FileManagerUiState(location = wsRoot, path = "/", pinned = true))).isTrue()
        assertThat(shouldShowPinAction(true, FileManagerUiState(location = wsRoot, path = "/docs", pinned = false))).isTrue()
        // 具体会话根目录允许固定；会话汇总根不允许新固定，已固定允许取消
        assertThat(shouldShowPinAction(true, FileManagerUiState(location = sessionRoot, path = "/", pinned = false))).isTrue()
        assertThat(shouldShowPinAction(true, FileManagerUiState(location = sessionsAggregate, path = "/", pinned = false))).isFalse()
        assertThat(shouldShowPinAction(true, FileManagerUiState(location = sessionsAggregate, path = "/", pinned = true))).isTrue()
        // 非资料页宿主（showPin=false）：永不显示
        assertThat(shouldShowPinAction(false, FileManagerUiState(location = wsRoot, path = "/docs", pinned = false))).isFalse()
    }

    @Test
    fun `完整路径拼接与紧凑共享存储显示路径正确`() {
        val loc = FileLocation(
            id = "workspace:w1",
            kind = FileLocationKind.PROJECT,
            title = "执行测试文件操作",
            capabilities = writable,
            displayPath = "/data/data/com.promenar.infinity/files/projects/session-20261115-0002",
        )
        assertThat(loc.fullDisplayPath("/")).isEqualTo("/data/data/com.promenar.infinity/files/projects/session-20261115-0002")
        assertThat(loc.fullDisplayPath("/sub/a.txt")).isEqualTo("/data/data/com.promenar.infinity/files/projects/session-20261115-0002/sub/a.txt")

        val saf = loc.copy(displayPath = "content://com.android.externalstorage.documents/tree/primary%3ADocs")
        assertThat(saf.fullDisplayPath("/")).isEqualTo("content://com.android.externalstorage.documents/tree/primary%3ADocs")
        assertThat(saf.fullDisplayPath("/notes/a.md")).isEqualTo("content://com.android.externalstorage.documents/tree/primary%3ADocs (notes/a.md)")

        assertThat(compactSharedDisplayPath("/storage/emulated/0/Personal-Archive")).isEqualTo("/Personal-Archive")
        assertThat(compactSharedDisplayPath("/sdcard/Download/Sub/Deep")).isEqualTo("…/Sub/Deep")
    }

    @Test
    fun `移除工作区时同步清空该位置下的快捷固定并保留其它固定`() = runBlocking {
        val backing = MutableStateFlow(
            listOf(
                FileRef("workspace:w1", "/docs"),
                FileRef("workspace:w1", "/"),
                FileRef("kb", "/帝国暗面"),
            ),
        )
        val persistence = object : PinPersistence {
            override fun observe(): Flow<List<FileRef>> = backing
            override fun read(): List<FileRef> = backing.value
            override fun write(pins: List<FileRef>) { backing.value = pins }
        }
        val store = DefaultPinnedFolderStore(persistence, flowOf(setOf("workspace:w1", "kb")))
        store.unpinLocation("workspace:w1")
        assertThat(store.observePins().first()).containsExactly(FileRef("kb", "/帝国暗面"))
    }

    @Test
    fun `资料页提示统一经全局顶部悬浮通知胶囊展示且不保留页底 SnackbarHost`() {
        val source = com.promenar.infinity.util.resolveSharedSource(
            com.promenar.infinity.util.findNativeUiRoot(),
            "ui/library/LibraryScreen.kt",
        ).readText()
        assertThat(source).doesNotContain("SnackbarHost(")
        val body = source.substringAfter("private fun LibraryNoticeEffect(")
        assertThat(body).contains("LocalInfinityNoticeController.current")
        assertThat(body).contains("noticeController?.show(")
    }
}
