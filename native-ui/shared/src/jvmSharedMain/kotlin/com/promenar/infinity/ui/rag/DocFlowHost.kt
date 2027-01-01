@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.rag

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.promenar.infinity.platform.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.*
import com.promenar.infinity.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.*

import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.testing.UiTags
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

internal val scheme @Composable get()=MaterialTheme.colorScheme
internal val ms @Composable get()=if(rememberAnimationsEnabled())210 else 0
internal fun pad(n:Int)=n.toString().padStart(2,'0')

@Composable internal fun Tool(icon:ImageVector,name:String,primary:Boolean=false,on:Boolean=true,small:Boolean=false,click:()->Unit){
    InfinityIconButton(icon,name,click,
        variant=if(primary)InfinityIconButtonVariant.Primary else InfinityIconButtonVariant.Ghost,
        enabled=on,size=if(small)InfinityIconButtonSize.Compact else InfinityIconButtonSize.Standard)
}
@Composable internal fun Label(t:String,mod:Modifier=Modifier,size:Int=13,strong:Boolean=false,ink:Color=scheme.onSurfaceVariant){
    Text(t,mod,fontSize=size.sp,lineHeight=(size+5).sp,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis,
        fontWeight=if(strong)FontWeight.SemiBold else FontWeight.Medium)
}
// 跨入口只传文档标识、长度、内容校验与位置，不持有用户原文。
private data class EditorLanding(val id: String, val size: Int, val hash: Int, val point: Int)
private var landing: EditorLanding? = null

internal fun takeReadingPosition(editor: DocEditorUiState): Int {
    val pending = landing ?: return 0
    landing = null
    return if (pending.id == editor.documentId && pending.size == editor.content.length &&
        pending.hash == editor.content.hashCode()) pending.point else 0
}

@Composable
internal fun LibraryFlowReader(
    documentId: String,
    title: String,
    content: String,
    markdown: Boolean,
    onEdit: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val offset = rememberSaveable(documentId) { mutableIntStateOf(0) }
    BoxWithConstraints(modifier) {
        val form = when {
            maxWidth >= 960.dp -> 2
            maxWidth >= 720.dp -> 1
            else -> 0
        }
        val scale = (LocalDensity.current.fontScale * 100).roundToInt()
        val editor = remember(documentId, title, content) {
            DocEditorUiState(phase = DocEditorPhase.Ready, documentId = documentId, title = title,
                content = content, contentAccess = DocEditorContentAccess.PerformanceProtected)
        }
        val d = remember(documentId, markdown) {
            DocFlowState(editor, DocEditorScreenActions()).also {
                it.markdown = markdown
                it.embedded = true
                it.form = form
                it.scale = scale
                it.locate(offset.intValue)
            }
        }
        SideEffect {
            d.form = form
            d.scale = scale
            d.editor = editor
            d.receive(content)
            d.libraryEdit = onEdit?.let { go ->
                {
                    landing = EditorLanding(documentId, content.length, content.hashCode(), d.point)
                    go()
                }
            }
        }
        LaunchedEffect(d) { snapshotFlow { d.point }.collect { offset.intValue = it } }
        DocFlowSurface(d)
    }
}

@Composable
internal fun DocFlowHeader(d: DocFlowState) {
    val duration = ms
    Box(Modifier.fillMaxWidth().height(if (d.form == 2) 64.dp else 56.dp),contentAlignment = Alignment.Center) {
        Crossfade(when {
            d.searching -> 2
            d.titleEdit -> 3
            d.compact && d.mode == 0 -> 1
            else -> 0
        }, animationSpec = tween(duration), label = "文档工具栏") { kind ->
            when (kind) {
                1 -> Row(Modifier.fillMaxSize().clickable { d.compact = false }.padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MenuBook,stringResource(Res.string.doc_flow_resume),Modifier.size(18.dp),scheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Label(d.current,Modifier.weight(1f))
                    Label((d.position * 100).roundToInt().toString() + "%")
                }
                2,3 -> FieldBar(d,kind == 2)
                else -> Top(d)
            }
        }
    }
}

@Composable
internal fun DocFlowSurface(d: DocFlowState, modifier: Modifier = Modifier) {
    val c = scheme
    val duration = ms
    val page = lerp(c.background,c.surfaceContainerLowest,.24f).copy(alpha = 1f)
    val focus = LocalFocusManager.current
    val glow = remember(d) { Animatable(0f) }
    DisposableEffect(d) {
        d.asyncHostAttached = true
        onDispose { d.asyncHostAttached = false }
    }
    SideEffect {
        d.mirrorEditorStatsIfMatching()
    }
    // 统计与非空白字数防抖下沉 Dispatchers.Default，避免编辑时重复执行 analyzeDocEditorText。
    LaunchedEffect(d, d.raw, d.editor.hasLoadedDocument, d.editor.totalLines, d.editor.wordCount, d.mode) {
        val text = d.raw
        if (d.metricsSyncedText == text) return@LaunchedEffect
        if (d.metricsSyncedText != null && d.mode != 0) delay(200)
        val editorHasStats = d.editor.hasLoadedDocument && d.editor.totalLines > 0 && d.editor.content == text
        val reusedLines = d.editor.totalLines
        val reusedWords = d.editor.wordCount
        val (nextStats, nextCount) = withContext(Dispatchers.Default) {
            val stats = if (editorHasStats) {
                DocEditorTextStatistics(reusedLines, reusedWords, 0)
            } else {
                analyzeDocEditorText(text)
            }
            stats to countDocFlowNonWhitespace(text)
        }
        d.applyAsyncMetrics(text, nextStats, nextCount)
    }
    // 搜索命中防抖下沉 Dispatchers.Default，避免逐字扫描长文阻塞主线程。
    LaunchedEffect(d, d.raw, d.search) {
        val query = d.search
        val text = d.raw
        if (query.isBlank()) {
            d.applyAsyncHits(text, "", emptyList())
            return@LaunchedEffect
        }
        if (d.hitsSyncedText == text && d.hitsSyncedQuery == query && !d.pendingSearchJump) return@LaunchedEffect
        delay(180)
        val found = withContext(Dispatchers.Default) { computeDocFlowHits(text, query) }
        d.applyAsyncHits(text, query, found)
    }
    // 书签偏移合法性校正延后至退出编辑、展开大纲或防抖后在后台线程执行。
    LaunchedEffect(d, d.hideRail) {
        if (d.rail && !d.hideRail && d.marksDirty) d.syncMarksNow()
    }
    LaunchedEffect(d, d.raw, d.marksDirty) {
        if (!d.marksDirty || d.marks.isEmpty()) return@LaunchedEffect
        delay(220)
        val text = d.raw
        val snapshotMarks = d.marks.toList()
        val headingStarts = withContext(Dispatchers.Default) {
            docFlowParts(text).asSequence().filter { it.level > 0 }.mapTo(hashSetOf()) { it.start }
        }
        if (d.raw == text && d.marksDirty) {
            d.applyReconciledMarks(snapshotMarks, headingStarts)
        }
    }
    LaunchedEffect(d.mode,d.pulse,d.savedFlash) {
        if (!d.lens.tracking && duration > 0 && d.pulse + d.savedFlash > 0) {
            glow.snapTo(0f)
            glow.animateTo(1f,tween(135))
            glow.animateTo(0f,tween(650))
        }
    }
    if (d.outline || d.searching || d.titleEdit || d.compact || d.info) {
        BackHandler { d.dismiss(); focus.clearFocus() }
    }
    Box(modifier.fillMaxSize().clipToBounds().background(page).onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) false
        else if (event.key == Key.Escape) { d.dismiss(); focus.clearFocus(); true }
        else if (event.isMetaPressed || event.isCtrlPressed) when (event.key) {
            Key.S -> { if (!d.embedded) d.commit(); !d.embedded }
            Key.F -> { if (!d.embedded) { d.searching = true; d.compact = false }; !d.embedded }
            Key.L -> { if (d.mode != 0) d.numbers = !d.numbers; d.mode != 0 }
            Key.I -> { if (d.mode == 0) d.compact = !d.compact; d.mode == 0 }
            Key.Z -> if (d.mode != 0 && !d.titleEdit && !d.searching) {
                d.undo(!event.isShiftPressed); true
            } else false
            else -> false
        } else false
    }) {
        Spacer(
            Modifier.fillMaxWidth().height(255.dp).drawWithCache {
                val radius = minOf(size.width * .75f, 590.dp.toPx()).coerceAtLeast(1f)
                val ambientBrush = Brush.radialGradient(
                    listOf(c.primary.copy(alpha = 1f), Color.Transparent),
                    Offset(size.width * .8f, -radius * .45f),
                    radius,
                )
                onDrawBehind {
                    drawRect(brush = ambientBrush, alpha = .106f + glow.value * .08f)
                }
            },
        )
        Row(Modifier.fillMaxSize()) {
            AnimatedVisibility(d.rail && !d.hideRail && !d.tight,
                enter = expandHorizontally(tween(duration)) + fadeIn(tween(duration)),
                exit = shrinkHorizontally(tween(duration)) + fadeOut(tween(duration))) {
                Rail(d, Modifier.width(if (d.form == 2) 264.dp else 204.dp).fillMaxHeight())
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Row(Modifier.fillMaxSize()) {
                    // 编辑与双栏复用同一输入连接，避免选区、组合文字和滚动状态重建。
                    AnimatedVisibility(d.mode != 0, Modifier.weight(1f),
                        enter = fadeIn(tween(duration)),exit = ExitTransition.None) {
                        Editor(d,d.mode == 2)
                    }
                    if (d.mode == 2) VerticalDivider(Modifier.testTag(UiTags.DOC_EDITOR_SPLIT_DIVIDER),color = c.outlineVariant)
                    AnimatedVisibility(d.mode != 1, Modifier.weight(1f),
                        enter = fadeIn(tween(duration)),exit = ExitTransition.None) {
                        Reader(d,d.mode == 2)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(!d.tight && (!d.compact || d.mode != 0),
                    Modifier.align(Alignment.BottomCenter),enter = fadeIn(tween(duration))+slideInVertically(tween(duration)){it/4},
                    exit = fadeOut(tween(duration))+slideOutVertically(tween(duration)){it/4}) {
                    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to page.copy(0f),.35f to page.copy(.94f),
                        .62f to page,1f to page)).padding(top=18.dp)) {
                        Bottom(d)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(d.lens.active,Modifier.align(Alignment.BottomCenter),
                    enter=fadeIn(tween(duration)),exit=fadeOut(tween(duration))) {
                    Spacer(Modifier.fillMaxWidth().height(222.dp).background(Brush.verticalGradient(
                        0f to page.copy(0f),.22f to page.copy(.79f),.5f to page.copy(.96f),.64f to page.copy(.8f),.70f to page.copy(0f))))
                }
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 76.dp)) { LensOverlay(d) }
                androidx.compose.animation.AnimatedVisibility(d.compact && d.mode == 0, Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(duration)),exit = fadeOut(tween(duration))) { LinearIndicator(d) }
            }
        }
        androidx.compose.animation.AnimatedVisibility(d.outline,enter = fadeIn(tween(duration)),exit = fadeOut(tween(duration))) {
            Box(Modifier.fillMaxSize().background(c.scrim.copy(.32f)).clickable { d.outline = false })
        }
        androidx.compose.animation.AnimatedVisibility(d.outline,enter = slideInHorizontally(tween(duration)) { -it },
            exit = slideOutHorizontally(tween(duration)) { -it }) {
            Rail(d,Modifier.fillMaxHeight().widthIn(max = 320.dp).fillMaxWidth(if (d.form == 0) .94f else 1f).background(page),true)
        }
    }
}
