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
    fun `估算与发送仅记录阶段错误码和失败分类`() = runBlocking {
        fun failure() = BackupValidationException(
            "测试消息 /private/sample 192.0.2.1 token=sample",
            cause = IllegalStateException("测试原始原因"),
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
            "stage=estimate code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=BackupValidationException",
            "stage=send_export code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=BackupValidationException",
            "stage=operation_sender code=SPACE backupReason=- backupDetail=- exception=SyncException",
        )
        logs.forEach {
            assertThat(it.type).isEqualTo(Log.WARN)
            assertThat(it.throwable).isNull()
        }
    }
}
