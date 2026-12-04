package com.promenar.infinity.data.git

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNoException
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FastGitHeadReaderTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun `读取标准git目录的分支名并保留多级斜杠`() = runBlocking {
        val repo = temp.newFolder("standard-repo")
        File(repo, ".git").mkdirs()
        File(repo, ".git/HEAD").writeText("ref: refs/heads/feature/perf-wave-a\n")

        val head = FastGitHeadReader.read(repo)
        assertNotNull(head)
        assertEquals("feature/perf-wave-a", head!!.branch)
        assertFalse(head.detached)
        assertNull(head.shortSha)
    }

    @Test fun `读取游离HEAD的40位和64位十六进制SHA`() = runBlocking {
        val repo40 = temp.newFolder("detached-sha1")
        File(repo40, ".git").mkdirs()
        File(repo40, ".git/HEAD").writeText("0123456789ABCDEF0123456789abcdef01234567\n")

        val head40 = FastGitHeadReader.read(repo40)
        assertNotNull(head40)
        assertNull(head40!!.branch)
        assertTrue(head40.detached)
        assertEquals("0123456", head40.shortSha)

        val repo64 = temp.newFolder("detached-sha256")
        File(repo64, ".git").mkdirs()
        File(repo64, ".git/HEAD").writeText("ABCDEF0123456789abcdef0123456789abcdef0123456789abcdef0123456789\n")

        val head64 = FastGitHeadReader.read(repo64)
        assertNotNull(head64)
        assertTrue(head64!!.detached)
        assertEquals("abcdef0", head64.shortSha)
    }

    @Test fun `读取worktree和submodule相对路径与绝对路径gitdir指针`() = runBlocking {
        val backingGitDir = temp.newFolder("backing-git-dir", "worktrees", "wt1")
        File(backingGitDir, "HEAD").writeText("ref: refs/heads/worktree-branch\n")

        val relativeRepo = temp.newFolder("relative-worktree")
        File(relativeRepo, ".git").writeText("gitdir: ../backing-git-dir/worktrees/wt1\n")
        val relativeHead = FastGitHeadReader.read(relativeRepo)
        assertEquals(FastGitHead("worktree-branch", false, null), relativeHead)

        val absoluteRepo = temp.newFolder("absolute-worktree")
        File(absoluteRepo, ".git").writeText("gitdir: ${backingGitDir.absolutePath}\n")
        val absoluteHead = FastGitHeadReader.read(absoluteRepo)
        assertEquals(FastGitHead("worktree-branch", false, null), absoluteHead)
    }

    @Test fun `非Git目录无效HEAD与符号链接安全返回null`() = runBlocking {
        val plain = temp.newFolder("plain-dir")
        assertNull(FastGitHeadReader.read(plain))
        assertNull(FastGitHeadReader.read(File(temp.root, "missing-dir")))

        val brokenHead = temp.newFolder("broken-head")
        File(brokenHead, ".git").mkdirs()
        File(brokenHead, ".git/HEAD").writeText("not-a-valid-ref-or-sha\n")
        assertNull(FastGitHeadReader.read(brokenHead))

        val brokenPointer = temp.newFolder("broken-pointer")
        File(brokenPointer, ".git").writeText("gitdir: ./does-not-exist\n")
        assertNull(FastGitHeadReader.read(brokenPointer))

        val symlinkRepo = temp.newFolder("symlink-repo")
        val externalGit = temp.newFolder("external-git")
        File(externalGit, "HEAD").writeText("ref: refs/heads/main\n")
        try {
            Files.createSymbolicLink(File(symlinkRepo, ".git").toPath(), externalGit.toPath())
        } catch (error: Exception) {
            assumeNoException("当前文件系统不支持符号链接", error)
        }
        assertNull(FastGitHeadReader.read(symlinkRepo))
    }
}
