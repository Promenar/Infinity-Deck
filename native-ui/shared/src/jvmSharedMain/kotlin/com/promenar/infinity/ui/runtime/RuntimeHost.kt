package com.promenar.infinity.ui.runtime

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.domain.storage.RemoteTransferState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal enum class Destination { RECORDING, SESSION, LIBRARY, TRANSFERS, SETTINGS }

@Composable
internal fun RuntimeHost(
    allowPreview: Boolean = false,
    key: Any,
    compact: Boolean,
    mergedRail: Boolean = false,
    fromHeader: Boolean = false,
    enabled: Boolean = true,
    load: () -> RuntimeSources,
    navigate: (Destination,String) -> Unit,
    content: @Composable () -> Unit,
) {
    val source by produceState<RuntimeSources?>(null,key,enabled) {
        if (enabled) {
            flow { emit(load()) }.flowOn(Dispatchers.IO).map<RuntimeSources,RuntimeSources?> { it }
                .recoverSource(null).collect { value=it }
        }
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val visible = enabled && lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val foreground = visible && LocalWindowInfo.current.isWindowFocused
    var opened by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    var entryOver by remember { mutableStateOf(false) }
    var cardOver by remember { mutableStateOf(false) }
    val onEntry = remember { { over: Boolean -> entryOver = over } }
    val onCard = remember { { over: Boolean -> cardOver = over } }
    LaunchedEffect(entryOver, cardOver, opened, foreground, allowPreview) {
        when {
            opened || !foreground || !allowPreview -> { preview = false; entryOver = false; cardOver = false }
            entryOver || cardOver -> if (!preview) { delay(165); preview = true }
            preview -> { delay(330); preview = false }
        }
    }
    val journal = runtimeHistory()
    val unread = journal.unread
    LaunchedEffect(journal, visible) { if (visible) journal.prune() }
    val scope = rememberCoroutineScope()
    val inputs = remember(source) { source?.inputs()?.shareIn(scope,SharingStarted.WhileSubscribed(),1) }
    val signals = remember(source,inputs,visible) {
        if (visible && inputs!=null) source?.badges(inputs) ?: emptyFlow() else emptyFlow()
    }
    val badge by signals.collectAsState(Badge())
    val currentNavigate by rememberUpdatedState(navigate)
    val pageFlow = remember { MutableStateFlow(RuntimePage.Home) }
    val openSyncSettings = remember {
        {
            opened = false
            currentNavigate(Destination.SETTINGS, NavDestinations.CROSS_DEVICE_SYNC)
        }
    }
    val route = remember(pageFlow, openSyncSettings) {
        RuntimeRoute(
            start = RuntimePage.Home,
            active = foreground,
            count = badge.active,
            pageFlow = pageFlow,
            settings = openSyncSettings,
        )
    }
    SideEffect {
        if (route.active != foreground) route.active = foreground
        if (route.count != badge.active) route.count = badge.active
    }
    val togglePanel = remember(route) {
        {
            route.start = RuntimePage.Home
            route.pageFlow.value = RuntimePage.Home
            opened = !opened
        }
    }
    val closePanel = remember { { opened = false } }
    val openBackgroundSettings = remember {
        {
            opened = false
            currentNavigate(Destination.SETTINGS, NavDestinations.BACKGROUND_ACTIVITY)
        }
    }
    val pinPage: (RuntimePage) -> Unit = remember(route) {
        { target ->
            route.start = target
            route.pageFlow.value = target
            preview = false
            opened = true
        }
    }
    val entry = remember(opened,badge,foreground,unread,allowPreview,togglePanel) {
        RuntimeEntryState(badge.active, unread, unread > 0, opened, togglePanel,
            foreground, if (allowPreview) onEntry else null)
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalRuntimeEntry provides entry.takeIf{enabled},content=content)
        val data = source
        if (data==null && opened) {
            RuntimeCenter(true,compact,emptyList(),listOf(RuntimeActivity("unavailable",RuntimeKind.PERMISSION,
                "监测服务尚未就绪","运行中心","","",RuntimePhase.FAILED)),emptyList(),closePanel,
                openBackgroundSettings, {},{}, {})
        } else if (data!=null && inputs!=null) {
            CompositionLocalProvider(LocalRuntimeDevices provides data.devices, LocalRuntimeRoute provides route) {
                RuntimeOverlay(data,inputs,opened,foreground,compact,mergedRail,fromHeader,closePanel,currentNavigate,
                    preview && !opened, onCard, route.pageFlow, pinPage)
            }
        }
    }
}

@Composable
private fun BoxScope.RuntimeOverlay(
    source: RuntimeSources,
    inputs: Flow<ActivityInputs>,
    opened:Boolean,
    active:Boolean,
    compact:Boolean,
    merged:Boolean,
    header:Boolean,
    close:()->Unit,
    navigate:(Destination,String)->Unit,
    preview: Boolean,
    onCard: (Boolean) -> Unit,
    pageFlow: StateFlow<RuntimePage>,
    pin: (RuntimePage) -> Unit,
) {
    val scope=rememberCoroutineScope()
    val process=remember { MutableStateFlow(false) }
    val meters=remember { MutableStateFlow(false) }
    var frame by remember(source) { mutableStateOf(RuntimeFrame()) }
    // 打开面板即在后台低开销预热首帧活动快照；切入活动/详情/监测对象/进程页时持续观测，
    // 切回首页或其他静态页时停采但保留已有快照，直至面板关闭退场后再释放。
    LaunchedEffect(source, opened, active, pageFlow) {
        if (!opened) {
            process.value = false
            meters.value = false
            delay(350)
            frame = RuntimeFrame()
            return@LaunchedEffect
        }
        if (!active) return@LaunchedEffect
        val reader = RuntimeReader(source)
        val missing = RuntimeActivity("missing", RuntimeKind.PERMISSION, "运行数据暂不可用","运行中心","","",RuntimePhase.FAILED)
        val activityFlow = source.withActivities(inputs)
        pageFlow.map { currentPage ->
            val isDetails = currentPage == RuntimePage.Details || currentPage == RuntimePage.Channels
            meters.value = isDetails
            if (currentPage != RuntimePage.Process) process.value = false
            isDetails || currentPage == RuntimePage.Activities || currentPage == RuntimePage.Process
        }.distinctUntilChanged().collectLatest { observing ->
            if (observing) {
                reader.watch(activityFlow, process, meters)
                    .recoverSource(RuntimeFrame(listOf(RuntimeRow(missing, 0))))
                    .collect { frame = it }
            } else if (frame.rows.isEmpty() && frame.channels.isEmpty()) {
                try {
                    val prewarmed = withContext(Dispatchers.IO) {
                        val firstInput = activityFlow.first()
                        reader.read(firstInput, showProcess = false)
                    }
                    frame = prewarmed
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    frame = RuntimeFrame(listOf(RuntimeRow(missing, 0)))
                }
            }
        }
    }
    val currentFrame by rememberUpdatedState(frame)
    val currentOpened by rememberUpdatedState(opened)
    val currentClose by rememberUpdatedState(close)
    val currentNavigate by rememberUpdatedState(navigate)
    val inFlight=remember { mutableSetOf<String>() }
    val onManage: () -> Unit = remember {
        {
            currentClose()
            currentNavigate(Destination.SETTINGS, NavDestinations.BACKGROUND_ACTIVITY)
        }
    }
    val onLocate: (String) -> Unit = remember(onManage) {
        { id ->
            val target = currentFrame.rows.firstOrNull { it.data.id == id }
            if (target != null) {
                when {
                    id.startsWith("record:") -> { currentClose(); currentNavigate(Destination.RECORDING, "") }
                    target.session != null -> { currentClose(); currentNavigate(Destination.SESSION, target.session) }
                    id.startsWith("file:") -> { currentClose(); currentNavigate(Destination.TRANSFERS, "") }
                    id.startsWith("index:") -> { currentClose(); currentNavigate(Destination.LIBRARY, "") }
                    id == "sync" || id == "realtime" -> { currentClose(); currentNavigate(Destination.SETTINGS, NavDestinations.CROSS_DEVICE_SYNC) }
                    id.startsWith("engine:") -> { currentClose(); currentNavigate(Destination.SETTINGS, NavDestinations.LOCAL_MODELS) }
                    else -> onManage()
                }
            }
        }
    }
    val onAction: (String) -> Unit = remember(source, scope, inFlight, onManage, onLocate) {
        { id ->
            when {
                id.startsWith("file:") -> {
                    val taskId = id.removePrefix("file:")
                    val command = currentFrame.rows.firstOrNull { it.data.id == id }?.data?.action
                    if (command != null && inFlight.add(id)) {
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    val tx = source.transfers
                                    val current = tx.tasks.value.firstOrNull { it.id == taskId }
                                    when {
                                        current?.state == RemoteTransferState.FAILED && current.canResume && command == "重试" -> tx.retry(taskId)
                                        current != null && current.state in listOf(RemoteTransferState.QUEUED, RemoteTransferState.PREFLIGHT, RemoteTransferState.TRANSFERRING) && command == "暂停" -> tx.pause(taskId)
                                        current?.state == RemoteTransferState.PAUSED && command == "继续" -> tx.resume(taskId)
                                    }
                                }
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                if (currentOpened) {
                                    currentClose()
                                    currentNavigate(Destination.TRANSFERS, "")
                                }
                            } finally {
                                inFlight.remove(id)
                            }
                        }
                    }
                }
                id.startsWith("job:") || id.startsWith("plan:") -> onManage()
                else -> onLocate(id)
            }
        }
    }
    val onProcessVisible: (Boolean) -> Unit = remember(process) { { process.value = it } }
    val onUnload: (String) -> Unit = remember(source, scope, inFlight) {
        { id ->
            val index = id.removePrefix("slot:").toIntOrNull()
            val slot = index?.let { SlotType.entries.getOrNull(it) }
            if (slot != null && currentFrame.channels.any { it.meter.id == id && it.canUnload } && inFlight.add(id)) {
                scope.launch {
                    try { source.engine?.unloadIfIdle(slot) }
                    finally { inFlight.remove(id) }
                }
            }
        }
    }
    RuntimePeek(preview, frame.jobs, onCard, pin)
    RuntimeCenter(open=opened,compact=compact,channels=frame.channels,jobs=frame.jobs,history=frame.history,
        onDismiss=close,onManage=onManage,onLocate=onLocate,onAction=onAction,process=frame.process,
        onProcessVisible=onProcessVisible,mergedRail=merged,fromHeader=header,
        modifier=Modifier.zIndex(14f),onUnload=onUnload)
}
