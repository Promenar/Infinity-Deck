package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.files.ResourceScheme
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.workspace.MountAccess
import com.promenar.infinity.domain.workspace.MountRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SessionMountManifestTest {
    @Test fun `Linux 清单保留真实绑定与逻辑路径的边界`() {
        val manifest = build(input.copy(mounts = listOf(
            mount("knowledge", "knowledge_base", "kb", readOnly = true),
            mount("knowledge-extra", "real_path", "/test/attached"),
            mount("saf", "saf_tree", "content://fake/tree"),
            mount("remote", "sftp_remote", "fixture"),
        )))
        val addresses = manifest.bindings.associateBy { it.role }
        assertEquals("/workspace", addresses.getValue(MountRole.PRIMARY_WORKSPACE).linuxExecutionPath)
        assertEquals("/home/session", addresses.getValue(MountRole.SESSION_PRIVATE).linuxExecutionPath)
        assertEquals("/test/private", addresses.getValue(MountRole.SESSION_PRIVATE).hostAbsoluteRoot)
        assertEquals("/mnt/skills", addresses.getValue(MountRole.USER_SKILLS).linuxExecutionPath)
        assertEquals(MountAccess.READ_ONLY, addresses.getValue(MountRole.USER_SKILLS).access)
        assertEquals("/mnt/knowledge-extra", addresses.getValue(MountRole.ATTACHMENT).linuxExecutionPath)
        assertEquals("/", addresses.getValue(MountRole.LINUX_ROOT).linuxExecutionPath)
        assertEquals("/workspace", addresses.getValue(MountRole.EXECUTION_WORKDIR).linuxExecutionPath)
        assertEquals(setOf("/mnt/knowledge", "/mnt/saf", "/mnt/remote"), manifest.legacyRoutes.map { it.path }.toSet())
        assertFalse(manifest.bindings.any { it.linuxExecutionPath == "/mnt/infinity/phone" })
    }

    @Test fun `保留段和同名绑定冲突但不误伤同前缀邻居`() {
        listOf("knowledge", "infinity", "skills").forEach { alias ->
            val failure = assertThrows(FileOpException::class.java) {
                build(input.copy(mounts = listOf(mount(alias, "real_path", "/test/attached"))))
            }
            assertEquals(FileOpCode.CONFLICT, failure.code)
        }
        assertThrows(FileOpException::class.java) {
            build(input.copy(mounts = listOf(mount("dupe", "real_path", "/test/attached"), mount("dupe", "saf_tree", "content://fake/tree"))))
        }
        assertTrue(build(input.copy(mounts = listOf(mount("infinity-extra", "real_path", "/test/other"))))
            .bindings.any { it.linuxExecutionPath == "/mnt/infinity-extra" })
    }

    @Test fun `内置路径真实且清单签名和授权版本随快照变化`() {
        val first = mount("alpha", "real_path", "/test/a")
        val second = mount("beta", "saf_tree", "content://fake/tree")
        val builtin = input.copy(runMode = SessionRunMode.BUILTIN, mounts = listOf(first, second))
        val manifest = build(builtin)
        assertEquals("/test/primary", manifest.bindings.first { it.role == MountRole.EXECUTION_WORKDIR }.builtinExecutionPath)
        assertEquals("/test/a", manifest.bindings.first { it.role == MountRole.ATTACHMENT }.builtinExecutionPath)
        assertTrue(manifest.bindings.all { it.linuxExecutionPath == null })
        assertEquals(manifest.stamp, build(builtin.copy(mounts = listOf(second, first))).stamp)
        val changed = build(builtin.copy(mounts = listOf(first, second.copy(readOnly = true))))
        assertNotEquals(manifest.stamp, changed.stamp)
        assertNotEquals(manifest.legacyRoutes.single().grantVersion, changed.legacyRoutes.single().grantVersion)
        assertTrue(build(input.copy(runMode = null)).bindings.none { it.role == MountRole.EXECUTION_WORKDIR })
    }

    @Test fun `分支起始目录使用原挂载下的 worktree`() {
        val branch = input.copy(
            primaryWorkspace = SessionWorkspace.Directory(
                WorkspaceEntity("branch-worktree:test", "branch_worktree", "分支", "/workspace/feature", 1), File("/test/base/feature"),
            ),
            linuxLaunchBinding = BranchLinuxCommandWorkspace(File("/test/base"), "/workspace/feature"),
        )
        val manifest = build(branch)
        assertEquals("/test/base", manifest.bindings.first { it.role == MountRole.PRIMARY_WORKSPACE }.hostAbsoluteRoot)
        val cwd = manifest.bindings.first { it.role == MountRole.EXECUTION_WORKDIR }
        assertEquals("/workspace/feature", cwd.linuxExecutionPath)
        assertEquals("/test/base/feature", cwd.hostAbsoluteRoot)
        assertEquals(ResourceScheme.PROJECT, cwd.resourceUri.identity.scheme)
    }

    private fun build(inputs: SessionMountInputs) = SessionMountManifestBuilder.build(inputs)

    private val input = SessionMountInputs(
        sessionId = "test",
        runMode = SessionRunMode.LINUX,
        primaryWorkspace = SessionWorkspace.Directory(
            WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1), File("/test/primary"),
        ),
        sessionPrivateRoot = File("/test/private"),
        userSkillsRoot = File("/test/skills"),
        mounts = emptyList(),
        linuxRootfs = File("/test/rootfs"),
    )

    private fun mount(alias: String, type: String, source: String, readOnly: Boolean = false) =
        ExternalMount("$alias-$type", alias, type, source, "test", 1, readOnly = readOnly)
}
