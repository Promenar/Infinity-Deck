package com.promenar.infinity.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.ChatStreamScrollMode
import com.promenar.infinity.ui.theme.InfinityTheme
import org.junit.jupiter.api.Test

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class ChatTurnAnchorScrollTest {
    private val historyMessages: List<Message> = (0 until 12).flatMap { turn ->
        listOf(
            Message(
                id = "hist-u-$turn",
                role = MessageRole.USER,
                content = "历史提问第 $turn 轮：请帮我回顾之前讨论的上下文细节。",
                createdAt = 1_000L + turn * 200L,
            ),
            Message(
                id = "hist-a-$turn",
                role = MessageRole.ASSISTANT,
                content = "历史回复第 $turn 轮：" + "这是一段用于撑满视口的历史正文内容。".repeat(8),
                createdAt = 1_000L + turn * 200L + 100L,
            ),
        )
    }

    @Test
    fun `纯对话模式分步插入用户与助手消息时新消息必须置顶展开而不沉入浮岛下方且超出一屏后停在起点并显示回底按钮`() {
        val harness = createChatScene(
            turnTopAnchorEnabled = true,
            streamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
        )
        harness.scene.use { scene ->
            harness.stepFrames(20)
            val composer = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot
            assertThat(composer.top).isGreaterThan(500f)

            val promptText = "PURE_CHAT_NEW_PROMPT_9001"
            val firstReplyChunk = "PURE_CHAT_FIRST_CHUNK_9001"
            harness.sendSequentially(promptText = promptText, initialAssistantText = firstReplyChunk)

            val userBounds = harness.findNodeByText(promptText)?.boundsInRoot
            val assistantBounds = harness.findNodeByText(firstReplyChunk)?.boundsInRoot
            val composerAfter = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot

            assertThat(userBounds).isNotNull()
            assertThat(assistantBounds).isNotNull()
            // 提问气泡必须真正推至顶部区域，绝不能停在底部或沉到输入框浮岛下面。
            assertThat(userBounds!!.top).isLessThan(200f)
            assertThat(userBounds.bottom).isLessThan(composerAfter.top)
            assertThat(assistantBounds!!.bottom).isLessThan(composerAfter.top)
            // 短回复未超一屏，不误弹回底按钮。
            assertThat(harness.findNodeByTag("chat_scroll_bottom")).isNull()

            // 流式输出增长超出一屏后，纯对话模式保持停在阅读起点，且立即出现回底按钮。
            val longBody = buildString {
                append(firstReplyChunk)
                repeat(32) { i ->
                    append("\n\n第 ${i + 1} 段：持续流式输出的长回复内容，用于验证纯对话模式在超出一屏后保持停在阅读起点且浮现回底按钮。")
                }
            }
            harness.updateLatestAssistant(longBody, true)
            harness.stepUntil(maxFrames = 120) {
                harness.findNodeByTag("chat_scroll_bottom") != null
            }

            val userBoundsDuringStream = harness.findNodeByText(promptText)?.boundsInRoot
            assertThat(userBoundsDuringStream).isNotNull()
            assertThat(userBoundsDuringStream!!.top).isLessThan(200f)
            assertThat(harness.findNodeByTag("chat_scroll_bottom")).isNotNull()
        }
    }

    @Test
    fun `智能体模式分步插入消息时首屏内先置顶展开且超出一屏后无缝衔接自动追底`() {
        val harness = createChatScene(
            turnTopAnchorEnabled = true,
            streamScrollMode = ChatStreamScrollMode.FOLLOW_TAIL,
        )
        harness.scene.use { scene ->
            harness.stepFrames(20)

            val promptText = "AGENT_MODE_NEW_PROMPT_9002"
            val firstReplyChunk = "AGENT_MODE_FIRST_CHUNK_9002"
            harness.sendSequentially(promptText = promptText, initialAssistantText = firstReplyChunk)

            val userBounds = harness.findNodeByText(promptText)?.boundsInRoot
            val composerAfter = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot
            assertThat(userBounds).isNotNull()
            // 首屏内同样稳定推至顶部，不被智能体尾随抢跑压回底部。
            assertThat(userBounds!!.top).isLessThan(200f)
            assertThat(userBounds.bottom).isLessThan(composerAfter.top)

            // 超出一屏后自动追底，等流式渐显把尾部标记放出后，校验正文底边紧贴浮岛上方。
            val tailMarker = "AGENT_TAIL_MARKER_9002"
            val longBody = (1..30).joinToString("\n\n") { i ->
                "智能体步骤输出第 $i 段：正在检查仓库构建与状态输出。"
            } + "\n\n$tailMarker"
            harness.updateLatestAssistant(longBody, true)
            harness.stepUntil(maxFrames = 240) {
                harness.findNodeByText(tailMarker) != null
            }
            harness.stepFrames(10)

            val tailNode = harness.findNodeByText(tailMarker)
            val bodyNode = harness.findAllNodesByTag("CHAT_ASSISTANT_BODY").lastOrNull()
            val composerFinal = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot
            assertThat(tailNode).isNotNull()
            assertThat(bodyNode).isNotNull()
            assertThat(bodyNode!!.size.height).isGreaterThan(600)
            assertThat(tailNode!!.boundsInRoot.bottom).isAtMost(composerFinal.top + 2f)
            assertThat(bodyNode.boundsInRoot.bottom).isAtMost(composerFinal.top + 2f)
        }
    }

    @Test
    fun `贴底发送多行长提问导致助手占位落出视口底边时仍保留垫高并顺利置顶`() {
        val harness = createChatScene(
            turnTopAnchorEnabled = true,
            streamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
        )
        harness.scene.use { scene ->
            harness.stepFrames(20)

            val multiLinePrompt = (1..7).joinToString("\n") { idx ->
                "TALL_PROMPT_LINE_$idx：这是一条特意写得多行的用户提问，用于在滚动前把紧跟其后的助手占位挤出视口底边。"
            }
            val firstReplyChunk = "TALL_PROMPT_REPLY_9003"
            harness.sendSequentially(promptText = multiLinePrompt, initialAssistantText = firstReplyChunk)

            val userBounds = harness.findNodeByText("TALL_PROMPT_LINE_1")?.boundsInRoot
            val composerAfter = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot
            assertThat(userBounds).isNotNull()
            assertThat(userBounds!!.top).isLessThan(200f)
            assertThat(userBounds.bottom).isLessThan(composerAfter.top)
        }
    }

    @Test
    fun `关闭新消息置顶展开时纯对话模式分步发送消息仍完整露出在浮岛上方而不沉底`() {
        val harness = createChatScene(
            turnTopAnchorEnabled = false,
            streamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
        )
        harness.scene.use { scene ->
            harness.stepFrames(20)

            val promptText = "NO_ANCHOR_PURE_PROMPT_9004"
            val firstReplyChunk = "NO_ANCHOR_PURE_REPLY_9004"
            harness.sendSequentially(promptText = promptText, initialAssistantText = firstReplyChunk)

            val userBounds = harness.findNodeByText(promptText)?.boundsInRoot
            val assistantBounds = harness.findNodeByText(firstReplyChunk)?.boundsInRoot
            val composerAfter = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot
            assertThat(userBounds).isNotNull()
            assertThat(assistantBounds).isNotNull()
            assertThat(userBounds!!.bottom).isAtMost(composerAfter.top + 2f)
            assertThat(assistantBounds!!.bottom).isAtMost(composerAfter.top + 2f)
        }
    }

    @Test
    fun `重进历史会话与空闲态同步补齐消息保持干净落底且不误触置顶`() {
        val harness = createChatScene(
            turnTopAnchorEnabled = true,
            streamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
        )
        harness.scene.use {
            harness.stepFrames(25)

            val lastUserBounds = harness.findNodeByText("历史提问第 11 轮")?.boundsInRoot
            val lastAssistantBounds = harness.findNodeByText("历史回复第 11 轮")?.boundsInRoot
            val composerBounds = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot
            assertThat(lastUserBounds).isNotNull()
            assertThat(lastAssistantBounds).isNotNull()
            // 历史会话落底，不把旧提问顶到顶栏下方留空白。
            assertThat(lastUserBounds!!.top).isGreaterThan(220f)
            assertThat(lastAssistantBounds!!.bottom).isAtMost(composerBounds.top + 2f)

            // 空闲态远端同步到达新消息（非本地发送、非生成中）：不触发置顶。
            harness.appendIdleSyncedTurn("SYNCED_IDLE_PROMPT_9005", "SYNCED_IDLE_REPLY_9005")
            harness.stepFrames(30)

            val syncedUserBounds = harness.findNodeByText("SYNCED_IDLE_PROMPT_9005")?.boundsInRoot
            assertThat(syncedUserBounds).isNotNull()
            assertThat(syncedUserBounds!!.top).isGreaterThan(220f)
        }
    }

    @Test
    fun `截断重生成确认通过外部顶锚请求触发且替换助手占位时不打断置顶`() {
        val harness = createChatScene(
            turnTopAnchorEnabled = true,
            streamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
        )
        harness.scene.use {
            harness.stepFrames(25)
            // 模拟点击“重新生成”确认截断后：仅留下 hist-u-10 并在 1 帧后插入新助手占位。
            harness.triggerExternalRegenerate(
                targetUserId = "hist-u-10",
                newAssistantText = "REGEN_REPLY_CHUNK_9006",
            )

            val targetUserBounds = harness.findNodeByText("历史提问第 10 轮")?.boundsInRoot
            val regenReplyBounds = harness.findNodeByText("REGEN_REPLY_CHUNK_9006")?.boundsInRoot
            val composerAfter = harness.requireNodeByTag(UiTags.CHAT_COMPOSER).boundsInRoot
            assertThat(targetUserBounds).isNotNull()
            assertThat(regenReplyBounds).isNotNull()
            assertThat(targetUserBounds!!.top).isLessThan(200f)
            assertThat(regenReplyBounds!!.bottom).isLessThan(composerAfter.top)
        }
    }

    private fun createChatScene(
        turnTopAnchorEnabled: Boolean,
        streamScrollMode: ChatStreamScrollMode,
    ): ChatSceneHarness {
        var sessionMessages by mutableStateOf(historyMessages)
        var input by mutableStateOf("")
        var generating by mutableStateOf(false)
        var status by mutableStateOf(GenerationStatus.IDLE)
        var streamingContent by mutableStateOf("")
        var streamingMessageId by mutableStateOf<String?>(null)
        var externalAnchorRequest by mutableStateOf<ChatTurnAnchorRequest?>(null)
        var sendCounter = 0

        val session = Session(
            id = "anchor-test-session",
            agentId = "agent-1",
            title = "顶锚测试",
            modelId = "provider/model",
        )

        val scene = ImageComposeScene(width = 960, height = 800, density = Density(1f)) {
            InfinityTheme(darkTheme = true) {
                ChatScreenContent(
                    state = ChatScreenState(
                        sessionId = session.id,
                        uiState = ChatUiState(
                            session = session.copy(messages = sessionMessages),
                            messages = sessionMessages,
                            isLoading = false,
                            isGenerating = generating,
                            status = status,
                            streamingContent = streamingContent,
                            streamingMessageId = streamingMessageId,
                        ),
                        inputText = input,
                        turnTopAnchorEnabled = turnTopAnchorEnabled,
                        streamScrollMode = streamScrollMode,
                        turnAnchorExternalRequest = externalAnchorRequest,
                    ),
                    actions = ChatScreenActions(
                        onTextChange = { input = it },
                        onSend = { text, _ ->
                            sendCounter++
                            input = ""
                            generating = true
                            status = GenerationStatus.RECEIVING
                            sessionMessages = sessionMessages + Message(
                                id = "user-new-$sendCounter",
                                role = MessageRole.USER,
                                content = text,
                                createdAt = 10_000L + sendCounter * 100L,
                            )
                        },
                    ),
                )
            }
        }

        return ChatSceneHarness(
            scene = scene,
            setInput = { input = it },
            appendAssistantPlaceholder = { text ->
                val msgId = "ai-new-$sendCounter"
                streamingMessageId = msgId
                streamingContent = text
                sessionMessages = sessionMessages + Message(
                    id = msgId,
                    role = MessageRole.ASSISTANT,
                    content = text,
                    parentMessageId = "user-new-$sendCounter",
                    createdAt = 10_000L + sendCounter * 100L + 10L,
                )
            },
            updateLatestAssistant = { text, stillGenerating ->
                val msgId = "ai-new-$sendCounter"
                generating = stillGenerating
                status = if (stillGenerating) GenerationStatus.RECEIVING else GenerationStatus.IDLE
                streamingContent = if (stillGenerating) text else ""
                streamingMessageId = if (stillGenerating) msgId else null
                sessionMessages = sessionMessages.map { msg ->
                    if (msg.id == msgId) msg.copy(content = text) else msg
                }
            },
            appendIdleSyncedTurn = { userText, assistantText ->
                sendCounter++
                sessionMessages = sessionMessages + listOf(
                    Message(
                        id = "sync-u-$sendCounter",
                        role = MessageRole.USER,
                        content = userText,
                        createdAt = 20_000L + sendCounter * 100L,
                    ),
                    Message(
                        id = "sync-a-$sendCounter",
                        role = MessageRole.ASSISTANT,
                        content = assistantText,
                        parentMessageId = "sync-u-$sendCounter",
                        createdAt = 20_000L + sendCounter * 100L + 10L,
                    ),
                )
            },
            beginExternalRegenerate = { targetUserId ->
                sendCounter++
                externalAnchorRequest = ChatTurnAnchorRequest(
                    nonce = (externalAnchorRequest?.nonce ?: 0) + 1,
                    userGroupKey = targetUserId,
                )
                generating = true
                status = GenerationStatus.RECEIVING
            },
            finishExternalRegenerateTruncateAndInsert = { targetUserId, replyText ->
                val userIdx = sessionMessages.indexOfFirst { it.id == targetUserId }
                val kept = if (userIdx >= 0) sessionMessages.take(userIdx + 1) else sessionMessages
                val msgId = "ai-regen-$sendCounter"
                streamingMessageId = msgId
                streamingContent = replyText
                sessionMessages = kept + Message(
                    id = msgId,
                    role = MessageRole.ASSISTANT,
                    content = replyText,
                    parentMessageId = targetUserId,
                    createdAt = 30_000L + sendCounter * 100L,
                )
            },
        )
    }

    private class ChatSceneHarness(
        val scene: ImageComposeScene,
        private val setInput: (String) -> Unit,
        private val appendAssistantPlaceholder: (String) -> Unit,
        val updateLatestAssistant: (String, Boolean) -> Unit,
        val appendIdleSyncedTurn: (String, String) -> Unit,
        private val beginExternalRegenerate: (String) -> Unit,
        private val finishExternalRegenerateTruncateAndInsert: (String, String) -> Unit,
    ) {
        private var nowNanos: Long = 0L

        fun stepFrames(count: Int, stepMillis: Long = 16L) {
            repeat(count) {
                scene.render(nowNanos).close()
                nowNanos += stepMillis * 1_000_000L
            }
        }

        fun stepUntil(maxFrames: Int, stepMillis: Long = 16L, predicate: () -> Boolean) {
            repeat(maxFrames) {
                scene.render(nowNanos).close()
                nowNanos += stepMillis * 1_000_000L
                if (predicate()) return
                Thread.sleep(2L)
            }
        }

        fun findAllNodesByTag(tag: String): List<SemanticsNode> = allNodes().filter {
            it.config.getOrNull(SemanticsProperties.TestTag) == tag
        }

        fun sendSequentially(promptText: String, initialAssistantText: String) {
            setInput(promptText)
            stepFrames(2)
            val sendBtn = requireNodeByTag(UiTags.CHAT_GENERATION_ACTION)
            val onClick = sendBtn.config.getOrNull(SemanticsActions.OnClick)?.action
            checkNotNull(onClick) { "Send button missing OnClick action" }
            onClick()
            // 精确复现真实链路：用户消息先入列表并渲染 1 帧，随后助手占位消息再落入列表。
            stepFrames(1)
            appendAssistantPlaceholder(initialAssistantText)
            stepFrames(40)
        }

        fun triggerExternalRegenerate(targetUserId: String, newAssistantText: String) {
            beginExternalRegenerate(targetUserId)
            stepFrames(1)
            finishExternalRegenerateTruncateAndInsert(targetUserId, newAssistantText)
            stepFrames(40)
        }

        fun findNodeByTag(tag: String): SemanticsNode? = allNodes().firstOrNull {
            it.config.getOrNull(SemanticsProperties.TestTag) == tag
        }

        fun requireNodeByTag(tag: String): SemanticsNode =
            checkNotNull(findNodeByTag(tag)) { "Missing semantics node with tag=$tag" }

        fun findNodeByText(substring: String): SemanticsNode? = allNodes().firstOrNull { node ->
            val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
            texts.any { it.text.contains(substring) }
        }

        private fun allNodes(): List<SemanticsNode> {
            val out = mutableListOf<SemanticsNode>()
            fun visit(node: SemanticsNode) {
                out.add(node)
                node.children.forEach(::visit)
            }
            scene.semanticsOwners.forEach { owner -> visit(owner.rootSemanticsNode) }
            return out
        }
    }
}
