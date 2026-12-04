package com.promenar.infinity.ui.canvas

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.artifact.ArtifactCandidate
import com.promenar.infinity.data.artifact.ArtifactException
import com.promenar.infinity.data.artifact.ArtifactFileSnapshot
import com.promenar.infinity.data.artifact.ArtifactKind
import com.promenar.infinity.data.artifact.ArtifactOrigin
import com.promenar.infinity.data.artifact.ArtifactSummary
import com.promenar.infinity.data.artifact.SessionArtifactRepository
import com.promenar.infinity.data.artifact.WorkspaceChangedFile
import com.promenar.infinity.data.canvas.CanvasDocument
import com.promenar.infinity.data.canvas.CanvasMetadata
import com.promenar.infinity.data.canvas.CanvasPatch
import com.promenar.infinity.data.canvas.CanvasStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CanvasSessionStateTest {

    @Test
    fun `CanvasSessionAccess 细粒度状态更新不改变访问句柄实例引用`() {
        val state = CanvasSessionState()
        val access = CanvasSessionAccess(
            sessionId = "s1",
            store = NoOpCanvasStore,
            state = state,
            open = {},
            openList = {},
        )
        val initialRef = access

        val meta = sampleCanvas("c1")
        val summary = sampleFileArtifact("f1", "/notes/a.md")
        val candidate = sampleCandidate("/notes/b.md")

        state.canvases = listOf(meta)
        state.loaded = true
        state.artifacts = listOf(summary)
        state.candidates = listOf(candidate)
        state.batchActionInProgress = true

        // 同一实例通过只读属性暴露最新细粒度状态，避免整体替换触发 staticCompositionLocalOf 全树重组。
        assertThat(access).isSameInstanceAs(initialRef)
        assertThat(access.canvases).containsExactly(meta)
        assertThat(access.loaded).isTrue()
        assertThat(access.listFailed).isFalse()
        assertThat(access.artifacts).containsExactly(summary)
        assertThat(access.candidates).containsExactly(candidate)
        assertThat(access.batchActionInProgress).isTrue()
    }

    @Test
    fun `CanvasSessionMemoryCache 命中合并快照并按 LRU 上限淘汰最旧会话`() {
        val cache = CanvasSessionMemoryCache(maxEntries = 3)
        val c1 = listOf(sampleCanvas("c1"))
        val f1 = listOf(sampleFileArtifact("a1", "/a.md"))

        cache.putCanvases("s1", c1)
        cache.putFileArtifacts("s1", f1)
        val hit1 = cache.get("s1")
        assertThat(hit1).isNotNull()
        assertThat(hit1!!.canvases).isEqualTo(c1)
        assertThat(hit1.fileArtifacts).isEqualTo(f1)
        assertThat(hit1.canvasesLoaded).isTrue()
        assertThat(hit1.effectiveArtifacts).isEqualTo(f1)

        cache.putCanvases("s2", listOf(sampleCanvas("c2")))
        cache.putCanvases("s3", listOf(sampleCanvas("c3")))
        // 访问 s1 使其变为最近使用，插入 s4 后应淘汰最久未用的 s2。
        assertThat(cache.get("s1")).isNotNull()
        cache.putCanvases("s4", listOf(sampleCanvas("c4")))

        assertThat(cache.size()).isEqualTo(3)
        assertThat(cache.get("s2")).isNull()
        assertThat(cache.get("s1")).isNotNull()
        assertThat(cache.get("s3")).isNotNull()
        assertThat(cache.get("s4")).isNotNull()
    }

    @Test
    fun `CanvasSessionMemoryCache 仅缓存画布时自动映射 effectiveArtifacts`() {
        val cache = CanvasSessionMemoryCache(maxEntries = 4)
        val canvases = listOf(sampleCanvas("c1"))

        cache.putCanvases("s1", canvases)
        val hit = cache.get("s1")

        assertThat(hit).isNotNull()
        assertThat(hit!!.fileArtifacts).isNull()
        assertThat(hit.effectiveArtifacts.map { it.id }).containsExactly("c1")
    }

    @Test
    fun `claimAllCandidates 具备同步防重入保护并在部分失败时准确汇报`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeArtifactRepository(
            publishGate = gate,
            failingPublishPaths = setOf("/bad.md"),
        )
        val cGood = sampleCandidate("/good.md")
        val cBad = sampleCandidate("/bad.md")
        val state = CanvasSessionState(candidates = listOf(cGood, cBad))
        val outcomes = mutableListOf<CandidateBatchOutcome>()

        val startedFirst = launchClaimAllCandidates(this, "s1", repo, state) { outcomes += it }
        assertThat(startedFirst).isTrue()
        assertThat(state.batchActionInProgress).isTrue()

        // 批量操作进行中再次触发必须被防重入拒绝。
        val startedSecond = launchClaimAllCandidates(this, "s1", repo, state) { outcomes += it }
        val ignoredWhileBusy = launchIgnoreAllCandidates(this, "s1", repo, state) { outcomes += it }
        assertThat(startedSecond).isFalse()
        assertThat(ignoredWhileBusy).isFalse()

        gate.complete(Unit)
        advanceUntilIdle()

        assertThat(state.batchActionInProgress).isFalse()
        assertThat(repo.publishedPaths).containsExactly("/good.md")
        // 成功的候选被移除，失败的候选保留等待用户处理或重试。
        assertThat(state.candidates).containsExactly(cBad)
        assertThat(outcomes).containsExactly(CandidateBatchOutcome(succeeded = 1, failed = 1))
    }

    @Test
    fun `ignoreAllCandidates 乐观清空并在部分失败时回补失败项且解除防重入`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeArtifactRepository(
            ignoreGate = gate,
            failingIgnorePaths = setOf("/locked.md"),
        )
        val cOk = sampleCandidate("/ok.md")
        val cLocked = sampleCandidate("/locked.md")
        val state = CanvasSessionState(candidates = listOf(cOk, cLocked))
        val outcomes = mutableListOf<CandidateBatchOutcome>()

        val started = launchIgnoreAllCandidates(this, "s1", repo, state) { outcomes += it }
        assertThat(started).isTrue()
        assertThat(state.batchActionInProgress).isTrue()
        // 乐观移除后候选立即可见为空，避免等待逐条写盘卡顿。
        assertThat(state.candidates).isEmpty()

        // 进行中防重入。
        assertThat(launchIgnoreAllCandidates(this, "s1", repo, state) { outcomes += it }).isFalse()

        gate.complete(Unit)
        advanceUntilIdle()

        assertThat(state.batchActionInProgress).isFalse()
        assertThat(repo.ignoredPaths).containsExactly("/ok.md")
        assertThat(state.candidates).containsExactly(cLocked)
        assertThat(outcomes).containsExactly(CandidateBatchOutcome(succeeded = 1, failed = 1))
    }

    @Test
    fun `全屏画布延迟缩略图预热调度器在命中精确或短SHA缓存时跳过并在关闭后只刷新最新一次`() {
        val fullSha = "0123456789abcdef1111222233334444555566667777888899990000aaaabbbb"
        val shortSha = thumbnailShortSha16(fullSha)
        val cachedKeys = mutableSetOf(
            CanvasThumbnailKey("s1", "c1", 1, true, shortSha),
        )
        val prewarmed = mutableListOf<DeferredCanvasThumbnailPrewarm>()
        val scheduler = DeferredCanvasThumbnailPrewarmScheduler(
            hasCachedThumbnail = { it in cachedKeys },
            prewarm = { prewarmed += it },
        )

        // 1. 命中磁盘槽位 16 位短 SHA 缓存：不登记，不触发预热。
        scheduler.recordLoaded(
            DeferredCanvasThumbnailPrewarm("s1", "c1", 1, true, "<p>v1</p>", fullSha),
        )
        assertThat(scheduler.hasPending()).isFalse()
        assertThat(scheduler.flushOnClose()).isFalse()
        assertThat(prewarmed).isEmpty()

        // 2. 内容发生变化（新 SHA 未命中缓存）：全屏打开期间不立即预热，多次切换版本仅保留最新。
        val newShaV2 = "aaaa1111bbbb2222cccc3333dddd4444eeee5555ffff66667777888899990000"
        val newShaV3 = "ffff9999eeee8888dddd7777cccc6666bbbb5555aaaa44443333222211110000"
        scheduler.recordLoaded(
            DeferredCanvasThumbnailPrewarm("s1", "c1", 2, true, "<p>v2</p>", newShaV2),
        )
        scheduler.recordLoaded(
            DeferredCanvasThumbnailPrewarm("s1", "c1", 3, true, "<p>v3</p>", newShaV3),
        )
        assertThat(prewarmed).isEmpty()
        assertThat(scheduler.hasPending()).isTrue()

        // 3. 关闭全屏释放交互 WebView 后再执行一次延迟预热，且二次 flush 幂等。
        assertThat(scheduler.flushOnClose()).isTrue()
        assertThat(scheduler.flushOnClose()).isFalse()
        assertThat(prewarmed).containsExactly(
            DeferredCanvasThumbnailPrewarm("s1", "c1", 3, true, "<p>v3</p>", newShaV3),
        )
    }

    private fun sampleCanvas(id: String) = CanvasMetadata(
        id = id,
        title = "Canvas $id",
        createdAt = 1L,
        updatedAt = 2L,
        currentVersion = 1,
        createdByMessageId = "m1",
        versions = listOf(1),
    )

    private fun sampleFileArtifact(id: String, path: String) = ArtifactSummary(
        id = id,
        kind = ArtifactKind.DOCUMENT,
        origin = ArtifactOrigin.CLAIMED,
        title = "Doc $id",
        createdAt = 1L,
        updatedAt = 2L,
        currentVersion = 1,
        createdByMessageId = null,
        sourcePath = path,
    )

    private fun sampleCandidate(path: String) = ArtifactCandidate(
        path = path,
        fileName = path.substringAfterLast('/'),
        kind = ArtifactKind.DOCUMENT,
        sizeBytes = 128L,
        changedByMessageId = "m1",
        changedAt = 10L,
    )

    private object NoOpCanvasStore : CanvasStore {
        override suspend fun list(sessionId: String): List<CanvasMetadata> = emptyList()
        override fun observe(sessionId: String): Flow<List<CanvasMetadata>> = emptyFlow()
        override suspend fun create(sessionId: String, title: String, html: String, createdByMessageId: String): CanvasDocument =
            error("unused")
        override suspend fun update(
            sessionId: String,
            id: String,
            html: String?,
            patches: List<CanvasPatch>?,
            expectedVersion: Int?,
        ): CanvasDocument = error("unused")
        override suspend fun read(sessionId: String, id: String, version: Int?): CanvasDocument? = null
        override suspend fun syncFromWorkspace(sessionId: String, id: String): CanvasDocument? = null
        override suspend fun deleteSession(sessionId: String) = Unit
        override suspend fun copySession(sourceSessionId: String, targetSessionId: String, messageIdMap: Map<String, String>) = Unit
    }

    private class FakeArtifactRepository(
        private val publishGate: CompletableDeferred<Unit>? = null,
        private val ignoreGate: CompletableDeferred<Unit>? = null,
        private val failingPublishPaths: Set<String> = emptySet(),
        private val failingIgnorePaths: Set<String> = emptySet(),
    ) : SessionArtifactRepository {
        val publishedPaths = mutableListOf<String>()
        val ignoredPaths = mutableListOf<String>()

        override fun observe(sessionId: String): Flow<List<ArtifactSummary>> = emptyFlow()

        override suspend fun publishFile(
            sessionId: String,
            path: String,
            title: String?,
            kind: ArtifactKind?,
            origin: ArtifactOrigin,
            messageId: String?,
        ): ArtifactSummary {
            publishGate?.await()
            if (path in failingPublishPaths) throw ArtifactException("IO", "failed $path")
            publishedPaths += path
            return ArtifactSummary(
                id = "art-$path",
                kind = ArtifactKind.DOCUMENT,
                origin = origin,
                title = path.substringAfterLast('/'),
                createdAt = 1L,
                updatedAt = 2L,
                currentVersion = 1,
                createdByMessageId = messageId,
                sourcePath = path,
            )
        }

        override suspend fun readFile(sessionId: String, id: String, version: Int?): ArtifactFileSnapshot? = null

        override suspend fun candidates(
            sessionId: String,
            changes: List<WorkspaceChangedFile>,
            excludedPathPrefixes: Set<String>,
        ): List<ArtifactCandidate> = emptyList()

        override suspend fun ignoreCandidate(sessionId: String, path: String) {
            ignoreGate?.await()
            if (path in failingIgnorePaths) throw ArtifactException("IO", "failed $path")
            ignoredPaths += path
        }
    }
}
