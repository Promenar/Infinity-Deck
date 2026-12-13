package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.skills.AgentSkillFormatException
import com.promenar.infinity.data.skills.DiscoveredSkill
import com.promenar.infinity.data.skills.SkillCatalog
import com.promenar.infinity.data.skills.SkillSnapshot
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.skills.SkillScope
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.registry.AsyncSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.stringArgument
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull


fun ActivateSkillTool(catalog: SkillCatalog, workspaceResolver: (suspend (String) -> SessionWorkspace)? = null): ActivateSkillTool =
    ActivateSkillTool(catalog.toolCatalog(workspaceResolver))

fun ReadSkillFileTool(catalog: SkillCatalog, workspaceResolver: (suspend (String) -> SessionWorkspace)? = null): ReadSkillFileTool =
    ReadSkillFileTool(catalog.toolCatalog(workspaceResolver))

fun AgentSkillToolRegistry(
    catalog: SkillCatalog, workspaceResolver: (suspend (String) -> SessionWorkspace)? = null, sessionId: String? = null,
): AgentSkillToolRegistry = AgentSkillToolRegistry(catalog.toolCatalog(workspaceResolver), sessionId)

internal fun SkillCatalog.toolCatalog(workspaceResolver: (suspend (String) -> SessionWorkspace)?): SkillToolCatalog =
    SkillToolCatalog { sessionId ->
        val directory = try {
            sessionId?.let { workspaceResolver?.invoke(it) } as? SessionWorkspace.Directory
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.log("[AgentSkills] 工作区解析失败，仅提供内置指南：${failure.javaClass.simpleName}")
            return@SkillToolCatalog scan(null).builtin.map { it.toolEntry(this) }
        }
        scan(directory?.let { SkillWorkspace(it.workspace.id, it.root) }).skills.map { it.toolEntry(this) }
    }

internal fun DiscoveredSkill.toolEntry(catalog: SkillCatalog) = SkillToolEntry(
    id, name, scope.name.lowercase(), virtualDir, files, status == SkillStatus.ENABLED, status.name,
    { catalog.readDocument(this)?.body },
    { file ->
        try { catalog.readFile(this, file) }
        catch (failure: AgentSkillFormatException) { throw SkillToolFormatException(failure.message.orEmpty()) }
    },
)
