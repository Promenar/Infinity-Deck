package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.params.LocalReasoningTemplateKind
import com.promenar.infinity.data.model.params.ReasoningEffort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalChatTemplateReasoningDetectorTest {
    @Test
    fun `自省区分开关默认态固定思考和普通模板`() {
        fun detect(template: String? = null, arch: String = "", name: String = "") =
            LocalChatTemplateReasoningDetector.detect(template, arch, name)

        val gemma = detect("{%- if enable_thinking | default(false) -%}<|think|>{%- endif -%}", "gemma4")
        assertEquals(LocalReasoningTemplateKind.GEMMA4_CHANNEL, gemma.templateKind)
        assertTrue(gemma.support!!.canDisable)
        assertFalse(gemma.thinksByDefault)

        val qwen3 = detect("{%- if enable_thinking is not defined -%}{% set enable_thinking = true %}{%- endif -%}{{ '<think>' }}", "qwen3")
        assertEquals(LocalReasoningTemplateKind.THINK_TAG, qwen3.templateKind)
        assertTrue(qwen3.thinksByDefault)

        val qwen4 = detect("{% if enable_thinking %}{{ '<think>' }}{% endif %}", "qwen4")
        assertFalse(qwen4.thinksByDefault)
        assertTrue(detect("{{ enable_thinking | default ( true ) }}<think>", "qwen4").thinksByDefault)
        assertTrue(detect("{{ true if enable_thinking is not defined else enable_thinking }}<think>").thinksByDefault)

        val fixed = detect("{% if add_generation_prompt %}{{ '<think>\\n' }}{% endif %}", name = "deepseek-r1")
        assertNull(fixed.support)
        assertTrue(fixed.thinksByDefault)
        assertTrue(detect(name = "qwq").thinksByDefault)
        assertFalse(detect("{{ user }}", "llama", "llama-3").thinksByDefault)
        assertNull(detect(null, "qwen4", "qwen4-30b-instruct").support)
        assertEquals(LocalReasoningTemplateKind.GEMMA4_CHANNEL, detect(arch = "gemma4").templateKind)
    }

    @Test
    fun `Qwen3_5 显式启用思考的模板默认关闭`() {
        val template = """
            {%- if add_generation_prompt -%}
                {{ '<|im_start|>assistant\n' }}
                {%- if enable_thinking is defined and enable_thinking is true -%}
                    {{ '<think>\n' }}
                {%- endif -%}
            {%- endif -%}
        """.trimIndent()
        val profile = LocalChatTemplateReasoningDetector.detect(template, "qwen3_5", "Qwen3.5")
        assertEquals(LocalReasoningTemplateKind.THINK_TAG, profile.templateKind)
        assertFalse(profile.thinksByDefault)
        val support = requireNotNull(profile.support)
        assertTrue(support.canDisable)
        assertEquals(ReasoningEffort.NONE, support.defaultEffort)
    }
}
