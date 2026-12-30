package com.promenar.infinity.ui.rag

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.forInput
import org.jetbrains.compose.resources.stringResource

private fun titleLine(text: String): String =
    text.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')

@Composable
internal fun FieldBar(d: DocFlowState, find: Boolean) {
    val c = scheme
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    var title by remember(d.doc) { mutableStateOf(d.editor.title) }
    val hint = stringResource(if (find) Res.string.doc_flow_bar_search else Res.string.doc_editor_title_placeholder)
    val description = if (find) hint else stringResource(Res.string.doc_editor_title_input_description)
    fun exit() {
        manager.clearFocus()
        d.searching = false
        d.titleEdit = false
        d.search = ""
        d.hit = 0
    }
    fun confirm() {
        if (title.isBlank()) return
        d.rename(title)
        exit()
    }
    Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Tool(Icons.Rounded.Close, stringResource(Res.string.shared_btn_close)) { exit() }
        BasicTextField(
            value = if (find) d.search else title,
            onValueChange = { if (find) d.searchFor(it) else title = titleLine(it) },
            modifier = Modifier.weight(1f)
                .background(c.surfaceContainer, CircleShape)
                .clipToBounds()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .focusRequester(focus)
                .then(if (find) Modifier else Modifier.testTag(UiTags.DOC_EDITOR_TITLE_INPUT))
                .semantics { contentDescription = description },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface).forInput(),
            keyboardOptions = KeyboardOptions(imeAction = if (find) ImeAction.Search else ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { confirm() }, onSearch = { d.find(1) }),
            cursorBrush = SolidColor(c.primary),
            decorationBox = { inner ->
                Box {
                    if ((if (find) d.search else title).isEmpty()) Label(hint)
                    inner()
                }
            },
        )
        if (find) {
            val matches = d.hits.size
            Label(
                if (matches == 0) "0" else "${d.hit + 1}/$matches",
                Modifier.padding(horizontal = 5.dp).widthIn(max = 88.dp),
                size = 12,
            )
            Tool(Icons.Rounded.KeyboardArrowUp, stringResource(Res.string.doc_flow_bar_prev_hit), on = matches > 0, small = true) { d.find(-1) }
            Tool(Icons.Rounded.KeyboardArrowDown, stringResource(Res.string.doc_flow_bar_next_hit), on = matches > 0, small = true) { d.find(1) }
        } else {
            Tool(Icons.Rounded.Check, stringResource(Res.string.shared_btn_done), primary = true, on = title.isNotBlank()) { confirm() }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun Title(d: DocFlowState, modifier: Modifier) {
    val c = scheme
    val library = stringResource(Res.string.doc_flow_bar_library)
    val titleDescription = stringResource(Res.string.doc_editor_title_input_description)
    val dirtyDescription = stringResource(Res.string.doc_flow_bar_unsaved)
    val manager = LocalFocusManager.current
    Row(
        modifier.testTag(UiTags.DOC_EDITOR_IDENTITY),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (d.form == 2) {
            Label(library, size = 13, ink = c.primary)
            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(19.dp), c.outline)
        }
        if (d.mode != 0 || d.readOnly) {
            // 标题保留工作区提供的完整名称。后缀、冲突与脏状态由既有重命名流程统一处理。
            BasicTextField(
                value = d.editor.title,
                onValueChange = { d.rename(titleLine(it)) },
                modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp)
                    .clipToBounds().testTag(UiTags.DOC_EDITOR_TITLE_INPUT)
                    .semantics { contentDescription = titleDescription },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { manager.clearFocus() }),
                textStyle = MaterialTheme.typography.titleSmall.copy(color = c.onSurface).forInput(),
                cursorBrush = SolidColor(c.primary),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (d.editor.title.isEmpty()) Label(stringResource(Res.string.doc_editor_title_placeholder))
                        inner()
                    }
                },
            )
        } else {
            val showTitle by remember(d) { derivedStateOf { d.form > 0 || d.position > .02f } }
            Label(if (showTitle) d.editor.title else library, Modifier.weight(1f, false), if (d.form > 0) 15 else 14, true, c.onSurface)
        }
        if (d.dirty) {
            Box(Modifier.padding(start = 7.dp).size(6.dp).background(c.primary, CircleShape)
                .semantics { stateDescription = dirtyDescription })
        }
    }
}

@Composable
private fun SaveAction(d: DocFlowState) {
    val savingLabel = stringResource(Res.string.doc_editor_saving)
    Crossfade(d.editor.phase == DocEditorPhase.Saving, animationSpec = tween(ms), label = "文档保存") { saving ->
        if (saving) {
            Box(
                Modifier.size(48.dp).testTag(UiTags.DOC_EDITOR_STATE_SAVING)
                    .semantics { contentDescription = savingLabel; liveRegion = LiveRegionMode.Polite },
                contentAlignment = Alignment.Center,
            ) { InfinityCircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
        } else {
            InfinityIconButton(
                Icons.Rounded.Save, stringResource(Res.string.common_cd_save), { d.commit() },
                modifier = Modifier.size(48.dp).testTag(UiTags.DOC_EDITOR_SAVE),
                enabled = d.canSave,
                tint = if (d.canSave) scheme.primary else scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun More(d: DocFlowState, bookmarkLabel: String) {
    Box(Modifier.infinityMenuHost(d.more)) {
        Tool(Icons.Rounded.MoreHoriz, stringResource(Res.string.doc_flow_bar_more)) { d.more = true }
        InfinityDropdownMenu(expanded = d.more, onDismissRequest = { d.more = false }, alignToAnchorEnd = true) {
            @Composable
            fun Action(name: String, action: () -> Unit) {
                InfinityMenuItem(text = { Text(name) }, onClick = { d.more = false; action() })
            }
            Action(stringResource(Res.string.doc_flow_bar_rename)) { d.titleEdit = true }
            Action(stringResource(Res.string.doc_flow_bar_info)) { d.info = true }
            Action(stringResource(Res.string.doc_flow_bar_top)) { d.jump(0) }
            Action(bookmarkLabel) { d.bookmark() }
            if (d.mode == 0) {
                Action(stringResource(Res.string.doc_flow_bar_focus)) { d.compact = true }
                Action(stringResource(if (d.autoHide) Res.string.doc_flow_bar_pin else Res.string.doc_flow_bar_hide)) {
                    d.autoHide = !d.autoHide
                }
            } else {
                Action(stringResource(if (d.numbers) Res.string.doc_flow_bar_lines_off else Res.string.doc_flow_bar_lines_on)) {
                    d.numbers = !d.numbers
                }
            }
            if (d.readOnly) Action(stringResource(Res.string.doc_editor_copy_full_content)) { d.actions.onCopyLocalContent() }
            if (d.dirty && d.editor.phase != DocEditorPhase.Saving) {
                Action(stringResource(Res.string.doc_editor_reload_latest)) { d.actions.onRequestReload() }
            }
        }
    }
}

@Composable
internal fun Top(d: DocFlowState) {
    val wide = d.form > 0
    val marked = (d.heads.getOrNull(d.section)?.start ?: 0) in d.doc.marks
    val markLabel = stringResource(if (marked) Res.string.doc_flow_bar_unmark else Res.string.doc_flow_bar_mark)
    Row(
        Modifier.fillMaxSize().padding(horizontal = if (wide) 20.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityIconButton(
            Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.common_cd_back), d.actions.onRequestBack,
            modifier = Modifier.size(48.dp).testTag(UiTags.DOC_EDITOR_BACK),
        )
        if (d.tight) {
            // 低高度窗口只保留返回、名称与保存，为输入法和冲突恢复留出操作区。
            Label(d.title, Modifier.weight(1f).padding(horizontal = 8.dp), strong = true, ink = scheme.onSurface)
            SaveAction(d)
            return@Row
        }
        if (wide) {
            Tool(Icons.Rounded.FormatListBulleted, stringResource(Res.string.doc_flow_bar_outline)) {
                if (d.rail) d.hideRail = !d.hideRail else d.outline = true
            }
        }
        Title(d, Modifier.weight(1f).padding(start = 4.dp))
        if (wide && !d.readOnly) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(0, stringResource(Res.string.doc_flow_bar_read), tag = UiTags.DOC_EDITOR_MODE_PREVIEW),
                    InfinitySegment(1, stringResource(Res.string.doc_editor_edit), tag = UiTags.DOC_EDITOR_MODE_EDIT),
                    InfinitySegment(2, stringResource(Res.string.doc_flow_bar_split), tag = UiTags.DOC_EDITOR_MODE_SPLIT),
                ),
                selected = d.mode,
                onSelect = { d.switch(it) },
                fillWidth = true,
                modifier = Modifier.width(222.dp).testTag(UiTags.DOC_EDITOR_MODE_SELECTOR),
            )
            if (d.form == 2) Spacer(Modifier.weight(1f)) else Spacer(Modifier.width(12.dp))
        }
        if (wide || (!d.dirty && d.mode == 0 && !d.readOnly && d.scale < 125)) {
            Tool(if (marked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, markLabel) { d.bookmark() }
        }
        Tool(Icons.Rounded.Search, stringResource(Res.string.doc_flow_bar_search)) { d.searching = true }
        if (d.mode != 0 || d.dirty || d.readOnly || d.editor.phase == DocEditorPhase.Saving) SaveAction(d)
        More(d, markLabel)
    }
}

@Composable
internal fun Rail(d: DocFlowState, mod: Modifier, overlay: Boolean = false) {
    val c = scheme
    val current = d.section + 1
    val list = rememberLazyListState()
    LaunchedEffect(current) {
        if (list.layoutInfo.visibleItemsInfo.none { it.index == current }) {
            list.requestScrollToItem((current - 2).coerceAtLeast(0))
        }
    }
    Column(mod.background(c.surfaceContainer.copy(.6f)).padding(horizontal = 14.dp, vertical = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(stringResource(Res.string.doc_flow_bar_outline), Modifier.weight(1f), 17, true, c.onSurface)
            val total = d.heads.size
            Label(if (total > 32 && current > 0) "$current / $total" else pad(total), size = 12, ink = c.primary)
            if (overlay) Tool(Icons.Rounded.Close, stringResource(Res.string.common_cd_collapse)) { d.outline = false }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items(d.heads.size + 1) { index ->
                val h = d.heads.getOrNull(index - 1)
                val pos = h?.start ?: 0
                val active = index == current
                val fg = if (active) c.primary else c.onSurfaceVariant
                val tint by animateColorAsState(
                    if (active) c.primary.copy(.108f) else Color.Transparent, tween(ms), label = "当前章节",
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(tint)
                        .clickable(role = Role.Button) { d.jump(pos) }.semantics { selected = active }
                        .heightIn(min = 44.dp).padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (index == 0) {
                        Icon(Icons.Rounded.VerticalAlignTop, null, Modifier.size(17.dp), fg)
                    } else {
                        Box(Modifier.width(12.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (active) 8.dp else 5.dp).background(if (active) fg else fg.copy(.38f), CircleShape))
                        }
                    }
                    Spacer(Modifier.width((10 + ((h?.level ?: 1) - 1) * 6).dp))
                    Label(
                        h?.title ?: stringResource(Res.string.doc_flow_bar_start), Modifier.weight(1f),
                        size = 14, strong = active, ink = if (active) c.primary else c.onSurface,
                    )
                    if (pos in d.doc.marks) {
                        Icon(Icons.Rounded.Bookmark, null, Modifier.size(14.dp), c.primary)
                    }
                }
            }
        }
        HorizontalDivider(color = c.outlineVariant.copy(.55f))
        Row(
            Modifier.fillMaxWidth().padding(10.dp, 16.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(stringResource(Res.string.doc_editor_chars, d.raw.length))
            Label(stringResource(Res.string.doc_flow_bar_lines, d.stats.lineCount))
        }
    }
}

@Composable
private fun EditTools(d: DocFlowState, small: Boolean, modifier: Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        Tool(Icons.Rounded.Title, stringResource(Res.string.doc_flow_bar_heading), small = small) { d.line("## ") }
        Tool(Icons.Rounded.FormatBold, stringResource(Res.string.prompt_editor_cd_bold), small = small) { d.mark("**", "**") }
        Tool(Icons.Rounded.FormatQuote, stringResource(Res.string.doc_flow_bar_quote), small = small) { d.line("> ") }
        Tool(Icons.Rounded.Code, stringResource(Res.string.prompt_editor_cd_code), small = small) { d.mark("`", "`") }
        Tool(Icons.Rounded.FormatListBulleted, stringResource(Res.string.doc_flow_bar_bullet), small = small) { d.line("- ") }
        Tool(Icons.Rounded.FormatItalic, stringResource(Res.string.doc_flow_bar_italic), small = small) { d.mark("*", "*") }
    }
}

@Composable
private fun CompactModeButton(d: DocFlowState, edit: Boolean, small: Boolean) {
    val currentLabel = stringResource(if (edit) Res.string.doc_editor_edit else Res.string.doc_flow_bar_read)
    val targetLabel = stringResource(if (edit) Res.string.doc_flow_bar_read else Res.string.doc_editor_edit)
    val currentTag = if (edit) UiTags.DOC_EDITOR_MODE_EDIT else UiTags.DOC_EDITOR_MODE_PREVIEW
    val targetTag = if (edit) UiTags.DOC_EDITOR_MODE_PREVIEW else UiTags.DOC_EDITOR_MODE_EDIT
    // 窄屏仅保留一个切换按钮；当前模式和目标模式分别保留语义与自动化定位点。
    Box(Modifier.testTag(UiTags.DOC_EDITOR_MODE_SELECTOR)) {
        Box(
            Modifier.testTag(currentTag).semantics {
                stateDescription = currentLabel
                role = Role.RadioButton
                selected = true
            },
        ) {
            InfinityIconButton(
                icon = if (edit) Icons.Rounded.MenuBook else Icons.Rounded.Edit,
                contentDescription = targetLabel,
                onClick = { d.switch(if (edit) 0 else 1) },
                modifier = Modifier.size(48.dp).testTag(targetTag),
                variant = InfinityIconButtonVariant.Primary,
                size = if (small) InfinityIconButtonSize.Compact else InfinityIconButtonSize.Standard,
            )
        }
    }
}

@Composable
internal fun Bottom(d: DocFlowState) {
    val c = scheme
    val edit = d.mode != 0 && !d.readOnly
    val shape = RoundedCornerShape(25.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
        val small = maxWidth < 352.dp
        Column(
            Modifier.widthIn(max = if (edit) 468.dp else 560.dp).fillMaxWidth()
                .shadow(10.dp, shape, ambientColor = c.primary, spotColor = c.primary.copy(.36f))
                .background(c.surface.copy(.985f), shape)
                .border(1.dp, c.outlineVariant.copy(.55f), shape),
        ) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!d.rail) Tool(Icons.Rounded.FormatListBulleted, stringResource(Res.string.doc_flow_bar_outline), small = small) {
                    d.outline = true
                }
                if (edit) {
                    Tool(Icons.Rounded.Undo, stringResource(Res.string.prompt_editor_cd_undo), on = d.doc.undo.isNotEmpty(), small = small) {
                        d.undo()
                    }
                    Tool(Icons.Rounded.Redo, stringResource(Res.string.prompt_editor_cd_redo), on = d.doc.redo.isNotEmpty(), small = small) {
                        d.redo()
                    }
                    EditTools(d, small, Modifier.weight(1f))
                } else {
                    Tool(Icons.Rounded.ChevronLeft, stringResource(Res.string.doc_flow_bar_prev), on = d.section >= 0, small = small) {
                        d.step(-1)
                    }
                    Meter(d, Modifier.weight(1f).height(44.dp))
                    Tool(Icons.Rounded.ChevronRight, stringResource(Res.string.doc_flow_bar_next), on = d.section < d.heads.lastIndex, small = small) {
                        d.step(1)
                    }
                }
                if (d.libraryEdit != null) {
                    Tool(Icons.Rounded.Edit, stringResource(Res.string.doc_editor_edit), true, small = small) { d.libraryEdit?.invoke() }
                } else if (d.form == 0 && !d.readOnly) CompactModeButton(d, edit, small)
            }
        }
    }
}
