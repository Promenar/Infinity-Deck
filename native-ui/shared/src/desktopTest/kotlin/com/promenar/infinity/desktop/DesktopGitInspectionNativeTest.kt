package com.promenar.infinity.desktop

import com.promenar.infinity.data.git.DesktopGitInspection
import com.promenar.infinity.data.git.GitBlobRef
import com.promenar.infinity.data.git.GitChangeKind
import com.promenar.infinity.data.git.GitInspectError
import com.promenar.infinity.data.git.GitInspectLimits
import com.promenar.infinity.data.git.GitInspectResult
import com.promenar.infinity.data.git.GitInspector
import com.promenar.infinity.data.git.GitWorkspaceTarget
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue

@EnabledOnOs(OS.MAC)
class DesktopGitInspectionNativeTest {
    @TempDir lateinit var temporary: File

    @Test
    fun `原生检查覆盖五类协议和非仓库空态`() = runBlocking<Unit> {
        val repo = temporary.resolve("仓库").apply { mkdir() }.canonicalFile
        val cache = temporary.resolve("cache")
        val runtime = DesktopGitInspection(MacSeatbeltExecutor(), cache)
        val inspector = GitInspector(runtime, runtime, { cache })
        val target = GitWorkspaceTarget(repo, "shared")
        assertEquals(GitInspectResult.Failure(GitInspectError.NotRepository), inspector.status(target))
        fun git(vararg arguments: String): String {
            val process = ProcessBuilder(listOf(runtime.launcher.path) + arguments)
                .directory(repo).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            check(process.waitFor() == 0) { output }
            return output.trim()
        }
        git("init", "-b", "main")
        git("config", "user.name", "测试作者")
        git("config", "user.email", "author@example.invalid")
        git("config", "commit.gpgsign", "false")
        repo.resolve("旧\t文件").writeText("一\n")
        git("add", ".")
        val unborn = inspector.status(target).success()
        assertTrue(unborn.unborn)
        assertEquals(1, unborn.staged.entries.single().addedLines)
        git("commit", "-m", "初始提交")
        val first = git("rev-parse", "HEAD")
        git("mv", "旧\t文件", "新\n文件")
        repo.resolve("新\n文件").appendText("二\n")
        repo.resolve("二进制").writeBytes(byteArrayOf(65, 0, 66))
        repo.resolve("大文件").writeBytes(ByteArray(GitInspectLimits.MAX_CONTENT_BYTES + 1) { 65 })
        Files.createSymbolicLink(repo.resolve("软链接").toPath(), temporary.resolve("外部").toPath())
        val status = inspector.status(target).success()
        assertEquals("旧\t文件", status.staged.entries.single().oldPath)
        assertEquals(1, status.unstaged.entries.single().addedLines)
        assertTrue(inspector.status(target, 1).success().untracked.truncated)
        val blobs = inspector.read(target, listOf(
            GitBlobRef("INDEX", "新\n文件"),
            GitBlobRef(first, "旧\t文件"),
            GitBlobRef("WORKTREE", "二进制"),
            GitBlobRef("WORKTREE", "软链接"),
            GitBlobRef("WORKTREE", "大文件"),
            GitBlobRef(first, "缺失"),
        )).success()
        assertEquals("一\n", blobs[0].text)
        assertEquals(blobs[0], blobs[1])
        assertTrue(blobs[2].binary)
        assertTrue(blobs[3].symlink)
        assertTrue(blobs[4].truncated)
        assertFalse(blobs[5].exists)
        assertInstanceOf(GitInspectResult.Failure::class.java, inspector.read(target, listOf(GitBlobRef("WORKTREE", "../外部"))))
        git("commit", "-m", "重命名", "-m", "提交正文")
        val head = git("rev-parse", "HEAD")
        val log = inspector.log(target, 1).success()
        assertTrue(log.truncated)
        assertEquals(listOf(first), log.commits.single().parents)
        assertTrue(inspector.branches(target).success().branches.single().current)
        val detail = inspector.commit(target, head).success()
        assertEquals(GitChangeKind.RENAMED, detail.files.entries.single().kind)
        assertEquals("旧\t文件", detail.files.entries.single().oldPath)
        assertTrue(detail.message.contains("提交正文"))
        assertEquals(1, inspector.commit(target, first).success().files.entries.single().addedLines)
        git("branch", "base", first)
        git("branch", "--set-upstream-to=base", "main")
        val tracked = inspector.status(target).success().tracking
        assertEquals("base", tracked.upstream)
        assertEquals(1, tracked.ahead)
        assertEquals(0, tracked.behind)
        assertEquals(1, inspector.branches(target).success().branches.first { it.current }.tracking.ahead)
        git("branch", "-D", "base")
        assertEquals(true, inspector.status(target).success().tracking.upstreamMissing)

        git("add", "--", "二进制", "大文件", "软链接")
        git("update-index", "--add", "--cacheinfo", "160000,$first,子模块")
        val indexed = inspector.read(target, listOf("二进制", "大文件", "软链接", "子模块").map {
            GitBlobRef("INDEX", it)
        }).success()
        assertTrue(indexed[0].binary)
        assertTrue(indexed[1].truncated)
        assertTrue(indexed[2].symlink)
        assertTrue(indexed[3].submodule)
        assertEquals("Subproject commit $first\n", indexed[3].text)

        git("checkout", "--detach", head)
        val detached = inspector.status(target).success()
        assertTrue(detached.detached)
        assertEquals(head, detached.head)

    }

    private fun <T> GitInspectResult<T>.success(): T = when (this) {
        is GitInspectResult.Success -> value
        is GitInspectResult.Failure -> error("Git 检查失败：$error")
    }
}
