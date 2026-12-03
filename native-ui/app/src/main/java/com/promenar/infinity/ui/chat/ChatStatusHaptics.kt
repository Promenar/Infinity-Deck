package com.promenar.infinity.ui.chat

import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.ui.common.InfinityHapticEvent

/** 聊天页一次状态快照中与状态振动相关的部分。 */
internal data class ChatHapticSnapshot(
    val sessionId: String?,
    val status: GenerationStatus,
    /** 当前待审批请求的身份；没有待审批时为空。 */
    val approvalKey: String?,
)

/** 一个生成任务进入终态时发出一次的结果。 */
internal data class ChatGenerationOutcome(
    val sessionId: String,
    val kind: Kind,
) {
    enum class Kind { COMPLETED, FAILED, CANCELLED }
}

internal fun chatGenerationOutcomeKind(phase: GenerationPhase, handledFailure: Boolean): ChatGenerationOutcome.Kind? =
    when {
        handledFailure || phase == GenerationPhase.FAILED || phase == GenerationPhase.PERSISTENCE_FAILED ->
            ChatGenerationOutcome.Kind.FAILED
        phase == GenerationPhase.COMPLETED -> ChatGenerationOutcome.Kind.COMPLETED
        phase == GenerationPhase.CANCELLED -> ChatGenerationOutcome.Kind.CANCELLED
        else -> null
    }

/**
 * 只在需要你留意的节点给出一次状态振动：出现新的审批请求、批准后运行超过 [minCompletedMs] 的一轮完成、生成失败。
 * 流式输出、工具步骤与你主动停止都不振动；切换会话或首次进入时只记录状态，不补发历史事件。
 *
 * 快照只用于审批提醒与运行计时。终态在状态值上停留可能不足一帧（确认后立即回到空闲），
 * 完成与失败因此只以 [onOutcome] 收到的任务结果为准。
 */
internal class ChatStatusHapticTracker(private val minCompletedMs: Long = 10_000) {
    private var last: ChatHapticSnapshot? = null
    /** 本页看到过当前这一轮在运行或等待审批；进入会话前就已结束的任务不振动。 */
    private var observedRun = false
    private var runningSince: Long? = null

    fun next(snapshot: ChatHapticSnapshot, now: Long): InfinityHapticEvent? {
        val previous = last
        last = snapshot
        if (previous == null || previous.sessionId != snapshot.sessionId) {
            observedRun = snapshot.isRunning || snapshot.approvalKey != null
            runningSince = if (snapshot.isRunning) now else null
            return null
        }
        if (snapshot.approvalKey != null) {
            // 等待审批的时间不计入生成用时，批准后重新计时。
            observedRun = true
            runningSince = null
            return if (snapshot.approvalKey != previous.approvalKey) InfinityHapticEvent.ATTENTION else null
        }
        if (snapshot.isRunning) {
            observedRun = true
            if (!previous.isRunning) runningSince = now
        }
        return null
    }

    fun onOutcome(outcome: ChatGenerationOutcome, now: Long): InfinityHapticEvent? {
        if (outcome.sessionId != last?.sessionId || !observedRun) return null
        val startedAt = runningSince
        observedRun = false
        runningSince = null
        return when (outcome.kind) {
            ChatGenerationOutcome.Kind.FAILED -> InfinityHapticEvent.FAILED
            ChatGenerationOutcome.Kind.COMPLETED ->
                if (startedAt != null && now - startedAt >= minCompletedMs) InfinityHapticEvent.COMPLETED else null
            ChatGenerationOutcome.Kind.CANCELLED -> null
        }
    }
}

private val ChatHapticSnapshot.isRunning: Boolean
    get() = approvalKey == null && (
        status == GenerationStatus.UPLOADING || status == GenerationStatus.THINKING || status == GenerationStatus.RECEIVING
        )

internal fun com.promenar.infinity.data.model.ApprovalRequest.hapticKey(): String =
    identityHash ?: listOfNotNull(assistantMessageId, toolName, args).joinToString("|")

/** 流式输出单次打字微振的力度档位：普通字符轻击，句末标点或换行处微幅加重形成自然节律。 */
internal enum class StreamHapticPulse { SUBTLE, ACCENT }

/**
 * 剥离流式正文里偶发由兼容接口内联输出的标准思考块（`<think>...</think>`，含流式尚未闭合的尾部思考段），
 * 确保思考过程绝不触发流式打字触感，仅对真正呈现给用户的正文与工具链中途进度汇报文本生效。
 */
internal fun extractVisibleStreamingProse(raw: String): String {
    if (raw.isEmpty() || !raw.contains('<')) return raw
    val lower = raw.lowercase()
    var cursor = 0
    var output: StringBuilder? = null
    while (cursor < raw.length) {
        val openStart = lower.indexOf("<think", startIndex = cursor)
        if (openStart < 0) {
            output?.append(raw, cursor, raw.length)
            break
        }
        val openEnd = raw.indexOf('>', startIndex = openStart + 6)
        if (openEnd < 0) {
            // 正在流式输出半截 `<think` 标签，先暂停视作未完成标记。
            val builder = output ?: StringBuilder(raw.length).also { output = it }
            builder.append(raw, cursor, openStart)
            break
        }
        val tagNameEnd = openStart + 6
        val validBoundary = tagNameEnd == openEnd || raw[tagNameEnd].isWhitespace() || raw[tagNameEnd] == '/'
        if (!validBoundary) {
            output?.append(raw, cursor, openEnd + 1)
            cursor = openEnd + 1
            continue
        }
        val builder = output ?: StringBuilder(raw.length).also { output = it }
        builder.append(raw, cursor, openStart)
        val closeStart = lower.indexOf("</think>", startIndex = openEnd + 1)
        if (closeStart < 0) {
            // 未闭合的思考段：直接静默忽略直到 `</think>` 出现。
            break
        }
        cursor = closeStart + "</think>".length
    }
    return output?.toString() ?: raw
}

/**
 * 流式输出打字感限频与防疲劳控制器。
 * - 仅在前台可见、未开启口袋触摸锁、未暂停于工具审批、处于 [GenerationStatus.RECEIVING] 且可见正文/进度汇报文本真实增长时触发；
 * - 思考阶段（`THINKING`）、工具调用执行期（`EXECUTING_TOOLS` → `THINKING`）、内联 `<think>...</think>` 思考块及纯水平空白增量均保持静默；
 * - 每次触发至少间隔 [minIntervalMs]（默认 76ms，约 13Hz，避免与硬件段互踩）；
 * - 单段连续文本输出超过 [maxBurstMs]（默认 15 秒）后自动静默防疲劳，工具调用后开启新一段进度汇报或正文回复时重新计时。
 */
internal class ChatStreamingHapticTracker(
    private val minIntervalMs: Long = 76L,
    private val maxBurstMs: Long = 15_000L,
) {
    private var lastSessionId: String? = null
    private var lastMessageId: String? = null
    private var lastLength: Int = 0
    private var burstStartedAtMs: Long? = null
    private var lastPulseAtMs: Long? = null

    fun onStreamSnapshot(
        sessionId: String?,
        messageId: String?,
        status: GenerationStatus,
        content: String,
        isForeground: Boolean,
        touchLocked: Boolean,
        nowMs: Long,
        approvalPending: Boolean = false,
    ): StreamHapticPulse? {
        val visible = extractVisibleStreamingProse(content)
        if (
            !isForeground ||
            touchLocked ||
            approvalPending ||
            status != GenerationStatus.RECEIVING ||
            sessionId == null
        ) {
            if (status != GenerationStatus.RECEIVING || approvalPending || sessionId != lastSessionId) {
                reset(sessionId, messageId, visible.length)
            } else {
                lastLength = visible.length
            }
            return null
        }

        val length = visible.length
        if (sessionId != lastSessionId || messageId != lastMessageId || length < lastLength) {
            // 新会话、新消息（如工具调用链下一轮进度汇报/终答）或流内容重置：仅记录基线；同会话新一轮且已有可见正文则首帧即可起振。
            val isFreshNonEmpty = sessionId == lastSessionId &&
                messageId != lastMessageId &&
                hasVisibleHapticChars(visible, 0, length)
            reset(sessionId, messageId, length)
            if (!isFreshNonEmpty) return null
            burstStartedAtMs = nowMs
            lastPulseAtMs = nowMs
            return pulseKindFor(visible, 0, length)
        }

        if (length == lastLength) return null
        val prevLength = lastLength
        lastLength = length
        if (!hasVisibleHapticChars(visible, prevLength, length)) return null

        val burstStart = burstStartedAtMs ?: nowMs.also { burstStartedAtMs = it }
        if (nowMs - burstStart > maxBurstMs) return null

        val lastTick = lastPulseAtMs
        if (lastTick != null && nowMs - lastTick < minIntervalMs) return null

        lastPulseAtMs = nowMs
        return pulseKindFor(visible, prevLength, length)
    }

    private fun reset(sessionId: String?, messageId: String?, length: Int) {
        lastSessionId = sessionId
        lastMessageId = messageId
        lastLength = length
        burstStartedAtMs = null
        lastPulseAtMs = null
    }

    private fun hasVisibleHapticChars(content: String, startIndex: Int, endIndex: Int): Boolean {
        val from = startIndex.coerceIn(0, content.length)
        val to = endIndex.coerceIn(from, content.length)
        for (i in from until to) {
            val ch = content[i]
            if (ch == '\n' || !ch.isWhitespace()) return true
        }
        return false
    }

    private fun pulseKindFor(content: String, startIndex: Int, endIndex: Int): StreamHapticPulse {
        val from = startIndex.coerceIn(0, content.length)
        val to = endIndex.coerceIn(from, content.length)
        for (i in from until to) {
            when (content[i]) {
                '\n', '。', '！', '？', '.', '!', '?' -> return StreamHapticPulse.ACCENT
            }
        }
        return StreamHapticPulse.SUBTLE
    }
}
