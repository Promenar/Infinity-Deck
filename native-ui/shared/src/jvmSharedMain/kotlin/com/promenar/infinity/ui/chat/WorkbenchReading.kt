@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.chat

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.ui.chat.command.SlashPaletteNavigation
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.diff.*
import com.promenar.infinity.ui.files.fileKindIcon
import com.promenar.infinity.ui.files.fileKindOf
import com.promenar.infinity.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

internal class ReferenceCursor {
    var atEnd by mutableStateOf(true)
}
internal val LocalReferenceCursor = staticCompositionLocalOf<ReferenceCursor?> { null }
internal val LocalComposerKeys = staticCompositionLocalOf<SlashPaletteNavigation?> { null }

@Composable
internal fun ReferenceSuggestions(
    files: WorkbenchFiles, query: String, draft: String, change: (String) -> Unit,
    keys: SlashPaletteNavigation, queued: Boolean,
) {
    val c = MaterialTheme.colorScheme
    val duration = commandMotionMillis()
    val list = rememberLazyListState()
    val active = referenceQuery(draft) == query
    val result = key(files, query) {
        val values by produceState<List<FileItem>?>(null) {
            delay(140)
            value = try { files.find(query) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { emptyList() }
        }
        values
    }
    val hits = result.orEmpty()
    var cursor by remember(files,query) { mutableIntStateOf(0) }
    var keyboard by remember(files,query) { mutableStateOf(false) }
    fun pick(item: FileItem) {
        if (active) change(insertReference(draft,item.ref.path.removePrefix("/")))
    }
    val handler by rememberUpdatedState<(KeyEvent) -> Boolean> { event ->
        if (!active || event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed ||
            event.isAltPressed || (event.isShiftPressed && event.key != Key.Tab)
        ) false else when (event.key) {
            Key.DirectionUp, Key.DirectionDown, Key.Tab -> {
                if (hits.isNotEmpty()) {
                    val up = event.key == Key.DirectionUp || event.isShiftPressed
                    cursor = (hits.size + cursor + if (up) -1 else 1) % hits.size
                    keyboard = true
                }
                hits.isNotEmpty()
            }
            Key.Enter, Key.NumPadEnter -> {
                hits.getOrNull(cursor)?.let(::pick)
                hits.isNotEmpty() || result == null
            }
            Key.Escape -> { change(draft.dropLast(query.length+1)); true }
            else -> false
        }
    }
    DisposableEffect(keys,active) {
        val listener: (KeyEvent) -> Boolean = { handler(it) }
        if (active) keys.handle = listener
        onDispose { if (keys.handle === listener) keys.handle = null }
    }
    LaunchedEffect(query) { list.scrollToItem(0) }
    LaunchedEffect(keyboard,cursor) { if (keyboard && hits.isNotEmpty()) list.revealCommand(cursor) }
    Box(Modifier.fillMaxWidth().height(if (queued) 108.dp else 156.dp).testTag("composer_file_suggestions")) {
        if (hits.isEmpty()) {
            Row(Modifier.align(Alignment.Center),horizontalArrangement=Arrangement.spacedBy(8.dp),
                verticalAlignment=Alignment.CenterVertically) {
                if (result != null) Icon(Icons.Rounded.SearchOff,null,Modifier.size(18.dp),c.onSurfaceVariant)
                Text(if (result == null) inspectorWords("查找文件…","Finding files…")
                    else inspectorWords("未找到匹配文件","No matching files"),
                    style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant,
                    maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(),state=list) {
                itemsIndexed(hits,key={ _, item -> item.ref.path }) { index,item ->
                    CommandCandidateRow(item.name, item.ref.path.substringBeforeLast('/').ifEmpty { "/" }, "",
                        fileKindIcon(fileKindOf(item)),query,index==cursor,duration,
                        hover={ keyboard=false; cursor=index },pick={pick(item)})
                }
            }
            InfinityVerticalScrollbar(list)
        }
    }
}

@Composable
internal fun LinkedSource(source: WorkspaceSource, back: () -> Unit, change: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val colors = MaterialTheme.infinityDomainColors
    val font = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace)
    val state = rememberLazyListState((source.line - 4).coerceAtLeast(0))
    val pan = rememberScrollState()
    val lines = source.lines
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize()) {
        InfinityInspectorTopBar(title=source.ref.path.substringAfterLast('/'),onBack=back) {
            DiffCopyButton { lines.joinToString("\n") }
            if (change != null) InfinityIconButton(ChatPage.Git.hubIcon,inspectorWords("查看差异","View diff"),change)
        }
        Text(source.ref.path.removePrefix("/"),Modifier.padding(horizontal=16.dp,vertical=6.dp),
            style=font,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.MiddleEllipsis)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val visibleWidth = (maxWidth - 12.dp).coerceAtLeast(0.dp)
            SelectionContainer {
                LazyColumn(Modifier.fillMaxSize().padding(end=12.dp).horizontalScroll(pan),state=state) {
                    items(lines.size) { i ->
                        val active = i+1 == source.line
                        Row(Modifier.widthIn(min = visibleWidth).then(if (active) Modifier.background(c.primary.copy(.11f)) else Modifier)) {
                            Text((i+1).toString().padStart(lines.size.toString().length),
                                Modifier.padding(horizontal=8.dp),style=font,color=if(active)c.primary else c.onSurfaceVariant)
                            Text(remember(lines,i,colors){ highlightDiffSource(diffDisplayText(lines[i]),colors) },
                                style=font,color=c.onSurface,softWrap=false)
                        }
                    }
                }
            }
            DiffRail(lines.size,listOf(source.line-1),state,Modifier.align(Alignment.CenterEnd).width(12.dp).fillMaxHeight())
        }
        Text(inspectorWords("第 ${source.line} 行 · 共 ${lines.size} 行","Line ${source.line} of ${lines.size}"),
            Modifier.padding(horizontal=16.dp,vertical=10.dp),style=font,color=c.primary)
    }
}
