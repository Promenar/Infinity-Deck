package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.local.inference.*
import com.promenar.infinity.data.sync.engine.*
import com.promenar.infinity.domain.generation.*
import com.promenar.infinity.domain.jobs.*
import com.promenar.infinity.domain.runtime.*
import com.promenar.infinity.domain.storage.*
import com.promenar.infinity.ui.runtime.RuntimePhase.*
import com.promenar.infinity.ui.runtime.RuntimeKind.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.Locale

/** 每次打开创建一份采样窗口。计数、读数与操作均指向原始对象 ID。 */
internal class RuntimeReader(private val s: RuntimeSources) {
    private val samples = mutableMapOf<String, MetricWindow>()
    private var heap = emptyList<Float?>()
    private var step = 0
    private var previousNames = emptySet<String>()
    private var labels = emptyMap<String,String>()
    private var lastTick = 0L
    @Volatile private var memorySample: RuntimeMemory? = null
    private var previousFiles: List<RemoteTransferTask>? = null
    private var fileRows = emptyList<RuntimeRow>()

    fun watch(inputs: Flow<ActivityInputs>, process: StateFlow<Boolean>, meters: StateFlow<Boolean> = MutableStateFlow(true)): Flow<RuntimeFrame> {
        val signals = merge(
            s.coordinator.activitySessions, s.sync, s.realtime, s.queue, s.transfers.tasks,
            s.engine?.runtime ?: emptyFlow(), s.engine?.mainSlot ?: emptyFlow(),
            s.engine?.embeddingSlot ?: emptyFlow(), s.engine?.rerankSlot ?: emptyFlow(),
            runtimeMemoryPressureEvents(s.context).onEach { memorySample = null },
        ).map { Unit }.onStart { emit(Unit) }
        return flow {
            coroutineScope {
                val events = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
                var latest: ActivityInputs? = null
                launch { inputs.collect { latest = it; events.trySend(Unit) } }
                launch { signals.collect { events.trySend(Unit) } }
                launch { meters.collect { events.trySend(Unit) } }
                launch { process.collect { events.trySend(Unit) } }
                var live = false
                while (isActive) {
                    if (live) {
                        val until = (1000L - (System.nanoTime()/1_000_000L-lastTick)).coerceIn(1L,1000L)
                        withTimeoutOrNull(until) { events.receive() }
                    } else events.receive()
                    val a = latest ?: continue
                    val page = read(a,process.value)
                    live = process.value || meters.value && page.channels.any {
                        it.meter.live || it.meter.id=="pressure" || it.meter.id.startsWith("engine:") ||
                            it.meter.id.startsWith("traffic:")
                    }
                    emit(page)
                    delay(400)
                }
            }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    suspend fun read(a: ActivityInputs, showProcess: Boolean): RuntimeFrame {
        val instant = System.nanoTime()/1_000_000L
        val tick = lastTick == 0L || instant-lastTick >= 970
        if (tick) { lastTick = instant; step++ }
        val rows = mutableListOf<RuntimeRow>()
        val channels = mutableListOf<RuntimeChannel>()
        val keys = mutableSetOf<String>()
        fun rate(key:String, value:Long?): List<Float?> {
            keys.add(key)
            val window = samples.getOrPut(key) { MetricWindow() }
            return if (tick) window.push(value,instant) else window.points
        }
        fun row(activity:RuntimeActivity, at:Long=0, session:String?=null) {
            rows += RuntimeRow(activity,at,session)
        }
        fun channel(id:String,title:String,label:String,value:String,unit:String,state:String,
            section:String,summary:String,fields:List<Pair<String,String>>,source:String,job:String?=null,
            trace:List<Float?> = emptyList(),live:Boolean=false,warning:Boolean=false,unload:Boolean=false) {
            channels += RuntimeChannel(RuntimeMeter(id,title,label,value,unit,state,trace=trace,
                live=live,warning=warning,step=step,notes=fields.take(2)),section,summary,fields,source,job,unload)
        }

        val generations = s.coordinator.sessions.value
        rows.addAll(a.activities)
        val waiting = a.prompts
        val ids = (generations.keys + a.jobs.map { it.sessionId } + a.schedules.map { it.sessionId } + waiting).toSet()
        if (ids != previousNames) {
            labels = ids.chunked(400).flatMap { s.sessions.runtimeLabels(it) }.associate { it.id to it.title }
            previousNames = ids
        }
        fun name(id:String) = (a.pending[id]?.title ?: labels[id])?.takeIf { it.isNotBlank() } ?: "智能体会话"
        fun locate(id:String) = if (id in labels || id in a.pending) "打开会话" else null
        val memory = memorySample?.takeUnless { tick && showProcess } ?: readRuntimeMemory(s.context).also { memorySample=it }
        val pressure = when (memory.pressure) {
            MemoryPressure.NORMAL -> "正常"
            MemoryPressure.WARNING -> "偏高"
            MemoryPressure.CRITICAL -> "严重"
            null -> "未提供"
        }
        val high = memory.pressure == MemoryPressure.WARNING || memory.pressure == MemoryPressure.CRITICAL
        val memoryFields = listOf("内存压力" to pressure,"进程驻留" to (memory.rssBytes?.let(::mib)?:"—"),
            "已用堆" to mib(memory.heapUsedBytes),"已提交堆" to mib(memory.heapCommittedBytes),
            "堆上限" to (memory.heapLimitBytes?.let(::mib)?:"—"))
        val memoryOrigin = "压力取自系统。进程驻留包含堆中驻留的部分，两者不相加。"
        if (a.unavailable.isNotEmpty()) {
            row(RuntimeActivity("sources",PERMISSION,"部分监测暂不可用","运行中心",
                a.unavailable.joinToString("、"),"",FAILED,"未连接"))
        }
        if (high) {
            row(RuntimeActivity("pressure",MODEL,"内存压力$pressure","本机","系统内存压力信号","",APPROVAL,"需关注"))
            channel("pressure","系统内存","进程驻留",decimal(memory.rssBytes?.div(1048576f)),"MiB",pressure,
                "资源压力","系统内存压力$pressure",memoryFields,memoryOrigin,"pressure",warning=true)
        }
        val e = s.engine
        val runtime = e?.runtimeSnapshot()
        val owner = runtime?.owner
        val queue = s.queue.value
        if (e != null && runtime != null) {
            val slots = mapOf(SlotType.MAIN to e.mainSlot.value, SlotType.EMBEDDING to e.embeddingSlot.value, SlotType.RERANK to e.rerankSlot.value)
            val now = System.currentTimeMillis()
            (runtime.waiting + listOfNotNull(owner)).forEach { op ->
                val held = op.startedAtMs != null
                val id = "engine:${op.id}"
                val waitMs = ((op.startedAtMs ?: now)-op.queuedAtMs).coerceAtLeast(0)
                val slot = slots.getValue(op.slot)
                val title = slot.modelName.ifBlank { op.operationName() }
                val status = when {
                    !held -> "等待引擎"
                    op.kind != LocalOperationKind.GENERATE -> op.operationName()
                    op.firstTokenAtMs == null -> "等待首字"
                    else -> "解码中"
                }
                val blockedBy = owner?.operationName()?.plus("占用中") ?: "等待分配"
                val isIndex = held && op.kind==LocalOperationKind.EMBED && queue.isProcessing && queue.currentTask!=null
                if(!isIndex) row(RuntimeActivity(id,MODEL,op.operationName(),title,if(held)status else blockedBy,
                    timeLabel(op.queuedAtMs),if(held)RUNNING else WAITING,status,events=listOfNotNull(timeLabel(op.queuedAtMs)+"  请求引擎",
                        op.startedAtMs?.let{timeLabel(it)+"  取得引擎"},op.firstTokenAtMs?.let{timeLabel(it)+"  首字输出"}),
                    locate="本地模型"),op.queuedAtMs)
                val decode = held && op.kind==LocalOperationKind.GENERATE
                val trace = if(decode) rate(id,op.completionTokens?.toLong()) else emptyList()
                val first = if(op.firstTokenAtMs!=null && op.startedAtMs!=null) "${(op.firstTokenAtMs-op.startedAtMs).coerceAtLeast(0)} ms" else "—"
                val fields = listOf("引擎" to if(held)op.operationName() else blockedBy,"排队用时" to "$waitMs ms",
                    "首字耗时" to first, "推理后端" to slot.backendType.displayName,"量化" to slot.quantization.ifBlank{"—"},
                    "上下文" to (slot.contextSize.takeIf{it>0}?.let{"$it token"}?:"—"),
                    "输入 / 输出" to "${op.promptTokens?:"—"} / ${op.completionTokens?:"—"} token")
                channel(id,title,if(decode)"解码速率" else if(held)"执行时间" else "等待时间",
                    if(decode)decimal(trace.lastOrNull()) else decimal((now-(op.startedAtMs?:op.queuedAtMs)).coerceAtLeast(0)/1000f),
                    if(decode)"t/s" else "秒",status,op.operationName(),if(!held)blockedBy else listOf(slot.backendType.displayName,slot.quantization,if(decode)"首字 $first" else status).filter{it.isNotBlank()}.joinToString("，"),
                    fields,"引擎实际排队与持有时间。解码速率按本次推理新增的 Token 与采样间隔计算。",id.takeUnless{isIndex},trace,held,!held)
            }
            val last = runtime.lastGeneration
            if (last != null) {
                val state = if(last.failed) FAILED else if(last.cancelled) CANCELLED else DONE
                val cost = (last.endedAtMs ?: 0) - (last.startedAtMs ?: 0)
                val details = listOfNotNull(last.completionTokens?.let{"输出 $it token"},cost.takeIf{it>0}?.let{"耗时 $it ms"})
                row(RuntimeActivity("engine:${last.id}",MODEL,"上次本地生成","本地推理",details.joinToString("，"),timeLabel(last.endedAtMs),state,locate="本地模型"), last.endedAtMs ?: 0)
            }
        }
        for (g in generations.values) {
            if (g.sessionId in waiting || g.phaseForCenter() == APPROVAL) continue
            val key = "gen:${g.taskId}"
            val phase = g.phaseForCenter()
            val label = g.stageName()
            val source = if(g.localModel==true)"本地会话" else if(g.localModel==false)"云端推理" else "智能体"
            val title = name(g.sessionId)
            val info = listOfNotNull(g.modelId?.substringAfterLast('/')?.take(60),g.retry?.let{"重试 ${it.attempt}/${it.maxAttempts}"},
                g.queuePosition?.let{"队列第 $it 位"},g.error?.let { "生成未完成" }).joinToString("，").ifBlank {label}
            row(RuntimeActivity(key, AGENT,title,source,info,timeLabel(g.startedAt),phase,label,
                events=listOfNotNull(g.timing?.let{timeLabel(it.requestStartedAt)+"  发起请求"},
                    g.timing?.firstOutputAt?.let{timeLabel(it)+"  首次输出"},
                    g.timing?.endedAt?.let{timeLabel(it)+"  本次响应结束"},
                    g.outputTokens?.let{"输出 $it token"}),
                action=if(phase==APPROVAL && locate(g.sessionId)!=null) "前往处理" else null,
                locate=if(phase==APPROVAL)null else locate(g.sessionId)),g.startedAt,g.sessionId)
            if (phase !in listOf(RUNNING,WAITING) || g.localModel==true) continue
            val live = g.phase in listOf(GenerationPhase.STREAMING,GenerationPhase.THINKING) && g.retry==null
            val trace = if(live)rate("$key:${g.assistantMessageId}:${g.timing?.requestStartedAt}",g.generatedChars.toLong()) else emptyList()
            val first = g.timing?.let { t->t.firstOutputAt?.minus(t.requestStartedAt)?.takeIf{it>=0} }?.let { "$it ms" }?:"—"
            val fields = listOf("首字耗时" to first,"累计输出" to "${g.generatedChars} 字","会话" to title,
                "模型" to (g.modelId ?: "—"),"输出用量" to (g.outputTokens?.let{"$it token"}?:"—"),
                "工具调用" to "${g.progress.calls} 次") + listOfNotNull(g.retry?.let { "重试间隔" to "${it.delayMs} ms" })
            channel(key,title,"出字速率",decimal(trace.lastOrNull()),"字/秒",label,source,"首字 $first，已输出 ${g.generatedChars} 字",
                fields,"按当前消息的正文与思考文本长度增量计算。首字取自请求时序，Token 仅采用实际回执。",key,trace,live)
        }
        a.jobs.forEach { j ->
            val f=j.transfer
            val title = j.title?.takeIf { it.isNotBlank() } ?: if(f!=null)"后台传输" else "后台命令"
            val stage=j.stage()
            // 会话内单条命令的退出留在执行记录，不把局部错误上升为全局事件。
            if (f == null && stage != RUNNING && stage != WAITING) return@forEach
            row(RuntimeActivity("job:${j.id}",if(f!=null)TRANSFER else AGENT,title,name(j.sessionId),
                listOfNotNull(j.runner.name,j.exitCode?.let{"退出码 $it"},f?.let{mib(it.transferredBytes)}).joinToString("，"),
                timeLabel(j.endedAtMillis ?: j.startedAtMillis),stage,
                events=listOfNotNull(timeLabel(j.startedAtMillis)+"  启动",j.endedAtMillis?.let{timeLabel(it)+"  结束"}),
                fraction=f?.totalBytes?.let{fraction(f.transferredBytes,it)},locate=locate(j.sessionId),action="管理"),j.endedAtMillis?:j.startedAtMillis,j.sessionId)
        }
        a.schedules.forEach { task ->
            val at=task.nextFireAtMillis
            val done=task.maxRuns?.let{task.runCount>=it}==true || task.expiresAtMillis?.let {it<=System.currentTimeMillis()}==true
            row(RuntimeActivity("plan:${task.id}",SCHEDULE,task.name,name(task.sessionId),
                listOfNotNull("已执行 ${task.runCount} 次",at?.takeIf{task.enabled&&!done}?.let{"下次 ${timeLabel(it)}"}).joinToString("，"),
                timeLabel(task.lastFiredAtMillis?:task.createdAtMillis),if(done)DONE else if(task.enabled)WAITING else PAUSED,
                events=listOfNotNull(timeLabel(task.createdAtMillis)+"  创建计划",
                    task.lastFiredAtMillis?.let{timeLabel(it)+"  上次触发"}),
                action="管理",locate=locate(task.sessionId)),task.lastFiredAtMillis?:task.createdAtMillis,task.sessionId)
        }
        val pendingIndex = listOfNotNull(queue.currentTask)+queue.queue
        pendingIndex.distinctBy{it.id}.forEach { task ->
            val state=when {
                queue.isProcessing && queue.currentTask?.id==task.id -> RUNNING
                task.id in queue.activeTaskIds -> WAITING
                task.status in listOf("failed","partial","interrupted")->FAILED
                else->return@forEach
            }
            val parts=task.totalChunks
            row(RuntimeActivity("index:${task.id}",INDEX,task.docTitle?.takeIf{it.isNotBlank()}?:"索引任务","资料库",
                if(parts!=null && parts>0)"分块共 $parts 个" else "索引队列",timeLabel(task.createdAt),state,locate="资料库"),task.createdAt)
        }
        val files=s.transfers.tasks.value
        if(previousFiles !== files) {
            previousFiles=files
            fileRows=files.map { f ->
                val action=when(f.state){
                    RemoteTransferState.PAUSED -> "继续"
                    RemoteTransferState.FAILED -> if(f.canResume)"重试" else null
                    RemoteTransferState.QUEUED, RemoteTransferState.PREFLIGHT, RemoteTransferState.TRANSFERRING -> "暂停"
                    else->null
                }
                val direction=if(f.direction==RemoteTransferDirection.UPLOAD)"上传" else "下载"
                RuntimeRow(RuntimeActivity("file:${f.id}",TRANSFER,f.fileName,f.hostAlias,
                    "$direction，"+mib(f.bytesTransferred)+if(f.bytesTotal>0)" / "+mib(f.bytesTotal) else "",
                    timeLabel(f.updatedAt),f.stage(),fraction=fraction(f.bytesTransferred,f.bytesTotal),
                    events=listOfNotNull(timeLabel(f.createdAt)+"  加入传输",
                        if(f.updatedAt>f.createdAt)timeLabel(f.updatedAt)+"  最近更新" else null,
                        if(f.state==RemoteTransferState.FAILED && !f.canResume)"请在传输管理中核对来源" else null),
                    action=action,locate="传输管理"),f.updatedAt)
            }
        }
        rows.addAll(fileRows)
        val traffic=s.transfers.traffic.snapshot().takeLast(30)
        val (liveUploads, liveDownloads) = files.filter { it.stage() == RUNNING }
            .partition { it.direction == RemoteTransferDirection.UPLOAD }
        for (up in listOf(true,false)) {
            val live = if (up) liveUploads else liveDownloads
            val values=traffic.map { (if(up)it.up else it.down)/1048576f }
            if(live.isEmpty() && values.none{it>0})continue
            val direction=if(up)"上传" else "下载"
            val first=live.firstOrNull()
            channel("traffic:$up","文件$direction","${direction}速率",decimal(values.lastOrNull()),"MiB/s",
                if(live.isEmpty())"已结束" else "进行中","文件$direction","${live.size} 项进行中",
                listOf("进行中" to "${live.size} 项","当前文件" to (first?.fileName?:"—")),"同向已确认的字节按完整秒汇总，预览缓存计入下载。",first?.let{"file:${it.id}"},values,live.isNotEmpty())
        }
        val r=s.realtime.value
        val peers=r.syncingPeerIds + r.sendingPeerIds + r.receivingPeerIds
        val hasError=r.enabled && (r.lastErrorByPeer.isNotEmpty()||r.lastGlobalError!=null)
        if (r.enabled || peers.isNotEmpty()) {
            val state=when { hasError->"同步异常";peers.isNotEmpty()->"同步中";else->"已连接" }
            if(peers.isNotEmpty()||hasError) row(RuntimeActivity("realtime",SYNC,"实时同步","跨设备",
                "发送 ${r.sendingPeerIds.size}，接收 ${r.receivingPeerIds.size}", "",if(hasError)FAILED else RUNNING,locate="设备同步"))
            val fields=listOf("已连接" to "${r.connectedPeerIds.size} 台","正在同步" to "${peers.size} 台")+
                r.pairedPeers.map { p->(p.displayName?.takeIf{it.isNotBlank()}?:"已配对设备") to when(p.deviceId) {
                    in r.lastErrorByPeer -> "异常"
                    in peers -> "同步中"
                    in r.connectedPeerIds -> "在线"
                    else -> "离线"
                } }
            channel("realtime","实时同步","已连接",r.connectedPeerIds.size.toString(),"台",
                if(!hasError&&peers.isEmpty()&&r.connectedPeerIds.isEmpty())"无连接" else state,"实时同步",
                "${peers.size} 台同步中",fields,"取自当前连接和实际的收发事件。双向同步的同一设备只统计一次。",
                "realtime".takeIf{peers.isNotEmpty()||hasError},warning=hasError)
        }
        val sync=s.sync.value
        if(sync.session!=SyncSessionState.Idle) {
            val p=when(val v=sync.session){is SyncSessionState.Transfer->v.progress;is SyncSessionState.Validating->v.progress;else->null}
            val text=when(val v=sync.session){
                is SyncSessionState.Failed->v.code.messageZh
                is SyncSessionState.Validating->"校验中"
                is SyncSessionState.Transfer->"传输中"
                is SyncSessionState.Pairing->"等待确认"
                SyncSessionState.ReadyToRestart->"等待重启"
                SyncSessionState.Completed->"已完成"
                SyncSessionState.Cancelled->"已取消"
                is SyncSessionState.QrReady->"等待配对"
                else->"连接准备中"
            }
            row(RuntimeActivity("sync",SYNC,"跨设备迁移","设备同步",text,"",sync.stage(),
                fraction=p?.let{fraction(it.confirmedBytes,it.totalBytes)},measure=p?.let{mib(it.confirmedBytes)}?:"",locate="设备同步"))
            if(p!=null) channel("sync","跨设备迁移","已确认",decimal(p.confirmedBytes/1048576f),"MiB",text,
                "设备同步",text,listOf("总计" to mib(p.totalBytes),"已确认" to mib(p.confirmedBytes)),"来自同步会话，不计入远程文件流量。","sync")
        }
        val (endedRows, activeRows) = rows.partition { it.data.ended }
        var active = 0
        var attention = 0
        var queued = 0
        for (r in activeRows) {
            val d = r.data
            if (d.attention) attention++
            when (d.phase) {
                RUNNING -> active++
                WAITING -> queued++
                else -> Unit
            }
        }
        val sortedActive = activeRows.sortedWith(
            compareBy<RuntimeRow> {
                when {
                    it.data.attention -> 0
                    it.data.phase == RUNNING -> 1
                    else -> 2
                }
            }.thenByDescending { it.at },
        )
        val sortedEnded = endedRows.sortedByDescending { it.at }
        val sorted = ArrayList<RuntimeRow>(rows.size).apply {
            addAll(sortedActive)
            addAll(sortedEnded)
        }
        if (a.schedules.isNotEmpty()||a.jobs.isNotEmpty()) {
            val running=a.jobs.count{it.state==BackgroundJobState.RUNNING}
            val fields=listOf("后台运行" to "$running 项","启用计划" to "${a.schedules.count{it.enabled}} 项")
            channel("background","后台与计划","后台运行",running.toString(),"项",if(running>0)"进行中" else "无在运行任务",
                "后台任务","定时 ${a.schedules.size} 项",fields,"仅统计后台任务管理器中的作业，定时计划单独计数。")
        }
        if (e!=null) {
            val slots=listOf("主模型" to e.mainSlot.value,"嵌入" to e.embeddingSlot.value,"重排" to e.rerankSlot.value)
            for((i, pair) in slots.withIndex()) {
                val (name,slot)=pair
                if (!slot.isLoaded && !slot.isLoading) continue
                if (owner?.slot==SlotType.entries[i]) continue
                val fields=listOf("计算后端" to slot.backendType.displayName,"量化" to slot.quantization.ifBlank{"—"},
                    "模型" to slot.modelName,"上下文" to (slot.contextSize.takeIf{it>0}?.toString()?:"—"))
                channel("slot:$i",slot.modelName.ifBlank{name},"上下文",slot.contextSize.takeIf{it>0}?.toString()?:"—","token",
                    if(slot.isLoading)"加载中" else "已加载",name,slot.modelName.ifBlank{name},fields,
                    "读取本地引擎槽位。上下文为有效容量，未将模型文件大小换算为内存。",unload=slot.isLoaded && owner==null && runtime?.waiting.isNullOrEmpty())
            }
        }
        val status=when {attention>0->"待处理";active>0->"进行中";queued>0->"等待中";else->"空闲"}
        val overview=RuntimeChannel(RuntimeMeter("overview","全局活动","当前运行",active.toString(),"项",status),
            "全局活动","运行 $active，等待 $queued，需处理 $attention",listOf("等待中" to "$queued 项","本次可查历史" to "${endedRows.size} 项"),
            "按在管活动计数。会话、引擎操作和作业是不同对象，不代表并行会话数。")
        val firstLive = channels.indexOfFirst { it.meter.live || it.meter.warning || it.meter.id.startsWith("engine:") }
        if(firstLive>0) channels.add(0,channels.removeAt(firstLive))
        if(firstLive<0)channels.add(0,overview) else channels.add(overview)
        val list=channels.map { it.copy(meter=it.meter.copy(running=active,waiting=queued,attention=attention,
            notes=it.fields.take(2))) }
        if(!showProcess)heap=emptyList() else if(tick||heap.isEmpty()) heap=(heap+memory.heapUsedBytes/1048576f).takeLast(30)
        val process = if(!showProcess)null else RuntimeChannel(
            RuntimeMeter("process","进程内存","已用堆",decimal(heap.lastOrNull()),"MiB",pressure, trace=heap,step=step,warning=high),
            "进程内存","本机采样",memoryFields + ("窗口峰值" to (decimal(heap.filterNotNull().maxOrNull())+" MiB")),memoryOrigin)
        samples.keys.retainAll(keys)
        return RuntimeFrame(sorted,list,process)
    }
}
