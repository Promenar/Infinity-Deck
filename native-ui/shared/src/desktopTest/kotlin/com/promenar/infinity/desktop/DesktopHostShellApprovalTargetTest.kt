package com.promenar.infinity.desktop

import com.promenar.infinity.data.generation.desktopHostShellApprovalTarget
import com.promenar.infinity.data.generation.isDesktopHostShellApprovalTarget
import com.promenar.infinity.data.generation.requiresDesktopHostShellWorkspaceBinding
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolToolFunction
import com.promenar.infinity.domain.model.ExecutionMode
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopHostShellApprovalTargetTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun `只绑定桌面风险档内置 shell 的宿主申请`() {
        val shell = ProtocolTool(function = ProtocolToolFunction("shell_exec", "", "{}"), sourceId = "builtin")
        val unrestricted = JsonObject(mapOf("sandbox_mode" to JsonPrimitive("unrestricted")))
        val workspaceWrite = JsonObject(mapOf("sandbox_mode" to JsonPrimitive("workspace_write")))
        assertTrue(requiresDesktopHostShellWorkspaceBinding(ExecutionMode.WORKSPACE, shell, unrestricted, isDesktop = true))
        assertFalse(requiresDesktopHostShellWorkspaceBinding(ExecutionMode.WORKSPACE, shell, unrestricted, isDesktop = false))
        assertFalse(requiresDesktopHostShellWorkspaceBinding(ExecutionMode.FULL_ACCESS, shell, unrestricted, isDesktop = true))
        assertFalse(requiresDesktopHostShellWorkspaceBinding(ExecutionMode.WORKSPACE, shell, workspaceWrite, isDesktop = true))
        assertFalse(requiresDesktopHostShellWorkspaceBinding(ExecutionMode.WORKSPACE, shell.copy(sourceId = "mcp"), unrestricted, isDesktop = true))
    }

    @Test
    fun `目标绑定工作区身份和实际目录且不暴露原始路径`() = runBlocking {
        val root = Files.createDirectory(temporary.resolve("private-path"))
        val other = Files.createDirectory(temporary.resolve("other"))
        val session = Session(id = "session", agentId = "agent", workspaceId = "workspace-id", workspaceRootUuid = "private-root")
        val target = desktopHostShellApprovalTarget(session, root.toFile())
        assertTrue(isDesktopHostShellApprovalTarget(target))
        assertFalse("private-path" in target.orEmpty() || "workspace-id" in target.orEmpty())
        assertEquals(target, desktopHostShellApprovalTarget(session, root.resolve(".").toFile()))
        assertNotEquals(target, desktopHostShellApprovalTarget(session.copy(workspaceId = "changed"), root.toFile()))
        assertNotEquals(target, desktopHostShellApprovalTarget(session.copy(workspaceId = null), root.toFile()))
        assertNotEquals(target, desktopHostShellApprovalTarget(session, other.toFile()))
        assertNotEquals(target, desktopHostShellApprovalTarget(session.copy(worktreeDirectory = root.toString()), root.toFile()))
        Files.move(root, temporary.resolve("moved"))
        Files.createDirectory(root)
        assertNotEquals(target, desktopHostShellApprovalTarget(session, root.toFile()))
    }

    @Test
    fun `缺失和旧版目标无法取得有效工作区绑定`() = runBlocking {
        val session = Session(id = "session", agentId = "agent")
        assertFalse(isDesktopHostShellApprovalTarget(null))
        assertFalse(isDesktopHostShellApprovalTarget("[\"shell_exec\"]"))
        assertNull(desktopHostShellApprovalTarget(session, temporary.toFile()))
        assertNull(desktopHostShellApprovalTarget(session.copy(workspaceRootUuid = "root"), temporary.resolve("missing").toFile()))
        assertNull(desktopHostShellApprovalTarget(session.copy(workspaceRootUuid = "root"), Files.createFile(temporary.resolve("file")).toFile()))
    }
}
