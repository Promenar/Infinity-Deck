package com.promenar.infinity.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.backup.BackupExportTiming
import com.promenar.infinity.data.backup.BackupFailureDetail
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupResultSummary
import com.promenar.infinity.data.backup.BackupSkippedItem
import com.promenar.infinity.data.backup.BackupValidationException
import com.promenar.infinity.data.sync.engine.RepositorySyncPackageStore
import com.promenar.infinity.data.sync.engine.SyncPackageStore
import com.promenar.infinity.data.sync.engine.SyncSessionController
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.data.sync.engine.syncBackupRule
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
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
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
    fun `同步日志映射备份校验规则并拒绝未知归属`() {
        val rules = listOf(
            "偏好 payload 无效", "Provider ID 无效", "偏好键重复", "偏好 payload 包含非白名单字段",
            "Agent 默认工作区 外键无效", "Session 工作区 外键无效", "制作项目会话 外键无效",
            "制作项目 外键无效", "Agent 外键无效", "引用文档 外键无效", "Session 外键无效",
            "状态面板会话 外键无效", "Message 外键无效", "Tag 外键无效", "FileEntry 外键无效",
            "long_term_memories 主键为空或重复", "document_tags 复合主键重复",
            "session_participants 的来源引用不存在", "story_runs 所属剧场房间不存在", "剧场记录缺少 session_id",
            "内置代理备份节点配置嵌套过深", "内置代理设置提交失败",
            "SFTP 挂载作用域内挂载别名重复", "SFTP 挂载字段 source_id 必须为字符串",
            "Secret 事务元数据损坏", "技能分区远端地址未经脱敏", "恢复 root 缺少父目录",
            "恢复 journal 不是受信的有界普通文件", "备份密钥元数据不一致", "备份密码不能为空",
        )
        rules.forEach { rule -> assertThat(syncBackupRule(rule)).isEqualTo(rule) }
        assertThat(syncBackupRule("story_lore_embeddings 缺少主键 binding_revision")).isEqualTo("备份表缺少主键")
        assertThat(syncBackupRule("偏好值类型无效: settings.fixture-key")).isEqualTo("偏好值类型无效")
        assertThat(syncBackupRule("旧 managed root 包含未登记、缺失或异常内容；missing=[fixture-key]；unexpected=[]"))
            .isEqualTo("旧 managed root 包含未登记、缺失或异常内容")
        listOf(
            "fixture-key 外键无效", "fixture-key 主键为空或重复", "剧场记录缺少 fixture-key",
            "SFTP 挂载字段 fixture-key 必须为字符串", "fixture-key 的来源引用不存在",
            "story_lore_embeddings 缺少主键 fixture-key",
            "偏好键重复: fixture-key", "偏好值类型无效: fixture-key\n下一行",
            "偏好值类型无效: fixture-key\u202E",
            "偏好值类型无效: fixture-key\uDB40\uDC01",
            "数据库列不允许 NULL:", "数据库列不允许 NULL:  ",
            "旧 managed root 包含未登记、缺失或异常内容；missing=；unexpected=",
            "旧 managed root 包含未登记、缺失或异常内容；missing=[]；unexpected=[]",
            "偏好值类型无效: " + "x".repeat(4096),
        ).forEach { message -> assertThat(syncBackupRule(message)).isEqualTo("-") }
    }

    @Test
    fun `导出成功通过统一日志记录固定数字字段`() = runBlocking {
        val unused = RepositorySyncPackageStore(lazy { error("测试不访问备份仓库") })
        val packages = object : SyncPackageStore by unused {
            override suspend fun export(file: Path, layers: Set<BackupLayer>, password: CharArray): BackupResultSummary {
                Files.write(file, byteArrayOf(1, 2, 3))
                return BackupResultSummary(
                    manifestDigest = "fixture-digest",
                    skipped = listOf(BackupSkippedItem(BackupLayer.CORE, "/private/sample", "fixture-secret")),
                    timing = BackupExportTiming(
                        totalMs = 101, snapshotMs = 40, dbMs = 10, portraitMs = 9, filesMs = 8, avatarMs = 7, skillsMs = 6,
                        encodeMs = 37, kdfMs = 20, entries = 240, skillEntries = 200, totalBytes = 3_000_000_001,
                        prefsMs = 51, secretsMs = 13,
                    ),
                )
            }
        }
        val lan = object : SyncLanProvider {
            override fun snapshot() = SyncLanSnapshot(SyncNetworkSummary(), emptyList())
            override val dialer = SyncNetworkDialer { _, _, _ -> error("测试不建立连接") }
        }
        val controller = SyncSessionController(
            this, temporary.root.toPath(), packages, lan, SyncHotspotFactory { error("测试不建立热点") }, "私有设备名",
        )

        val logs = captureSyncLogs {
            assertThat(controller.startSender()).isTrue()
            val final = withTimeout(10_000) { controller.state.first { it.session is SyncSessionState.Failed } }
            assertThat((final.session as SyncSessionState.Failed).code).isEqualTo(SyncError.BACKUP)
        }

        val log = logs.single { it.startsWith("stage=send_export_timing") }
        assertThat(log).isEqualTo(
            "stage=send_export_timing totalMs=101 snapshotMs=40 dbMs=10 portraitMs=9 filesMs=8 avatarMs=7" +
                " skillsMs=6 encodeMs=37 kdfMs=20 entries=240 skillEntries=200 totalBytes=3000000001 prefsMs=51 secretsMs=13",
        )
        logs.forEach {
            listOf("fixture-digest", "fixture-secret", "/private/sample", "私有设备名").forEach { marker ->
                assertThat(it).doesNotContain(marker)
            }
        }
    }

    @Test
    fun `估算与发送只记录静态规则和异常类名`() = runBlocking {
        fun failure() = BackupValidationException(
            "状态面板字段值无效：私有字段 /private/sample 00000000-0000-0000-0000-000000000001 token=fixture-key password=fixture-password",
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

        val logs = captureSyncLogs {
            controller.refreshEstimate()
            withTimeout(10_000) { controller.state.first { it.estimateError == SyncError.SPACE } }
            assertThat(controller.startSender()).isTrue()
            val final = withTimeout(10_000) { controller.state.first { it.session is SyncSessionState.Failed } }
            assertThat((final.session as SyncSessionState.Failed).code).isEqualTo(SyncError.SPACE)
        }

        assertThat(logs).containsExactly(
            "stage=estimate code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=BackupValidationException rule=状态面板字段值无效 cause=IllegalStateException",
            "stage=send_export code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=BackupValidationException rule=状态面板字段值无效 cause=IllegalStateException",
            "stage=operation_sender code=SPACE backupReason=CAPACITY_EXCEEDED backupDetail=INSUFFICIENT_STORAGE exception=SyncException rule=状态面板字段值无效 cause=BackupValidationException",
        )
        logs.forEach {
            listOf("私有字段", "/private/", "00000000-", "fixture-key", "fixture-password", "私有原因").forEach { value ->
                assertThat(it).doesNotContain(value)
            }
        }
    }

    private suspend fun captureSyncLogs(block: suspend () -> Unit): List<String> {
        com.promenar.infinity.utils.installDeckLogBackend()
        val originalOut = System.out
        val output = ByteArrayOutputStream()
        PrintStream(output, true, Charsets.UTF_8.name()).use { capturedOut ->
            System.setOut(capturedOut)
            try {
                block()
            } finally {
                System.setOut(originalOut)
            }
        }
        val prefix = "[InfinityLogger] [CrossDeviceSync] "
        return output.toString(Charsets.UTF_8.name()).lineSequence()
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .toList()
    }
}
