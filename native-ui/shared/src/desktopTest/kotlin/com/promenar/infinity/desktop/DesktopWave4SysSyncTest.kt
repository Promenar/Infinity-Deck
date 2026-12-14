package com.promenar.infinity.desktop

import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.backup.DefaultBackupPackageCodec
import com.promenar.infinity.data.backup.DesktopRestoreJournalAuthenticator
import com.promenar.infinity.data.backup.DesktopStreamingPendingRestoreFile
import com.promenar.infinity.data.backup.PendingRestorePhase
import com.promenar.infinity.data.backup.DesktopTransactionalBackupSecretStore
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.remote.webdav.DavMultiStatusParser
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.domain.schedule.ScheduleCreateArgs
import com.promenar.infinity.domain.schedule.ScheduleRunResult
import com.promenar.infinity.domain.schedule.ScheduleTrigger
import com.promenar.infinity.domain.trigger.SystemTurnDispatcher
import com.promenar.infinity.domain.trigger.SystemTurnOutcome
import com.promenar.infinity.domain.trigger.SystemTurnRequest
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.DesktopPlatformPaths
import java.io.File
import java.net.URI
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWave4SysSyncTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun `桌面启动结算旧同步根后开放写入并保留有目录的引用`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val database = handle.database
            val secrets = TestSecrets()
            val identity = RealtimeIdentityManager(secrets)
            val local = identity.loadOrCreate().deviceId
            assertEquals(local, identity.existingLocalDeviceId())
            val paths = paths()
            val orphan = UUID.randomUUID().toString()
            val withDirectory = UUID.randomUUID().toString()
            for ((session, root) in listOf("repairable" to orphan, "has-directory" to withDirectory)) {
                database.sessionDao().insert(SessionEntity(
                    session, "agent", workspaceRootUuid = root, createdAt = 1, updatedAt = 1,
                ))
                val author = if (local.value == "a".repeat(64)) "b".repeat(64) else "a".repeat(64)
                database.realtimeSyncDao().putRecord(SyncRecordEntity(
                    SyncLane.DATA.code, SyncDomain.SESSION.code, session, "workspace_root_uuid",
                    1, author, 1, """"$root"""".encodeToByteArray(),
                ))
            }
            val legacyDirectory = paths.workspacesDir.resolve("has-directory")
            assertTrue(legacyDirectory.mkdirs())
            val runtime = DesktopWave4SysSyncRuntime.open(
                paths, database, secrets, NoTurns, startSchedules = false, startRealtime = false,
            )
            try {
                assertTrue(runtime.backupRuntime.isWriterGateOpen)
                assertNull(database.sessionDao().getById("repairable")?.workspaceRootUuid)
                assertEquals(withDirectory, database.sessionDao().getById("has-directory")?.workspaceRootUuid)
                assertTrue(legacyDirectory.isDirectory)
            } finally {
                runtime.shutdown()
            }
        }
    }

    @Test
    fun `共享内置技能全部解析且自定义技能可安装启用卸载`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val assets = DesktopPlatformAssets()
            val runtime = DesktopWave4SysSyncRuntime.open(paths(), handle.database, TestSecrets(), NoTurns, assets = assets)
            try {
                val catalog = runtime.skillCatalog
                val builtins = catalog.scan(null).builtin
                val packaged = assets.list("builtin_skills").filter { assets.exists("builtin_skills/$it/SKILL.md") }
                assertTrue(packaged.isNotEmpty())
                assertEquals(packaged.toSet(), builtins.map { it.name }.toSet())
                builtins.forEach { skill ->
                    assertEquals(SkillStatus.ENABLED, skill.status)
                    assertNull(skill.brokenReason)
                    assertEquals(skill.name, catalog.readDocument(skill)?.metadata?.name)
                    skill.files.forEach { assertTrue(catalog.readFile(skill, it).isNotBlank()) }
                }

                val markdown = "---\nname: wave-four-test\ndescription: 测试桌面目录安装。\n---\n正文\n"
                val installed = runtime.fileSkillCatalog.installApproved(
                    mapOf("SKILL.md" to markdown.encodeToByteArray()), overwrite = false, enableAfterInstall = false,
                )
                assertEquals(SkillStatus.DISABLED, installed.status)
                catalog.setEnabled(installed, true)
                val enabled = catalog.scan(null).user.single()
                assertEquals(SkillStatus.ENABLED, enabled.status)
                assertEquals("wave-four-test", catalog.readDocument(enabled)?.metadata?.name)
                catalog.delete(enabled)
                assertTrue(catalog.scan(null).user.isEmpty())
            } finally {
                runtime.shutdown()
            }
        }
    }

    @Test
    fun `持久单次计划恢复执行且 Cron 重排后可取消`() = runBlocking<Unit> {
        val paths = paths()
        val dbFile = paths.dataDir.resolve("schedule.db")
        val secrets = TestSecrets()
        val clock = AtomicLong(Instant.parse("2026-05-12T00:02:00Z").toEpochMilli())
        val turns = Channel<SystemTurnRequest>(Channel.UNLIMITED)
        val dispatcher = object : SystemTurnDispatcher {
            override suspend fun request(request: SystemTurnRequest): SystemTurnOutcome {
                turns.send(request)
                return SystemTurnOutcome.Completed
            }
        }
        val (once, cron) = DesktopDatabaseFactory.open(dbFile).use { handle ->
            seedSession(handle.database)
            val runtime = DesktopWave4SysSyncRuntime.open(paths, handle.database, secrets, dispatcher, clock = clock::get)
            try {
                val controller = runtime.scheduledTaskController
                val onceAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(clock.get() + 60_000), ZoneOffset.UTC)
                val once = controller.create("session", ScheduleCreateArgs(
                    "单次", "检查一次", ScheduleTrigger.Once(onceAt.toString(), "UTC"),
                )).task
                val cron = controller.create("session", ScheduleCreateArgs(
                    "周期", "周期检查", ScheduleTrigger.Cron("*/5 * * * *", "UTC"), exactRequested = true,
                )).task
                once to cron
            } finally {
                runtime.shutdown()
            }
        }

        clock.set(checkNotNull(once.nextFireAtMillis))
        DesktopDatabaseFactory.open(dbFile).use { handle ->
            val runtime = DesktopWave4SysSyncRuntime.open(paths, handle.database, secrets, dispatcher, clock = clock::get)
            try {
                val controller = runtime.scheduledTaskController
                assertEquals(once.id, withTimeout(5_000) { turns.receive() }.sourceId)
                withTimeout(5_000) {
                    while (controller.find(once.id)?.lastResult != ScheduleRunResult.COMPLETED) delay(10)
                }
                assertFalse(checkNotNull(controller.find(once.id)).enabled)
                clock.set(checkNotNull(cron.nextFireAtMillis))
                controller.reconcile()
                assertEquals(cron.id, withTimeout(5_000) { turns.receive() }.sourceId)
                val next = withTimeout(5_000) {
                    while (controller.find(cron.id)?.lastResult != ScheduleRunResult.COMPLETED) delay(10)
                    checkNotNull(controller.find(cron.id)?.nextFireAtMillis)
                }
                assertTrue(next > clock.get())
                controller.pause(cron.id)
                clock.set(next)
                controller.reconcile()
                assertFalse(checkNotNull(controller.find(cron.id)).enabled)
                assertTrue(turns.tryReceive().isFailure)
            } finally {
                runtime.shutdown()
                turns.close()
            }
        }
    }

    @Test
    fun `真实 Room 偏好与密钥通过加密 v3 备份在进程内恢复`() = runBlocking<Unit> {
        val paths = paths()
        val preferences = DesktopKeyValueStoreFactory(paths.prefsDir)
        val settings = preferences.open("infinity_settings")
        val secrets = TestSecrets()
        val secretId = SecretCatalog.tavilyApiKey
        val secret = byteArrayOf(10, 22, 44)
        val password = "wave-four-round-trip".toCharArray()
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val database = handle.database
            val agent = seedSession(database)
            settings.edit().putString("user_name", "备份用户名").putBoolean("haptic_enabled", false).apply()
            secrets.put(secretId, secret)
            var reloads = 0
            val runtime = DesktopWave4SysSyncRuntime.open(
                paths, database, secrets, NoTurns, preferences = preferences, afterRestore = { reloads++ },
            )
            try {
                assertEquals(BackupStartupState.Ready, runtime.backupRuntime.state.value)
                val packageFile = directory.resolve("wave-four.idbk")
                packageFile.outputStream().use {
                    runtime.backupRepository.exportTo(it, BackupExportOptions(
                        includeSecrets = true, encryptPackage = true, password = password, passwordConfirmation = password,
                        layers = setOf(BackupLayer.CORE, BackupLayer.SESSIONS, BackupLayer.SECRETS),
                    ))
                }
                DefaultBackupPackageCodec().decodeFile(packageFile.toPath(), password, paths.cacheDir.toPath()).use {
                    assertEquals(3, it.manifest.formatVersion)
                    assertTrue(it.manifest.encrypted)
                }
                database.sessionDao().deleteById("session")
                database.agentDao().delete(agent)
                settings.edit().clear().apply()
                secrets.remove(secretId)

                val pending = packageFile.inputStream().use { runtime.backupRepository.stageLocalRestore(it, password) }
                runtime.backupRepository.authorizePendingRestore(pending.txId)
                runtime.applyPendingRestore()

                assertEquals(agent, database.agentDao().getById(agent.id))
                assertEquals("session", database.sessionDao().getById("session")?.id)
                assertEquals("备份用户名", settings.getString("user_name"))
                assertFalse(settings.getBoolean("haptic_enabled", true))
                assertArrayEquals(secret, secrets.get(secretId))
                assertEquals(1, reloads)
                assertTrue(runtime.backupRuntime.hasCompletedRestore(pending.txId))
            } finally {
                password.fill('\u0000')
                runtime.shutdown()
            }
        }
    }

    @Test
    fun `密钥事务与 HMAC 在重建适配器后可以补偿与验证`() = runBlocking<Unit> {
        val paths = paths()
        val preferences = DesktopKeyValueStoreFactory(paths.prefsDir)
        val secrets = TestSecrets()
        val directory = paths.noBackupFilesDir.resolve("test-staging")
        val id = SecretCatalog.tavilyApiKey
        val before = byteArrayOf(1, 2, 3)
        val after = byteArrayOf(4, 5, 6)
        secrets.put(id, before)
        fun adapter() = DesktopTransactionalBackupSecretStore(secrets, preferences, directory)
        adapter().prepare("test-transaction", mapOf(id to before), mapOf(id to after))
        assertArrayEquals(before, secrets.get(id))
        adapter().commitPrepared("test-transaction")
        assertArrayEquals(after, secrets.get(id))
        adapter().rollbackPrepared("test-transaction")
        assertArrayEquals(before, secrets.get(id))
        adapter().finalizePrepared("test-transaction")
        assertTrue(directory.listFiles().orEmpty().isEmpty())
        val payload = byteArrayOf(10, 20, 30)
        val signature = DesktopRestoreJournalAuthenticator(secrets).sign(payload)
        assertTrue(DesktopRestoreJournalAuthenticator(secrets).verify(payload, signature))
        payload[0] = 11
        assertFalse(DesktopRestoreJournalAuthenticator(secrets).verify(payload, signature))
    }

    @Test
    fun `授权的流式暂存可跨实例读取并清理`() {
        val root = directory.canonicalFile
        val state = root.resolve("pending")
        val source = root.resolve("import.idbk").apply { writeBytes(ByteArray(150_000) { (it % 217).toByte() }) }
        val secrets = TestSecrets()
        val password = "staging-test".toCharArray()
        fun store() = DesktopStreamingPendingRestoreFile(state, secrets)
        try {
            store().begin("pending-test")
            val staged = store().stageFile("pending-test", source.toPath(), password)
            assertEquals(PendingRestorePhase.STAGING, staged.phase)
            store().authorize("pending-test")
            checkNotNull(store().readForStartup()).use { opened ->
                assertEquals(PendingRestorePhase.STAGED, opened.metadata.phase)
                assertArrayEquals(source.readBytes(), opened.openPackage().use { it.readBytes() })
                assertArrayEquals(password, opened.password)
            }
            store().clear("pending-test")
            assertNull(store().readForStartup())
        } finally {
            password.fill('\u0000')
        }
    }

    @Test
    fun `WebDAV MultiStatus 解析目录和共享 v3 文件名`() {
        val xml = """
            <D:multistatus xmlns:D="DAV:">
              <D:response><D:href>/backups/</D:href><D:propstat><D:prop>
                <D:resourcetype><D:collection/></D:resourcetype>
              </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>
              <D:response><D:href>/backups/infinity_backup_1760000000000.iwb</D:href><D:propstat><D:prop>
                <D:getcontentlength>8192</D:getcontentlength><D:getetag>"wave-four"</D:getetag>
              </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>
            </D:multistatus>
        """.trimIndent()
        val parsed = DavMultiStatusParser().parse(xml.encodeToByteArray(), URI("https://dav.example/backups/"))
        assertTrue(parsed.containsTargetCollection)
        assertEquals("infinity_backup_1760000000000.iwb", parsed.backups.single().fileName)
        assertEquals(8192L, parsed.backups.single().sizeBytes)
    }

    @Test
    fun `运行时可重复关闭且宿主仍持有数据库`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val runtime = DesktopWave4SysSyncRuntime.open(paths(), handle.database, TestSecrets(), NoTurns)
            try {
                runtime.mcpClient("https://mcp.example/")
                checkNotNull(runtime.skillStoreRepository)
                checkNotNull(runtime.webDavBackupClient)
                checkNotNull(runtime.appUpdateChecker)
            } finally {
                runtime.close()
                runtime.shutdown()
                runtime.close()
            }
            assertFalse(runtime.syncSessionController.startSender())
            assertTrue(runCatching { runtime.mcpClient("https://mcp.example/") }.isFailure)
            seedSession(handle.database)
            checkNotNull(handle.database.sessionDao().getById("session"))
        }
    }

    private fun paths() = DesktopPlatformPaths(DesktopAppPaths.fromBaseDir(directory.canonicalFile))

    private suspend fun seedSession(database: InfinityDatabase): AgentEntity {
        val agent = AgentEntity("test-agent", "测试助手", createdAt = 1)
        database.agentDao().insert(agent)
        database.sessionDao().insert(SessionEntity("session", agent.id, title = "备份会话", createdAt = 1, updatedAt = 1))
        return agent
    }

    private object NoTurns : SystemTurnDispatcher {
        override suspend fun request(request: SystemTurnRequest): SystemTurnOutcome = error("未安排测试轮次")
    }

    private class TestSecrets : SecretStore {
        private val values = ConcurrentHashMap<SecretId, ByteArray>()
        override fun put(id: SecretId, value: ByteArray) { values.put(id, value.copyOf())?.fill(0) }
        override fun get(id: SecretId): ByteArray? = values[id]?.copyOf()
        override fun contains(id: SecretId): Boolean = values.containsKey(id)
        override fun remove(id: SecretId) { values.remove(id)?.fill(0) }
        override fun ids(): Set<SecretId> = values.keys.toSet()
    }
}
