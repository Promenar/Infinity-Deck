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
 * 流式输出打字感限频与防疲劳控制器。
 * - 仅在前台可见、未开启口袋触摸锁、处于 [GenerationStatus.RECEIVING] 且正文长度真实增长时触发；
 * - 每次触发至少间隔 [minIntervalMs]（默认 52ms，约 16–19Hz）；
 * - 单轮连续输出超过 [maxBurstMs]（默认 15 秒）后自动静默防疲劳，待新一轮流式回复或切换消息时重置。
 */
internal class ChatStreamingHapticTracker(
    private val minIntervalMs: Long = 52L,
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
    ): StreamHapticPulse? {
        if (!isForeground || touchLocked || status != GenerationStatus.RECEIVING || sessionId == null) {
            if (status != GenerationStatus.RECEIVING || sessionId != lastSessionId) {
                reset(sessionId, messageId, content.length)
            } else {
                lastLength = content.length
            }
            return null
        }

        val length = content.length
        if (sessionId != lastSessionId || messageId != lastMessageId || length < lastLength) {
            // 新会话、新消息或流内容重置：仅记录基线，若首次即含真实输出则在下一增量或当次非空起振。
            val isFreshNonEmpty = sessionId == lastSessionId && messageId != lastMessageId && length > 0
            reset(sessionId, messageId, length)
            if (!isFreshNonEmpty) return null
            burstStartedAtMs = nowMs
            lastPulseAtMs = nowMs
            return pulseKindFor(content, 0, length)
        }

        if (length == lastLength) return null
        val prevLength = lastLength
        lastLength = length

        val burstStart = burstStartedAtMs ?: nowMs.also { burstStartedAtMs = it }
        if (nowMs - burstStart > maxBurstMs) return null

        val lastTick = lastPulseAtMs
        if (lastTick != null && nowMs - lastTick < minIntervalMs) return null

        lastPulseAtMs = nowMs
        return pulseKindFor(content, prevLength, length)
    }

    private fun reset(sessionId: String?, messageId: String?, length: Int) {
        lastSessionId = sessionId
        lastMessageId = messageId
        lastLength = length
        burstStartedAtMs = null
        lastPulseAtMs = null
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
