package com.promenar.infinity.desktop

import com.promenar.infinity.data.generation.GenerationSkillCatalog
import com.promenar.infinity.data.generation.GenerationSkillSnapshot
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.ui.chat.manager.SkillPromptEntry
import com.promenar.infinity.ui.chat.manager.skills.RequestedSkill
import com.promenar.infinity.ui.chat.manager.skills.SkillToolCatalog
import com.promenar.infinity.ui.chat.manager.skills.SkillToolEntry
import com.promenar.infinity.ui.chat.manager.skills.SkillToolFormatException
import com.promenar.infinity.ui.chat.manager.skills.SlashSkillPrompt

/** 制品内置技能以只读资产为来源。项目及用户技能由带信任状态的目录服务提供。 */
internal class DesktopS2BuiltInSkillCatalog(private val assets: PlatformAssets) : SkillToolCatalog, GenerationSkillCatalog {
    override val revision = 0L
    private val guideRoot = "builtin_skills/infinity-deck"
    private val guidePath = "/.infinity/$guideRoot"

    override suspend fun scan(sessionId: String?): List<SkillToolEntry> = entries()

    override suspend fun scan(workspace: SessionWorkspace.Directory?): GenerationSkillSnapshot {
        val tools = entries()
        val guide = tools.singleOrNull() ?: return GenerationSkillSnapshot()
        val description = "Infinity Deck 内置工具、会话权限与资源路径使用指南。"
        fun requested(text: String): Boolean = Regex("^/infinity-deck(?:\\s|$)", RegexOption.IGNORE_CASE).containsMatchIn(text)
        suspend fun load(): RequestedSkill {
            val body = guide.readDocument() ?: return RequestedSkill.Unavailable(guide.name)
            return RequestedSkill.Loaded(guide.name, SlashSkillPrompt.render(guide, body))
        }
        return GenerationSkillSnapshot(
            listOf(SkillPromptEntry(guide.id, guide.name, guide.scope, 2, true, description, null, guide.virtualDir, true)),
            { text -> if (requested(text)) load() else null },
            { text ->
                if (requested(text) || Regex("""(?:^|\s)\${'$'}infinity-deck(?![a-zA-Z0-9_-])""").containsMatchIn(text)) listOf(load())
                else emptyList()
            },
        )
    }

    private fun entries(): List<SkillToolEntry> {
        if (!assets.exists("$guideRoot/SKILL.md")) return emptyList()
        val files = assets.list(guideRoot).filter { it != "SKILL.md" }.flatMap { list(it) }
        return listOf(SkillToolEntry(
            "builtin:infinity-deck", "infinity-deck", "builtin", guidePath, files,
            enabled = true, status = "ENABLED",
            readDocument = {
                val text = read("SKILL.md")
                if (text.startsWith("---\n")) text.substringAfter("\n---\n", text) else text
            },
            readFile = { path ->
                if (path != "SKILL.md" && path !in files) throw SkillToolFormatException("未找到内置技能附带文件。")
                read(path)
            },
        ))
    }

    private fun list(path: String): List<String> {
        val children = assets.list("$guideRoot/$path")
        return if (children.isEmpty()) listOf(path) else children.flatMap { list("$path/$it") }
    }

    private fun read(path: String): String = assets.open("$guideRoot/$path").bufferedReader(Charsets.UTF_8).use { it.readText() }
}
