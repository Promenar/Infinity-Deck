package com.promenar.infinity.desktop

import com.promenar.infinity.data.generation.GenerationSkillCatalog
import com.promenar.infinity.data.generation.GenerationSkillSnapshot
import com.promenar.infinity.data.skills.DiscoveredSkill
import com.promenar.infinity.data.skills.ParsedSkillDocument
import com.promenar.infinity.data.skills.SkillCatalog
import com.promenar.infinity.data.skills.SkillSlashInvocation
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.ui.chat.manager.SkillPromptEntry
import com.promenar.infinity.ui.chat.manager.skills.RequestedSkill
import com.promenar.infinity.ui.chat.manager.skills.SkillToolCatalog
import com.promenar.infinity.ui.chat.manager.skills.SkillToolEntry
import com.promenar.infinity.ui.chat.manager.skills.SkillToolFormatException
import com.promenar.infinity.ui.chat.manager.skills.SlashSkillPrompt
import kotlinx.coroutines.CancellationException

/**
 * 显式点名技能预加载到用户轮上下文，正文随消息保存并重放。
 * 模型无需再次读取已经加载的技能。
 */
private object SlashSkillActivation {
    /** 与 `activate_skill` 共用的技能说明格式。 */
    fun render(skill: DiscoveredSkill, document: ParsedSkillDocument): String = SlashSkillPrompt.render(
        SkillToolEntry(skill.id, skill.name, skill.scope.name.lowercase(), skill.virtualDir, skill.files,
            skill.status == SkillStatus.ENABLED, skill.status.name, { null }, { error("缺少文件读取端口") }),
        document.body,
    )

    /**
     * 按用户消息原文解析本轮点名的技能。不是斜杠命令或没有同名技能时返回 null；
     * 同名技能存在但不可用时返回 [RequestedSkill.Unavailable]，让模型向用户说明。
     */
    suspend fun resolve(
        userText: String,
        skills: List<DiscoveredSkill>,
        readDocument: suspend (DiscoveredSkill) -> ParsedSkillDocument?,
    ): RequestedSkill? {
        val name = SkillSlashInvocation.parse(userText)?.skillName ?: return null
        return when (val selection = SkillSlashInvocation.select(skills, name)) {
            SkillSlashInvocation.Selection.NotFound -> null
            is SkillSlashInvocation.Selection.Unavailable -> RequestedSkill.Unavailable(name)
            is SkillSlashInvocation.Selection.Ready -> {
                val document = try {
                    readDocument(selection.skill)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                document?.let { RequestedSkill.Loaded(name, render(selection.skill, it)) }
                    ?: RequestedSkill.Unavailable(name)
            }
        }
    }

    /** 斜杠命令与合法 $名称点名共用相同的信任选择与读取规则。 */
    suspend fun resolveAll(
        userText: String,
        skills: List<DiscoveredSkill>,
        readDocument: suspend (DiscoveredSkill) -> ParsedSkillDocument?,
    ): List<RequestedSkill> {
        val names = buildSet {
            SkillSlashInvocation.parse(userText)?.skillName?.let(::add)
            Regex("""\$([a-zA-Z0-9_-]+)""").findAll(userText).filter {
                it.range.first == 0 || userText[it.range.first - 1].isWhitespace()
            }.map { it.groupValues[1] }.filter {
                runCatching { com.promenar.infinity.data.skills.SkillMarkdownParser.validateName(it) }.isSuccess
            }.forEach(::add)
        }
        return names.sorted().mapNotNull { resolve("/$it", skills, readDocument) }
    }

}

/** 工具和生成提示词共用同一份带启用与信任状态的技能目录。 */
internal class DesktopS2SkillCatalog(
    private val catalog: SkillCatalog,
    private val workspaceForSession: suspend (String) -> SessionWorkspace,
) : SkillToolCatalog, GenerationSkillCatalog {
    override val revision get() = catalog.revision.value

    override suspend fun scan(sessionId: String?): List<SkillToolEntry> =
        catalog.scan(sessionId?.let { workspaceForSession(it) as? SessionWorkspace.Directory }?.skillWorkspace())
            .skills.map { skill ->
                SkillToolEntry(
                    skill.id, skill.name, skill.scope.name.lowercase(), skill.virtualDir, skill.files,
                    enabled = skill.status == SkillStatus.ENABLED, status = skill.status.name,
                    readDocument = { catalog.readDocument(skill)?.body },
                    readFile = { path ->
                        try {
                            catalog.readFile(skill, path)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            throw SkillToolFormatException("无法读取技能文件。")
                        }
                    },
                )
            }

    override suspend fun scan(workspace: SessionWorkspace.Directory?): GenerationSkillSnapshot {
        val skills = catalog.scan(workspace?.skillWorkspace()).skills
        return GenerationSkillSnapshot(
            skills.map { skill ->
                SkillPromptEntry(
                    skill.id, skill.name, skill.scope.name.lowercase(), skill.scope.ordinal,
                    skill.status == SkillStatus.ENABLED, skill.description, skill.shortDescription,
                    skill.virtualDir, skill.allowImplicitInvocation,
                )
            },
            { text -> SlashSkillActivation.resolve(text, skills, catalog::readDocument) },
            { text -> SlashSkillActivation.resolveAll(text, skills, catalog::readDocument) },
        )
    }

    private fun SessionWorkspace.Directory.skillWorkspace() = SkillWorkspace(workspace.id, root)
}
