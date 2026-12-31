package com.promenar.infinity.ui.git

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.git.GitStatus
import com.promenar.infinity.ui.chat.ChatPage
import com.promenar.infinity.ui.chat.hubIcon
import com.promenar.infinity.ui.chat.inspectorWords
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.theme.*

internal data class WorkspaceTotals(val count:Int, val added:Long?, val removed:Long?, val partial:Boolean)

// 同一路径同时出现在暂存区与工作树时，两个基准的统计不得相加。
internal fun workspaceTotals(status: GitStatus): WorkspaceTotals {
    val entries = status.staged.entries + status.unstaged.entries + status.untracked.entries
    val count = entries.distinctBy { it.path }.size
    if (status.truncated || count != entries.size || entries.any {
        it.linesSkipped != null || (it.addedLines ?: -1) < 0 || (it.removedLines ?: -1) < 0
    }) return WorkspaceTotals(count,null,null,status.truncated)
    return WorkspaceTotals(count,entries.sumOf { it.addedLines!!.toLong() },entries.sumOf { it.removedLines!!.toLong() },false)
}

@Composable
internal fun WorkspaceSummary(status: GitStatus?, target: ChatPage, open: () -> Unit) {
    val total = remember(status) { status?.let(::workspaceTotals) }
    var last by remember { mutableStateOf(total) }
    if(total != null && (total.count > 0 || total.partial)) last = total
    AnimatedVisibility(total != null && (total.count > 0 || total.partial),
        enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
        val t = last ?: return@AnimatedVisibility
        val plus = MaterialTheme.infinityDomainColors.success
        val minus = MaterialTheme.colorScheme.error
        val digits = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace)
        Row(Modifier.fillMaxWidth().padding(start = InfinitySpacing.ScreenHorizontal, end = InfinitySpacing.XSmall),
            horizontalArrangement = Arrangement.spacedBy(8.dp),verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val a = t.added
                val d = t.removed
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val count = t.count
                    Text(if (t.partial) inspectorWords("已载入 $count 个文件","$count files shown")
                        else inspectorWords("变更 $count 个文件",if (count == 1) "1 changed file" else "$count changed files"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    if(a != null && d != null) {
                        Text("+$a",style=digits,color=plus)
                        Text("−$d",style=digits,color=minus)
                    }
                }
                if(a != null && d != null && a+d > 0) {
                    Row(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                        if(a>0) Spacer(Modifier.weight(a.toFloat()).fillMaxHeight().background(plus.copy(.76f)))
                        if(d>0) Spacer(Modifier.weight(d.toFloat()).fillMaxHeight().background(minus.copy(.76f)))
                    }
                }
            }
            InfinityIconButton(icon = target.hubIcon,
                contentDescription = if(target == ChatPage.Git) inspectorWords("查看变更","View changes") else inspectorWords("查看资源","View files"),
                onClick = open)
        }
    }
}
