package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.chat.queue.PanelMessageOrigin

/** 制作面板向会话投递消息的结果，供后续 U5 `ProductionPanelRuntime` 解耦 `ChatViewModel`。 */
enum class ProductionChatSendOutcome {
    STARTED,
    QUEUED,
    IMPORTING,
    APPROVAL_PENDING,
    UNAVAILABLE,
}

/** 制作面板（U5）与会话发送通道之间的薄 2 方法桥接接口。 */
interface ProductionChatBridge {
    /** 投递带制作审核来源标记的消息。 */
    suspend fun sendPanelMessage(
        sessionId: String,
        text: String,
        origin: PanelMessageOrigin,
    ): ProductionChatSendOutcome

    /** 投递不带审核来源的会话提示词。 */
    suspend fun sendSessionPrompt(
        sessionId: String,
        text: String,
    ): ProductionChatSendOutcome
}
