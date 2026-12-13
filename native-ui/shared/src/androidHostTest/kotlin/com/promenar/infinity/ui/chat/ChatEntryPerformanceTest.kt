package com.promenar.infinity.ui.chat

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.artifact.WorkspaceChangedFile
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateBoardSnapshot
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Test

class ChatEntryPerformanceTest {

    @Test
    fun `增量工作区改动索引对已缓存消息零重复解析且步骤增长时精准增量补算`() {
        val parseCount = AtomicInteger(0)
        val index = IncrementalWorkspaceChangesIndex(
            maxEntries = 32,
            parser = { messageId, steps ->
                parseCount.incrementAndGet()
                listOf(WorkspaceChangedFile("/$messageId-${steps.size}.md", messageId, steps.size.toLong()))
            },
        )
        val m1 = assistantMessage("m1", stepCount = 2)
        val m2 = assistantMessage("m2", stepCount = 1)
        val plain = Message(id = "u1", role = MessageRole.USER, content = "hi")

        // 冷态尚未命中缓存，同步查询返回 null，交由后台线程解析。
        assertThat(index.getIfAllCached(listOf(plain, m1, m2))).isNull()

        val first = index.resolveAll(listOf(plain, m1, m2))
        assertThat(first.map { it.path }).containsExactly("/m1-2.md", "/m2-1.md").inOrder()
        assertThat(parseCount.get()).isEqualTo(2)

        // 全部命中后同步直出，不触发任何解析。
        val syncHit = index.getIfAllCached(listOf(plain, m1, m2))
        assertThat(syncHit).isEqualTo(first)
        assertThat(index.resolveAll(listOf(plain, m1, m2))).isEqualTo(first)
        assertThat(parseCount.get()).isEqualTo(2)

        // 仅新增 m3 与 m2 步骤数变化时，m1 直接复用缓存，只解析变化的 2 条消息。
        val m2Grown = assistantMessage("m2", stepCount = 3)
        val m3 = assistantMessage("m3", stepCount = 1)
        assertThat(index.getIfAllCached(listOf(plain, m1, m2Grown, m3))).isNull()

        val second = index.resolveAll(listOf(plain, m1, m2Grown, m3))
        assertThat(second.map { it.path }).containsExactly("/m1-2.md", "/m2-3.md", "/m3-1.md").inOrder()
        assertThat(parseCount.get()).isEqualTo(4)
    }

    @Test
    fun `CanvasInvocationCache 命中后不重复解析 JSON 且无关步骤短路返回空`() {
        val parseCalls = AtomicInteger(0)
        val cache = CanvasInvocationCache(
            maxEntries = 16,
            parser = { steps ->
                parseCalls.incrementAndGet()
                parseCanvasTurnInvocations(steps)
            },
        )
        val canvasSteps = listOf(
            ExecutionStep(id = "c1", type = "tool_call", toolName = "canvas_create", toolCallId = "call-1"),
            ExecutionStep(
                id = "r1",
                type = "tool_result",
                toolCallId = "call-1",
                content = """{"canvasId":"cv-1","title":"仪表盘","version":2}""",
            ),
        )
        assertThat(cache.get(canvasSteps)).isNull()

        val first = cache.getOrPut(canvasSteps)
        val second = cache.getOrPut(canvasSteps.toList())
        assertThat(first.references).containsExactly(CanvasInvocation("cv-1", "仪表盘", 2))
        assertThat(second).isEqualTo(first)
        assertThat(cache.get(canvasSteps)).isEqualTo(first)
        assertThat(parseCalls.get()).isEqualTo(1)

        // 普通命令步骤不含 canvasId / artifactId，直接短路返回空且不触发 JSON 解析。
        val shellSteps = listOf(
            ExecutionStep(id = "s1", type = "tool_call", toolName = "shell_exec", toolCallId = "call-2"),
            ExecutionStep(id = "s2", type = "tool_result", toolCallId = "call-2", content = "{invalid json"),
        )
        assertThat(hasPotentialCanvasOrArtifactResult(shellSteps)).isFalse()
        assertThat(parseCanvasTurnInvocations(shellSteps)).isEqualTo(CanvasTurnInvocations.EMPTY)
    }

    @Test
    fun `ChatSessionDockCache 按会话隔离并按 LRU 上限淘汰`() {
        val cache = ChatSessionDockCache(maxEntries = 2)
        val boardA = StateBoardSnapshot(revision = 7L, board = StateBoard(title = "雾港灯塔", fields = emptyList()))
        val stepsA = listOf(TaskStep(id = "t1", title = "检查灯塔电源", status = "in_progress"))

        cache.putTaskTree("sA", stepsA)
        cache.putTaskGoal("sA", "重启灯塔")
        cache.putStateBoard("sA", boardA)

        val snapA = cache.get("sA")
        assertThat(snapA).isNotNull()
        assertThat(snapA!!.activeTaskTree).isEqualTo(stepsA)
        assertThat(snapA.activeTaskGoal).isEqualTo("重启灯塔")
        assertThat(snapA.stateBoard).isEqualTo(boardA)
        assertThat(cache.get("sB")).isNull()

        cache.putTaskGoal("sB", "会话B目标")
        // 再次读取 sA，再插入 sC，应淘汰最久未用的 sB。
        assertThat(cache.get("sA")).isNotNull()
        cache.putTaskGoal("sC", "会话C目标")

        assertThat(cache.size()).isEqualTo(2)
        assertThat(cache.get("sB")).isNull()
        assertThat(cache.get("sA")?.stateBoard).isEqualTo(boardA)
        assertThat(cache.get("sC")?.activeTaskGoal).isEqualTo("会话C目标")
    }

    @Test
    fun `chatComposerInsets 校准无运行坞与带运行坞估算高度且实测高度优先`() {
        val noDock = chatComposerInsets(0.dp, runDockVisible = false)
        assertThat(noDock.contentBottom).isEqualTo(ChatComposerEstimatedHeight + ChatTailReserve)
        assertThat(noDock.fabBottom).isEqualTo(ChatComposerEstimatedHeight + 16.dp)

        val withDock = chatComposerInsets(0.dp, runDockVisible = true)
        assertThat(withDock.contentBottom - noDock.contentBottom).isEqualTo(ChatComposerRunDockEstimatedHeight)
        assertThat(withDock.streamingOverlap - noDock.streamingOverlap).isEqualTo(ChatComposerRunDockEstimatedHeight)

        // 实测高度有效时不受估算开关影响。
        val measured = chatComposerInsets(172.dp, runDockVisible = true)
        assertThat(measured.contentBottom).isEqualTo(188.dp)
    }

    @Test
    fun `ChatComposerHeightCache 按运行坞形态与屏幕密度隔离记录实测像素高度`() {
        val cache = ChatComposerHeightCache()
        cache.record(hasRunDock = false, heightPx = 348, density = 3f, fontScale = 1f)
        cache.record(hasRunDock = true, heightPx = 492, density = 3f, fontScale = 1f)
        cache.record(hasRunDock = true, heightPx = 540, density = 3f, fontScale = 1.3f)

        assertThat(cache.get(hasRunDock = false, density = 3f, fontScale = 1f)).isEqualTo(348)
        assertThat(cache.get(hasRunDock = true, density = 3f, fontScale = 1f)).isEqualTo(492)
        assertThat(cache.get(hasRunDock = true, density = 3f, fontScale = 1.3f)).isEqualTo(540)
        assertThat(cache.get(hasRunDock = false, density = 2f, fontScale = 1f)).isNull()
    }

    @Test
    fun `RunDockEntryTransitionPolicy 区分冷启首帧回源与实时状态切换`() {
        // 1. 首帧即命中缓存：保持稳态，不递增 snapGeneration。
        val hotPolicy = RunDockEntryTransitionPolicy(enteredAtMs = 1_000L, initiallyVisible = true)
        assertThat(hotPolicy.previewSnapGeneration(visible = true, isGenerating = false, nowMs = 1_010L)).isEqualTo(0)
        assertThat(hotPolicy.commit(visible = true, isGenerating = false, nowMs = 1_010L)).isFalse()

        // 2. 冷启首帧为隐藏，450ms 内非生成态首次到达：瞬时对齐一次。
        val coldPolicy = RunDockEntryTransitionPolicy(enteredAtMs = 1_000L, initiallyVisible = false)
        assertThat(coldPolicy.previewSnapGeneration(visible = true, isGenerating = false, nowMs = 1_120L)).isEqualTo(1)
        assertThat(coldPolicy.commit(visible = true, isGenerating = false, nowMs = 1_120L)).isTrue()
        assertThat(coldPolicy.snapGeneration).isEqualTo(1)
        // 之后在会话内收起再重新展开时保留完整动画，不再瞬时对齐。
        assertThat(coldPolicy.commit(visible = false, isGenerating = false, nowMs = 1_200L)).isFalse()
        assertThat(coldPolicy.commit(visible = true, isGenerating = false, nowMs = 1_250L)).isFalse()
        assertThat(coldPolicy.snapGeneration).isEqualTo(1)

        // 3. 450ms 内因用户发送进入生成态：保留展开动效。
        val generatingPolicy = RunDockEntryTransitionPolicy(enteredAtMs = 1_000L, initiallyVisible = false)
        assertThat(generatingPolicy.commit(visible = true, isGenerating = true, nowMs = 1_100L)).isFalse()
        assertThat(generatingPolicy.snapGeneration).isEqualTo(0)

        // 4. 超过 450ms 窗口后出现运行坞（如后台任务或审批到来）：保留展开动效。
        val latePolicy = RunDockEntryTransitionPolicy(enteredAtMs = 1_000L, initiallyVisible = false)
        assertThat(latePolicy.commit(visible = true, isGenerating = false, nowMs = 1_600L)).isFalse()
        assertThat(latePolicy.snapGeneration).isEqualTo(0)
    }

    @Test
    fun `ChatExactAlarmCache 缓存授权状态避免会话首帧同步Binder并支持重置`() {
        ChatExactAlarmCache.resetForTesting()
        try {
            assertThat(ChatExactAlarmCache.initial()).isFalse()
            ChatExactAlarmCache.update(true)
            assertThat(ChatExactAlarmCache.initial()).isTrue()
            ChatExactAlarmCache.update(false)
            assertThat(ChatExactAlarmCache.initial()).isFalse()
        } finally {
            ChatExactAlarmCache.resetForTesting()
        }
    }

    @Test
    fun `会话进入消除首帧staticCompositionLocal重置且基线配置文件完整声明核心热点`() {
        val nativeUiRoot = findNativeUiRoot()
        val route = resolveSharedSource(nativeUiRoot, "ui/chat/ChatRoute.kt").readText()
        val routeAndroid = resolveSharedSource(nativeUiRoot, "ui/chat/ChatRouteAndroid.kt").readText()
        val screen = resolveSharedSource(nativeUiRoot, "ui/chat/ChatScreen.kt").readText()
        val baselineProfile = nativeUiRoot.resolve("app/src/main/baseline-prof.txt")

        assertThat(route).doesNotContain("mutableStateOf(com.promenar.infinity.background.schedule.canScheduleExact(context))")
        assertThat(routeAndroid).doesNotContain("mutableStateOf(com.promenar.infinity.background.schedule.canScheduleExact(context))")
        assertThat(routeAndroid).contains("ChatExactAlarmCache.initial()")
        assertThat(route).contains("val chatBrowserAccess = remember(browserState, openBrowserFromLocal)")
        assertThat(route).contains("val imageAnnotationLauncher: ((String) -> Unit)? = remember(imageAnnotationAvailable)")

        assertThat(screen).contains("sessionId = activeSessionId,")
        assertThat(screen).contains("sessionKey = activeSessionId,")
        assertThat(screen).contains("@Immutable\ndata class ChatScreenActions(")

        assertThat(baselineProfile.isFile).isTrue()
        val rules = baselineProfile.readText()
        assertThat(rules).contains("HSPLcom/promenar/infinity/MainActivity*;->**(**)**")
        assertThat(rules).contains("HSPLcom/promenar/infinity/ui/chat/**;->**(**)**")
        assertThat(rules).contains("HPLcom/mikepenz/markdown/**;->**(**)**")
        assertThat(rules).contains("Lorg/intellij/markdown/**;")
        assertThat(rules).contains("HSPLandroidx/compose/runtime/**;->**(**)**")
    }

    private fun assistantMessage(id: String, stepCount: Int): Message = Message(
        id = id,
        role = MessageRole.ASSISTANT,
        content = "done",
        executionSteps = List(stepCount) { index ->
            ExecutionStep(id = "$id-step-$index", type = "tool_call", toolName = "read_file", toolCallId = "$id-c-$index")
        },
    )
}
