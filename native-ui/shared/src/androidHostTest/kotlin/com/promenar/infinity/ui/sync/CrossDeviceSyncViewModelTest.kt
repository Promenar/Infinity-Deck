package com.promenar.infinity.ui.sync

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupLayerStats
import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.engine.SyncProgress
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.data.sync.engine.SyncTransferPhase
import org.junit.jupiter.api.Test

class CrossDeviceSyncViewModelTest {
    @Test
    fun `默认同步范围全选 5 层且估算正确合计并校验 512 MiB 上限`() {
        assertThat(SyncDefaults.DEFAULT_LAYERS).containsExactlyElementsIn(BackupLayer.entries)
        val estimates = mapOf(
            BackupLayer.CORE to BackupLayerStats(12, 12L * 1024 * 1024),
            BackupLayer.KNOWLEDGE to BackupLayerStats(8, 18L * 1024 * 1024),
            BackupLayer.SESSIONS to BackupLayerStats(20, 20L * 1024 * 1024),
            BackupLayer.WORKSPACE_FILES to BackupLayerStats(5, 500L * 1024 * 1024),
            BackupLayer.SECRETS to BackupLayerStats(4, 4096L),
        )
        assertThat(estimatedSelectedSyncBytes(SyncDefaults.DEFAULT_LAYERS, emptyMap())).isNull()
        val total = estimatedSelectedSyncBytes(SyncDefaults.DEFAULT_LAYERS, estimates)
        assertThat(total).isEqualTo(550L * 1024 * 1024 + 4096L)
        assertThat(isSyncEstimateOverLimit(total)).isTrue()

        val withoutFiles = estimatedSelectedSyncBytes(SyncDefaults.DEFAULT_LAYERS - BackupLayer.WORKSPACE_FILES, estimates)
        assertThat(withoutFiles).isEqualTo(50L * 1024 * 1024 + 4096L)
        assertThat(isSyncEstimateOverLimit(withoutFiles)).isFalse()
    }

    @Test
    fun `倒计时、字节、确认进度与传输速率格式化稳定且无溢出`() {
        assertThat(formatSyncCountdown(272)).isEqualTo("04:32")
        assertThat(formatSyncCountdown(-5)).isEqualTo("00:00")
        assertThat(formatCompactBytes(512L)).isEqualTo("512 B")
        assertThat(formatCompactBytes(1536L)).isEqualTo("1.5 KB")
        assertThat(formatCompactBytes(48L * 1024 * 1024 + 614 * 1024)).isEqualTo("48.6 MB")
        assertThat(formatConfirmedPair(33_100_000L, 48_600_000L)).isEqualTo("31.6/46.3 MB")
        assertThat(formatTransferRate(24L * 1024 * 1024 + 819 * 1024)).isEqualTo("24.8 MB/s")
        assertThat(formatTransferRate(640 * 1024L)).isEqualTo("640 KB/s")
    }

    @Test
    fun `4 阶段传输进度清单映射正确`() {
        val progress = SyncProgress(
            confirmedBytes = 10L * 1024 * 1024,
            totalBytes = 20L * 1024 * 1024,
            bytesPerSecond = 5L * 1024 * 1024,
            etaSeconds = 2L,
            currentChunk = 3,
            totalChunks = 5,
            phase = SyncTransferPhase.TRANSFERRING,
        )
        assertThat(transferChecklistStates(SyncSessionState.Transfer(progress))).containsExactly(
            SyncStepState.DONE,
            SyncStepState.ACTIVE,
            SyncStepState.PENDING,
            SyncStepState.PENDING,
        ).inOrder()

        assertThat(
            transferChecklistStates(SyncSessionState.Validating(progress.copy(phase = SyncTransferPhase.VERIFYING))),
        ).containsExactly(
            SyncStepState.DONE,
            SyncStepState.DONE,
            SyncStepState.ACTIVE,
            SyncStepState.PENDING,
        ).inOrder()

        assertThat(transferChecklistStates(SyncSessionState.ReadyToRestart)).containsExactly(
            SyncStepState.DONE,
            SyncStepState.DONE,
            SyncStepState.DONE,
            SyncStepState.ACTIVE,
        ).inOrder()

        assertThat(transferChecklistStates(SyncSessionState.Completed)).containsExactly(
            SyncStepState.DONE,
            SyncStepState.DONE,
            SyncStepState.DONE,
            SyncStepState.DONE,
        ).inOrder()
    }
}
