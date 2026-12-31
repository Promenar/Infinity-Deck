package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.registry.AsyncSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.stringArgument
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import com.promenar.infinity.utils.InfinityLogger
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** 每次操作重新扫描会话工作区，不复用其它会话的项目技能或旧启用状态。 */
private class SkillToolAccess(val catalog: SkillToolCatalog) {
    suspend fun scan(sessionId: String?): List<SkillToolEntry> = catalog.scan(sessionId)

    fun select(snapshot: List<SkillToolEntry>, name: String?, path: String?): SkillToolEntry {
        val selector = path?.trim()?.takeIf(String::isNotEmpty)
        val skillName = name?.trim()?.takeIf(String::isNotEmpty)
        val matches = if (selector != null) {
            val directory = selector.trimEnd('/').removeSuffix("/SKILL.md")
            snapshot.filter { it.virtualDir == directory && (skillName == null || it.name == skillName) }
        } else if (skillName != null) {
            val named = snapshot.filter { it.name == skillName }
            named.filter { it.scope == "builtin" }.ifEmpty { named }
        } else emptyList()
        if (matches.size > 1) {
            throw SkillToolFormatException("技能名称 `$skillName` 对应多个来源，请用 path 指定：\n" +
                matches.joinToString("\n") { "- ${it.virtualDir}/SKILL.md" })
        }
        val skill = matches.singleOrNull() ?: throw SkillToolFormatException("未找到技能 `${selector ?: skillName.orEmpty()}`，请使用清单中的名称或虚拟路径。")
        if (!skill.enabled) {
            throw SkillToolFormatException("技能 `${skill.virtualDir}` 未启用（${skill.status}），无法加载。")
        }
        return skill
    }
}

private suspend fun skillToolResult(id: String, block: suspend () -> String): ToolResult = try {
    ToolResult("${id}_${System.currentTimeMillis()}", block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: SkillToolFormatException) {
    ToolResult("${id}_${System.currentTimeMillis()}", failure.message.orEmpty(), "error")
} catch (failure: Exception) {
    InfinityLogger.log("[AgentSkills] $id 失败：${failure.javaClass.simpleName}")
    ToolResult("${id}_${System.currentTimeMillis()}", "技能目录或工作区无法读取，请检查当前工作区与技能状态。", "error")
}

/** 加载已启用技能的完整指令；来源路径用于区分两级同名技能。 */
class ActivateSkillTool(
    catalog: SkillToolCatalog,
) : SkillDefinition {
    private val access = SkillToolAccess(catalog)
    override val id = "activate_skill"
    override val name = "activate_skill"
    override val description = "读取内置、已启用的用户级或当前工作区项目级技能的 SKILL.md。管理技能、规则或询问能力与权限时先读取 infinity-deck。任务匹配描述或用户以 \$名称点名技能时先读取并遵循指令；同名时内置技能优先，其它来源以 path 区分。附带脚本沿用 shell_exec/python_exec 的审批规则。"
    override val mcpServerId: String? = null
    override val risk = ToolRisk.SAFE_READ
    override val parametersSchema = """{"type":"object","description":"name 或 path 至少提供一个；同时提供时必须指向同一技能","properties":{"name":{"type":"string","description":"技能名称；两级同名时须用 path"},"path":{"type":"string","description":"技能目录或 SKILL.md 的虚拟路径，例如 /skills/demo/SKILL.md 或 /.agents/skills/demo"}}}"""

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult = withContext(Dispatchers.IO) {
        skillToolResult(id) {
            val skill = access.select(access.scan(context.sessionId), args.stringArgument("name"), args.stringArgument("path"))
            val document = access.catalog.readDocument(skill)
                ?: throw SkillToolFormatException("技能 `${skill.virtualDir}/SKILL.md` 无法读取。")
            SlashSkillPrompt.render(skill, document)
        }
    }
}

/** 读取两级技能的附带文件；目录边界、编码与大小约束由 SkillCatalog 统一执行。 */
class ReadSkillFileTool(
    catalog: SkillToolCatalog,
) : SkillDefinition {
    private val access = SkillToolAccess(catalog)
    override val id = "read_skill_file"
    override val name = "read_skill_file"
    override val description = "读取已启用技能的文本文件。可传 name 与相对 path，或直接传完整虚拟文件 path；同名时用 skill_path 指定技能目录或 SKILL.md。支持可选 start_line / end_line 按 1-based 行范围分段读取大文件。"
    override val mcpServerId: String? = null
    override val risk = ToolRisk.SAFE_READ
    override val parametersSchema = """{"type":"object","properties":{"name":{"type":"string","description":"技能名称"},"skill_path":{"type":"string","description":"技能目录或 SKILL.md 的虚拟路径，用于搭配相对 path"},"path":{"type":"string","description":"技能内相对文件路径，或完整虚拟文件路径，例如 /.agents/skills/demo/references/guide.md"},"start_line":{"type":"integer","description":"可选起始行号（1-based，含）"},"end_line":{"type":"integer","description":"可选结束行号（1-based，含）"}},"required":["path"]}"""

    override suspend fun execute(args: JsonObject, context: SkillExecutionContext): ToolResult = withContext(Dispatchers.IO) {
        skillToolResult(id) {
            val snapshot = access.scan(context.sessionId)
            val path = args.stringArgument("path").orEmpty()
            val skillPath = args.stringArgument("skill_path")
            val startLine = optionalIntArgument(args, "start_line")
            val endLine = optionalIntArgument(args, "end_line")
            if (startLine != null && startLine < 1) {
                throw SkillToolFormatException("start_line 必须 >= 1")
            }
            if (endLine != null && endLine < 1) {
                throw SkillToolFormatException("end_line 必须 >= 1")
            }
            if (startLine != null && endLine != null && endLine < startLine) {
                throw SkillToolFormatException("end_line ($endLine) 不能小于 start_line ($startLine)")
            }
            val absoluteSkill = if (path.startsWith('/')) snapshot.firstOrNull { path.startsWith("${it.virtualDir}/") } else null
            val skill = access.select(snapshot, args.stringArgument("name"), skillPath ?: absoluteSkill?.virtualDir)
            if (path.startsWith('/') && absoluteSkill?.id != skill.id) {
                throw SkillToolFormatException("文件路径不属于所选技能。")
            }
            val relative = if (absoluteSkill != null) path.removePrefix("${skill.virtualDir}/") else path
            val fullText = access.catalog.readFile(skill, relative)
            if (startLine == null && endLine == null) {
                fullText
            } else {
                sliceByLineRange(relative, fullText, startLine, endLine)
            }
        }
    }

    private fun optionalIntArgument(args: JsonObject, key: String): Int? {
        val raw = args[key] ?: return null
        if (raw == JsonNull) return null
        val prim = raw as? JsonPrimitive ?: throw SkillToolFormatException("$key 必须是整数")
        if (prim.isString) throw SkillToolFormatException("$key 必须是整数")
        return prim.intOrNull ?: throw SkillToolFormatException("$key 必须是有效整数")
    }

    private fun sliceByLineRange(relative: String, fullText: String, startLine: Int?, endLine: Int?): String {
        val lines = fullText.split('\n').map { it.removeSuffix("\r") }
        val total = lines.size
        val start = startLine ?: 1
        if (start > total) {
            throw SkillToolFormatException("$relative 共 $total 行，start_line=$start 超出文件行数范围")
        }
        val end = (endLine ?: total).coerceAtMost(total)
        val body = lines.subList(start - 1, end).joinToString("\n")
        return "[$relative: lines $start-$end/$total]\n$body"
    }
}

/** 仅本次工具广告使用已完成的会话技能扫描，执行前仍重新核验。 */
internal class ScannedSkillAvailability(val enabled: Boolean) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ScannedSkillAvailability>
}

/** 广告时只扫描用户级与所绑定会话的项目级技能，执行入口始终保留以便重验。 */
class AgentSkillToolRegistry(
    catalog: SkillToolCatalog,
    private val sessionId: String?,
) : AsyncSkillRegistry {
    private val access = SkillToolAccess(catalog)
    private val tools: List<SkillDefinition> = listOf(ActivateSkillTool(catalog), ReadSkillFileTool(catalog))

    override fun getSkill(name: String): SkillDefinition? = tools.firstOrNull { it.name == name }

    override fun getAllSkills(): List<SkillDefinition> = tools

    override fun getAllTools(allowedIds: List<String>?): List<ProtocolTool> =
        runBlocking { getAllToolsAsync(allowedIds) }

    override suspend fun getAllToolsAsync(allowedIds: List<String>?): List<ProtocolTool> {
        val enabled = coroutineContext[ScannedSkillAvailability]?.enabled ?: try {
            access.scan(sessionId).any { it.enabled }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.log("[AgentSkills] 工具目录扫描失败：${failure.javaClass.simpleName}")
            false
        }
        if (!enabled) return emptyList()
        return tools.filter { allowedIds == null || it.id in allowedIds }.map(SkillDefinition::toProtocolTool)
    }
}

/** 一次目录扫描得到的稳定工具入口，读取时由提供方重新校验技能来源。 */
fun interface SkillToolCatalog {
    suspend fun scan(sessionId: String?): List<SkillToolEntry>
}

data class SkillToolEntry(
    val id: String, val name: String, val scope: String, val virtualDir: String,
    val files: List<String>, val enabled: Boolean, val status: String,
    val readDocument: suspend () -> String?, val readFile: suspend (String) -> String,
)

private suspend fun SkillToolCatalog.readDocument(skill: SkillToolEntry) = skill.readDocument()
private suspend fun SkillToolCatalog.readFile(skill: SkillToolEntry, path: String) = skill.readFile(path)

class SkillToolFormatException(message: String) : IllegalArgumentException(message)
