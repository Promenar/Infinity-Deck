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
    internal const val MAX_INLINE_FILE_LIST = 200
    private const val MAX_SUMMARY_ROOT_FILES = 20
    private const val MAX_SUMMARY_GROUPS = 80
    private const val SPLIT_SUBDIR_THRESHOLD = 50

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
            appendBundledFiles(skill.files, showNoneWhenEmpty = false)
            return@buildString
        }
        appendLine("Read as needed with read_skill_file(path=\"${skill.virtualDir}/<relative-file>\") or file tools.")
        appendBundledFiles(skill.files, showNoneWhenEmpty = true)
        appendLine("Run bundled scripts with shell_exec or python_exec, subject to the execution tool's approval rules.")
        val shellDirectory = if (skill.scope == "user") "\$INFINITY_SKILLS/${skill.name}" else ".agents/skills/${skill.name}"
        appendLine("Script directory in the shell: `$shellDirectory`.")
    }.trimEnd()

    private fun StringBuilder.appendBundledFiles(files: List<String>, showNoneWhenEmpty: Boolean) {
        if (files.isEmpty()) {
            if (showNoneWhenEmpty) appendLine("(none)")
            return
        }
        if (files.size <= MAX_INLINE_FILE_LIST) {
            files.forEach { appendLine("- $it") }
            return
        }
        appendLine("Bundled file inventory summarized (${files.size} files total; inspect subdirectories on demand via file tools or shell):")
        val (nestedFiles, rootFiles) = files.partition { '/' in it }
        rootFiles.take(MAX_SUMMARY_ROOT_FILES).forEach { appendLine("- $it") }
        if (rootFiles.size > MAX_SUMMARY_ROOT_FILES) {
            appendLine("- ... (${rootFiles.size - MAX_SUMMARY_ROOT_FILES} more top-level files)")
        }
        val groups = buildList {
            nestedFiles.groupBy { it.substringBefore('/') }.toSortedMap().forEach { (topDir, dirFiles) ->
                if (dirFiles.size > SPLIT_SUBDIR_THRESHOLD) {
                    val direct = mutableListOf<String>()
                    val bySubdir = linkedMapOf<String, Int>()
                    dirFiles.forEach { path ->
                        val rest = path.substring(topDir.length + 1)
                        val slash = rest.indexOf('/')
                        if (slash < 0) {
                            direct += path
                        } else {
                            val sub = rest.substring(0, slash)
                            bySubdir[sub] = (bySubdir[sub] ?: 0) + 1
                        }
                    }
                    bySubdir.toSortedMap().forEach { (sub, count) -> add("$topDir/$sub/" to count) }
                    if (direct.isNotEmpty()) add("$topDir/ (direct)" to direct.size)
                } else {
                    add("$topDir/" to dirFiles.size)
                }
            }
        }
        groups.take(MAX_SUMMARY_GROUPS).forEach { (label, count) ->
            appendLine("- $label ($count ${if (count == 1) "file" else "files"})")
        }
        if (groups.size > MAX_SUMMARY_GROUPS) {
            val remaining = groups.drop(MAX_SUMMARY_GROUPS)
            appendLine("- ... (${remaining.size} more directories, ${remaining.sumOf { it.second }} files)")
        }
    }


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
