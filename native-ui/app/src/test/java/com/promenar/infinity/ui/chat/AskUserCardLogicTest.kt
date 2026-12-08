package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.domain.ask.AskUserOption
import com.promenar.infinity.domain.ask.AskUserQuestion
import com.promenar.infinity.domain.ask.AskUserRequest
import org.junit.Test

class AskUserCardLogicTest {
    private val single = AskUserQuestion("框架", "用哪个测试框架？", options = listOf(AskUserOption("JUnit 5（推荐）"), AskUserOption("JUnit 4"), AskUserOption("跟随现有")))
    private val multi = AskUserQuestion("范围", "分支可以做哪些事？", multiSelect = true, options = listOf(AskUserOption("写失败用例"), AskUserOption("加临时桩"), AskUserOption("回报后等待")))
    private val third = AskUserQuestion("命名", "测试类怎么命名？", options = listOf(AskUserOption("FooTest"), AskUserOption("FooSpec")))
    private val request = AskUserRequest(listOf(single, multi, third))

    @Test fun `单选替换且与自定义互斥，多选独立切换并允许与自定义共存`() {
        val singlePreset = askUserTogglePreset(single, AskUserQuestionDraft(selected = setOf(0)), 2)
        assertThat(singlePreset.selected).containsExactly(2)
        assertThat(singlePreset.customSelected).isFalse()

        // 单选切到「其他」时清空预设；切回预设时关闭自定义选中态，原文本保留在草稿但不进入提交。
        val singleCustom = askUserToggleCustom(single, singlePreset)
        assertThat(singleCustom.selected).isEmpty()
        assertThat(singleCustom.customSelected).isTrue()
        val singleCustomTyped = askUserUpdateCustomText(singleCustom, "  只改核心模块\n不改对账 ")
        val backToPreset = askUserTogglePreset(single, singleCustomTyped, 1)
        assertThat(backToPreset.selected).containsExactly(1)
        assertThat(backToPreset.customSelected).isFalse()

        // 多选预设勾选与「其他」互相独立。
        val multiPicked = askUserTogglePreset(multi, AskUserQuestionDraft(selected = setOf(0)), 2)
        assertThat(multiPicked.selected).containsExactly(0, 2)
        val multiWithCustom = askUserUpdateCustomText(askUserToggleCustom(multi, multiPicked), "上线前复核")
        assertThat(multiWithCustom.selected).containsExactly(0, 2)
        assertThat(multiWithCustom.customSelected).isTrue()
        val multiUncheckedPreset = askUserTogglePreset(multi, multiWithCustom, 0)
        assertThat(multiUncheckedPreset.selected).containsExactly(2)
        assertThat(multiUncheckedPreset.customSelected).isTrue()
        val multiUncheckedCustom = askUserToggleCustom(multi, multiUncheckedPreset)
        assertThat(multiUncheckedCustom.selected).containsExactly(2)
        assertThat(multiUncheckedCustom.customSelected).isFalse()
    }

    @Test fun `每题至少有效作答才算答完，空白自定义不算已答`() {
        val d0 = AskUserQuestionDraft(selected = setOf(0))
        val d1 = AskUserQuestionDraft(selected = setOf(1))
        val blankCustom = AskUserQuestionDraft(customSelected = true, customText = "  \n\t ")
        val validCustom = AskUserQuestionDraft(customSelected = true, customText = "按模块分批迁移")

        assertThat(askUserQuestionAnswered(blankCustom)).isFalse()
        assertThat(askUserQuestionAnswered(validCustom)).isTrue()

        assertThat(askUserIsComplete(request, listOf(d0, AskUserQuestionDraft(), d1))).isFalse()
        assertThat(askUserIsComplete(request, listOf(d0, blankCustom, d1))).isFalse()
        assertThat(askUserIsComplete(request, listOf(d0, validCustom, d1))).isTrue()
        assertThat(askUserIsComplete(request, listOf(d0, d1, d1))).isTrue()
        assertThat(askUserIsComplete(request, listOf(d0))).isFalse()
    }

    @Test fun `自定义回答按 Unicode 码点校验 1000 与 1001 边界，超限时多选即使已选预设也阻止提交`() {
        // 使用代理对汉字（每个占 2 个 UTF-16 Char、1 个 Unicode 码点）验证按码点而非 length 计数。
        val extIdeograph = "\uD840\uDC00"
        val exact1000 = extIdeograph.repeat(1_000)
        val over1001 = extIdeograph.repeat(1_001)
        assertThat(exact1000.length).isEqualTo(2_000)
        assertThat(askUserCustomCodePoints(exact1000)).isEqualTo(1_000)
        assertThat(askUserCustomCodePoints(over1001)).isEqualTo(1_001)

        val d0 = AskUserQuestionDraft(customSelected = true, customText = exact1000)
        val d1Exact = AskUserQuestionDraft(selected = setOf(0), customSelected = true, customText = exact1000)
        val d1Over = AskUserQuestionDraft(selected = setOf(0), customSelected = true, customText = over1001)
        val d2 = AskUserQuestionDraft(selected = setOf(1))

        assertThat(d0.isCustomOverLimit()).isFalse()
        assertThat(askUserIsComplete(request, listOf(d0, d1Exact, d2))).isTrue()

        // 多选勾选了预设与「其他」且「其他」超 1000 码点：必须阻止提交。
        assertThat(d1Over.isCustomOverLimit()).isTrue()
        assertThat(askUserQuestionAnswered(d1Over)).isFalse()
        assertThat(askUserIsComplete(request, listOf(d0, d1Over, d2))).isFalse()

        // 取消勾选「其他」后忽略未勾选的超长草稿，允许仅凭预设提交。
        val d1CustomOff = d1Over.copy(customSelected = false)
        assertThat(d1CustomOff.isCustomOverLimit()).isFalse()
        assertThat(askUserIsComplete(request, listOf(d0, d1CustomOff, d2))).isTrue()
    }

    @Test fun `下一道未答题先找后面再回头，空白或超长自定义仍视为未答，都答完为空`() {
        val preset = AskUserQuestionDraft(selected = setOf(0))
        val customOk = AskUserQuestionDraft(customSelected = true, customText = "手写回答")
        val customBlank = AskUserQuestionDraft(customSelected = true, customText = "   ")
        val customOver = AskUserQuestionDraft(selected = setOf(0), customSelected = true, customText = "a".repeat(1_001))

        assertThat(askUserNextUnanswered(request, listOf(preset, AskUserQuestionDraft(), AskUserQuestionDraft()), 0)).isEqualTo(1)
        assertThat(askUserNextUnanswered(request, listOf(customBlank, preset, preset), 2)).isEqualTo(0)
        assertThat(askUserNextUnanswered(request, listOf(customOk, customOver, preset), 0)).isEqualTo(1)
        assertThat(askUserNextUnanswered(request, listOf(customOk, preset, preset), 0)).isNull()
    }

    @Test fun `回答按 header 归档预设与逐题自定义，保留原顺序及空白换行，忽略未勾选草稿`() {
        val drafts = listOf(
            // 单选切回预设：保留的 customText 不得进入 customAnswers。
            AskUserQuestionDraft(selected = setOf(0), customSelected = false, customText = "已放弃的草稿"),
            // 多选预设与自定义共存：预设按选项原顺序，自定义原文保留空格与换行。
            AskUserQuestionDraft(selected = setOf(2, 0), customSelected = true, customText = " 保留前后空格\n第二行说明 "),
            // 单选仅自定义回答。
            AskUserQuestionDraft(selected = emptySet(), customSelected = true, customText = "按功能域命名"),
        )
        val answer = askUserAnswerOf(request, drafts)
        assertThat(answer.answers).containsExactly(
            "框架", listOf("JUnit 5（推荐）"),
            "范围", listOf("写失败用例", "回报后等待"),
        )
        assertThat(answer.customAnswers).containsExactly(
            "范围", " 保留前后空格\n第二行说明 ",
            "命名", "按功能域命名",
        )
        assertThat(answer.other).isNull()
        assertThat(answer.skipped).isFalse()
    }

    @Test fun `草稿持久化编解码无损还原多选索引与含逗号换行文本`() {
        val drafts = listOf(
            AskUserQuestionDraft(selected = setOf(2, 0), customSelected = true, customText = "含,逗号\n与 空格 "),
            AskUserQuestionDraft(selected = emptySet(), customSelected = false, customText = ""),
            AskUserQuestionDraft(selected = setOf(1), customSelected = false, customText = "未勾选草稿"),
        )
        val restored = decodeAskUserDrafts(encodeAskUserDrafts(drafts))
        assertThat(restored).isEqualTo(drafts)
    }

    @Test fun `已答摘要格式化覆盖纯预设、纯自定义与共存态`() {
        val combine = { p: String, c: String -> "$p；补充：$c" }
        assertThat(askUserAnsweredValue(listOf("JUnit 5"), null, "、", combine)).isEqualTo("JUnit 5")
        assertThat(askUserAnsweredValue(null, "只改支付模块", "、", combine)).isEqualTo("只改支付模块")
        assertThat(askUserAnsweredValue(listOf("保留兼容", "补单测"), "核对旧记录", "、", combine))
            .isEqualTo("保留兼容、补单测；补充：核对旧记录")
        assertThat(askUserAnsweredValue(emptyList(), "   ", "、", combine)).isNull()
    }

    private val args = """{"questions":[{"header":"框架","question":"用哪个？","options":[{"label":"A"},{"label":"B"}]}]}"""
    private fun call(id: String = "c1") = ExecutionStep(id = id, type = "tool_call", toolName = "ask_user", toolArgs = args, toolCallId = "call-1")
    private fun result(content: String, type: String = "tool_result") =
        ExecutionStep(id = "res_c1", type = type, toolName = "ask_user", toolCallId = "call-1", content = content)

    @Test fun `已答提问还原为摘要卡并从工具行隐藏`() {
        val steps = listOf(call(), result("""{"answers":{"框架":["B"]}}"""))
        val parsed = askUserSteps(steps)
        assertThat(parsed.hidden).containsExactly("c1", "res_c1")
        assertThat(parsed.answered.single().answer.answers).containsExactly("框架", listOf("B"))
        assertThat(parsed.answered.single().request.questions.single().header).isEqualTo("框架")
    }

    @Test fun `跳过、自由回答与逐题自定义混合回答同样还原`() {
        assertThat(askUserSteps(listOf(call(), result("""{"skipped":true}"""))).answered.single().answer.skipped).isTrue()
        assertThat(askUserSteps(listOf(call(), result("""{"other":"都不要"}"""))).answered.single().answer.other).isEqualTo("都不要")

        val customOnly = askUserSteps(listOf(call(), result("""{"customAnswers":{"框架":"自建轻框架"}}"""))).answered.single().answer
        assertThat(customOnly.answers).isEmpty()
        assertThat(customOnly.customAnswers).containsExactly("框架", "自建轻框架")

        val mixed = askUserSteps(
            listOf(call(), result("""{"answers":{"框架":["A"]},"customAnswers":{"框架":"补齐边界测试"}}""")),
        ).answered.single().answer
        assertThat(mixed.answers).containsExactly("框架", listOf("A"))
        assertThat(mixed.customAnswers).containsExactly("框架", "补齐边界测试")

        // 仅含空白 customAnswers 的畸形回执不误判为已答摘要。
        assertThat(askUserSteps(listOf(call(), result("""{"customAnswers":{"框架":"   "}}"""))).answered).isEmpty()
    }

    @Test fun `待回答的提问隐藏工具行但不出摘要`() {
        val parsed = askUserSteps(listOf(call()))
        assertThat(parsed.hidden).containsExactly("c1")
        assertThat(parsed.answered).isEmpty()
    }

    @Test fun `失败或无法解析的提问保留为工具行`() {
        assertThat(askUserSteps(listOf(call(), result("参数不合法", type = "error"))).hidden).isEmpty()
        assertThat(askUserSteps(listOf(call(), result("not json"))).hidden).isEmpty()
    }

    @Test fun `其它工具不受影响`() {
        val other = ExecutionStep(id = "x", type = "tool_call", toolName = "file_read", toolArgs = "{}", toolCallId = "call-x")
        assertThat(askUserSteps(listOf(other)).hidden).isEmpty()
    }

    @Test fun `提问调用与随后的回答消息补成执行步骤，再换成摘要卡`() {
        val args = """{"questions":[{"header":"框架","question":"用哪个？","options":[{"label":"甲"},{"label":"乙"}]}]}"""
        val assistant = Message(id = "a1", role = MessageRole.ASSISTANT, content = "",
            toolCalls = listOf(ToolCall("call-1", "ask_user", args), ToolCall("call-2", "ask_user", args)))
        val answered = Message(id = "r1", role = MessageRole.TOOL, content = """{"answers":{"框架":["甲"]}}""", toolCallId = "call-1", name = "ask_user")
        val failed = Message(id = "r2", role = MessageRole.TOOL, content = """{"status":"error","error":"ASK_USER_MULTIPLE_CALLS","message":"一次只能提一个问题。"}""", toolCallId = "call-2", name = "ask_user")

        val steps = askUserSyntheticSteps(assistant, listOf(answered, failed))
        assertThat(steps.map { it.type }).containsExactly("tool_call", "tool_result", "tool_call", "error")
        val asks = askUserSteps(steps)
        assertThat(asks.answered.single().answer.answers).containsExactly("框架", listOf("甲"))
        // 失败的那次留作工具行展示错误。
        assertThat(asks.hidden).containsExactly("ask-call-1", "ask-call-1-result")

        // 尚未回答：只有调用步骤，且被隐藏（由提问卡承担）。
        val pending = askUserSyntheticSteps(assistant.copy(toolCalls = assistant.toolCalls!!.take(1)), emptyList())
        assertThat(askUserSteps(pending).hidden).containsExactly("ask-call-1")

        // 已有执行步骤记录的调用不重复补。
        val recorded = assistant.copy(executionSteps = listOf(ExecutionStep("s", "tool_call", toolCallId = "call-1")))
        assertThat(askUserSyntheticSteps(recorded, listOf(answered)).map { it.id }).containsExactly("ask-call-2")
    }

    @Test fun `问答卡状态键与列表项键跨消息唯一隔离，避免短 toolCallId 复用串态`() {
        val key1 = askUserStateKey(sessionId = "s1", assistantMessageId = "m1", toolCallId = "call_1")
        val key2 = askUserStateKey(sessionId = "s1", assistantMessageId = "m2", toolCallId = "call_1")
        assertThat(key1).isNotEqualTo(key2)
        assertThat(askUserListItemKey(key1)).isNotEqualTo(askUserListItemKey(key2))
        assertThat(askUserListItemKey("")).isEqualTo("ask_question")
    }
}
