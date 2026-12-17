package com.promenar.infinity.desktop

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DesktopSubagentApprovalPreviewTest {
    @Test
    fun `宿主申请预览包含执行范围理由和原命令`() {
        val arguments = buildJsonObject {
            put("command", "pwd")
            put("sandbox_mode", "unrestricted")
            put("escalation_reason", "读取已配置的宿主项目目录")
        }
        assertEquals(
            "宿主无沙箱提权请求\nUNRESTRICTED_HOST（仅本次）\n智能体说明的提权原因\n读取已配置的宿主项目目录\npwd",
            desktopSubagentApprovalPreview("shell_exec", arguments),
        )
    }

    @Test
    fun `普通命令保留原预览且无说明的宿主申请只展示执行范围`() {
        val ordinary = buildJsonObject {
            put("command", "pwd")
            put("sandbox_mode", "workspace_write")
            put("escalation_reason", "普通命令说明")
        }
        assertEquals("pwd", desktopSubagentApprovalPreview("shell_exec", ordinary))

        val host = buildJsonObject {
            put("command", "pwd")
            put("sandbox_mode", "unrestricted")
            put("escalation_reason", "  ")
        }
        assertEquals("宿主无沙箱提权请求\nUNRESTRICTED_HOST（仅本次）\npwd", desktopSubagentApprovalPreview("shell_exec", host))
    }
}
