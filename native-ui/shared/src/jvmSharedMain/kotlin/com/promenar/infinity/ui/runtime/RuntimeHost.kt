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

internal enum class Destination { SESSION, LIBRARY, TRANSFERS, SETTINGS }

@Composable
internal fun RuntimeHost(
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
    val scope = rememberCoroutineScope()
    val inputs = remember(source) { source?.inputs()?.shareIn(scope,SharingStarted.WhileSubscribed(),1) }
    val signals = remember(source,inputs,visible) {
        if (visible && inputs!=null) source?.badges(inputs) ?: emptyFlow() else emptyFlow()
    }
    val badge by signals.collectAsState(Badge())
    val entry = remember(opened,badge,foreground) {
        RuntimeEntryState(badge.active,badge.pending,badge.failure,opened,{opened=!opened},foreground)
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalRuntimeEntry provides entry.takeIf{enabled},content=content)
        val data = source
        if (data==null && opened) {
            RuntimeCenter(true,compact,emptyList(),listOf(RuntimeActivity("unavailable",RuntimeKind.PERMISSION,
                "监测服务尚未就绪","运行中心","","",RuntimePhase.FAILED)),emptyList(),{opened=false},
                {opened=false;navigate(Destination.SETTINGS,NavDestinations.BACKGROUND_ACTIVITY)}, {},{}, {})
        } else if (data!=null && inputs!=null) {
            RuntimeOverlay(data,inputs,opened,foreground,compact,mergedRail,fromHeader,{opened=false},navigate)
        }
    }
}

@Composable
private fun RuntimeOverlay(
    source: RuntimeSources,
    inputs: Flow<ActivityInputs>,
    opened:Boolean,
    active:Boolean,
    compact:Boolean,
    merged:Boolean,
    header:Boolean,
    close:()->Unit,
    navigate:(Destination,String)->Unit,
) {
    val scope=rememberCoroutineScope()
    val process=remember { MutableStateFlow(false) }
    var frame by remember(source) { mutableStateOf(RuntimeFrame()) }
    LaunchedEffect(source,opened,active) {
        if (!opened) {
            process.value=false
            delay(350)
            frame=RuntimeFrame()
        } else if(active) {
            val missing = RuntimeActivity("missing", RuntimeKind.PERMISSION, "运行数据暂不可用","运行中心","","",RuntimePhase.FAILED)
            RuntimeReader(source).watch(inputs,process).recoverSource(RuntimeFrame(listOf(RuntimeRow(missing,0))))
                .collect { frame=it }
        }
    }
    fun go(destination:Destination,route:String="") {
        close()
        navigate(destination,route)
    }
    fun manage()=go(Destination.SETTINGS,NavDestinations.BACKGROUND_ACTIVITY)
    fun locate(id:String){
        val target=frame.rows.firstOrNull { it.data.id==id } ?: return
        when {
            target.session!=null -> go(Destination.SESSION,target.session)
            id.startsWith("file:") -> go(Destination.TRANSFERS)
            id.startsWith("index:") -> go(Destination.LIBRARY)
            id=="sync" || id=="realtime" -> go(Destination.SETTINGS,NavDestinations.CROSS_DEVICE_SYNC)
            id.startsWith("engine:") -> go(Destination.SETTINGS,NavDestinations.LOCAL_MODELS)
            else -> manage()
        }
    }
    val inFlight=remember { mutableSetOf<String>() }
    fun action(id:String) {
        when {
            id.startsWith("file:")-> {
                val taskId=id.removePrefix("file:")
                val command=frame.rows.firstOrNull{it.data.id==id}?.data?.action ?: return
                if(!inFlight.add(id))return
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val tx=source.transfers
                            val current=tx.tasks.value.firstOrNull{it.id==taskId}
                            when {
                                current?.state==RemoteTransferState.FAILED && current.canResume && command=="重试" -> tx.retry(taskId)
                                current!=null && current.state in listOf(RemoteTransferState.QUEUED,RemoteTransferState.PREFLIGHT,RemoteTransferState.TRANSFERRING) && command=="暂停" -> tx.pause(taskId)
                                current?.state==RemoteTransferState.PAUSED && command=="继续" -> tx.resume(taskId)
                            }
                        }
                    } catch(cancel:CancellationException) { throw cancel }
                    catch(_:Exception) { if(opened) go(Destination.TRANSFERS) }
                    finally { inFlight.remove(id) }
                }
            }
            id.startsWith("job:") || id.startsWith("plan:")->manage()
            else -> locate(id)
        }
    }
    RuntimeCenter(open=opened,compact=compact,channels=frame.channels,jobs=frame.jobs,history=frame.history,
        onDismiss=close,onManage=::manage,onLocate=::locate,onAction=::action,process=frame.process,
        onProcessVisible={process.value=it},mergedRail=merged,fromHeader=header,
        modifier=Modifier.zIndex(14f),onUnload={ id ->
            val index=id.removePrefix("slot:").toIntOrNull()
            val slot=index?.let{ SlotType.entries.getOrNull(it) }
            if (slot!=null && frame.channels.any { it.meter.id==id && it.canUnload } && inFlight.add(id)) {
                scope.launch {
                    try { source.engine?.unloadIfIdle(slot) }
                    finally { inFlight.remove(id) }
                }
            }
        })
}
