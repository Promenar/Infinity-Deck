package com.promenar.infinity.data.backup

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.sync.realtime.domain.allowedPreference
import kotlin.random.Random
import org.junit.Test

class BackupPreferencePolicyTest {
    @Test
    fun `主题风格仅保存在本机，明暗与色源保持原同步策略`() {
        val key = com.promenar.infinity.ui.theme.ThemePreferenceStore.APPEARANCE_KEY
        assertThat(BackupPreferencePolicy.isAllowed("settings", key)).isFalse()
        assertThat(allowedPreference("settings", key)).isFalse()
        assertThat(allowedPreference("settings", "theme_mode")).isTrue()
        assertThat(allowedPreference("settings", "theme_color_source")).isTrue()
    }


    @Test
    fun `对话滚动偏好可备份和实时同步且类型与持久化一致`() {
        val types = mapOf(
            "chat_turn_top_anchor" to PreferenceValueType.BOOLEAN,
            "chat_agent_stream_scroll_mode" to PreferenceValueType.STRING,
            "chat_pure_stream_scroll_mode" to PreferenceValueType.STRING,
        )

        types.forEach { (key, type) ->
            assertThat(BackupPreferencePolicy.isKnown("infinity_settings", key)).isTrue()
            assertThat(BackupPreferencePolicy.isAllowed("settings", key)).isTrue()
            assertThat(BackupPreferencePolicy.isAllowed("provider", key)).isFalse()
            assertThat(DurableBackupPreferenceStore.expectedType("settings", key)).isEqualTo(type)
            assertThat(allowedPreference("settings", key)).isTrue()
        }
    }

    @Test
    fun `字符扫描与旧正则一致且保留已归一化键的引用`() {
        val legacy = Regex("[^a-z0-9]+")
        val samples = listOf("", "_", "__", "A__B", "!!a?!", "İKÉßΣ", "😀a\r\nb", "\uD800a\uDC00")
        val random = Random(0)
        val alphabet = "aAzZ09_!\r\n\u0080\u2028İKΣ😀"
        val generated = List(2_000) {
            buildString { repeat(random.nextInt(40)) { append(alphabet[random.nextInt(alphabet.length)]) } }
        }
        (samples + generated).forEach { value ->
            val key = "test${value}key"
            assertThat(BackupPreferencePolicy.normalizeNamespace(key)).isEqualTo(key.lowercase().replace(legacy, "_"))
        }
        samples.forEach { value ->
            assertThat(BackupPreferencePolicy.normalizeNamespace(value)).isEqualTo(value.lowercase().replace(legacy, "_"))
        }
        val canonical = listOf("", "a0", "_", "_a_b_", "model_info_123_name")
        canonical.forEach { assertThat(BackupPreferencePolicy.normalizeNamespace(it)).isSameInstanceAs(it) }
    }

    @Test
    fun `会话请求头使用原始键和完整正则匹配`() {
        val enabled = Regex("session_header_provider_.+_enabled")
        val name = Regex("session_header_provider_.+_name")
        val model = Regex("session_header_model_.+")
        val ids = listOf("", "X", "token/API", "_", "__", "模型😀", "x\ny", "x\ry", "x\u0085y", "x\u2028y", "x\u2029y")
        val keys = ids.flatMap { id ->
            listOf("session_header_provider_${id}_enabled", "session_header_provider_${id}_name", "session_header_model_$id")
        } + listOf("SESSION_HEADER_MODEL_X", "session_header__model_x", "session_header_provider_x_model")
        keys.forEach { key ->
            val expected = when {
                enabled.matches(key) -> PreferenceValueType.BOOLEAN
                name.matches(key) || model.matches(key) -> PreferenceValueType.STRING
                else -> null
            }
            assertThat(BackupPreferencePolicy.sessionHeaderType("INFINITY--SETTINGS", key)).isEqualTo(expected)
            assertThat(BackupPreferencePolicy.isAllowed("settings", key)).isEqualTo(expected != null)
            assertThat(BackupPreferencePolicy.sessionHeaderType("provider", key)).isNull()
        }
    }

    @Test
    fun `模型与额外 Provider 的动态键保留归一化边界和敏感片段规则`() {
        val allowed = listOf(
            "MODEL__INFO_K_NAME", "model_info_a\r\nb_context", "model_info_a模型_name",
            "model_info_token_custom_pricing", "model_info_password_media_generation",
            "CUSTOM__MODEL_PRICING_OVERRIDES", "extra_provider_007_name",
            "extra--provider!!0__use_built_in_proxy", "model_info_a_provider_capabilities",
        )
        val denied = listOf(
            "model_info__name", "model_info_模型_name", "model_info_a_name!", "model_info_token_name", "model_info_api_key_context",
            "model_info_a_secret_metadata_sources", "model_info_模型_custom_pricing", "model_info_模型_media_generation",
            "model_info_a_media_generation\n", "!model_info_a_custom_pricing", "extra_provider_a_id",
            "extra_provider_١_id", "extra_provider_1_credential", "extra_provider_1_id_more",
        )
        allowed.forEach { assertThat(BackupPreferencePolicy.isAllowed("NEXARA_settings", it)).isTrue() }
        denied.forEach { assertThat(BackupPreferencePolicy.isAllowed("settings", it)).isFalse() }
        assertThat(BackupPreferencePolicy.isCustomPricing("settings", "model_info_a\r\nb_custom_pricing")).isTrue()
        assertThat(BackupPreferencePolicy.isCustomPricing("settings", "model_info__custom_pricing")).isFalse()
        assertThat(BackupPreferencePolicy.isCustomPricing("provider", "model_info_a_custom_pricing")).isFalse()
        assertThat(BackupPreferencePolicy.isAllowed("MODEL", "provider_a\nb_enabled")).isTrue()
        assertThat(BackupPreferencePolicy.isAllowed("provider", "provider__enabled")).isFalse()
        assertThat(BackupPreferencePolicy.isAllowed("provider", "provider_secret_name")).isFalse()
    }

    @Test
    fun `预算例外逐键匹配且退役键和敏感键仍可识别`() {
        val budgets = listOf(
            "task_token_limit", "kg_context_max_tokens", "kg_max_output_tokens",
            "kg_request_max_output_tokens", "kg_request_max_output_tokens_default_v2",
        )
        budgets.forEach { key ->
            val namespace = if (key.startsWith("kg_")) "rag_settings" else "settings"
            assertThat(BackupPreferencePolicy.isDenied(key.uppercase().replace("_", "__"))).isFalse()
            assertThat(BackupPreferencePolicy.isAllowed(namespace, key)).isTrue()
            assertThat(BackupPreferencePolicy.isDenied("${key}_extra")).isTrue()
        }
        assertThat(BackupPreferencePolicy.isRetired("INFINITY_BACKUP_SETTINGS", "AUTO__BACKUP")).isTrue()
        assertThat(BackupPreferencePolicy.isKnown("backup", "auto_backup")).isTrue()
        assertThat(BackupPreferencePolicy.isAllowed("backup", "auto_backup")).isFalse()
        assertThat(BackupPreferencePolicy.isKnown("settings", "last_local_model")).isTrue()
        assertThat(BackupPreferencePolicy.isKnown("settings", "api--key")).isTrue()
        assertThat(BackupPreferencePolicy.isKnown("settings", "future_unknown")).isFalse()
    }
}
