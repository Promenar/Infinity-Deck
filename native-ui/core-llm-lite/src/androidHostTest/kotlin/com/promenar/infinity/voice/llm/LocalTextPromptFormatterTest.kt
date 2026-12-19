package com.promenar.infinity.voice.llm

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.voice.llm.LocalTextPromptFormatter.stripThinkingStream
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class LocalTextPromptFormatterTest {

    @Test
    fun `依据模型名与 GGUF chat_template 准确判定端侧模板类型`() {
        assertThat(LocalTextPromptFormatter.detectTemplateKind("Qwen3.5-2B-Q4_K_M"))
            .isEqualTo(LocalPromptTemplateKind.CHAT_ML)
        assertThat(LocalTextPromptFormatter.detectTemplateKind("gemma-4-26B-A4B-it-UD-Q4_K_M"))
            .isEqualTo(LocalPromptTemplateKind.GEMMA4)
        assertThat(LocalTextPromptFormatter.detectTemplateKind("Meta-Llama-3.1-8B-Instruct"))
            .isEqualTo(LocalPromptTemplateKind.LLAMA3)

        assertThat(
            LocalTextPromptFormatter.detectTemplateKind(
                modelName = "custom-renamed.gguf",
                ggufChatTemplate = "{# comment #}<bos><|turn>user\n{{ content }}<turn|>\n<|turn>model\n<|channel>thought",
            ),
        ).isEqualTo(LocalPromptTemplateKind.GEMMA4)
    }

    @Test
    fun `ChatML 模板在关闭思考时为混合思考模型自动预填闭合空思考块`() {
        val suppressedPrompt = LocalTextPromptFormatter.format(
            systemInstruction = "逐段校对录音转写，只输出正文。",
            userPrompt = "待校对：\n今天讨论 Q3 预算。",
            modelName = "Qwen3.5-2B-Q4_K_M",
            enableThinking = false,
        )
        assertThat(suppressedPrompt).isEqualTo(
            "<|im_start|>system\n" +
                "逐段校对录音转写，只输出正文。<|im_end|>\n" +
                "<|im_start|>user\n" +
                "待校对：\n今天讨论 Q3 预算。<|im_end|>\n" +
                "<|im_start|>assistant\n" +
                "<think>\n</think>\n",
        )

        val thinkingEnabledPrompt = LocalTextPromptFormatter.format(
            systemInstruction = "提炼行动项。",
            userPrompt = "周五前提交测试报告。",
            modelName = "Qwen3.5-2B-Q4_K_M",
            enableThinking = true,
            assistantPrefix = "ACTION: ",
        )
        assertThat(thinkingEnabledPrompt).isEqualTo(
            "<|im_start|>system\n" +
                "提炼行动项。<|im_end|>\n" +
                "<|im_start|>user\n" +
                "周五前提交测试报告。<|im_end|>\n" +
                "<|im_start|>assistant\n" +
                "ACTION: ",
        )

        val nonThinkingQwenPrompt = LocalTextPromptFormatter.format(
            systemInstruction = "",
            userPrompt = "你好",
            modelName = "Qwen2.5-7B-Instruct",
            enableThinking = false,
        )
        assertThat(nonThinkingQwenPrompt).isEqualTo(
            "<|im_start|>user\n你好<|im_end|>\n<|im_start|>assistant\n",
        )
    }

    @Test
    fun `Gemma4 与 Llama3 纯文本模板严格对齐端侧协议标记`() {
        val gemmaNoThink = LocalTextPromptFormatter.format(
            systemInstruction = "输出简体中文纪要。",
            userPrompt = "确定下周二上线。",
            modelName = "gemma-4-26b-a4b",
            enableThinking = false,
        )
        assertThat(gemmaNoThink).isEqualTo(
            "<bos><|turn>system\n" +
                "输出简体中文纪要。<turn|>\n" +
                "<|turn>user\n" +
                "确定下周二上线。<turn|>\n" +
                "<|turn>model\n" +
                "<|channel>thought\n<channel|>",
        )

        val gemmaThink = LocalTextPromptFormatter.format(
            systemInstruction = "输出简体中文纪要。",
            userPrompt = "确定下周二上线。",
            modelName = "gemma-4-26b-a4b",
            enableThinking = true,
        )
        assertThat(gemmaThink).isEqualTo(
            "<bos><|turn>system\n" +
                "<|think|>\n" +
                "输出简体中文纪要。<turn|>\n" +
                "<|turn>user\n" +
                "确定下周二上线。<turn|>\n" +
                "<|turn>model\n",
        )

        val llama3Prompt = LocalTextPromptFormatter.format(
            systemInstruction = "校对标点。",
            userPrompt = "会议开始",
            modelName = "llama-3.2-3b",
        )
        assertThat(llama3Prompt).isEqualTo(
            "<|begin_of_text|><|start_header_id|>system<|end_header_id|>\n\n" +
                "校对标点。<|eot_id|>" +
                "<|start_header_id|>user<|end_header_id|>\n\n" +
                "会议开始<|eot_id|>" +
                "<|start_header_id|>assistant<|end_header_id|>\n\n",
        )
    }

    @Test
    fun `stripThinking 覆盖 think 标签、Gemma4 思考通道、孤立闭合标签与未结束截断思考`() {
        assertThat(
            LocalTextPromptFormatter.stripThinking("<think>\n先核对说话人姓名与预算数字\n</think>\n第一阶段预算为 120 万。"),
        ).isEqualTo("第一阶段预算为 120 万。")

        assertThat(
            LocalTextPromptFormatter.stripThinking("<|channel>thought\n内部推理不对外显示\n<channel|>\nACTION: 周三完成联调<turn|>"),
        ).isEqualTo("ACTION: 周三完成联调")

        // 模板预填了 <think> 时模型只输出后半段 </think>
        assertThat(
            LocalTextPromptFormatter.stripThinking("这是预填后的思考草稿</think>\n正式校对结果"),
        ).isEqualTo("正式校对结果")

        assertThat(
            LocalTextPromptFormatter.stripThinking("Gemma 预填思考草稿<channel|>\n正式摘要正文"),
        ).isEqualTo("正式摘要正文")

        // 未闭合思考绝不当成正文返回
        assertThat(
            LocalTextPromptFormatter.stripThinking("<think>思考到一半达到最大输出长度被截断"),
        ).isEmpty()
        assertThat(
            LocalTextPromptFormatter.stripThinking("已输出要点。<|channel>thought后续未闭合思考"),
        ).isEqualTo("已输出要点。")

        // 合法数学符号不被误伤
        assertThat(
            LocalTextPromptFormatter.stripThinking("阈值满足 2 < 3 且延迟 > 10ms。"),
        ).isEqualTo("阈值满足 2 < 3 且延迟 > 10ms。")
    }

    @Test
    fun `流式剥离器在逐字符极限切分下零泄露思考内容`() = runTest {
        val rawOutput = "<|channel>thought\n逐字思考敏感推理<channel|>\n第一行结论\n<THINK>第二段隐式思考</THINK>\n第二行满足 a < b"
        val oneCharTokens = rawOutput.map { it.toString() }

        val cleaned = oneCharTokens.asFlow()
            .stripThinkingStream()
            .toList()
            .joinToString("")

        assertThat(cleaned).isEqualTo("第一行结论\n第二行满足 a < b")
    }
}
