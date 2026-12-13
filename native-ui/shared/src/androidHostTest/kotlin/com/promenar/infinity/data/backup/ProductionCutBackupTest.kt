package com.promenar.infinity.data.backup

import android.content.Context
import android.util.AtomicFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.ProductionEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.SessionProductionEntity
import com.promenar.infinity.data.production.CutExportRecord
import com.promenar.infinity.data.production.Production
import com.promenar.infinity.data.production.ProductionCuts
import com.promenar.infinity.data.production.ProductionKind
import com.promenar.infinity.data.production.ProductionStage
import com.promenar.infinity.data.production.ProductionWorkspaceFiles
import com.promenar.infinity.data.production.Episode
import com.promenar.infinity.data.production.Scene
import com.promenar.infinity.data.production.Season
import com.promenar.infinity.data.production.Shot
import com.promenar.infinity.data.production.StageStatus
import com.promenar.infinity.data.production.Take
import com.promenar.infinity.data.production.TakeDerivation
import com.promenar.infinity.data.production.TakeSource
import com.promenar.infinity.data.production.stageStatus
import com.promenar.infinity.data.remote.webdav.KtorWebDavBackupClient
import com.promenar.infinity.data.repository.BackupRepository
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.sync.engine.RepositorySyncPackageStore
import com.promenar.infinity.data.sync.protocol.SyncOffer
import com.promenar.infinity.data.sync.protocol.SyncScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.nio.file.Path

/** 实际打包和恢复 productions.snapshot，覆盖新增默认字段与恢复期领域校验。 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class ProductionCutBackupTest {
    private lateinit var db: InfinityDatabase
    private lateinit var base: Path
    private lateinit var source: RoomBackupDataSource
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val codec = DefaultBackupPackageCodec()
    private val content = setOf(BackupContent.DATABASE, BackupContent.PREFERENCES, BackupContent.FILES, BackupContent.SECRETS)

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), InfinityDatabase::class.java)
            .allowMainThreadQueries().build()
        base = Files.createTempDirectory(Path.of(System.getProperty("user.dir")), ".infinity-cut-backup-test")
        val files = Files.createDirectory(base.resolve("source"))
        val restore = Files.createDirectory(base.resolve("restore"))
        source = RoomBackupDataSource(db, EmptyPreferences(), EmptySecrets(), setOf(files), restore, "test",
            journalAuthenticator = TestRestoreJournalAuthenticator, restoreFileOperations = TestRestoreFileOperations())
    }

    @After fun close() { db.close(); base.toFile().deleteRecursively() }

    private fun production() = Production("p", "剪辑项目", ProductionKind.FILM, "productions/p", createdAt = 1, updatedAt = 1,
        seasons = listOf(Season("S1", 1, episodes = listOf(Episode("S1E01", 1, "集", scenes = listOf(Scene("SC01", 1, "场",
            shots = listOf(Shot("SC01-01", "标题卡", durationSeconds = 2.0)))))))))

    private suspend fun store(p: Production, serialized: String = json.encodeToString(p)) {
        db.agentDao().insert(AgentEntity("agent", "助手", createdAt = 1))
        db.productionDao().insert(ProductionEntity(p.id, p.title, p.rootPath, 1, serialized, null, null, p.createdAt, p.updatedAt))
    }

    private suspend fun packageBytes(): ByteArray {
        val snapshot = source.snapshot(content)
        return try { codec.encode(snapshot, BackupOptions(content)) } finally { snapshot.wipe() }
    }

    @Test fun `完整备份恢复剪辑冻结字幕导出记录和删除编号`() = runBlocking {
        var p = ProductionCuts.create(production(), "S1E01", emptyMap(), 2)
        val first = p.cuts.single()
        p = ProductionCuts.delete(p, first.id)
        p = ProductionCuts.create(p, "S1E01", emptyMap(), 3)
        val cut = p.cuts.single()
        p = ProductionCuts.setSubtitles(p, cut.id, true)
        p = ProductionCuts.registerExport(p, cut.id, CutExportRecord(ProductionCuts.videoPath(p, cut), ProductionCuts.subtitlePath(p, cut), 2.0, 100, 4))
        store(p)
        val bytes = packageBytes()
        db.clearAllTables()
        codec.decode(bytes, null).use { source.restore(it) }
        val restored = json.decodeFromString<Production>(db.productionDao().get("p")!!.snapshot)
        assertThat(restored).isEqualTo(p)
        assertThat(restored.cuts.single().number).isEqualTo(2)
        val afterDelete = ProductionCuts.delete(restored, cut.id)
        assertThat(ProductionCuts.create(afterDelete, "S1E01", emptyMap(), 5).cuts.single().number).isEqualTo(3)
    }

    @Test fun `旧备份快照缺少剪辑字段时恢复为空列表与空编号记录`() = runBlocking {
        val p = production()
        val old = JsonObject(Json.parseToJsonElement(json.encodeToString(p)).jsonObject - "cuts" - "cutVersionHighWatermarks")
        store(p, old.toString())
        val bytes = packageBytes()
        db.clearAllTables()
        codec.decode(bytes, null).use { source.restore(it) }
        val restored = json.decodeFromString<Production>(db.productionDao().get("p")!!.snapshot)
        assertThat(restored.cuts).isEmpty()
        assertThat(restored.cutVersionHighWatermarks).isEmpty()
    }

    @Test fun `备份恢复拒绝剪辑无效镜头引用`() = runBlocking {
        val valid = ProductionCuts.create(production(), "S1E01", emptyMap(), 2)
        val cut = valid.cuts.single()
        val invalid = valid.copy(cuts = listOf(cut.copy(clips = listOf(cut.clips.single().copy(shotCode = "SC01-99")))))
        store(invalid)
        val bytes = packageBytes()
        val failure = codec.decode(bytes, null).use { runCatching { source.restore(it) }.exceptionOrNull() }
        assertThat(failure).isInstanceOf(BackupValidationException::class.java)
        assertThat(failure?.message).contains("制作项目快照无效")
    }

    @Test fun `完整备份暂存和恢复兼容旧制作阶段及预算字段`() = runBlocking {
        storeLegacyProjects()
        val bytes = packageBytes()
        codec.decode(bytes, null).use { source.validateStaged(it) }
        db.clearAllTables()
        codec.decode(bytes, null).use { source.restore(it) }
        assertRestoredLegacyProjects()
    }

    @Test fun `同步接收校验和启动分层恢复均兼容旧制作阶段`() = runBlocking {
        storeLegacyProjects()
        val ticket = AtomicFile(base.resolve("pending.bin").toFile())
        val cryptor = PendingRestoreStoreTest.TestCryptor(ByteArray(32) { 7 })
        val pending = AndroidPendingRestoreStore(ticket, cryptor)
        val cache = Files.createDirectory(base.resolve("cache"))
        val packages = RepositorySyncPackageStore(lazy {
            BackupRepository(source, codec, KtorWebDavBackupClient(), pending, cacheDirectory = cache)
        })
        val packageFile = base.resolve("sync.iwb")
        val password = "test-sync-password".toCharArray()
        try {
            val layers = setOf(BackupLayer.CORE, BackupLayer.SESSIONS)
            val summary = packages.export(packageFile, layers, password)
            val offer = SyncOffer(
                1, 3, SyncOffer.SNAPSHOT_REPLACE, SyncOffer.CAPABILITIES, SyncScope(layers, summary.layers, false),
                checkNotNull(summary.manifestDigest), checkNotNull(summary.packageSha256), Files.size(packageFile), "测试设备",
            )
            db.clearAllTables()
            val tx = "legacy-production-sync"
            packages.stage(tx, packageFile, password, offer)
            assertThat(Files.exists(packageFile)).isFalse()
            packages.authorize(tx)
            val reopened = AndroidPendingRestoreStore(ticket, cryptor)
            val startup = BackupRuntime(source, reopened, codec)
            assertThat(startup.recoverBeforeWriters()).isEqualTo(BackupStartupState.Ready)
            assertThat(startup.hasCompletedRestore(tx)).isTrue()
            assertThat(reopened.read()).isNull()
            assertRestoredLegacyProjects()
        } finally { password.fill('\u0000') }
    }

    @Test fun `旧制作快照只兼容后处理阶段缺失并保留领域校验原因`() = runBlocking {
        val p = production()
        store(p)
        val legacy = p.stages.filterNot { it.stage == ProductionStage.POST_PROCESS }
        val invalid = listOf(
            p.copy(stages = legacy + legacy.first()),
            p.copy(stages = legacy.dropLast(1)),
            p.copy(stages = legacy, rootPath = "../out"),
            p.copy(stages = legacy, policyChangedAt = 2),
        )
        for (project in invalid) {
            db.productionDao().update(db.productionDao().get(p.id)!!.copy(snapshot = json.encodeToString(project)))
            val bytes = packageBytes()
            for (restore in listOf(false, true)) {
                val failure = codec.decode(bytes, null).use {
                    runCatching { if (restore) source.restore(it) else source.validateStaged(it) }.exceptionOrNull()
                }
                assertThat(failure).isInstanceOf(BackupValidationException::class.java)
                assertThat(failure?.message).isEqualTo("制作项目快照无效")
                assertThat(failure?.cause).isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    private suspend fun storeLegacyProjects() {
        val plain = production()
        val derived = plain.copy(id = "derived", rootPath = "productions/derived", seasons = plain.seasons.map { season ->
            season.copy(episodes = season.episodes.map { episode ->
                episode.copy(scenes = episode.scenes.map { scene ->
                    scene.copy(shots = scene.shots.map { shot ->
                        shot.copy(takes = listOf(
                            Take("one", "productions/derived/one.mp4", TakeSource("生成"), 1),
                            Take("two", "productions/derived/two.mp4", TakeSource("后处理"), 2,
                                derivedFrom = TakeDerivation("one", "超分")),
                        ))
                    })
                })
            })
        })
        db.agentDao().insert(AgentEntity("agent", "助手", createdAt = 1))
        for (project in listOf(plain, derived)) {
            val legacy = project.copy(stages = project.stages.filterNot { it.stage == ProductionStage.POST_PROCESS })
            val serialized = JsonObject(json.encodeToJsonElement(Production.serializer(), legacy).jsonObject +
                ("budgetCents" to JsonPrimitive(300))).toString()
            db.productionDao().insert(ProductionEntity(project.id, project.title, project.rootPath, 1, serialized, null, null, 1, 1))
            db.sessionDao().insert(SessionEntity(project.id, "agent", createdAt = 1, updatedAt = 1))
            db.productionDao().bind(SessionProductionEntity(project.id, project.id, active = true, boundAt = 1))
        }
    }

    private suspend fun assertRestoredLegacyProjects() {
        val panel = ProductionRepository(db, object : ProductionWorkspaceFiles {
            override suspend fun read(sessionId: String, path: String): ByteArray? = null
            override suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?) = Unit
            override suspend fun isImageOrVideo(sessionId: String, path: String) = false
        })
        for ((id, status) in mapOf("p" to StageStatus.SKIPPED, "derived" to StageStatus.IN_PROGRESS)) {
            val row = checkNotNull(db.productionDao().get(id))
            assertThat(json.decodeFromString<Production>(row.snapshot).stages).hasSize(7)
            val restored = checkNotNull(panel.get(id))
            assertThat(restored.revision).isEqualTo(1)
            assertThat(restored.production.stages.map { it.stage }).containsExactlyElementsIn(ProductionStage.entries).inOrder()
            assertThat(restored.production.stageStatus(ProductionStage.POST_PROCESS)).isEqualTo(status)
        }
    }

    private class EmptyPreferences : TransactionalBackupPreferenceStore {
        override suspend fun snapshot(maxTotalBytes: Long) = BackupPreferenceSnapshot(emptyList(), emptySet())
        override suspend fun preflightRestore(txId: String, before: BackupPreferenceSnapshot, after: BackupPreferenceSnapshot) = Unit
        override suspend fun prepare(txId: String, before: BackupPreferenceSnapshot, after: BackupPreferenceSnapshot) = Unit
        override suspend fun commitPrepared(txId: String) = Unit
        override suspend fun rollbackPrepared(txId: String) = Unit
        override suspend fun finalizePrepared(txId: String) = Unit
    }

    private class EmptySecrets : TransactionalBackupSecretStore {
        override suspend fun ids() = emptySet<SecretId>()
        override suspend fun snapshot(ids: Set<SecretId>, maxTotalBytes: Long) = emptyMap<SecretId, ByteArray>()
        override suspend fun prepare(txId: String, before: Map<SecretId, ByteArray>, after: Map<SecretId, ByteArray>) = Unit
        override suspend fun commitPrepared(txId: String) = Unit
        override suspend fun rollbackPrepared(txId: String) = Unit
        override suspend fun finalizePrepared(txId: String) = Unit
    }
}
