package com.promenar.infinity.ui.chat.manager

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.ask.AskUserAnswer
import com.promenar.infinity.domain.ask.AskUserOption
import com.promenar.infinity.domain.ask.AskUserQuestion
import com.promenar.infinity.domain.ask.AskUserRequest
import org.junit.Test

class AskUserValidationTest {
    private val valid = AskUserRequest(listOf(AskUserQuestion("方案", "选哪个？", options = listOf(AskUserOption("甲"), AskUserOption("乙")))))

    @Test fun `请求限制分别给出错误`() {
        val q = valid.questions.single()
        val invalid = listOf(
            valid.copy(questions = emptyList()),
            valid.copy(questions = List(5) { q.copy(header = "$it") }),
            valid.copy(questions = listOf(q.copy(header = " "))),
            valid.copy(questions = listOf(q.copy(header = "1234567890123"))),
            valid.copy(questions = listOf(q.copy(question = " "))),
            valid.copy(questions = listOf(q.copy(options = listOf(AskUserOption("甲"))))),
            valid.copy(questions = listOf(q.copy(options = List(5) { AskUserOption("$it") }))),
            valid.copy(questions = listOf(q.copy(options = listOf(AskUserOption(" "), AskUserOption("乙"))))),
            valid.copy(questions = listOf(q.copy(options = listOf(AskUserOption("甲"), AskUserOption("甲"))))),
            valid.copy(questions = listOf(q, q)),
        )
        assertThat(AskUserValidation.request(valid)).isNull()
        invalid.forEach { assertThat(AskUserValidation.request(it)).isNotEmpty() }
    }

    @Test fun `回答校验选项单选自由回答和跳过`() {
        val multi = valid.copy(questions = listOf(valid.questions.single().copy(multiSelect = true)))
        assertThat(AskUserValidation.answer(valid, AskUserAnswer(mapOf("方案" to listOf("甲"))))).isNull()
        assertThat(AskUserValidation.answer(multi, AskUserAnswer(mapOf("方案" to listOf("甲", "乙"))))).isNull()
        assertThat(AskUserValidation.answer(valid, AskUserAnswer(other = "自由回答"))).isNull()
        assertThat(AskUserValidation.answer(valid, AskUserAnswer(skipped = true))).isNull()
        listOf(
            AskUserAnswer(mapOf("未知" to listOf("甲"))),
            AskUserAnswer(mapOf("方案" to listOf("未知"))),
            AskUserAnswer(mapOf("方案" to listOf("甲", "乙"))),
            AskUserAnswer(mapOf("方案" to listOf("甲", "甲"))),
            AskUserAnswer(mapOf("方案" to listOf("甲")), skipped = true),
            AskUserAnswer(other = "自由回答", skipped = true),
        ).forEach { assertThat(AskUserValidation.answer(valid, it)).isNotEmpty() }
    }

    @Test fun `逐题自定义须使用原始标题并按单选或多选判断共存`() {
        val custom = AskUserAnswer(customAnswers = mapOf("方案" to "  新 选项\n下一行  "))
        assertThat(AskUserValidation.answer(valid, custom)).isNull()
        assertThat(AskUserValidation.answer(valid, custom.copy(customAnswers = mapOf(" 方案" to "新选项"))))
            .contains("未知问题 header")
        val mixed = custom.copy(answers = mapOf("方案" to listOf("甲")))
        assertThat(AskUserValidation.answer(valid, mixed)).isNotEmpty()
        val multi = valid.copy(questions = listOf(valid.questions.single().copy(multiSelect = true)))
        assertThat(AskUserValidation.answer(multi, mixed)).isNull()
    }

    @Test fun `逐题自定义拒绝空白并按 Unicode 码点判断单题长度`() {
        val text = "😀𠀀字 ".repeat(250)
        fun validate(value: String) =
            AskUserValidation.answer(valid, AskUserAnswer(customAnswers = mapOf("方案" to value)))

        assertThat(validate(" \t\n\u3000")).contains("空白")
        assertThat(validate(text)).isNull()
        assertThat(validate(text + "😀")).contains("1000")
    }

    @Test fun `逐题自定义与旧补充回答及跳过互斥并保留旧错误文案`() {
        val custom = AskUserAnswer(customAnswers = mapOf("方案" to "补充"))
        assertThat(AskUserValidation.answer(valid, custom.copy(other = ""))).contains("other")
        assertThat(AskUserValidation.answer(valid, custom.copy(skipped = true))).contains("跳过")
        assertThat(AskUserValidation.answer(valid, AskUserAnswer(other = "", skipped = true)))
            .isEqualTo("跳过时 answers 和 other 必须为空")
        assertThat(AskUserValidation.answer(valid, AskUserAnswer(mapOf("方案" to emptyList()), skipped = true)))
            .isEqualTo("跳过时 answers 和 other 必须为空")
    }

    @Test fun `历史空选项列表和只回答部分问题仍可提交`() {
        val request = valid.copy(questions = valid.questions + valid.questions.single().copy(header = "顺序"))
        val legacy = AskUserAnswer(mapOf("方案" to emptyList()), other = "整体补充")
        assertThat(AskUserValidation.answer(request, legacy)).isNull()
        assertThat(AskUserValidation.answer(request, legacy.copy(other = null, customAnswers = mapOf("方案" to " 自定义 "))))
            .isNull()
    }
}
