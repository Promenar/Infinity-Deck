package com.promenar.infinity.ui.rag

import androidx.compose.runtime.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** 输入法、读写切换、搜索和撤销使用同一个 UTF-16 选区。正文保存仍由正式 ViewModel 负责。 */
internal class DocFlowState(
    initial: DocEditorUiState,
    var actions: DocEditorScreenActions,
) {
    var editor by mutableStateOf(initial)
    val doc: DocFlowState get() = this
    val title get() = editor.title
    val readOnly get() = editor.contentAccess != DocEditorContentAccess.Editable
    val dirty get() = editor.isDirty
    var canSave by mutableStateOf(false)
    var form by mutableIntStateOf(0)
    var scale by mutableIntStateOf(100)
    var tight by mutableStateOf(false)
    var mode by mutableIntStateOf(if (readOnly) 0 else 1)
    var embedded = false
    var markdown = true
    var libraryEdit: (() -> Unit)? = null
    var info by mutableStateOf(false)
    var value by mutableStateOf(TextFieldValue(initial.content))
        private set
    private var caret by mutableIntStateOf(0)
    val undo = mutableStateListOf<TextFieldValue>()
    val redo = mutableStateListOf<TextFieldValue>()
    val marks = mutableStateListOf<Int>()
    val rail get() = form == 2 || (!embedded && form == 1 && mode != 2)
    val revisions get() = savedFlash
    val raw by derivedStateOf(structuralEqualityPolicy()) { value.text }
    val lens=LensState()
    var numbers by mutableStateOf(true)
    var readerMoved by mutableIntStateOf(0)
    var autoHide by mutableStateOf(true)
    var preserve by mutableStateOf(false)
    var restoreIndex by mutableIntStateOf(0)
    var restoreOffset by mutableIntStateOf(0)
    var restoreWidth by mutableIntStateOf(0)
    var restorePoint by mutableIntStateOf(0)
    fun partAt(list:List<DocFlowPart>,offset:Int):Int{
        var lo=0
        var hi=list.size
        while(lo<hi){
            val mid=(lo+hi) ushr 1
            if(list[mid].start<=offset)lo=mid+1 else hi=mid
        }
        return lo-1
    }
    fun indexAt(offset:Int)=partAt(chunks,offset).coerceAtLeast(0)
    fun chapterAt(offset:Int)=partAt(heads,offset)
    val anchorPart by derivedStateOf(structuralEqualityPolicy()){indexAt(point)}
    // 双栏渲染由宿主防抖。编辑内容与预览相互独立，防止输入时重排另一栏。
    var previewText by mutableStateOf(initial.content)
    val chunks by derivedStateOf { docFlowParts(previewText) }
    val heads by derivedStateOf { chunks.filter{ it.level>0 } }
    val point get()=caret.coerceIn(0,raw.length)
    val section by derivedStateOf(structuralEqualityPolicy()) { chapterAt(point) }
    val current get()=heads.getOrNull(section)?.title?:title
    val stats by derivedStateOf { analyzeDocEditorText(raw) }
    val count by derivedStateOf { raw.count { !it.isWhitespace() } }
    var request by mutableIntStateOf(0)
    var editingFocus by mutableIntStateOf(0)
    var outline by mutableStateOf(false)
    var hideRail by mutableStateOf(false)
    var searching by mutableStateOf(false)
    var titleEdit by mutableStateOf(false)
    var more by mutableStateOf(false)
    var search by mutableStateOf("")
    var hit by mutableIntStateOf(0)
    var savedFlash by mutableIntStateOf(0)
    var position by mutableFloatStateOf(0f)
    var compact by mutableStateOf(false)
    var pulse by mutableIntStateOf(0)
    val hits by derivedStateOf {
        if(search.isBlank()) emptyList() else buildList<Int>{
            var index=raw.indexOf(search,ignoreCase=true)
            while(index>=0){
                add(index)
                index=raw.indexOf(search,index+search.length,ignoreCase=true)
            }
        }
    }
    fun dismiss() {
        lens.clear()
        more = false
        outline = false
        titleEdit = false
        searching = false
        compact = false
        info = false
        search = ""
        hit = 0
    }

    fun receive(content: String) {
        if (content == raw) return
        value = TextFieldValue(content, TextRange(point.coerceAtMost(content.length)))
        previewText = content
        preserve = false
        undo.clear()
        redo.clear()
        marks.clear()
        locate(value.selection.start)
        request++
    }

    fun rename(title: String) = actions.onTitleChange(title)

    fun switch(to:Int){
        if ((to == 2 && form == 0) || (readOnly && to != 0)) return
        lens.clear()
        if(to==mode){compact=false;return}
        editingFocus=0
        if(mode==0 && to!=0 && !searching && value.selection.start!=point){
            value=TextFieldValue(raw,TextRange(point))
        }
        if (to != 1) previewText = raw
        mode = to
        actions.onViewModeChange(when (to) {
            0 -> DocEditorViewMode.PREVIEW
            2 -> DocEditorViewMode.SPLIT
            else -> DocEditorViewMode.EDIT
        })
        more = false
        titleEdit = false
        compact = false
        outline = false
        request++
    }
    fun jump(where:Int,span:Int=0,close:Boolean=true){
        if (previewText !== raw) previewText = raw
        preserve=false
        val target=where.coerceIn(0,raw.length)
        locate(target)
        if(close)outline=false
        value=TextFieldValue(raw,TextRange(target,(target+span).coerceIn(target,raw.length)))
        request++;pulse++
    }
    fun step(delta:Int){
        if (previewText !== raw) previewText = raw
        if(heads.isEmpty())return
        val j=(section+delta).coerceIn(-1,heads.lastIndex)
        jump(heads.getOrNull(j)?.start?:0)
    }
    fun locate(offset:Int){
        val pos=offset.coerceIn(0,raw.length)
        caret=if(pos>0 && raw.getOrNull(pos)?.isLowSurrogate()==true)pos-1 else pos
        position=point.toFloat()/raw.length.coerceAtLeast(1)
    }
    // 按编辑产生的前后相同区间搬移章节锚点。重命名优先保留原地，删除后释放。
    private fun replaceBody(next:TextFieldValue){
        val before=raw
        val after=next.text
        if(before!=after && marks.isNotEmpty()){
            val prefix=before.commonPrefixWith(after).length
            val tail=minOf(before.length-prefix,after.length-prefix,before.commonSuffixWith(after).length)
            val delta=after.length-before.length
            val starts=docFlowParts(after).filter{it.level>0}.map{it.start}.toSet()
            val result=marks.mapNotNull{pos->
                when{
                    pos==0->0
                    pos>=before.length-tail -> (pos+delta).takeIf{it in starts}
                    else -> pos.takeIf{it in starts}
                }
            }.distinct()
            marks.clear()
            marks.addAll(result)
        }
        value = next
        if (before != after) {
            if (mode == 0) previewText = after
            actions.onContentChange(after)
        }
    }
    fun update(next:TextFieldValue){
        if (readOnly) return
        if(next.text!=raw){
            preserve=false
            if(value.composition==null){
                undo.add(value.copy(composition=null))
                if(undo.size>80)undo.removeAt(0)
            }
            redo.clear()
        }
        replaceBody(next)
        locate(next.selection.end)
    }
    fun mark(before:String,after:String=""){
        val a=value.selection.min
        val b=value.selection.max
        val text=raw.substring(0,a)+before+raw.substring(a,b)+after+raw.substring(b)
        update(TextFieldValue(text,TextRange(a+before.length,b+before.length)))
        editingFocus++
    }
    fun line(prefix:String){
        val s=raw.lastIndexOf('\n',value.selection.min-1)+1
        val old=value.selection
        val insert=!raw.startsWith(prefix,s)
        val delta=if(insert)prefix.length else -prefix.length
        val next=if(insert)raw.replaceRange(s,s,prefix) else raw.removeRange(s,s+prefix.length)
        update(TextFieldValue(next,TextRange((old.start+delta).coerceAtLeast(s),(old.end+delta).coerceAtLeast(s))))
        editingFocus++
    }
    fun undo(back:Boolean=true){
        if (readOnly) return
        val from=if(back)undo else redo
        val to=if(back)redo else undo
        if(from.isEmpty())return
        preserve=false
        to.add(value)
        replaceBody(from.removeAt(from.lastIndex))
        locate(value.selection.end);request++
    }
    fun redo()=undo(false)
    fun commit() {
        if (canSave) actions.onSave()
    }

    fun searchFor(s:String){
        search=s;hit=0
        hits.firstOrNull()?.let{jump(it,s.length)}
    }
    fun find(delta:Int){
        if(hits.isEmpty())return
        hit=(hit+delta+hits.size).mod(hits.size)
        jump(hits[hit],search.length)
    }
    fun bookmark(){
        val start=heads.getOrNull(section)?.start?:0
        if (!marks.remove(start)) marks.add(start)
    }
}
