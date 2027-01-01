package com.promenar.infinity.ui.chat

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.draw.clip
import androidx.compose.animation.animateColorAsState
import com.promenar.infinity.ui.common.infinityPointerHand
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.data.model.*

internal fun numberTurns(messages: List<Message>): Map<String, Int> = buildMap {
    var number = 0
    for (message in messages) if (message.role == MessageRole.USER && message.isExecutionMessage()) {
        put(message.id, ++number)
    }
}

@Composable internal fun LedgerQuestion(n: Int?, selected: Boolean, onOpen: () -> Unit, content: @Composable () -> Unit) {
    if(n==null){ content();return }
    val c=MaterialTheme.colorScheme
    val label = n.toString().padStart(2, '0')
    val style=InfinityTypography.labelSmall.copy(fontFeatureSettings="tnum",letterSpacing=.5.sp)
    val measure=rememberTextMeasurer()
    val density=LocalDensity.current
    val action = inspectorWords("查看本轮执行", "Show executions for this turn")
    val description = inspectorWords("第 ${n} 轮，查看执行记录", "Turn $n, show executions")
    val markWidth = remember(label, style, density, measure) {
        with(density) { measure.measure(label, style, maxLines = 1).size.width.toDp() + 15.dp }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 正式气泡上限为行宽的 82%。只在标记和气泡即将相碰时收窄本条问题。
        val inset=((markWidth-maxWidth*.18f)/.82f).coerceAtLeast(0.dp)
        Box(Modifier.fillMaxWidth().padding(start=inset)){ content() }
        val source=remember{MutableInteractionSource()}
        val hover by source.collectIsHoveredAsState()
        val wash by animateColorAsState(c.primary.copy(if(selected).145f else if(hover).095f else .046f),label="轮次关联")
        Row(Modifier.align(Alignment.TopStart).heightIn(min=42.dp).widthIn(min=40.dp)
            .clip(RoundedCornerShape(8.dp)).infinityPointerHand()
            .clickable(interactionSource=source,indication=null,role=Role.Button,onClickLabel=action, onClick=onOpen)
            .semantics { contentDescription=description },
            verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.size(2.dp,if(selected)17.dp else 12.dp).background(c.primary.copy(if(selected)1f else .7f),RoundedCornerShape(1.dp)))
            Text(label,Modifier.padding(start=2.dp).background(wash,RoundedCornerShape(5.dp)).padding(horizontal=3.dp,vertical=2.dp),
                maxLines=1,softWrap=false,color=if(selected)c.primary else c.onSurfaceVariant,style=style)
        }
    }
}
