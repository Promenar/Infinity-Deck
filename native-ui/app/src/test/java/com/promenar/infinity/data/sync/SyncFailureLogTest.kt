package com.promenar.infinity.data.sync

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.backup.BackupFailureDetail
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupValidationException
import com.promenar.infinity.data.sync.engine.RepositorySyncPackageStore
import com.promenar.infinity.data.sync.engine.SyncPackageStore
import com.promenar.infinity.data.sync.engine.SyncSessionController
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.data.sync.engine.syncFailureFields
import com.promenar.infinity.data.sync.transport.SyncHotspotFactory
import com.promenar.infinity.data.sync.transport.SyncLanProvider
import com.promenar.infinity.data.sync.transport.SyncLanSnapshot
import com.promenar.infinity.data.sync.transport.SyncNetworkDialer
import com.promenar.infinity.data.sync.transport.SyncNetworkSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.nio.file.Path

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class SyncFailureLogTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `接收校验只提取首个已知规则且拒绝未知中文和控制字符`() {
        val stage = "receive_restore"
        val rejected = BackupValidationException(
            "状态面板字段值无效:token=fixture-key",
            BackupValidationException("备份格式无效或内容读取失败"),
        )
        val fields = syncFailureFields(stage, SyncError.RESTORE, SyncException(SyncError.RESTORE, rejected))
        assertThat(fields["stage"]).isEqualTo(stage)
        assertThat(fields["rule"]).isEqualTo("状态面板字段值无效")
        assertThat(fields["cause"]).isEqualTo("BackupValidationException")
        assertThat(fields.values.joinToString()).doesNotContain("fixture-key")
        listOf("私有中文口令：状态面板字段值无效", "状态面板字段值无效\r:", "状态面板字段值无效" + "字".repeat(70))
            .forEach { message ->
                assertThat(syncFailureFields(stage, SyncError.RESTORE, BackupValidationException(message))["rule"]).isEqualTo("-")
            }
    }

    @Test
    fun `估算与发送只记录静态规则和异常类名`() = runBlocking {
        fun failure() = BackupValidationException(
            "状态面板字段值无效：私有字段 /private/sample 00000000-0000-0000-0000-000000000001 token=fixture-key password=fixture-password\n下一行",
            cause = IllegalStateException("私有原因 /private/cause"),
            reason = BackupFailureReason.CAPACITY_EXCEEDED,
            detail = BackupFailureDetail.INSUFFICIENT_STORAGE,
        )
        val unused = RepositorySyncPackageStore(lazy { error("测试不访问备份仓库") })
        val packages = object : SyncPackageStore by unused {
            override suspend fun estimate() = throw failure()
            override suspend fun export(file: Path, layers: Set<BackupLayer>, password: CharArray) = throw failure()
        }
        val lan = object : SyncLanProvider {
            override fun snapshot() = SyncLanSnapshot(SyncNetworkSummary(), emptyList())
            override val dialer = SyncNetworkDialer { _, _, _ -> error("测试不建立连接") }
        }
        val controller = SyncSessionController(
            this, temporary.root.toPath(), packages, lan, SyncHotspotFactory { error("测试不建立热点") }, "测试设备",
        )

        controller.refreshEstimate()
        withTimeout(10_000) { controller.state.first { it.estimateError == SyncError.SPACE } }
        assertThat(controller.startSender()).isTrue()
        val final = withTimeout(10_000) { controller.state.first { it.session is SyncSessionState.Failed } }
        assertThat((final.session as SyncSessionState.Failed).code).isEqualTo(SyncError.SPACE)

        val logs = ShadowLog.getLogsForTag("CrossDeviceSync")
        assertThat(logs.map { it.msg }).containsExactly(
            "stage=estimate code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=BackupValidationException rule=状态面板字段值无效 cause=IllegalStateException",
            "stage=send_export code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=BackupValidationException rule=状态面板字段值无效 cause=IllegalStateException",
            "stage=operation_sender code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=SyncException rule=状态面板字段值无效 cause=BackupValidationException",
        )
        logs.forEach {
            assertThat(it.type).isEqualTo(Log.WARN)
            assertThat(it.throwable).isNull()
            listOf("私有字段", "/private/", "00000000-", "fixture-key", "fixture-password", "下一行", "私有原因").forEach { value ->
                assertThat(it.msg).doesNotContain(value)
            }
        }
    }
}
