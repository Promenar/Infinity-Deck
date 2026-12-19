package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.params.LocalReasoningProfile
import com.promenar.infinity.data.model.params.LocalReasoningTemplateKind
import com.promenar.infinity.data.model.params.ReasoningDialect
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.model.params.ReasoningSupport

/** 只读取常见模板中的开关和标签，不执行 GGUF 文件里的 Jinja。 */
object LocalChatTemplateReasoningDetector {
    private val comment = Regex("""\{#[\s\S]*?#\}""")
    private val block = Regex("""\{%([\s\S]*?)%\}|\{\{([\s\S]*?)\}\}""")
    private val enableThinking = Regex("""\benable_thinking\b""")
    private val explicitDefault = Regex("""\benable_thinking\s*\|\s*default\s*\(\s*(true|false)\b""")
    private val undefinedDefaultsToOn = Regex(
        """\benable_thinking\s+is\s+not\s+defined\s+or\s+enable_thinking\b|""" +
            """\benable_thinking\s+is\s+not\s+defined\s*-?%\}\s*\{%-?\s*set\s+enable_thinking\s*=\s*true\b|""" +
            """\btrue\s+if\s+enable_thinking\s+is\s+not\s+defined\s+else\s+enable_thinking\b|""" +
            """\benable_thinking\s+if\s+enable_thinking\s+is\s+defined\s+else\s+true\b|""" +
            """\benable_thinking\s+is\s+defined\s+and\s+enable_thinking\s+(?:is\s+false|==\s*false)\b""",
    )
    private val ifEnabled = Regex(
        """\bif\s+enable_thinking\s*(?:-?%\}|\band\b|==\s*true\b|is\s+true\b|""" +
            """is\s+defined\s+and\s+enable_thinking\s+(?:is\s+true|==\s*true)\b)""",
    )
    private val generationGuard = Regex("""(?s)if\s+add_generation_prompt\b(?:\s+and\b.*)?""")
    private val emittedThinkTag = Regex("""(?:^|\+)\s*['"][^'"]*<think>""")
    private val gemma4 = Regex("""gemma[-_]?4""")
    private val qwen = Regex("""qwen[-_]?[34]""")
    private val qwenNonThinking = Regex("""[-_](instruct|coder)(?:\b|_)""")
    private val fixedFamily = Regex("""deepseek[-_]?r1|\bqwq\b|qwen[-_]?[34].*[-_]thinking\b""")
    private val hybridFamily = Regex("""glm[-_]?(?:4\.[5-9]|5)|deepseek[-_]?v4""")

    fun detect(chatTemplate: String?, architecture: String = "", modelName: String = ""): LocalReasoningProfile {
        val fallback = familyProfile(architecture, modelName)
        val template = chatTemplate?.replace(comment, "").orEmpty()
        val kind = when {
            "<|think|>" in template || "<|channel>thought" in template -> LocalReasoningTemplateKind.GEMMA4_CHANNEL
            "<think>" in template -> LocalReasoningTemplateKind.THINK_TAG
            else -> fallback.templateKind
        }
        if (enableThinking.containsMatchIn(template)) {
            val defaultValue = explicitDefault.find(template)?.groupValues?.get(1)
            val defaultEnabled = when {
                defaultValue != null -> defaultValue == "true"
                undefinedDefaultsToOn.containsMatchIn(template) -> true
                ifEnabled.containsMatchIn(template) -> false
                else -> fallback.thinksByDefault
            }
            return toggle(defaultEnabled, kind)
        }
        if ("<think>" in template && emitsFixedThinkTag(template)) {
            return LocalReasoningProfile(null, true, LocalReasoningTemplateKind.THINK_TAG)
        }
        return fallback
    }

    private fun familyProfile(architecture: String, modelName: String): LocalReasoningProfile {
        val name = modelName.lowercase()
        val identity = "${architecture.lowercase()} $name"
        return when {
            gemma4.containsMatchIn(identity) -> toggle(false, LocalReasoningTemplateKind.GEMMA4_CHANNEL)
            fixedFamily.containsMatchIn(name) -> LocalReasoningProfile(null, true, LocalReasoningTemplateKind.THINK_TAG)
            qwen.containsMatchIn(identity) && !qwenNonThinking.containsMatchIn(name) ->
                toggle(true, LocalReasoningTemplateKind.THINK_TAG)
            hybridFamily.containsMatchIn(identity) -> toggle(true, LocalReasoningTemplateKind.THINK_TAG)
            else -> LocalReasoningProfile(null, false)
        }
    }

    private fun toggle(defaultEnabled: Boolean, kind: LocalReasoningTemplateKind) = LocalReasoningProfile(
        support = ReasoningSupport(
            ReasoningDialect.LOCAL_TEMPLATE, emptyList(), canDisable = true,
            defaultEffort = if (defaultEnabled) ReasoningEffort.HIGH else ReasoningEffort.NONE,
        ),
        thinksByDefault = defaultEnabled,
        templateKind = kind,
    )

    private fun emitsFixedThinkTag(template: String): Boolean {
        val guards = mutableListOf<Boolean>()
        var end = 0
        for (match in block.findAll(template)) {
            if (guards.all { it } && "<think>" in template.substring(end, match.range.first)) return true
            end = match.range.last + 1
            val expression = match.groupValues[2].trim().trim('-').trim()
            if (guards.all { it } && emittedThinkTag.containsMatchIn(expression)) return true
            val statement = match.groupValues[1].trim().trim('-').trim()
            when (statement.takeWhile { !it.isWhitespace() }) {
                "if" -> guards.add(generationGuard.matches(statement))
                "for", "macro", "filter", "block" -> guards.add(false)
                "else", "elif" -> if (guards.isNotEmpty()) guards[guards.lastIndex] = false
                "endif", "endfor", "endmacro", "endfilter", "endblock" -> if (guards.isNotEmpty()) guards.removeAt(guards.lastIndex)
            }
        }
        return guards.all { it } && "<think>" in template.substring(end)
    }
}
