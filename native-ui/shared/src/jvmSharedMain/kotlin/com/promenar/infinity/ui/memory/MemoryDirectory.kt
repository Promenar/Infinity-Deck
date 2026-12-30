package com.promenar.infinity.ui.memory

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace

@Composable internal fun Directory(d:Desk,modifier:Modifier,scroll:LazyListState,focus:FocusRequester){
    val c=MaterialTheme.colorScheme
    val type=MaterialTheme.typography
    val motion=if(!androidx.compose.ui.platform.LocalInspectionMode.current && rememberAnimationsEnabled())175 else 0
    val keyboard=LocalFocusManager.current
    val sessions=d.results
    val bg=if(d.form==0)c.background else c.surfaceContainerLow
    val arrival=remember{androidx.compose.animation.core.Animatable(if(motion==0)1f else .64f)}
    LaunchedEffect(arrival){arrival.animateTo(1f,tween(motion))}
    Column(modifier.background(bg).graphicsLayer{alpha=arrival.value;translationX=(1f-alpha)*24.dp.toPx()}){
        Row(Modifier.height(64.dp).fillMaxWidth().padding(start=5.dp,end=16.dp),verticalAlignment=Alignment.CenterVertically){
            InfinityIconButton(Icons.AutoMirrored.Rounded.ArrowBack,d.t("返回记忆管理","Back to memory"),{keyboard.clearFocus();d.closeDirectory()})
            Text(d.t("智能体视角","Agent view"),Modifier.weight(1f),color=c.onSurface,fontSize=(if(d.scale>115)17 else 20).sp,fontWeight=FontWeight.Bold)
            Icon(Icons.Rounded.Visibility,null,Modifier.size(18.dp),c.primary)
        }
        InfinityTextField(value=d.sessionQuery,onValueChange={d.findSession(it);scroll.requestScrollToItem(0)},
            modifier=Modifier.fillMaxWidth().padding(horizontal=15.dp).focusRequester(focus),
            singleLine=true,placeholder={Text(if(d.scale>115)d.t("搜索会话","Find chat") else d.t("搜索会话或智能体","Find chat or agent"),style=type.bodyMedium,maxLines=1,overflow=TextOverflow.Ellipsis)},
            leadingIcon={Icon(Icons.Rounded.Search,null,Modifier.size(20.dp))},
            trailingIcon={if(d.sessionQuery.isNotEmpty())InfinityIconButton(Icons.Rounded.Close,d.t("清空会话搜索","Clear chat search"),{d.findSession("");scroll.requestScrollToItem(0)})})
        Row(Modifier.fillMaxWidth().padding(start=18.dp,end=18.dp,top=18.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
            Text(if(d.sessionQuery.isBlank())d.t("全部会话","Chats") else d.t("匹配会话","Matches"),Modifier.weight(1f),style=type.labelLarge,color=c.onSurfaceVariant)
            Text(sessions.size.toString(),style=type.labelLarge,fontFamily=InfinityMonospace,color=c.primary)
        }
        HorizontalDivider(Modifier.padding(horizontal=18.dp),color=c.outlineVariant.copy(.6f))
        if(sessions.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                Icon(if(d.sessions.isEmpty())Icons.Rounded.Forum else Icons.Rounded.SearchOff,null,Modifier.size(34.dp),c.primary)
                Spacer(Modifier.height(16.dp))
                Text(if(d.sessions.isEmpty())d.t("还没有会话","No chats yet") else d.t("没有匹配的会话","No chats found"),style=type.titleMedium,color=c.onSurface)
                Spacer(Modifier.height(16.dp))
                InfinityButton(if(d.sessions.isEmpty())d.t("返回管理","Manage") else d.t("清空搜索","Clear"),{
                    if(d.sessions.isEmpty())d.closeDirectory() else d.findSession("")
                },size=InfinityButtonSize.Compact,variant=InfinityButtonVariant.AccentSurface)
            }
        }else LazyColumn(Modifier.fillMaxWidth().weight(1f),state=scroll,contentPadding=PaddingValues(8.dp,8.dp,8.dp,24.dp)){
            items(sessions,key={it.id}){item->
                val selected=item.id==d.view
                val selectedFill by animateColorAsState(if(selected)c.primaryContainer.copy(.72f) else Color.Transparent,tween(motion))
                val ink=if(selected)c.primary else c.onSurface
                val circle=if(selected)c.surface.copy(.86f) else c.primary.copy(.065f)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(selectedFill)
                    .semantics{this.selected=selected}.infinityPointerHand(true).clickable{keyboard.clearFocus();d.changeView(item.id)}
                    .height((if(d.scale>110)104 else 86).dp).padding(horizontal=10.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(34.dp).background(circle,CircleShape),contentAlignment=Alignment.Center){
                        Icon(when(d.modeOf(item.visibility)){2,5->Icons.Rounded.Lock;3->Icons.Rounded.Description;4->Icons.Rounded.SpeakerNotesOff;else->Icons.Rounded.Public},null,
                            Modifier.size(17.dp),if(d.modeOf(item.visibility)==4)c.onSurfaceVariant else c.primary)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                        InfinityScrollingLine(Modifier.fillMaxWidth(),fadeWidth=12.dp){
                            Text(item.title,color=ink,style=type.titleMedium,fontWeight=FontWeight.SemiBold,maxLines=1,softWrap=false)
                        }
                        Text(item.agent,style=type.labelMedium,color=if(selected)c.primary else c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        InfinityMetaLine(d.modeLabel(item.visibility),style=type.labelSmall,color=c.onSurfaceVariant,maxLines=1)
                    }
                    if(d.form==0 || selected)Icon(if(selected)Icons.Rounded.Check else Icons.AutoMirrored.Rounded.KeyboardArrowRight,null,Modifier.size(18.dp),c.primary)
                }
            }
        }
    }
}

@Composable internal fun AwaitChoice(d:Desk,modifier:Modifier){
    val c=MaterialTheme.colorScheme
    Column(modifier.padding(32.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Box(Modifier.size(74.dp).background(c.primary.copy(.065f),CircleShape),contentAlignment=Alignment.Center){
            Icon(Icons.Rounded.Visibility,null,Modifier.size(32.dp),c.primary)
        }
        Spacer(Modifier.height(18.dp))
        Text(when{d.sessions.isEmpty()->d.t("暂无会话","No chats yet");d.results.isEmpty()->d.t("无匹配结果","No results");else->d.t("选择会话查看可用记忆","Choose a chat to see available memories")},
            color=c.onSurface,style=MaterialTheme.typography.titleMedium)
    }
}
