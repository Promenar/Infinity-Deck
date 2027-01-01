package com.promenar.infinity.data.session

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

class SessionWorkspaceRootPolicyTest {
    private lateinit var base: Path
    private lateinit var primary: Path
    private lateinit var legacy: Path
    private lateinit var restoreBase: Path
    private lateinit var policy: SessionWorkspaceRootPolicy

    @Before
    fun setUp() {
        base = Files.createTempDirectory("session-root-policy").toFile().canonicalFile.toPath()
        primary = Files.createDirectories(base.resolve("session_workspaces"))
        legacy = Files.createDirectories(base.resolve("workspaces"))
        restoreBase = Files.createDirectories(base.resolve("no_backup/backup-restore-runtime-v1"))
        policy = SessionWorkspaceRootPolicy(
            workspaceParent = primary,
            restoreParent = restoreBase,
            additionalParents = mapOf("workspaces" to legacy),
        )
    }

    @After
    fun tearDown() {
        if (::base.isInitialized && Files.exists(base)) {
            Files.walk(base).sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        }
    }

    @Test
    fun `支持主父目录、登记附加父目录与已验主备份恢复容器并往返解析一致`() {
        val primaryRoot = Files.createDirectories(primary.resolve("session-hash-1"))
        val legacyRoot = Files.createDirectories(legacy.resolve("legacy-session-1"))
        val txId = "e8529f84-66a1-465c-9fd5-a06577aa88e8"
        val container = Files.createDirectories(restoreBase.resolve("restore-$txId"))
        Files.writeString(container.resolve(".restore-owner"), txId)
        val restoredRoot = Files.createDirectories(container.resolve("root-abc123"))

        val v1 = policy.verifyPhysicalRoot(primaryRoot)
        assertThat(v1.physicalRoot).isEqualTo(primaryRoot)
        assertThat(v1.sourceRelativePath).isEqualTo("session-hash-1")
        assertThat(policy.resolveJournalSource(v1.sourceRelativePath)).isEqualTo(primaryRoot)

        val v2 = policy.verifyPhysicalRoot(legacyRoot)
        assertThat(v2.physicalRoot).isEqualTo(legacyRoot)
        assertThat(v2.sourceRelativePath).isEqualTo("parent/workspaces/legacy-session-1")
        assertThat(policy.resolveJournalSource(v2.sourceRelativePath)).isEqualTo(legacyRoot)

        val v3 = policy.verifyPhysicalRoot(restoredRoot)
        assertThat(v3.physicalRoot).isEqualTo(restoredRoot)
        assertThat(v3.sourceRelativePath).isEqualTo("backup-restore/restore-$txId/root-abc123")
        assertThat(policy.resolveJournalSource(v3.sourceRelativePath)).isEqualTo(restoredRoot)
    }

    @Test
    fun `备份恢复容器缺少或伪造owner标记或为符号链接时一律拒绝`() {
        val missingOwner = Files.createDirectories(restoreBase.resolve("restore-missing"))
        val missingRoot = Files.createDirectories(missingOwner.resolve("root-1"))
        assertSecurityFailure { policy.verifyPhysicalRoot(missingRoot) }
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-missing/root-1") }

        val mismatchOwner = Files.createDirectories(restoreBase.resolve("restore-mismatch"))
        Files.writeString(mismatchOwner.resolve(".restore-owner"), "other-tx")
        val mismatchRoot = Files.createDirectories(mismatchOwner.resolve("root-2"))
        assertSecurityFailure { policy.verifyPhysicalRoot(mismatchRoot) }
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-mismatch/root-2") }

        val symlinkOwnerDir = Files.createDirectories(restoreBase.resolve("restore-symowner"))
        val outsideMarker = Files.writeString(base.resolve("outside-owner"), "symowner")
        Files.createSymbolicLink(symlinkOwnerDir.resolve(".restore-owner"), outsideMarker)
        val symOwnerRoot = Files.createDirectories(symlinkOwnerDir.resolve("root-3"))
        assertSecurityFailure { policy.verifyPhysicalRoot(symOwnerRoot) }

        val oversizedOwner = Files.createDirectories(restoreBase.resolve("restore-huge"))
        Files.writeString(oversizedOwner.resolve(".restore-owner"), "a".repeat(200))
        val hugeRoot = Files.createDirectories(oversizedOwner.resolve("root-4"))
        assertSecurityFailure { policy.verifyPhysicalRoot(hugeRoot) }

        val outsideContainer = Files.createDirectories(base.resolve("outside-container"))
        Files.writeString(outsideContainer.resolve(".restore-owner"), "linktx")
        val outsideChild = Files.createDirectories(outsideContainer.resolve("root-5"))
        val containerLink = Files.createSymbolicLink(restoreBase.resolve("restore-linktx"), outsideContainer)
        assertSecurityFailure { policy.verifyPhysicalRoot(containerLink.resolve("root-5")) }
        assertSecurityFailure { policy.verifyPhysicalRoot(outsideChild) }
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-linktx/root-5") }
    }

    @Test
    fun `拒绝符号链接根、未配置恢复目录、保留名与路径穿越`() {
        val outside = Files.createDirectories(base.resolve("outside-root"))
        val linkedRoot = Files.createSymbolicLink(primary.resolve("link-root"), outside)
        assertSecurityFailure { policy.verifyPhysicalRoot(linkedRoot) }
        assertSecurityFailure { policy.verifyPhysicalRoot(outside) }

        val txId = "valid-tx"
        val container = Files.createDirectories(restoreBase.resolve("restore-$txId"))
        Files.writeString(container.resolve(".restore-owner"), txId)
        val restoredRoot = Files.createDirectories(container.resolve("root-ok"))
        val primaryOnlyPolicy = SessionWorkspaceRootPolicy(workspaceParent = primary)
        assertSecurityFailure { primaryOnlyPolicy.verifyPhysicalRoot(restoredRoot) }
        assertSecurityFailure { primaryOnlyPolicy.resolveJournalSource("backup-restore/restore-$txId/root-ok") }

        listOf(
            "",
            "/abs",
            "../outside",
            "a\\b",
            ".infinity_session_deletions",
            ".recycle_bin",
            "backup-restore/restore-$txId/.restore-owner",
            "backup-restore/restore-$txId/.restore-cleanup-owner",
            "backup-restore/not-restore/root-ok",
            "backup-restore/restore-$txId/nested/root-ok",
            "parent/unknown/root-ok",
            "unknown/a/b",
            "two/segments",
        ).forEach { bad ->
            assertSecurityFailure { policy.resolveJournalSource(bad) }
        }
    }

    @Test
    fun `存在恢复清理标记或活跃恢复journal或可写符号链接祖先或冲突附加父目录时一律拒绝`() {
        val txId = "guard-tx"
        val container = Files.createDirectories(restoreBase.resolve("restore-$txId"))
        Files.writeString(container.resolve(".restore-owner"), txId)
        val restoredRoot = Files.createDirectories(container.resolve("root-guard"))

        // 1) 存在 .restore-cleanup-owner 时拒绝
        val cleanupMarker = Files.writeString(container.resolve(".restore-cleanup-owner"), "next-tx")
        assertSecurityFailure { policy.verifyPhysicalRoot(restoredRoot) }
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-$txId/root-guard") }
        Files.delete(cleanupMarker)

        // 2) restoreBase 存在活跃 .restore-journal.json 时拒绝
        val activeJournal = Files.writeString(restoreBase.resolve(".restore-journal.json"), "{}")
        assertSecurityFailure { policy.verifyPhysicalRoot(restoredRoot) }
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-$txId/root-guard") }
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-gone/root-x", allowMissingRestoreContainer = true) }
        Files.delete(activeJournal)

        // 3) 可写祖先符号链接必须拒绝
        val symlinkedAncestor = Files.createSymbolicLink(base.resolve("writable-link"), restoreBase)
        assertSecurityFailure { policy.verifyPhysicalRoot(symlinkedAncestor.resolve("restore-$txId/root-guard")) }

        // 4) 大小写变体 .Restore* 保留名拒绝
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-$txId/.Restore-Custom") }

        // 5) 附加父目录与恢复目录重叠时拒绝
        val overlappingPolicy = SessionWorkspaceRootPolicy(
            workspaceParent = primary,
            restoreParent = restoreBase,
            additionalParents = mapOf("bad" to restoreBase),
        )
        assertSecurityFailure { overlappingPolicy.verifyPhysicalRoot(restoredRoot) }
        assertSecurityFailure { overlappingPolicy.resolveJournalSource("parent/bad/root-guard") }

        // 6) DB_COMMITTED 终态容忍已回收的恢复容器，PREPARED 仍严格拒绝
        assertSecurityFailure { policy.resolveJournalSource("backup-restore/restore-gone/root-x", allowMissingRestoreContainer = false) }
        val resolvedMissing = policy.resolveJournalSource("backup-restore/restore-gone/root-x", allowMissingRestoreContainer = true)
        assertThat(resolvedMissing).isEqualTo(restoreBase.resolve("restore-gone/root-x"))
    }

    @Test
    fun `session delete诊断事件保留布尔deleted与结果错误码`() {
        val projected = com.promenar.infinity.startup.diagnostics.DiagnosticRedactor.projectStructuredFields(
            "session.delete",
            mapOf(
                "sessionId" to kotlinx.serialization.json.JsonPrimitive("session-1"),
                "retentionMode" to kotlinx.serialization.json.JsonPrimitive("ARCHIVE_TO_KNOWLEDGE"),
                "deleted" to kotlinx.serialization.json.JsonPrimitive(false),
                "outcome" to kotlinx.serialization.json.JsonPrimitive("Failed"),
                "errorCode" to kotlinx.serialization.json.JsonPrimitive("INVALID_TARGET"),
            ),
        )
        assertThat(projected["deleted"]?.toString()).isEqualTo("false")
        assertThat(projected["retentionMode"]?.toString()).isEqualTo("\"ARCHIVE_TO_KNOWLEDGE\"")
        assertThat(projected["outcome"]?.toString()).isEqualTo("\"Failed\"")
        assertThat(projected["errorCode"]?.toString()).isEqualTo("\"INVALID_TARGET\"")
    }

    private fun assertSecurityFailure(block: () -> Unit) {
        val error = runCatching(block).exceptionOrNull()
        assertThat(error).isInstanceOf(SecurityException::class.java)
    }
}
