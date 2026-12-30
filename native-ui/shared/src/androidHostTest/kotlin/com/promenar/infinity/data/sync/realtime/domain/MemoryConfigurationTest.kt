package com.promenar.infinity.data.sync.realtime.domain

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Test

class MemoryConfigurationTest {
    private val spec = configurationTables.single { it.prefix == "memory" }
    private val old = Json.parseToJsonElement("""
        {"kind":"user","title":"标题","content":"正文","sourceAgentId":null,"sourceSessionId":"来源",
         "sourceMessageId":null,"createdAt":1,"updatedAt":2,"ownerSessionId":"范围"}
    """).jsonObject

    @Test fun `主动记忆同步保留显式停用和恢复启用的状态`() {
        for (paused in listOf(true, false)) {
            val body = JsonObject(old + ("paused" to JsonPrimitive(paused)))
            val values = spec.values("id", "body", body)
            assertThat(spec.entries(values).getValue("body")).isEqualTo(body)
        }
    }

    @Test fun `旧版补丁不覆盖已有停用状态且仍严格校验其他字段`() {
        val patch = spec.values("id", "body", old)
        assertThat(patch.containsKey("paused")).isFalse()
        assertThat(runCatching { spec.values("id", "body", JsonObject(old - "ownerSessionId")) }.isFailure).isTrue()
        val invalid = JsonObject(old + ("paused" to JsonPrimitive(1)))
        assertThat(runCatching { spec.values("id", "body", invalid) }.isFailure).isTrue()
    }
}
