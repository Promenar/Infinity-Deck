package com.promenar.infinity.ui.memory

import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import androidx.compose.runtime.*
import com.promenar.infinity.data.memory.*
import com.promenar.infinity.ui.chat.manager.memoryMaterials
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID

internal data class Entry(
    val m: LongTermMemory, val agent: String? = null, val session: String? = null,
    val fresh: Boolean = false, val turns: List<MemoryTurn> = emptyList(),
) {
    val paused get() = m.paused
    val quote get() = turns.firstOrNull { it.original }?.text
}

private data class ResumeList(val term:String,val search:Boolean,val scope:Int,val order:Int,
    val kind:LongTermMemoryKind?,val recent:Boolean,val paused:Boolean,val focus:String?)
private data class Change(
    val before:List<LongTermMemory>, val after:List<LongTermMemory>,
    val read:Set<String> = emptySet(), val mark:Boolean = true,
) {
    fun reversed() = Change(after,before,read,!mark)
}
private val clock = DateTimeFormatter.ofPattern("HH:mm")

/** 管理页的操作状态。持久化只提交本次改变的记录，后台更新不能被旧列表覆盖。 */
internal class Desk(
    private val jobs:CoroutineScope,
    private val chinese:Boolean,
    private val write:suspend (List<LongTermMemory>,List<LongTermMemory>)->Unit = { _,_ -> error("未连接仓储") },
    private val resolve:suspend (String)->MemoryVisibility = { MemoryVisibility(false,null,false) },
    private val loadTrace:suspend (LongTermMemory)->List<MemoryTurn> = { emptyList() },
    private val read:suspend (Set<String>,Boolean)->Unit = { _,_ -> error("未连接已读状态") },
    private val rollbackMove:(suspend (List<LongTermMemory>,List<LongTermMemory>)->Unit)? = null,
    private val restore:(suspend (List<LongTermMemory>)->Map<String,String>)? = null,
    val enable:()->Unit = {},
) {
    fun t(zh:String,en:String) = if(chinese) zh else en
    var form by mutableIntStateOf(0)
    var scale by mutableIntStateOf(100)
    var enabled by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var loadingTrace by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var today by mutableStateOf(LocalDate.now())
    private val date = DateTimeFormatter.ofPattern(t("M月d日","MMM d"),if(chinese) java.util.Locale.CHINA else java.util.Locale.ENGLISH)
    private fun stamp(e:Entry)=Instant.ofEpochMilli(e.m.updatedAt).atZone(ZoneId.systemDefault())
    fun bucket(e:Entry)=when(today.toEpochDay()-stamp(e).toLocalDate().toEpochDay()){
        0L -> t("今天","Today")
        1L -> t("昨天","Yesterday")
        in 2L..6L -> date.format(today.minusDays(6))+" – "+date.format(today.minusDays(2))
        else -> t("更早","Earlier")
    }
    fun age(e:Entry):String {
        val time=stamp(e)
        return when(today.toEpochDay()-time.toLocalDate().toEpochDay()){
            0L,1L -> bucket(e)+" "+clock.format(time)
            else -> (if(time.year!=today.year)time.year.toString()+" " else "")+date.format(time)
        }
    }
    fun kindName(k:LongTermMemoryKind) = when(k){
        LongTermMemoryKind.USER->t("用户偏好","Preferences")
        LongTermMemoryKind.FEEDBACK->t("协作反馈","Feedback")
        LongTermMemoryKind.PROJECT->t("项目","Project")
        LongTermMemoryKind.REFERENCE->t("外部引用","Reference")
    }
    var sessions by mutableStateOf(emptyList<MemorySession>())
        private set
    private val byId by derivedStateOf { sessions.associateBy{it.id} }
    private val duplicates by derivedStateOf { sessions.groupingBy{it.title}.eachCount() }
    val owners by derivedStateOf { listOf<String?>(null)+sessions.filter{it.isolated}.map{it.id} }
    fun ownerName(id:String?):String {
        if(id==null)return t("全局共享","Global")
        val s=byId[id]?:return t("隔离会话不可用","Unavailable chat")
        return if((duplicates[s.title]?:0)>1)"${s.title}（${s.agent} #${s.id.takeLast(5)}）" else s.title
    }
    fun sourceLabel(e:Entry)=e.session?:if(e.m.sourceSessionId==null && e.m.sourceAgentId==null)t("手动添加","Manual") else t("来源不可用","Unavailable")
    fun sourceKey(e:Entry)=e.m.sourceSessionId?.takeIf{e.session!=null} ?: sourceLabel(e)
    fun modeOf(v:MemoryVisibility?)=when{
        v==null || !v.enabled || !enabled->4
        !v.canRead->3
        v.owner!=null->2
        else->1
    }
    fun modeLabel(v:MemoryVisibility?):List<String> {
        if(!enabled)return listOf(t("主动记忆已关闭","Memory off"))
        if(v==null)return listOf(t("检查中","Checking"))
        if(!v.enabled)return listOf(t("会话不可用","Unavailable"))
        val scope=if(v.owner==null)t("全局共享","Global") else t("隔离会话","Isolated")
        return listOf(scope, if(v.canRead)t("按需读取","On demand") else t("有限正文","Limited"))
    }
    // null 为管理页，空串为独立目录，非空值为真实会话主键。
    var view by mutableStateOf<String?>(null)
        private set
    val inAgents get()=view!=null
    val perspective get()=inAgents
    val session get()=byId[view]
    private var access by mutableStateOf<MemoryVisibility?>(null)
    private var resolving:Job?=null
    val mode get()=modeOf(access)
    val modeText get()=modeLabel(access)
    val sessionTitle get()=session?.title?:t("智能体视角","Agent view")
    val stacked get()=form==0 || (form==1 && inAgents)
    var sessionQuery by mutableStateOf("")
        private set
    private var resume:ResumeList?=null
    val results by derivedStateOf {
        val q=sessionQuery.trim()
        if(q.isEmpty()) sessions else sessions.filter{it.title.contains(q,true)||it.agent.contains(q,true)}
    }
    fun findSession(text:String){
        sessionQuery=text
        if(!view.isNullOrEmpty() && results.none{it.id==view})openDirectory()
    }
    var restoredHome = -1
    fun openDirectory()=changeView("")
    fun closeDirectory(){
        val old=resume
        changeView(null)
        if(old!=null && !inAgents){
            query=old.term;searching=old.search;global=old.scope;order=old.order
            kind=old.kind;recent=old.recent;onlyPaused=old.paused;focus=old.focus;restoredHome=home
        }
    }
    private var rows by mutableStateOf(emptyList<Entry>())
    val total get()=rows.size
    val loadingAccess get()=inAgents && session!=null && access==null
    val all by derivedStateOf {
        val permission=access
        if(!inAgents)rows
        else if(!enabled || permission==null || !permission.enabled || session==null)emptyList()
        else memoryMaterials(rows.map{it.m}.filter{it.ownerSessionId==permission.owner},permission.canRead).map{ item->
            val m=item.memory
            Entry(m.copy(content=if(item.bodyIncluded)m.content else "",sourceAgentId=null,sourceSessionId=null,
                sourceMessageId=null,createdAt=0,updatedAt=0))
        }
    }
    fun fetchBody(id:String):String?{
        val v=access?:return null
        if(!inAgents || !v.canRead || !enabled || all.none{it.m.id==id})return null
        return rows.firstOrNull { it.m.id==id && !it.paused && it.m.ownerSessionId==v.owner }?.m?.content
    }
    fun exposed(e:Entry)=!perspective || e.m.content.isNotEmpty()
    fun describe(e:Entry)=if(exposed(e))t("含正文","Included") else t("仅标题","Title only")
    private fun refreshAccess(){
        resolving?.cancel()
        access=null
        val id=session?.id?:return
        resolving=jobs.launch{
            val v=resolve(id)
            if(isActive && view==id && session!=null)access=v
        }
    }
    fun bind(memories:List<LongTermMemory>,directory:List<MemorySession>,agents:Map<String,String>,unread:Set<String>,on:Boolean){
        val previous=session
        val wasEnabled=enabled
        val active=selected?.m
        enabled=on
        sessions=directory
        rows=memories.sortedByDescending{it.updatedAt}.map{m->
            Entry(m,agents[m.sourceAgentId],byId[m.sourceSessionId]?.title,m.id in unread)
        }
        if(previous!=session || wasEnabled!=on){
            if(previous!=null && session==null)openDirectory() else refreshAccess()
        }
        if(!busy && active!=selected?.m){
            trace=false
            moving=false
            confirmDelete=false
            if(detail && !editing)detail=false
        }
        if(batch)checked=checked.intersect(visible.map{it.m.id}.toSet())
    }

    var global by mutableIntStateOf(0)
    var order by mutableIntStateOf(0)
    var recent by mutableStateOf(false)
    var onlyPaused by mutableStateOf(false)
    var kind by mutableStateOf<LongTermMemoryKind?>(null)
    var searching by mutableStateOf(false)
    var query by mutableStateOf("")
    var editing by mutableStateOf(false)
    var adding by mutableStateOf(false)
    var detail by mutableStateOf(false)
    var trace by mutableStateOf(false)
    var moving by mutableStateOf(false)
    var destination by mutableStateOf<String?>(null)
    var discard by mutableStateOf(false)
    var batch by mutableStateOf(false)
    var checked by mutableStateOf<Set<String>>(emptySet())
    var confirmDelete by mutableStateOf(false)
    var draftTitle by mutableStateOf("")
    var draftBody by mutableStateOf("")
    var draftKind by mutableStateOf(LongTermMemoryKind.USER)
    var draftOwner by mutableStateOf<String?>(null)
    var focus by mutableStateOf<String?>(null)
    var toast by mutableStateOf("")
    var toastSeverity by mutableStateOf(InfinityNoticeSeverity.INFO)
    var ticket by mutableIntStateOf(0)
    var target by mutableIntStateOf(0)
    var home by mutableIntStateOf(0)
    private var undoChange by mutableStateOf<Change?>(null)
    val canUndo get()=undoChange!=null
    private var undoFocus:String?=null
    private var original:LongTermMemory?=null
    private var loaded by mutableStateOf<Pair<LongTermMemory,List<MemoryTurn>>?>(null)
    private var traceTask:Job?=null
    fun matchesBase(e:Entry):Boolean{
        val term=query.trim()
        return (global==0 || (global==1)==(e.m.ownerSessionId==null)) &&
            (kind==null || kind==e.m.kind) &&
            (term.isEmpty() || e.m.title.contains(term,true) || e.m.content.contains(term,true) ||
                (!perspective && (sourceLabel(e).contains(term,true)||e.agent?.contains(term,true)==true)))
    }
    val visible by derivedStateOf {
        all.filter { matchesBase(it) && (!recent || it.fresh) && (!onlyPaused || it.paused) }
    }
    val groups by derivedStateOf {
        if(perspective)listOf(visible).filter{it.isNotEmpty()}
        else visible.groupBy{if(order==0)bucket(it) else sourceKey(it)}.values.toList()
    }
    val selected by derivedStateOf {
        val e=visible.firstOrNull{it.m.id==focus} ?: groups.firstOrNull()?.firstOrNull()
        if(e!=null && !perspective && loaded?.first==e.m)e.copy(turns=loaded?.second.orEmpty()) else e
    }
    val dirty get() = editing && if(adding)draftTitle.isNotBlank()||draftBody.isNotBlank()
        else original?.let{it.title!=draftTitle || it.content!=draftBody || it.kind!=draftKind}==true
    val chosen by derivedStateOf { if(batch)visible.filter{it.m.id in checked} else listOfNotNull(selected) }
    val willPause get()=chosen.any{!it.paused}
    val conflict get()=selected?.let { current -> rows.firstOrNull {
        it.m.ownerSessionId==destination && it.m.id!=current.m.id && it.m.title.equals(current.m.title,true)
    }}
    val filtering get()=recent || onlyPaused || global!=0 || kind!=null || query.isNotEmpty()
    private fun resetAnchor(){focus=null;home++;checked=emptySet();trace=false;detail=false}
    fun resetFilters(){
        if(editing)return
        kind=null;global=0;recent=false;onlyPaused=false;query="";searching=false;resetAnchor()
    }
    fun changeView(to:String?){
        if(editing || busy || (!to.isNullOrEmpty() && to !in byId))return
        if(to!=null && view==null){
            resume=ResumeList(query,searching,global,order,kind,recent,onlyPaused,focus)
        }
        if(to==null){resume=null;sessionQuery=""}
        view=to;order=0;end();resetFilters();moving=false;confirmDelete=false;dismiss();loaded=null;refreshAccess()
        draftTitle="";draftBody="";draftOwner=null
    }
    fun filter(k:LongTermMemoryKind?) { if(!editing){kind=if(kind==k)null else k;resetAnchor()} }
    fun scope(which:Int) { if(!editing && !perspective){global=which;resetAnchor()} }
    fun toggleRecent() { if(!editing && !perspective){recent=!recent;onlyPaused=false;resetAnchor()} }
    fun togglePaused() { if(!editing && !perspective){onlyPaused=!onlyPaused;recent=false;resetAnchor()} }
    fun switchOrder(){if(!editing && !perspective){order=1-order;resetAnchor()}}
    fun search(text:String){if(!editing){query=text;resetAnchor()}}
    fun seek(e:Entry){if(!editing && e in visible){focus=e.m.id;target++}}
    fun pick(e:Entry) {
        if(busy || editing || moving || confirmDelete || e !in visible)return
        if(batch){checked=if(e.m.id in checked)checked-e.m.id else checked+e.m.id;return}
        trace=false;focus=e.m.id;detail=true
    }
    fun begin(e:Entry?=null){
        if(perspective || editing || busy)return
        dismiss();trace=false;detail=false;batch=true
        checked=e?.takeIf{it in visible}?.let{setOf(it.m.id)}?:emptySet()
    }
    fun checkAll(){if(batch)checked=if(checked.size==visible.size)emptySet() else visible.map{it.m.id}.toSet()}
    fun end(){batch=false;checked=emptySet();confirmDelete=false}
    fun openTrace(){
        val m=selected?.m?:return
        if(perspective || editing || batch || busy || m.sourceMessageId==null || m.sourceSessionId==null)return
        trace=true;detail=true;loadingTrace=true;loaded=null
        traceTask?.cancel()
        traceTask=jobs.launch {
            try {
                val turns=loadTrace(m)
                if(isActive && !perspective && selected?.m==m)loaded=m to turns
            }finally{if(isActive) loadingTrace=false}
        }
    }
    fun edit(){
        val e=selected?:return
        if(busy || perspective || batch || editing)return
        dismiss();original=e.m;detail=true;trace=false;adding=false
        draftTitle=e.m.title;draftBody=e.m.content;draftKind=e.m.kind;draftOwner=e.m.ownerSessionId;editing=true
    }
    fun create(){
        if(busy||perspective||batch||editing)return
        if(total>=LongTermMemoryValidation.MAX_MEMORIES){notify(t("已达 200 条，请先清理","200 memories · storage full"));return}
        draftTitle="";draftBody="";draftKind=kind?:LongTermMemoryKind.USER
        if(global==2 && owners.size==1){notify(t("暂无可选隔离会话","No isolated chats available"));return}
        draftOwner=if(global==2)owners.drop(1).singleOrNull() ?: "" else null
        dismiss();original=null;trace=false;adding=true;editing=true;detail=true
    }
    fun back(){
        if(busy)return
        error=null
        when{
            discard -> discard=false
            moving -> moving=false
            confirmDelete -> confirmDelete=false
            dirty -> discard=true
            editing -> abandon()
            trace -> trace=false
            batch -> end()
            detail && stacked -> detail=false
            searching -> {search("");searching=false}
            !view.isNullOrEmpty() && form==0 -> openDirectory()
            inAgents -> closeDirectory()
            else -> detail=false
        }
    }
    fun abandon(){ original=null;error=null; if(adding)detail=false;discard=false;editing=false;adding=false }
    fun dismiss(){ toast="";undoChange=null;error=null }
    fun notify(text: String, severity: InfinityNoticeSeverity = InfinityNoticeSeverity.INFO) {
        dismiss()
        toastSeverity = severity
        toast = text
        ticket++
    }

    private fun commit(
        delta:Change, message:String, undoable:Boolean=true, restoring:Boolean=false, completed:()->Unit={},
    ){
        if(busy || perspective)return
        val anchor=chosen.firstOrNull()?.m?.id
        busy=true;error=null
        jobs.launch {
            try{
                val remap = when {
                    delta.read.isNotEmpty() -> { read(delta.read,delta.mark); emptyMap() }
                    restoring && delta.before.isEmpty() && restore!=null -> restore.invoke(delta.after)
                    restoring && rollbackMove!=null && delta.before.singleOrNull()?.ownerSessionId != delta.after.singleOrNull()?.ownerSessionId -> {
                        rollbackMove.invoke(delta.before, delta.after); emptyMap()
                    }
                    else -> { write(delta.before,delta.after); emptyMap() }
                }
                val written=delta.after.map { m -> remap[m.id]?.let { m.copy(id=it) } ?: m }
                if(restoring)undoFocus=remap[undoFocus] ?: undoFocus
                // 数据库观察流可能先于写入回调抵达。仅合并本批次，保留同期其它记录。
                val known=delta.before.associateBy{it.id}
                val after=written.associateBy{it.id}
                val ids=rows.map{it.m.id}.toSet()
                val merged=rows.mapNotNull { e ->
                    when{
                        e.m.id in delta.read -> e.copy(fresh=!delta.mark)
                        e.m!=known[e.m.id] -> e
                        else -> after[e.m.id]?.let{e.copy(m=it)}
                    }
                }+written.filter{it.id !in ids && it.id !in known}.map{m->
                    Entry(m,session=byId[m.sourceSessionId]?.title)
                }
                rows=merged.sortedByDescending{it.m.updatedAt}
                end();moving=false;notify(message, InfinityNoticeSeverity.SUCCESS)
                if(undoable){undoFocus=anchor;undoChange=delta.reversed()}
                completed()
            }catch(cancelled:CancellationException){throw cancelled}
            catch(failure:Exception){
                val problem=when((failure as? LongTermMemoryException)?.reason){
                    LongTermMemoryFailure.CONFLICT -> t("记忆已变化，请重新打开","Memory changed. Reopen to edit.")
                    LongTermMemoryFailure.LIMIT_REACHED -> t("已达 200 条上限","Memory limit reached")
                    LongTermMemoryFailure.DUPLICATE_TITLE -> t("此范围已有同名记忆","Title already in use")
                    else -> t("操作未完成，请稍后重试","Could not save. Try again.")
                }
                if(editing || moving || confirmDelete)error=problem else notify(problem, InfinityNoticeSeverity.ERROR)
            }finally{busy=false}
        }
    }

    fun requestDelete(){
        if(!perspective && !editing && !busy && chosen.isNotEmpty()){dismiss();confirmDelete=true}
    }
    fun confirmRemoval(){
        if(!confirmDelete || perspective || editing)return
        val entries=chosen.map{it.m}
        if(entries.isEmpty())return
        commit(Change(entries,emptyList()),t("已删除 "+entries.size+" 条","Deleted "+entries.size)){
            detail=false;trace=false;focus=null
            if(visible.isEmpty())resetFilters()
        }
    }
    fun markRead(){
        if(perspective || editing)return
        val ids=chosen.filter{it.fresh}.map{it.m.id}.toSet()
        if(ids.isEmpty())return
        commit(Change(emptyList(),emptyList(),ids),t("已读 "+ids.size+" 条","Marked read · "+ids.size)){
            if(recent)resetFilters()
        }
    }
    fun toggleActive(){
        if(perspective || editing || chosen.isEmpty())return
        val pause=willPause
        val old=chosen.map{it.m}.filter{it.paused!=pause}
        val single=!batch
        val id=selected?.m?.id
        val label=if(pause)t("已停用","Disabled") else t("已启用","Enabled")
        commit(Change(old,old.map{it.copy(paused=pause)}),label+" "+old.size){
            if(onlyPaused && !pause && (single || visible.isEmpty())){
                resetFilters()
                if(single){focus=id;detail=true;target++}
            }
        }
    }
    fun undo(){
        val change=undoChange?:return
        if(perspective||editing)return
        commit(change,t("已撤销","Undone"),false,restoring=true){
            resetFilters();focus=undoFocus;target++
        }
    }
    fun askMove(){
        if(perspective || editing || batch || busy)return
        val e=selected?:return
        if(owners.none{it!=e.m.ownerSessionId}){
            notify(t("暂无其他可用范围","No other scopes available"));return
        }
        dismiss()
        val targets=owners.filter{it!=e.m.ownerSessionId}
        destination=if(targets.size==1)targets.single() else ""
        moving=true
    }
    fun applyMove(){
        if(!moving || perspective || conflict!=null || destination !in owners)return
        val m=selected?.m?:return
        if(m.ownerSessionId==destination)return
        val moved=m.copy(ownerSessionId=destination,updatedAt=System.currentTimeMillis())
        commit(Change(listOf(m),listOf(moved)),t("归属已更新","Scope updated")){
            if(visible.none{it.m.id==m.id}){resetFilters();detail=true}
            focus=m.id;target++
        }
    }
    fun save():String? {
        if(perspective || !editing || busy)return null
        val title=draftTitle.trim()
        val content=draftBody.trim()
        if(title.length !in 1..80 || content.length !in 1..2000)return t("检查标题与正文长度","Check title and text length")
        if(runCatching{LongTermMemoryValidation.validate(title,content)}.isFailure)
            return t("请移除敏感信息","Remove sensitive content")
        val old=original
        val owner=if(old!=null)old.ownerSessionId else draftOwner
        if(adding && owner !in owners)return t("请选择有效范围","Choose an available scope")
        if(rows.any{it.m.id!=old?.id && it.m.ownerSessionId==owner && it.m.title.trim().equals(title,true)})
            return t("此范围已有同名记忆，请修改标题","Choose a different title for this scope")
        if(adding && total>=LongTermMemoryValidation.MAX_MEMORIES)return t("已达容量上限","Memory limit reached")
        val now=System.currentTimeMillis()
        val m=old?.copy(title=title,content=content,kind=draftKind,updatedAt=now)
            ?: LongTermMemory(UUID.randomUUID().toString(),draftKind,title,content,null,null,null,now,now,owner)
        commit(Change(listOfNotNull(old),listOf(m)),t("已保存","Saved"),false){
            original=null;editing=false;adding=false
            if(visible.none{it.m.id==m.id})resetFilters()
            focus=m.id;target++;detail=true
        }
        return null
    }
}
