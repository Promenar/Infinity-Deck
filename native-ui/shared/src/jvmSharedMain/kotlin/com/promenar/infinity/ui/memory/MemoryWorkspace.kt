package com.promenar.infinity.ui.memory

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.promenar.infinity.data.memory.LongTermMemoryKind

import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.*
import kotlinx.coroutines.delay

private val cs @Composable get()= MaterialTheme.colorScheme
private val duration @Composable get()= if(!LocalInspectionMode.current && rememberAnimationsEnabled())190 else 0
@Composable internal fun kindInk(k:LongTermMemoryKind):Color = when(k.ordinal){
    0 -> cs.primary
    1 -> MaterialTheme.usageColors.output
    2 -> lerp(MaterialTheme.infinityDomainColors.success,MaterialTheme.usageColors.input,.55f)
    else -> MaterialTheme.infinityDomainColors.warning
}
@Composable internal fun MemoryWorkspace(d:Desk,leading:@Composable ()->Unit){
    val motion=duration
    val focus=LocalFocusManager.current
    val find=remember{FocusRequester()}
    val sessionScroll=rememberLazyListState()
    val manageScroll=rememberLazyListState()
    val sessionVisible=d.inAgents && (d.form!=0 || d.view=="")
    val bg=lerp(cs.background,cs.surfaceContainerLowest,.4f)
    LaunchedEffect(d.inAgents){
        if(!d.inAgents)sessionScroll.requestScrollToItem(0)
    }
    LaunchedEffect(d.ticket) {
        if(d.toast.isNotEmpty()){
            delay(if(d.canUndo)5800 else 2000)
            d.dismiss()
        }
    }
    Box(Modifier.fillMaxSize().background(bg).onPreviewKeyEvent{
        when{
            it.type!=KeyEventType.KeyDown -> false
            it.key==Key.Escape -> {d.back();focus.clearFocus();true}
            it.key==Key.F && (it.isCtrlPressed||it.isMetaPressed) && sessionVisible -> {find.requestFocus();true}
            it.key==Key.F && (it.isCtrlPressed||it.isMetaPressed) && !d.editing && !d.batch && !d.moving && !d.confirmDelete -> {d.detail=false;d.trace=false;d.searching=true;true}
            else -> false
        }
    }){
        Row(Modifier.fillMaxSize()){
            if(sessionVisible){
                Directory(d,Modifier.fillMaxHeight().then(if(d.form==0)Modifier.fillMaxWidth() else Modifier.width(if(d.form==1)284.dp else 264.dp)),sessionScroll,find)
                if(d.form!=0)VerticalDivider(color=cs.outlineVariant.copy(.55f))
            }else if(d.form==2){
                Navigator(d, Modifier.fillMaxHeight().width(244.dp))
                VerticalDivider(color=cs.outlineVariant.copy(.55f))
            }
            if(d.view==""){
                if(d.form!=0)AwaitChoice(d,Modifier.weight(1f).fillMaxHeight())
            }else{
            val arrival=remember(d.view){Animatable(if(motion==0)1f else .78f)}
            LaunchedEffect(arrival){arrival.animateTo(1f,tween(motion))}
            Box(Modifier.fillMaxHeight().graphicsLayer{alpha=arrival.value;translationX=(1-alpha)*36.dp.toPx()}.then(when(d.form){
                2->Modifier.fillMaxWidth(.47f)
                1->Modifier.fillMaxWidth(if(d.inAgents)1f else .495f)
                else->Modifier.fillMaxWidth()
            })){
                Column(Modifier.fillMaxSize()){
                    Crossfade(d.batch,animationSpec=tween(motion),label=d.t("批量管理","Select")){if(it) BatchTop(d) else Top(d,leading)}
                    if(!d.batch && !d.enabled && !d.perspective) Warning(d)
                    if(d.perspective) Disclosure(d)
                    if(d.kind!=null && !d.batch){
                        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
                            InfinityButton(d.kindName(d.kind?:LongTermMemoryKind.USER),{d.filter(null)},size=InfinityButtonSize.Compact,
                                enabled=!d.busy && !d.editing,variant=InfinityButtonVariant.AccentSurface,trailingIcon=Icons.Rounded.Close)
                        }
                    }
                    if(d.loadingAccess){
                        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){InfinityCircularProgressIndicator(Modifier.size(24.dp))}
                    }else if(d.all.isEmpty()){
                        EmptyPanel(d)
                    }else{
                        if(!d.perspective)Controls(d)
                        Summary(d,Modifier.fillMaxWidth())
                        if(d.visible.isEmpty()) EmptyPanel(d)
                        else key(d.view) { Records(d,Modifier.weight(1f),if(d.inAgents)rememberLazyListState() else manageScroll) }
                    }
                    androidx.compose.animation.AnimatedVisibility(d.batch,enter=fadeIn(tween(motion))+expandVertically(tween(motion)),exit=fadeOut(tween(motion))+shrinkVertically(tween(motion))){BatchActions(d)}
                }
                if(d.stacked)key(d.view){
                    val active=d.selected
                    androidx.compose.animation.AnimatedVisibility(d.detail && (active!=null || d.adding),enter=fadeIn(tween(motion))+slideInHorizontally(tween(motion)){it/6},
                        exit=fadeOut(tween(motion))+slideOutHorizontally(tween(motion)){it/7}){
                        val item=remember(d.view){active}
                        if(item!=null || d.adding || active!=null) Inspect(d,if(d.adding)null else if(d.detail)active?:item else item,Modifier.fillMaxSize().background(bg).pointerInput(Unit){awaitPointerEventScope { while(true) awaitPointerEvent() }})
                    }
                }
            }
            if(!d.stacked){
                VerticalDivider(color=cs.outlineVariant.copy(.6f))
                val e=d.selected
                Box(Modifier.fillMaxHeight().weight(1f).background(lerp(cs.surface,cs.surfaceContainerLowest,.43f))){
                    if(d.batch) Selection(d)
                    else if(d.adding)Inspect(d,null,Modifier.fillMaxSize())
                    else if(e==null) EmptyPanel(d,true)
                    else key(d.view){
                        val transition=remember(e.m.id){Animatable(if(motion==0)1f else .7f)}
                        LaunchedEffect(transition){transition.animateTo(1f,tween(motion))}
                        Inspect(d,e,Modifier.fillMaxSize().graphicsLayer{alpha=transition.value;translationY=(1-alpha)*14.dp.toPx()})
                    }
                }
            }
        }
        }
        AnimatedVisibility(d.toast.isNotEmpty(),Modifier.align(Alignment.BottomCenter).padding(18.dp),
            enter=fadeIn(tween(motion))+slideInVertically(tween(motion)){it/3},
            exit=fadeOut(tween(motion))+slideOutVertically(tween(motion)){it/3}){
            val msg=remember(d.ticket){d.toast}
            val undo=remember(d.ticket){d.canUndo}
            Row(Modifier.shadow(4.dp,CircleShape).background(cs.surfaceContainerHighest,CircleShape).border(.7.dp,cs.outlineVariant,CircleShape).padding(horizontal=18.dp,vertical=7.dp)
                .heightIn(min=32.dp),verticalAlignment=Alignment.CenterVertically){
                Text(msg,Modifier.weight(1f,fill=false),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelLarge,color=cs.onSurface)
                if(undo) {
                    Spacer(Modifier.width(14.dp))
                    InfinityButton(d.t("撤销","Undo"),{ d.undo() },size=InfinityButtonSize.Compact,variant=InfinityButtonVariant.Primary)
                }
            }
        }
        if(d.busy)Box(Modifier.fillMaxSize().pointerInput(Unit){
            awaitPointerEventScope { while(true)awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach{it.consume()} }
        })
        Review(d)
    }
}

private val symbols = listOf(Icons.Rounded.Bookmarks,Icons.Rounded.Forum,Icons.Rounded.Lock,Icons.Rounded.Description,Icons.Rounded.SpeakerNotesOff,Icons.Rounded.Lock)
private fun filters(d:Desk) = listOf(d.t("全部范围","All scopes"),d.t("全局共享","Global"),d.t("隔离会话","Isolated"))
@Composable private fun Top(d:Desk,leading:@Composable ()->Unit){
    val motion=duration
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val narrow=maxWidth<365.dp
    val compact=maxWidth<470.dp || d.scale>110
    val inlineAdd=maxWidth>=345.dp || d.scale<=100
    Crossfade(d.searching,Modifier.fillMaxWidth().height(64.dp),animationSpec=tween(motion),label=d.t("查找记忆","Search")){ search ->
        Row(Modifier.fillMaxSize().padding(start=if(search || (d.inAgents && d.form!=0))16.dp else 4.dp,end=4.dp),verticalAlignment=Alignment.CenterVertically) {
            if(search) {
                val focus = remember{FocusRequester()}
                InfinityTextField(value=d.query,onValueChange={d.search(it)},
                    modifier=Modifier.weight(1f).focusRequester(focus),singleLine=true,
                    placeholder={ Text(if(d.perspective)d.t("搜索可见内容","Search visible memories") else d.t("搜索记忆或来源","Search memory or source"),maxLines=1,overflow=TextOverflow.Ellipsis) },
                    leadingIcon={ Icon(Icons.Rounded.Search,null) },
                    trailingIcon={Text(d.visible.size.toString(),style=MaterialTheme.typography.labelMedium)})
                InfinityIconButton(Icons.Rounded.Close,d.t("结束搜索","Close search"),{d.search("");d.searching=false})
                LaunchedEffect(Unit){if(d.searching)focus.requestFocus()}
            }else{
                if(!d.inAgents)leading()
                if(d.perspective && d.form==0)InfinityIconButton(Icons.AutoMirrored.Rounded.ArrowBack,d.t("返回会话列表","Back to chats"),{d.openDirectory()})
                Text(if(d.perspective)d.sessionTitle else d.t("主动记忆","Memory"),Modifier.weight(1f),
                    fontSize=(if(d.form==2)22 else if(narrow || d.scale>115)16 else 19).sp,fontWeight=FontWeight.Bold, maxLines=1,
                    color=cs.onSurface,overflow=TextOverflow.Ellipsis)
                if(!d.perspective && d.form!=2){
                    if(compact)InfinityIconButton(Icons.Rounded.Visibility,d.t("智能体视角","Agent view"),{d.openDirectory()},enabled=!d.busy && !d.editing)
                    else InfinityButton(if(d.scale>110)d.t("视角","View") else d.t("智能体视角","Agent view"),{d.openDirectory()},variant=InfinityButtonVariant.AccentSurface,
                        enabled=!d.busy && !d.editing,size=InfinityButtonSize.Compact)
                }
                InfinityIconButton(Icons.Rounded.Search,d.t("查找记忆","Search"),{d.searching=true},enabled=!d.busy && !d.editing)
                if(!d.perspective && inlineAdd)InfinityIconButton(Icons.Rounded.Add,d.t("新增记忆","Add memory"),{d.create()},enabled=!d.busy && !d.editing,tint=cs.primary)
                FilterMenu(d,inlineAdd)
            }
        }
    }
}
}
private fun sequences(d:Desk)=listOf(InfinitySegment(0,d.t("时间","Time")),InfinitySegment(1,d.t("来源","Source")))
@Composable private fun Controls(d:Desk){
    val can=!d.busy && !d.editing && !d.batch
    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
        InfinitySegmentedControl(sequences(d),d.order,{if(it!=d.order)d.switchOrder()},
            modifier=Modifier.width(if(d.scale>110)148.dp else 140.dp),compact=true,enabled=can,fillWidth=true)
        Spacer(Modifier.weight(1f))
        if(d.form!=2){
            var open by remember{mutableStateOf(false)}
            Box(Modifier.infinityMenuHost(open)){
                InfinityButton(filters(d)[d.global],{open=true},size=InfinityButtonSize.Compact,variant=if(d.global!=0)InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                    enabled=can,trailingIcon=Icons.Rounded.ExpandMore)
                InfinityDropdownMenu(expanded=open,onDismissRequest={open=false},minWidth=158.dp,alignToAnchorEnd=true){
                    filters(d).forEachIndexed{i,t->
                        InfinityMenuItem(text={Text(t)},selected=d.global==i,onClick={open=false;d.scope(i)})
                    }
                }
            }
        }else{
            InfinityButton(d.t("批量管理","Select"),{d.begin()},size=InfinityButtonSize.Compact,variant=InfinityButtonVariant.Surface,
                enabled=can && d.visible.isNotEmpty(),icon=Icons.Rounded.DoneAll)
        }
    }
}
@Composable private fun FilterMenu(d:Desk, inlineAdd:Boolean){
    var open by remember{mutableStateOf(false)}
    val active=d.kind!=null
    Box(Modifier.infinityMenuHost(open)){
        InfinityIconButton(Icons.Rounded.Tune,d.t("筛选记忆","Filter"),{open=true},enabled=!d.busy && !d.editing,
            tint=if(active)cs.primary else cs.onSurfaceVariant)
        if(active)Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(6.dp).background(cs.primary,CircleShape))
        InfinityDropdownMenu(expanded=open,onDismissRequest={open=false},minWidth=184.dp,alignToAnchorEnd=true){
            if(!d.perspective && d.form!=2){
                if(!inlineAdd)InfinityMenuItem(text={Text(d.t("新增记忆","Add memory"))},onClick={open=false;d.create()})
                InfinityMenuItem(text={Text(d.t("批量管理","Select"))},onClick={open=false;d.begin()},enabled=d.visible.isNotEmpty())
                HorizontalDivider()
            }
            InfinityMenuItem(text={Text(d.t("全部分类","All types"))},selected=d.kind==null,onClick={open=false;d.filter(null)})
            HorizontalDivider()
            LongTermMemoryKind.entries.forEach{k->
                InfinityMenuItem(text={Text(d.kindName(k))},selected=d.kind==k,onClick={open=false;d.filter(k)})
            }
        }
    }
}
@Composable private fun Disclosure(d:Desk){
    val label=d.modeText
    Row(Modifier.fillMaxWidth().padding(horizontal=17.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(symbols[d.mode.coerceIn(0,5)],null,Modifier.size(16.dp),tint=cs.primary)
        Spacer(Modifier.width(8.dp))
        InfinityMetaLine(label,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,color=cs.primary)
        Text(d.t("只读","Read only"),style=MaterialTheme.typography.labelMedium,color=cs.onSurfaceVariant)
    }
}
@Composable private fun Warning(d:Desk){
    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
        Text(d.t("主动记忆已关闭","Memory is off"),Modifier.weight(1f),color=cs.onSurfaceVariant)
        InfinityButton(d.t("开启","Enable"),{d.enable()},variant=InfinityButtonVariant.AccentSurface,size=InfinityButtonSize.Compact)
    }
}
@Composable private fun EmptyPanel(d:Desk,aside:Boolean=false){
    val full=d.all.isEmpty()
    val name=when{
        aside -> d.t("未选择记忆","No selection")
        !full -> d.t("没有匹配的记忆","No results")
        !d.enabled -> d.t("主动记忆已关闭","Memory is off")
        d.perspective && d.mode==4 -> d.t("会话工具已关闭","Memory unavailable")
        d.perspective -> d.t("此会话暂无可用记忆","No memories available")
        else -> d.t("还没有记忆","No memories yet")
    }
    Column(Modifier.fillMaxSize().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Box(Modifier.size(78.dp).background(cs.primary.copy(.06f),CircleShape),contentAlignment=Alignment.Center){
            Icon(if(aside)Icons.AutoMirrored.Rounded.Article else if(!full)Icons.Rounded.SearchOff else Icons.Rounded.AutoStories,null,Modifier.size(31.dp),tint=cs.primary)
        }
        Spacer(Modifier.height(16.dp))
        Text(name,color=cs.onSurface,style=MaterialTheme.typography.titleMedium)
        if(!aside && full && !d.perspective){
            Spacer(Modifier.height(16.dp))
            InfinityButton(d.t("新增记忆","Add memory"),{d.create()},size=InfinityButtonSize.Compact,variant=InfinityButtonVariant.AccentSurface,enabled=!d.busy && !d.editing)
        }
        if(!aside && (!full || d.perspective)){
            Spacer(Modifier.height(16.dp))
            InfinityButton(if(full)d.t("返回管理","Manage") else d.t("清除筛选","Reset filters"),{if(full)d.closeDirectory() else d.resetFilters()},size=InfinityButtonSize.Compact,
                variant=InfinityButtonVariant.AccentSurface)
        }
    }
}

@Composable private fun Records(d:Desk,modifier:Modifier,scroll:LazyListState){
    val groups=d.groups
    val ms=duration
    LaunchedEffect(d.home,d.target,d.form){
        if(!d.inAgents && d.home==d.restoredHome)return@LaunchedEffect
        val id=d.focus
        if(id==null || d.visible.none { it.m.id==id }){
            scroll.requestScrollToItem(0)
            return@LaunchedEffect
        }
        var n=0
        for(g in groups){
            val i=g.indexOfFirst{it.m.id==id}
            if(i>=0){
                val item=if(d.perspective)i else if(i==0)n else n+i+1
                if(ms!=0 && kotlin.math.abs(scroll.firstVisibleItemIndex-item)<12)scroll.animateScrollToItem(item)
                else scroll.requestScrollToItem(item)
                break
            }
            n+=g.size+1
        }
    }
    LazyColumn(modifier.fillMaxWidth(),state=scroll,contentPadding=PaddingValues(top=6.dp,bottom=48.dp)){
        groups.forEachIndexed { index,g ->
            val title=when{
                d.perspective->""
                d.order==0->d.bucket(g.first())
                else->d.sourceLabel(g.first())
            }
            if(!d.perspective)item("g"+if(d.order==0)title else d.sourceKey(g.first())){Section(d,title,g.size,null,index+1)}
            itemsIndexed(g,key={_,e->e.m.id}){i,e->
                Box(if(ms>0)Modifier.animateItem(fadeInSpec=tween(ms),fadeOutSpec=null,placementSpec=tween(ms)) else Modifier){
                    Record(d,e,i==0,i==g.lastIndex)
                }
            }
        }
    }
}
@Composable private fun Navigator(d:Desk,modifier:Modifier){
    Column(modifier.background(cs.surfaceContainerLow).verticalScroll(rememberScrollState()).padding(14.dp,18.dp)){
        Text(d.t("资料库","Library"),Modifier.padding(start=12.dp,bottom=30.dp),fontWeight=FontWeight.Bold,fontSize=23.sp,color=cs.onSurface)
        val unlocked=!d.busy && !d.editing && !d.batch
        Row(Modifier.fillMaxWidth().background(cs.primaryContainer.copy(.65f),RoundedCornerShape(14.dp)).padding(12.dp,15.dp),
            verticalAlignment=Alignment.CenterVertically){
            Icon(Icons.Rounded.Bookmarks,null,Modifier.size(20.dp),cs.primary)
            Text(d.t("记忆管理","Manage memory"),Modifier.weight(1f).padding(start=12.dp),style=MaterialTheme.typography.titleSmall,color=cs.onSurface)
            Text(d.total.toString(),color=cs.primary,style=MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.surfaceContainer.copy(.62f))
            .infinityPointerHand(unlocked).clickable(enabled=unlocked){d.openDirectory()}.padding(12.dp,15.dp),verticalAlignment=Alignment.CenterVertically){
            Icon(Icons.Rounded.Visibility,null,Modifier.size(20.dp),cs.primary)
            Text(d.t("智能体视角","Agent view"),Modifier.weight(1f).padding(start=12.dp),style=MaterialTheme.typography.titleSmall,color=cs.onSurface)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight,null,Modifier.size(18.dp),cs.onSurfaceVariant)
        }
        Spacer(Modifier.height(36.dp))
        if(!d.perspective){
            HorizontalDivider(color=cs.outlineVariant.copy(.65f))
            Text(d.t("作用范围","Scope"),Modifier.padding(start=12.dp,top=23.dp,bottom=10.dp),color=cs.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
            filters(d).forEachIndexed{i,t->
                val n=if(i==0)d.total else d.all.count{(it.m.ownerSessionId==null)==(i==1)}
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if(d.global==i)cs.primary.copy(.08f) else Color.Transparent)
                    .clickable(enabled=!d.busy && !d.editing && !d.batch){d.scope(i)}.padding(13.dp,12.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(t,Modifier.weight(1f),color=if(i==d.global)cs.primary else cs.onSurface,style=MaterialTheme.typography.bodyMedium)
                    Text(n.toString(),color=cs.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
