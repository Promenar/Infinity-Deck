package com.promenar.infinity.data.sync.realtime

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.sync.realtime.domain.CredentialDomainApplier
import com.promenar.infinity.data.sync.realtime.domain.CredentialProjector
import com.promenar.infinity.data.sync.realtime.domain.SettingsDomainApplier
import com.promenar.infinity.data.sync.realtime.domain.preferencePayload
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SettingsAndCredentialDomainTest {
    @Test
    fun `偏好投影保留数值精度和集合类型`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val values = mapOf(
                "language" to "zh-CN", "loop_limit" to 4, "model_timeout_llm_seconds" to 60L,
                "default_temperature" to 0.5f, "pet_enabled" to true, "enabled_skills" to setOf("甲", "乙"),
            )
            for ((key, value) in values) {
                f.receive(f.mutation(SyncDomain.SETTINGS, "settings", key, preferencePayload(value)))
            }
            assertThat(f.preferences.open("infinity_settings").all()).containsExactlyEntriesIn(values)
            expectSyncFailure<IllegalArgumentException> {
                f.receive(f.mutation(SyncDomain.SETTINGS, "settings", "loop_limit",
                    """{"type":"INT","value":"4"}""".encodeToByteArray(), 2))
            }
        }
    }

    @Test
    fun `平台专有偏好乱序复制和删除后保持胜出版本`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val value = f.mutation(SyncDomain.SETTINGS, "provider", "use_built_in_proxy", preferencePayload(true), 9)
            f.receive(value)
            f.receive(value.copy(version = value.version.copy(lamport = 8), payload = preferencePayload(false)))
            val prefs = f.preferences.open("infinity_provider")
            assertThat(prefs.getBoolean("use_built_in_proxy")).isTrue()
            f.receive(f.deleted(value, 10))
            f.receive(value)
            f.registry.projectAllPending()
            assertThat(prefs.contains("use_built_in_proxy")).isFalse()
            for ((namespace, key) in listOf(
                "provider" to "api_key", "backup" to "auto_backup",
                "realtime_sync" to "enabled", "onboarding" to "enabled",
                "infinity_ui_state" to "chat_inspector_strip_lift",
            )) {
                expectSyncFailure<IllegalArgumentException> {
                    SettingsDomainApplier().validate(value.copy(entityId = namespace, recordKey = key))
                }
            }
        }
    }

    @Test
    fun `凭据投影崩溃后重放且新版不会被旧版覆盖`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val id = SecretCatalog.tavilyApiKey
            val old = f.mutation(SyncDomain.CREDENTIALS, id.value, "value", byteArrayOf(1), 5)
            f.receive(old, project = false)
            val projector = CredentialProjector(f.database, f.secrets, f.aead) { throw IOException("模拟投影崩溃") }
            expectSyncFailure<IOException> { projector.projectPending() }
            assertThat(f.scalar("SELECT projection_state FROM sync_records WHERE lane = 2")).isEqualTo(1)
            val newest = old.copy(version = old.version.copy(lamport = 6), payload = byteArrayOf(2))
            var published = false
            CredentialProjector(f.database, f.secrets, f.aead) {
                if (!published) {
                    published = true
                    runBlocking { f.receive(newest, project = false) }
                }
            }.projectPending()
            assertThat(f.secrets.get(id)?.toList()).containsExactly(2.toByte())
            f.receive(old)
            assertThat(f.scalar("SELECT projection_state FROM sync_records WHERE lane = 2")).isEqualTo(0)
            f.receive(f.deleted(newest, 7))
            f.registry.projectAllPending()
            assertThat(f.secrets.contains(id)).isFalse()

            val applier = CredentialDomainApplier()
            expectSyncFailure<IllegalArgumentException> { applier.validate(old.copy(lane = SyncLane.DATA)) }
            for (invalid in listOf("realtime_sync_local", "automatic_backup_password", "built_in_proxy_local_v1:0")) {
                expectSyncFailure<IllegalArgumentException> { applier.validate(old.copy(entityId = SecretId(invalid).value)) }
            }
        }
    }
}
