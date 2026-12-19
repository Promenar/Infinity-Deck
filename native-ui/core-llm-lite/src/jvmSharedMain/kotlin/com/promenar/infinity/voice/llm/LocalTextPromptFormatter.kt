package com.promenar.infinity.voice.llm

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** 独立录音应用支持的端侧纯文本提示词模板类型。 */
public enum class LocalPromptTemplateKind {
    CHAT_ML,
    GEMMA4,
    LLAMA3,
}

/** 端侧纯文本对话轮次（无多模态附件与工具调用载荷）。 */
public data class LocalTextMessage(
    val role: String,
    val content: String,
)

/**
 * 流式思维链与控制标记剥离状态机：
 * 实时过滤 `<think>...</think>`、`<thought>...</thought>`、`<|thought|>...<|/thought|>`、
 * `<!-- THINKING_START -->...<!-- THINKING_END -->` 与 Gemma 4 `<|channel>thought...<channel|>`，
 * 兼容任意单字符/跨分片边界切分，并在思考期间维持常数级缓冲内存。
 */
public class StreamingThinkingStripper(
    initiallyInThinking: Boolean = false,
) {
    private sealed interface CloseMatcher {
        data class Literal(val token: String) : CloseMatcher
        data class Pattern(val regex: Regex) : CloseMatcher
    }

    private var activeCloseMatcher: CloseMatcher? =
        if (initiallyInThinking) CloseMatcher.Pattern(XML_THINK_CLOSE_REGEX) else null
    private val pending = StringBuilder()
    private var trimLeadingLineBreak = false

    public val isInsideThinking: Boolean
        get() = activeCloseMatcher != null

    public fun feed(chunk: String): String {
        if (chunk.isEmpty()) return ""
        if (activeCloseMatcher == null && pending.isEmpty() && !trimLeadingLineBreak && '<' !in chunk) {
            return chunk
        }
        pending.append(chunk)
        val out = StringBuilder()
        drain(final = false, out = out)
        return out.toString()
    }

    public fun finish(): String {
        val out = StringBuilder()
        drain(final = true, out = out)
        pending.clear()
        activeCloseMatcher = null
        trimLeadingLineBreak = false
        return out.toString()
    }

    public fun reset(initiallyInThinking: Boolean = false) {
        pending.clear()
        activeCloseMatcher = if (initiallyInThinking) CloseMatcher.Pattern(XML_THINK_CLOSE_REGEX) else null
        trimLeadingLineBreak = false
    }

    private fun drain(final: Boolean, out: StringBuilder) {
        while (pending.isNotEmpty()) {
            if (trimLeadingLineBreak) {
                if (pending[0] == '\r') {
                    if (pending.length == 1 && !final) return
                    pending.deleteCharAt(0)
                    if (pending.isNotEmpty() && pending[0] == '\n') {
                        pending.deleteCharAt(0)
                    }
                    trimLeadingLineBreak = false
                    continue
                }
                if (pending[0] == '\n') {
                    pending.deleteCharAt(0)
                    trimLeadingLineBreak = false
                    continue
                }
                trimLeadingLineBreak = false
            }

            val closeMatcher = activeCloseMatcher
            if (closeMatcher == null) {
                val match = findEarliestTextTag(pending)
                if (match != null) {
                    if (match.startIndex > 0) {
                        out.append(pending, 0, match.startIndex)
                    }
                    pending.delete(0, match.endExclusive)
                    if (match.nextCloseMatcher != null) {
                        activeCloseMatcher = match.nextCloseMatcher
                        if (match.trimInnerLineBreak) {
                            trimLeadingLineBreak = true
                        }
                    }
                    continue
                }
                if (final) {
                    out.append(pending)
                    pending.clear()
                    return
                }
                val holdLen = holdLengthForPossibleOpeningTag(pending)
                val safeLen = pending.length - holdLen
                if (safeLen > 0) {
                    out.append(pending, 0, safeLen)
                    pending.delete(0, safeLen)
                }
                return
            } else {
                val closeHit = findCloseMatch(pending, closeMatcher)
                if (closeHit != null) {
                    pending.delete(0, closeHit.second)
                    activeCloseMatcher = null
                    trimLeadingLineBreak = true
                    continue
                }
                if (final) {
                    // 未闭合的思考内容绝不降级当成正文输出。
                    pending.clear()
                    return
                }
                val keepFrom = holdStartForPossibleClosingTag(pending)
                if (keepFrom > 0) {
                    pending.delete(0, keepFrom)
                }
                return
            }
        }
    }

    private data class TextTagHit(
        val startIndex: Int,
        val endExclusive: Int,
        val nextCloseMatcher: CloseMatcher?,
        val trimInnerLineBreak: Boolean = false,
    )

    private fun findEarliestTextTag(text: CharSequence): TextTagHit? {
        var best: TextTagHit? = null

        fun consider(candidate: TextTagHit) {
            val current = best
            if (current == null || candidate.startIndex < current.startIndex ||
                (candidate.startIndex == current.startIndex && candidate.endExclusive > current.endExclusive)
            ) {
                best = candidate
            }
        }

        val str = text.toString()

        val gemmaIdx = str.indexOf(GEMMA4_THINK_OPEN)
        if (gemmaIdx >= 0) {
            consider(
                TextTagHit(
                    startIndex = gemmaIdx,
                    endExclusive = gemmaIdx + GEMMA4_THINK_OPEN.length,
                    nextCloseMatcher = CloseMatcher.Literal(GEMMA4_THINK_CLOSE),
                    trimInnerLineBreak = true,
                ),
            )
        }

        val pipeThoughtIdx = str.indexOf(PIPE_THOUGHT_OPEN, ignoreCase = true)
        if (pipeThoughtIdx >= 0) {
            consider(
                TextTagHit(
                    startIndex = pipeThoughtIdx,
                    endExclusive = pipeThoughtIdx + PIPE_THOUGHT_OPEN.length,
                    nextCloseMatcher = CloseMatcher.Pattern(PIPE_THOUGHT_CLOSE_REGEX),
                ),
            )
        }

        HTML_THINK_OPEN_REGEX.find(str)?.let { m ->
            consider(
                TextTagHit(
                    startIndex = m.range.first,
                    endExclusive = m.range.last + 1,
                    nextCloseMatcher = CloseMatcher.Pattern(HTML_THINK_CLOSE_REGEX),
                ),
            )
        }

        XML_THINK_OPEN_REGEX.find(str)?.let { m ->
            val selfClosing = m.value.trimEnd().endsWith("/>")
            consider(
                TextTagHit(
                    startIndex = m.range.first,
                    endExclusive = m.range.last + 1,
                    nextCloseMatcher = if (selfClosing) null else CloseMatcher.Pattern(XML_THINK_CLOSE_REGEX),
                ),
            )
        }

        XML_THOUGHT_OPEN_REGEX.find(str)?.let { m ->
            val selfClosing = m.value.trimEnd().endsWith("/>")
            consider(
                TextTagHit(
                    startIndex = m.range.first,
                    endExclusive = m.range.last + 1,
                    nextCloseMatcher = if (selfClosing) null else CloseMatcher.Pattern(XML_THOUGHT_CLOSE_REGEX),
                ),
            )
        }

        for (control in STANDALONE_CONTROL_TOKENS) {
            val idx = str.indexOf(control, ignoreCase = true)
            if (idx >= 0) {
                consider(
                    TextTagHit(
                        startIndex = idx,
                        endExclusive = idx + control.length,
                        nextCloseMatcher = null,
                    ),
                )
            }
        }

        return best
    }

    private fun findCloseMatch(text: CharSequence, matcher: CloseMatcher): Pair<Int, Int>? = when (matcher) {
        is CloseMatcher.Literal -> {
            val idx = text.indexOf(matcher.token)
            if (idx >= 0) idx to (idx + matcher.token.length) else null
        }
        is CloseMatcher.Pattern -> {
            matcher.regex.find(text)?.let { it.range.first to (it.range.last + 1) }
        }
    }

    private fun holdLengthForPossibleOpeningTag(text: CharSequence): Int {
        val searchStart = maxOf(0, text.length - MAX_TAG_HOLD_CHARS)
        for (i in searchStart until text.length) {
            if (text[i] != '<') continue
            val tail = text.subSequence(i, text.length).toString()
            if (couldBeIncompleteOpeningOrControlTag(tail)) {
                return text.length - i
            }
        }
        return 0
    }

    private fun couldBeIncompleteOpeningOrControlTag(tail: String): Boolean {
        if (tail.length == 1) return true // 单个 '<'
        if (FIXED_WATCH_TAGS.any { tag -> tag.length > tail.length && tag.startsWith(tail, ignoreCase = true) }) {
            return true
        }
        if ('>' !in tail && tail.length <= MAX_TAG_HOLD_CHARS) {
            val lower = tail.lowercase()
            if (lower.startsWith("<think ") || lower.startsWith("<think\t") || lower.startsWith("<think/") ||
                lower.startsWith("<thought ") || lower.startsWith("<thought\t") || lower.startsWith("<thought/")
            ) {
                return true
            }
            if ("<!".startsWith(lower) || "<!--".startsWith(lower) || lower.startsWith("<!--")) {
                val afterComment = lower.removePrefix("<!--").trimStart()
                if (afterComment.isEmpty() ||
                    "thinking_start".startsWith(afterComment) ||
                    afterComment.startsWith("thinking_start")
                ) {
                    return true
                }
            }
        }
        return false
    }

    private fun holdStartForPossibleClosingTag(text: CharSequence): Int {
        val searchStart = maxOf(0, text.length - MAX_TAG_HOLD_CHARS)
        for (i in searchStart until text.length) {
            if (text[i] == '<') return i
        }
        return text.length
    }

    internal companion object {
        internal const val GEMMA4_THINK_OPEN = "<|channel>thought"
        internal const val GEMMA4_THINK_CLOSE = "<channel|>"
        internal const val GEMMA4_THINK_SWITCH = "<|think|>"
        internal const val PIPE_THOUGHT_OPEN = "<|thought|>"
        internal const val PIPE_THOUGHT_CLOSE = "<|/thought|>"

        private const val MAX_TAG_HOLD_CHARS = 36

        internal val XML_THINK_OPEN_REGEX = Regex("<think(?:\\s[^>]*|/)?>", RegexOption.IGNORE_CASE)
        internal val XML_THINK_CLOSE_REGEX = Regex("</think/?\\s*>", RegexOption.IGNORE_CASE)
        internal val XML_THOUGHT_OPEN_REGEX = Regex("<thought(?:\\s[^>]*|/)?>", RegexOption.IGNORE_CASE)
        internal val XML_THOUGHT_CLOSE_REGEX = Regex("</thought/?\\s*>", RegexOption.IGNORE_CASE)
        internal val PIPE_THOUGHT_CLOSE_REGEX = Regex("<\\|/thought\\|>", RegexOption.IGNORE_CASE)
        internal val HTML_THINK_OPEN_REGEX = Regex("<!--\\s*thinking_start\\s*-->", RegexOption.IGNORE_CASE)
        internal val HTML_THINK_CLOSE_REGEX = Regex("<!--\\s*thinking_end\\s*-->", RegexOption.IGNORE_CASE)

        internal val STANDALONE_CONTROL_TOKENS = listOf(
            GEMMA4_THINK_SWITCH,
            "<|end_of_thinking|>",
            "< | end__of__thinking | >",
            "<|endofthinking|>",
            "<|im_end|>",
            "<|eot_id|>",
            "<turn|>",
        )

        private val FIXED_WATCH_TAGS = listOf(
            "<think>",
            "<thought>",
            GEMMA4_THINK_OPEN,
            PIPE_THOUGHT_OPEN,
        ) + STANDALONE_CONTROL_TOKENS
    }
}

/**
 * 端侧 `LocalInferenceEngine` 纯文本提示词构造与思维链清洗器（零视觉标记、零工具注入）。
 * 覆盖 ChatML（Qwen / DeepSeek / GLM）、Gemma 4（`<|turn>` + `<|channel>thought...<channel|>`）与 Llama 3。
 */
public object LocalTextPromptFormatter {
    private val jinjaCommentRegex = Regex("""\{#[\s\S]*?#\}""")
    private val gemma4NameRegex = Regex("""gemma[-_]?4""", RegexOption.IGNORE_CASE)
    private val llama3NameRegex = Regex("""llama[-_]?3""", RegexOption.IGNORE_CASE)
    private val thinkCapableChatMlNameRegex = Regex(
        """qwen[-_]?[34]|deepseek[-_]?(?:r1|v4)|\bqwq\b|glm[-_]?(?:4\.[5-9]|5)""",
        RegexOption.IGNORE_CASE,
    )
    private val nonThinkingQwenSuffixRegex = Regex("""[-_](?:instruct|coder)(?:\b|[-_])""", RegexOption.IGNORE_CASE)

    private val orphanCloseRegex = Regex(
        """</think/?\s*>|</thought/?\s*>|<\|\s*/thought\s*\|>|<channel\|>|<!--\s*thinking_end\s*-->""",
        RegexOption.IGNORE_CASE,
    )
    private val anyOpenRegex = Regex(
        """<think(?:\s[^>]*|/)?>|<thought(?:\s[^>]*|/)?>|<\|thought\|>|<\|channel>thought|<!--\s*thinking_start\s*-->""",
        RegexOption.IGNORE_CASE,
    )

    /** 依据可选 GGUF `chat_template` 元数据与模型名自动判定模板家族。 */
    public fun detectTemplateKind(
        modelName: String,
        ggufChatTemplate: String? = null,
    ): LocalPromptTemplateKind {
        val cleanedTemplate = ggufChatTemplate?.replace(jinjaCommentRegex, "").orEmpty()
        if (cleanedTemplate.isNotBlank()) {
            when {
                "<|turn>" in cleanedTemplate ||
                    StreamingThinkingStripper.GEMMA4_THINK_OPEN in cleanedTemplate ||
                    StreamingThinkingStripper.GEMMA4_THINK_SWITCH in cleanedTemplate ->
                    return LocalPromptTemplateKind.GEMMA4
                "<|start_header_id|>" in cleanedTemplate || "<|begin_of_text|>" in cleanedTemplate ->
                    return LocalPromptTemplateKind.LLAMA3
                "<|im_start|>" in cleanedTemplate ->
                    return LocalPromptTemplateKind.CHAT_ML
            }
        }
        return when {
            gemma4NameRegex.containsMatchIn(modelName) -> LocalPromptTemplateKind.GEMMA4
            llama3NameRegex.containsMatchIn(modelName) -> LocalPromptTemplateKind.LLAMA3
            else -> LocalPromptTemplateKind.CHAT_ML
        }
    }

    /** 判断 ChatML 模型关闭思考时是否应预填 `<think>\n</think>\n` 空思考块以抑制长思维链。 */
    public fun supportsThinkTagPrefill(
        modelName: String,
        ggufChatTemplate: String? = null,
    ): Boolean {
        val cleanedTemplate = ggufChatTemplate?.replace(jinjaCommentRegex, "").orEmpty()
        if ("<think>" in cleanedTemplate || "enable_thinking" in cleanedTemplate) {
            return true
        }
        if (!thinkCapableChatMlNameRegex.containsMatchIn(modelName)) return false
        val isNonThinkingQwen = modelName.contains("qwen", ignoreCase = true) &&
            nonThinkingQwenSuffixRegex.containsMatchIn(modelName)
        return !isNonThinkingQwen
    }

    /** 构造录音整理/热词提取所需的单轮纯文本提示词。 */
    public fun format(
        systemInstruction: String,
        userPrompt: String,
        modelName: String = "",
        ggufChatTemplate: String? = null,
        templateKind: LocalPromptTemplateKind = detectTemplateKind(modelName, ggufChatTemplate),
        enableThinking: Boolean = false,
        assistantPrefix: String = "",
        suppressThinkPrefill: Boolean? = null,
    ): String {
        val messages = buildList {
            if (systemInstruction.isNotBlank()) {
                add(LocalTextMessage(role = "system", content = systemInstruction))
            }
            add(LocalTextMessage(role = "user", content = userPrompt))
        }
        return formatMessages(
            messages = messages,
            modelName = modelName,
            ggufChatTemplate = ggufChatTemplate,
            templateKind = templateKind,
            enableThinking = enableThinking,
            assistantPrefix = assistantPrefix,
            suppressThinkPrefill = suppressThinkPrefill,
        )
    }

    /** 构造多轮纯文本提示词（支持 ChatML / Gemma 4 / Llama 3）。 */
    public fun formatMessages(
        messages: List<LocalTextMessage>,
        modelName: String = "",
        ggufChatTemplate: String? = null,
        templateKind: LocalPromptTemplateKind = detectTemplateKind(modelName, ggufChatTemplate),
        enableThinking: Boolean = false,
        assistantPrefix: String = "",
        suppressThinkPrefill: Boolean? = null,
    ): String {
        val base = when (templateKind) {
            LocalPromptTemplateKind.CHAT_ML -> {
                val shouldPrefillEmptyThink = !enableThinking &&
                    (suppressThinkPrefill ?: supportsThinkTagPrefill(modelName, ggufChatTemplate))
                formatChatMl(messages, shouldPrefillEmptyThink)
            }
            LocalPromptTemplateKind.GEMMA4 -> formatGemma4(messages, enableThinking)
            LocalPromptTemplateKind.LLAMA3 -> formatLlama3(messages)
        }
        return base + assistantPrefix
    }

    private fun formatChatMl(
        messages: List<LocalTextMessage>,
        prefillEmptyThinkBlock: Boolean,
    ): String = buildString {
        for (msg in messages) {
            val role = normalizeChatMlRole(msg.role)
            if (role == "system" && msg.content.isBlank()) continue
            append("<|im_start|>").append(role).append('\n')
            append(msg.content).append("<|im_end|>\n")
        }
        append("<|im_start|>assistant\n")
        if (prefillEmptyThinkBlock) {
            append("<think>\n</think>\n")
        }
    }

    private fun formatGemma4(
        messages: List<LocalTextMessage>,
        enableThinking: Boolean,
    ): String = buildString {
        append("<bos>")
        val firstSystem = messages.firstOrNull()?.takeIf {
            it.role.equals("system", ignoreCase = true) || it.role.equals("developer", ignoreCase = true)
        }
        val systemText = firstSystem?.content?.trimStart()
            ?.removePrefix(StreamingThinkingStripper.GEMMA4_THINK_SWITCH)
            ?.trimStart()
            .orEmpty()

        if (systemText.isNotEmpty() || enableThinking) {
            append("<|turn>system\n")
            if (enableThinking) {
                append(StreamingThinkingStripper.GEMMA4_THINK_SWITCH).append('\n')
            }
            if (systemText.isNotEmpty()) {
                append(systemText)
            }
            append("<turn|>\n")
        }

        val remaining = if (firstSystem != null) messages.drop(1) else messages
        for (msg in remaining) {
            val role = when (msg.role.lowercase()) {
                "assistant", "model" -> "model"
                "system", "developer" -> "system"
                else -> "user"
            }
            append("<|turn>").append(role).append('\n')
            append(msg.content).append("<turn|>\n")
        }
        append("<|turn>model\n")
        if (!enableThinking) {
            append(StreamingThinkingStripper.GEMMA4_THINK_OPEN)
                .append('\n')
                .append(StreamingThinkingStripper.GEMMA4_THINK_CLOSE)
        }
    }

    private fun formatLlama3(messages: List<LocalTextMessage>): String = buildString {
        append("<|begin_of_text|>")
        for (msg in messages) {
            val role = normalizeChatMlRole(msg.role)
            if (role == "system" && msg.content.isBlank()) continue
            append("<|start_header_id|>").append(role).append("<|end_header_id|>\n\n")
            append(msg.content).append("<|eot_id|>")
        }
        append("<|start_header_id|>assistant<|end_header_id|>\n\n")
    }

    private fun normalizeChatMlRole(rawRole: String): String = when (rawRole.trim().lowercase()) {
        "system", "developer" -> "system"
        "assistant", "model" -> "assistant"
        else -> "user"
    }

    /**
     * 批量剥离完整输出中的思考标签、Gemma 4 思考通道及孤立闭合前导思考块。
     * 未闭合的思考片段不作为正文返回。
     */
    public fun stripThinking(raw: String): String {
        if (raw.isEmpty()) return ""
        var remaining = stripLeadingOrphanClosedThoughts(raw)
        val stripper = StreamingThinkingStripper()
        val body = stripper.feed(remaining) + stripper.finish()
        remaining = stripLeadingOrphanClosedThoughts(body)
        if (remaining !== body) {
            val secondPass = StreamingThinkingStripper()
            return (secondPass.feed(remaining) + secondPass.finish()).trim()
        }
        return body.trim()
    }

    public fun createStreamingStripper(initiallyInThinking: Boolean = false): StreamingThinkingStripper =
        StreamingThinkingStripper(initiallyInThinking = initiallyInThinking)

    /** 将端侧 `LocalInferenceEngine.generate` 的原始 Token 流转换为已剥离思维链的纯正文流。 */
    public fun Flow<String>.stripThinkingStream(initiallyInThinking: Boolean = false): Flow<String> = flow {
        val stripper = StreamingThinkingStripper(initiallyInThinking = initiallyInThinking)
        collect { token ->
            val clean = stripper.feed(token)
            if (clean.isNotEmpty()) emit(clean)
        }
        val tail = stripper.finish()
        if (tail.isNotEmpty()) emit(tail)
    }

    /** 处理模板已预填开标签、模型输出仅携带孤立闭合标签（如 `...</think>正文` 或 `...<channel|>正文`）的情形。 */
    private fun stripLeadingOrphanClosedThoughts(input: String): String {
        var current = input
        while (current.isNotEmpty()) {
            val closeMatch = orphanCloseRegex.find(current) ?: break
            val openMatch = anyOpenRegex.find(current)
            if (openMatch == null || closeMatch.range.first < openMatch.range.first) {
                current = current.substring(closeMatch.range.last + 1)
            } else {
                break
            }
        }
        return current
    }
}
