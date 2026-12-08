package com.promenar.infinity.domain.ask

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class AskUserModelsTest {
    @Test fun `历史 JSON 按默认值解码并重新编码为相同结构`() {
        val cases = mapOf(
            """{"answers":{"方案":["甲"]}}""" to AskUserAnswer(mapOf("方案" to listOf("甲"))),
            """{"other":" 旧回答 "}""" to AskUserAnswer(other = " 旧回答 "),
            """{"skipped":true}""" to AskUserAnswer(skipped = true),
            "{}" to AskUserAnswer(),
        )
        for ((encoded, expected) in cases) {
            val decoded = Json.decodeFromString<AskUserAnswer>(encoded)
            assertThat(decoded).isEqualTo(expected)
            assertThat(Json.encodeToString(AskUserAnswer.serializer(), decoded)).isEqualTo(encoded)
        }
    }

    @Test fun `逐题自定义原文与混合答案无损往返`() {
        val cases = mapOf(
            """{"customAnswers":{"方案":"  😀𠀀\n下一行  "}}""" to
                AskUserAnswer(customAnswers = mapOf("方案" to "  😀𠀀\n下一行  ")),
            """{"answers":{"方案":["甲","乙"]},"customAnswers":{"方案":" 补充\n内容 "}}""" to
                AskUserAnswer(mapOf("方案" to listOf("甲", "乙")), customAnswers = mapOf("方案" to " 补充\n内容 ")),
        )
        for ((encoded, expected) in cases) {
            val decoded = Json.decodeFromString<AskUserAnswer>(encoded)
            assertThat(decoded).isEqualTo(expected)
            assertThat(Json.encodeToString(AskUserAnswer.serializer(), decoded)).isEqualTo(encoded)
        }
    }
}
