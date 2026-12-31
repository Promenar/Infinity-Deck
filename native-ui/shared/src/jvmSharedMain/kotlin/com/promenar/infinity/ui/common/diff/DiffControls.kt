package com.promenar.infinity.ui.common.diff

import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.promenar.infinity.ui.theme.InfinityDomainColors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_inline_expand_all
import com.promenar.infinity.resources.code_block_copied
import com.promenar.infinity.resources.common_cd_collapse
import com.promenar.infinity.resources.diff_reader_copy
import com.promenar.infinity.resources.diff_reader_next
import com.promenar.infinity.resources.diff_reader_position
import com.promenar.infinity.resources.diff_reader_previous
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DiffCopyButton(description: String = stringResource(Res.string.diff_reader_copy), text: () -> String) {
    val actions = LocalPlatformUiActions.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableIntStateOf(0) }
    LaunchedEffect(copied) {
        if (copied > 0) {
            delay(1400)
            copied = 0
        }
    }
    InfinityIconButton(
        if (copied == 0) Icons.Rounded.ContentCopy else Icons.Rounded.Check,
        if (copied == 0) description else stringResource(Res.string.code_block_copied),
        {
            if (actions !== NoopPlatformUiActions) actions.copyToClipboard(text())
            else clipboard.setText(AnnotatedString(text()))
            copied++
        },
        modifier = Modifier.size(40.dp),
        size = InfinityIconButtonSize.Compact,
        tint = if (copied == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.infinityDomainColors.success,
    )
}

@Composable
internal fun DiffNavigation(
    position: String,
    jumps: List<Int>,
    focus: Int,
    canFold: Boolean,
    expanded: Boolean,
    toggle: () -> Unit,
    jump: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val font = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace)
    Row(
        Modifier.fillMaxWidth().background(c.primary.copy(.045f)).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (canFold) InfinityIconButton(
            if (expanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
            stringResource(if (expanded) Res.string.common_cd_collapse else Res.string.chat_inline_expand_all),
            toggle, Modifier.size(40.dp), size = InfinityIconButtonSize.Compact, tint = c.onSurfaceVariant,
        )
        Text(position, Modifier.weight(1f), style = font, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
        if (jumps.isNotEmpty()) {
            val current = jumps.indexOfLast { it <= focus }
            InfinityIconButton(
                Icons.Rounded.ExpandLess, stringResource(Res.string.diff_reader_previous),
                { jump(jumps.lastOrNull { it < focus } ?: jumps.last()) },
                Modifier.size(40.dp), size = InfinityIconButtonSize.Compact, tint = c.primary,
            )
            Text("${current + 1} / ${jumps.size}", style = font, color = c.primary, maxLines = 1, softWrap = false)
            InfinityIconButton(
                Icons.Rounded.ExpandMore, stringResource(Res.string.diff_reader_next),
                { jump(jumps.firstOrNull { it > focus } ?: jumps.first()) },
                Modifier.size(40.dp), size = InfinityIconButtonSize.Compact, tint = c.primary,
            )
        }
    }
}

@Composable
internal fun DiffRail(n: Int, jumps: List<Int>, state: LazyListState, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    val label = stringResource(Res.string.diff_reader_position)
    fun seek(y: Float, height: Int) {
        state.requestScrollToItem((y / height.coerceAtLeast(1) * n).toInt().coerceIn(0, n - 1))
    }
    Canvas(
        modifier.padding(vertical = 5.dp)
            .semantics { contentDescription = label }
            .pointerInput(n, state) { detectTapGestures { seek(it.y, size.height) } }
            .pointerInput(n, state) {
                detectVerticalDragGestures { point, _ ->
                    point.consume()
                    seek(point.position.y, size.height)
                }
            },
    ) {
        val visible = state.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) return@Canvas
        val h = size.height
        val w = size.width
        val top = h * visible.first().index / n
        val bottom = h * (visible.last().index + 1) / n
        val span = (bottom - top).coerceAtLeast(5.dp.toPx()).coerceAtMost(h)
        val y = top.coerceAtMost(h - span)
        val marks = minOf(n, (h / 7.dp.toPx()).toInt()).coerceAtLeast(1)
        repeat(marks) { i ->
            val v = h * (i + .5f) / marks
            val major = i % 5 == 0
            drawLine(ink.copy(if (major) .55f else .28f), Offset(w * (if (major) .18f else .42f), v),
                Offset(w * .75f, v), 1.dp.toPx())
        }
        drawLine(ink.copy(.7f), Offset(w * .75f, y), Offset(w * .75f, y + span), 1.dp.toPx())
        for (index in jumps) {
            val v = h * (index + .5f) / n
            drawLine(ink, Offset(w * .04f, v), Offset(w * .32f, v), 2.dp.toPx())
        }
    }
}
private val token =
    Regex(
        """//.*|#.*|"[^"]*"|\b(?:import|package|val|var|class|private|fun|try|finally|if|else|in|type|return|export|function|const|as)\b|\b(?:null|true|false|\d+)\b|\b[A-Z]\w*|\b[a-z]\w*(?=\()"""
    )

internal fun highlightDiffSource(s: String, c: InfinityDomainColors) = buildAnnotatedString {
    append(s)
    token.findAll(s).forEach { m ->
        val v = m.value
        val ink =
            when {
                v.startsWith("//") -> c.codeComment
                v.startsWith("#") -> c.codeDeclaration
                v.startsWith("\"") -> c.codeString
                v.first().isDigit() || v in listOf("null", "true", "false") -> c.codeLiteral
                v.first().isUpperCase() -> c.codeDeclaration
                s.getOrNull(m.range.last + 1) == '(' -> c.codeFunction
                else -> c.codeKeyword
            }
        addStyle(SpanStyle(color = ink), m.range.first, m.range.last + 1)
    }
}
