package com.promenar.infinity.ui.chat.manager.skills

/** 本轮用户显式点名的技能；由客户端在生成前完成加载。 */
sealed interface RequestedSkill {
    val name: String

    /** 已加载：[activation] 与 `activate_skill` 的返回内容一致。 */
    data class Loaded(override val name: String, val activation: String) : RequestedSkill

    /** 技能存在但当前无法加载（停用、待信任、损坏或读取失败）。 */
    data class Unavailable(override val name: String) : RequestedSkill
}

internal object SlashSkillPrompt {
    fun render(skill: SkillToolEntry, body: String): String = buildString {
        appendLine("# Skill: ${skill.name}")
        appendLine("Source: ${skill.scope}")
        appendLine("Directory: ${skill.virtualDir}")
        appendLine("Document: ${skill.virtualDir}/SKILL.md")
        appendLine("Follow these skill instructions for the current task.")
        appendLine()
        appendLine(body.ifBlank { "(empty)" })
        appendLine()
        appendLine("## Bundled files")
        if (skill.scope == "builtin") {
            appendLine("内置技能只读，通过 activate_skill 或 read_skill_file 读取；虚拟路径不对应 shell 目录。")
            if (skill.files.isNotEmpty()) appendLine("按需读取：read_skill_file(name=\"${skill.name}\", path=\"<相对路径>\")")
            skill.files.forEach { appendLine("- $it") }
            return@buildString
        }
        appendLine("Read as needed with read_skill_file(path=\"${skill.virtualDir}/<relative-file>\") or file tools.")
        if (skill.files.isEmpty()) appendLine("(none)")
        skill.files.forEach { appendLine("- $it") }
        appendLine("Run bundled scripts with shell_exec or python_exec, subject to the execution tool's approval rules.")
        val shellDirectory = if (skill.scope == "user") "\$INFINITY_SKILLS/${skill.name}" else ".agents/skills/${skill.name}"
        appendLine("Script directory in the shell: `$shellDirectory`.")
    }.trimEnd()


    /** 本轮上下文中的点名技能段落；正文仅在显式请求时生效。 */
    fun promptSection(requested: RequestedSkill): String = buildString {
        appendLine("## Requested Skill")
        when (requested) {
            is RequestedSkill.Loaded -> {
                appendLine(
                    "The user explicitly requested skill `${requested.name}` for this turn using a slash command or \$name mention. " +
                        "Its SKILL.md is already loaded below, so do not call `activate_skill` for it. " +
                        "Follow the skill for the user's request in this turn; historical skill activations are context, not a new request.",
                )
                appendLine("<skill_activation>")
                appendLine(requested.activation)
                appendLine("</skill_activation>")
            }
            is RequestedSkill.Unavailable -> appendLine(
                "The user explicitly requested `${requested.name}`, but that skill is not available (disabled, untrusted, or unreadable). " +
                    "Tell the user briefly, then help with the rest of the message without it.",
            )
        }
    }
}
