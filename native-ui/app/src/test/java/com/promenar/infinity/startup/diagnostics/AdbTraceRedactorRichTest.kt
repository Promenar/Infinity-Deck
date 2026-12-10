package com.promenar.infinity.startup.diagnostics

import com.google.common.truth.Truth.assertThat
import java.util.concurrent.TimeUnit
import org.junit.Test

class AdbTraceRedactorRichTest {
    private fun redactor(budget: AdbRedactionBudget = AdbRedactionBudget.DETAIL) =
        RichTraceRedaction(budget, AdbTraceDeadline(System.nanoTime() + TimeUnit.SECONDS.toNanos(10)))

    @Test fun `深度截断以类型路径保留最深叶子`() {
        val source = """{"nested":""".repeat(14) +
            """{"fields":[{"current":"100"},{"current":100}]}""" + "}".repeat(14)
        val result = redactor()
        val json = result.payload(source, structured = true).toString()
        assertThat(json).contains("/fields/0/current\":\"string\"")
        assertThat(json).contains("/fields/1/current\":\"number\"")
        assertThat(result.reasons).containsExactly("depth_limit")
    }

    @Test fun `先按完整 UTF8 源脱敏再裁剪且超扫描上限整段省略`() {
        val source = "字".repeat(5500) + "\nAuthorization: Bearer synthetic-secret-at-boundary"
        val projected = redactor(AdbRedactionBudget.TIMELINE).payload(source).toString()
        assertThat(projected.toByteArray().size).isAtMost(16 * 1024)
        assertThat(projected).doesNotContain("synthetic-secret")
        assertThat(projected).contains("[truncated:output_limit]")
        val oversize = "字".repeat(44_000)
        assertThat(redactor().payload(oversize).toString()).isEqualTo("\"[omitted:source_limit]\"")
    }

    @Test fun `旧版预览与富版本文共用带空格凭据标签清洗`() {
        val text = "API Key: synthetic-short-value"
        assertThat(AdbTraceRedactor.errorPreview(text)).doesNotContain("synthetic-short-value")
        assertThat(redactor().payload(text).toString()).doesNotContain("synthetic-short-value")
    }

    @Test fun `结构化回执过滤敏感头与路径并保留类型`() {
        val source = """{"headers":[{"name":"Cookie","value":"synthetic"}],"path":"secure_env/settings.pem","value":"100","count":100}"""
        val output = redactor().payload(source).toString()
        assertThat(output).doesNotContain("synthetic")
        assertThat(output).doesNotContain("settings.pem")
        assertThat(output).contains("\"value\":\"100\"")
        assertThat(output).contains("\"count\":100")
    }
    @Test fun `剧场业务结构保留状态值并过滤嵌套凭据和私钥`() {
        val source = """{"state":{"value":42,"label":"行动点","token":"fixture-story-token",
            "api_key":"fixture-story-api","private_key":"fixture-story-pem",
            "headers":{"Cookie":"fixture-story-cookie","Authorization":"fixture-story-auth"},
            "detail":"-----BEGIN PRIVATE KEY-----\nfixture-inline-pem\n-----END PRIVATE KEY-----"}}"""
        val output = redactor().payload(source).toString()
        assertThat(output).contains("行动点")
        assertThat(output).contains("\"value\":42")
        assertThat(output).doesNotContain("fixture-story-")
        assertThat(output).doesNotContain("fixture-inline-pem")
    }
}
