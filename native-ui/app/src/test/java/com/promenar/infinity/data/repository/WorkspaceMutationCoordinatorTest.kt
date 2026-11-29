package com.promenar.infinity.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

class WorkspaceMutationCoordinatorTest {
    @Test
    fun `取消跨根长期登记会释放已登记的根并归还身份保护`() = runBlocking<Unit> {
        val first = Files.createTempDirectory("infinity-lease-first")
        val second = Files.createTempDirectory("infinity-lease-second")
        val coordinator = WorkspaceExternalMutationCoordinator
        val gateEntered = CompletableDeferred<Unit>()
        val releaseGate = CompletableDeferred<Unit>()
        try {
            val blocker = async {
                coordinator.indexedMutation(second) {
                    gateEntered.complete(Unit)
                    releaseGate.await()
                }
            }
            gateEntered.await()
            var restored = 0
            val starting = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                coordinator.beginLinuxCommand(first.toFile(), second.toFile(), longRunning = true) {
                    suspend { restored++ }
                }
            }
            assertThat(coordinator.hasLongTasks(first)).isTrue()
            starting.cancel()
            starting.join()
            assertThat(restored).isEqualTo(1)
            assertThat(coordinator.hasLongTasks(first)).isFalse()
            assertThat(coordinator.hasLongTasks(second)).isFalse()
            releaseGate.complete(Unit)
            blocker.await()
        } finally {
            releaseGate.complete(Unit)
            Files.delete(first)
            Files.delete(second)
        }
    }

    @Test
    fun `active root identity is pinned while bounded cache trims`() = runBlocking<Unit> {
        val base = Files.createTempDirectory(Path.of(System.getProperty("user.dir")), ".workspace-coordinator")
        val holder = Files.createDirectory(base.resolve("holder"))
        val blockerEntered = CompletableDeferred<Unit>()
        val releaseBlocker = CompletableDeferred<Unit>()
        try {
            val blocker = async(Dispatchers.Default) {
                WorkspaceMutationCoordinator.withRoot(holder) {
                    blockerEntered.complete(Unit)
                    releaseBlocker.await()
                }
            }
            blockerEntered.await()
            val waiter = async(Dispatchers.Default) {
                WorkspaceMutationCoordinator.withBoundRoot(holder, "holder-identity") { }
            }
            kotlinx.coroutines.delay(100)
            repeat(4_097) { index ->
                WorkspaceMutationCoordinator.bindIdentityForTesting(base.resolve("root-$index"), "identity-$index")
            }

            assertThat(WorkspaceMutationCoordinator.expectedIdentity(holder)).isEqualTo("holder-identity")
            releaseBlocker.complete(Unit)
            blocker.await()
            waiter.await()
        } finally {
            releaseBlocker.complete(Unit)
            base.toFile().deleteRecursively()
        }
    }
}
