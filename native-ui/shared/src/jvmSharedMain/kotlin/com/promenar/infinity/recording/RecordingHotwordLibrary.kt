package com.promenar.infinity.recording

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_close
import com.promenar.infinity.resources.recording_dialog_hotword_enabled
import com.promenar.infinity.resources.recording_hotword_add
import com.promenar.infinity.resources.recording_hotword_count
import com.promenar.infinity.resources.recording_hotword_delete
import com.promenar.infinity.resources.recording_hotword_delete_detail
import com.promenar.infinity.resources.recording_hotword_edit
import com.promenar.infinity.resources.recording_hotword_empty
import com.promenar.infinity.resources.recording_hotword_import
import com.promenar.infinity.resources.recording_hotword_import_count
import com.promenar.infinity.resources.recording_hotword_import_format
import com.promenar.infinity.resources.recording_hotword_library
import com.promenar.infinity.resources.recording_hotword_no_match
import com.promenar.infinity.resources.recording_hotword_out_of_vocab
import com.promenar.infinity.resources.recording_hotword_out_of_vocab_detail
import com.promenar.infinity.resources.recording_hotword_read_as
import com.promenar.infinity.resources.recording_hotword_search
import com.promenar.infinity.resources.recording_hotword_spoken
import com.promenar.infinity.resources.recording_hotword_toggle
import com.promenar.infinity.resources.recording_hotword_written
import com.promenar.infinity.resources.recording_save
import com.promenar.infinity.resources.recording_ui_delete_confirm
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private enum class HotwordPane { Edit, Import }

@Composable
internal fun RecordingHotwordLibrary(controller: RecordingController, onBack: () -> Unit) {
    val entries by controller.hotwords.collectAsStateWithLifecycle()
    val asr by controller.asrModel.collectAsStateWithLifecycle()
    val state by controller.state.collectAsStateWithLifecycle()
    val unknown = controller::unknownHotwordCharacters.takeIf { asr == RecordingAsrModelState.Installed }
    val failure = state.failure?.takeIf { it == RecordingMessage.HOTWORD_STORAGE.code }
    RecordingHotwordLibraryContent(
        entries = entries,
        ready = state.ready,
        unknown = unknown,
        failure = failure,
        onDismissFailure = { failure?.let(controller::dismissFailure) },
        onSave = controller::saveHotword,
        onDelete = controller::deleteHotword,
        onToggle = controller::setHotwordEnabled,
        onImport = controller::importHotwords,
        onBack = onBack,
    )
}

@Composable
internal fun RecordingHotwordLibraryContent(
    entries: List<RecordingHotword>,
    ready: Boolean,
    unknown: ((String) -> List<Char>?)?,
    onSave: suspend (RecordingHotword) -> Int?,
    onDelete: (String) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onImport: suspend (String) -> RecordingHotwordImport?,
    onBack: () -> Unit,
    failure: Int? = null,
    onDismissFailure: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var pane by rememberSaveable { mutableStateOf<HotwordPane?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by rememberSaveable { mutableStateOf("") }
    var spoken by rememberSaveable { mutableStateOf("") }
    var enabled by rememberSaveable { mutableStateOf(true) }
    var importText by rememberSaveable { mutableStateOf("") }
    var importResult by remember { mutableStateOf<RecordingHotwordImport?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val selected = entries.firstOrNull { it.id == selectedId }
    val visible = remember(entries, query) {
        val search = query.trim()
        entries.filter { it.text.contains(search, ignoreCase = true) || it.spoken.contains(search, ignoreCase = true) }
    }
    val computedPreview by produceState<Pair<String, RecordingHotwordImport>?>(null, pane, importText, entries) {
        val text = importText
        value = if (pane == HotwordPane.Import) withContext(Dispatchers.Default) {
            text to RecordingHotwordPolicy.previewImport(text, entries)
        } else null
    }
    val preview = computedPreview?.takeIf { it.first == importText }?.second
    fun closePane() {
        focusManager.clearFocus()
        pane = null
        selectedId = null
        error = null
    }
    fun openEditor(entry: RecordingHotword?) {
        focusManager.clearFocus()
        selectedId = entry?.id
        writing = entry?.text.orEmpty()
        spoken = entry?.spoken.orEmpty()
        enabled = entry?.enabled ?: true
        error = null
        importResult = null
        pane = HotwordPane.Edit
    }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.recording_hotword_library),
        onBack = onBack,
        topContentPadding = InfinitySpacing.Small,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XLarge)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                    SettingsInput(query, { query = it }, label = stringResource(Res.string.recording_hotword_search))
                    Text(
                        stringResource(Res.string.recording_hotword_count, entries.count { it.enabled }, entries.size),
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val shownImportResult = importResult
                    if (shownImportResult != null) {
                        Text(
                            hotwordImportLabel(shownImportResult),
                            style = InfinityTypography.bodySmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    if (failure != null) {
                        Text(
                            recordingMessageText(failure),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        InfinityPillButton(stringResource(Res.string.recording_close), onDismissFailure, compact = true)
                    }
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        if (ready && visible.isEmpty()) item {
                            Text(
                                stringResource(if (query.isBlank()) Res.string.recording_hotword_empty else Res.string.recording_hotword_no_match),
                                style = InfinityTypography.bodyMedium,
                                modifier = Modifier.padding(vertical = InfinitySpacing.Large),
                            )
                        }
                        itemsIndexed(visible, key = { _, entry -> entry.id }) { index, entry ->
                            ProvideGroupedPress {
                                val unknownChars = unknown?.invoke(entry.text + " " + entry.spoken).orEmpty()
                                val readAsText = if (entry.spoken.isNotBlank()) {
                                    stringResource(Res.string.recording_hotword_read_as, entry.spoken)
                                } else null
                                val outOfVocabText = if (unknownChars.isNotEmpty()) {
                                    stringResource(Res.string.recording_hotword_out_of_vocab, unknownChars.joinToString("、"))
                                } else null
                                InfinitySettingsItem(
                                    title = entry.text,
                                    subtitleSegments = listOfNotNull(readAsText, outOfVocabText),
                                    onClick = { openEditor(entry) },
                                    enabled = !pending,
                                    selected = pane == HotwordPane.Edit && selectedId == entry.id,
                                    modifier = Modifier.bettboxListGroupItem(index, visible.size),
                                    subtitleMaxLines = 1,
                                    trailingContent = {
                                        val label = stringResource(Res.string.recording_hotword_toggle, entry.text)
                                        InfinitySwitch(
                                            entry.enabled,
                                            { onToggle(entry.id, it) },
                                            Modifier.semantics { contentDescription = label },
                                            enabled = !pending,
                                        )
                                    },
                                )
                            }
                        }
                    }
                    InfinityPillRow(Modifier.fillMaxWidth()) {
                        InfinityPillButton(
                            stringResource(Res.string.recording_hotword_import),
                            { importText = ""; importResult = null; error = null; pane = HotwordPane.Import },
                            enabled = ready && !pending,
                        )
                        InfinityPillButton(
                            stringResource(Res.string.recording_hotword_add),
                            { openEditor(null) },
                            tone = InfinityPillTone.PRIMARY,
                            icon = Icons.Rounded.Add,
                            enabled = ready && !pending && entries.size < RecordingHotwordPolicy.MAX_LIBRARY,
                        )
                    }
                }
            }
            val editing = pane == HotwordPane.Edit
            if (pane != null && !confirmDelete) {
                val title = if (!editing) Res.string.recording_hotword_import
                    else if (selectedId == null) Res.string.recording_hotword_add else Res.string.recording_hotword_edit
                val deleteExtra: (@Composable () -> Unit)? = if (editing && selected != null) {
                    {
                        InfinityPillButton(
                            stringResource(Res.string.recording_ui_delete_confirm),
                            { focusManager.clearFocus(); confirmDelete = true },
                            enabled = !pending,
                            tone = InfinityPillTone.DANGER,
                        )
                    }
                } else {
                    null
                }
                RecordingDialog(
                    stringResource(title),
                    ::closePane,
                    icon = if (editing) Icons.Rounded.Description else Icons.Rounded.FileDownload,
                    dismissEnabled = !pending,
                    width = if (editing) 412.dp else 464.dp,
                    footer = {
                        RecordingDialogActions(
                            stringResource(if (editing) Res.string.recording_save else Res.string.recording_hotword_import),
                            onConfirm = {
                                if (!pending) {
                                    pending = true
                                    val text = importText
                                    val entry = RecordingHotword(selectedId ?: UUID.randomUUID().toString(), writing, spoken, enabled)
                                    scope.launch {
                                        try {
                                            if (editing) {
                                                error = onSave(entry)
                                                if (error == null) closePane()
                                            } else {
                                                val result = onImport(text)
                                                if (result == null) error = RecordingMessage.HOTWORD_STORAGE.code
                                                else {
                                                    importResult = result
                                                    closePane()
                                                }
                                            }
                                        } finally {
                                            pending = false
                                        }
                                    }
                                }
                            },
                            dismiss = ::closePane,
                            enabled = !pending,
                            confirmEnabled = if (editing) writing.isNotBlank() else (preview?.added ?: 0) > 0,
                            extra = deleteExtra,
                        )
                    },
                ) {
                    if (editing) {
                        val focus = remember { FocusRequester() }
                        val keyboard = LocalSoftwareKeyboardController.current
                        SettingsInput(
                            writing,
                            { writing = it; error = null },
                            label = stringResource(Res.string.recording_hotword_written),
                            modifier = Modifier.focusRequester(focus),
                        )
                        LaunchedEffect(selectedId) { focus.requestFocus(); keyboard?.show() }
                        SettingsInput(
                            spoken,
                            { spoken = it; error = null },
                            label = stringResource(Res.string.recording_hotword_spoken),
                        )
                        RecordingDialogGroup {
                            RecordingDialogRow(
                                stringResource(Res.string.recording_dialog_hotword_enabled),
                                { enabled = !enabled },
                                checked = enabled,
                            )
                        }
                        HotwordVocabularyNotice(unknown?.invoke(writing + " " + spoken).orEmpty())
                    } else {
                        SettingsInput(
                            importText,
                            { importText = it; error = null },
                            label = stringResource(Res.string.recording_hotword_import_format),
                            singleLine = false,
                            maxLines = 8,
                        )
                        if (preview != null) {
                            RecordingDialogNote(hotwordImportLabel(preview))
                        }
                    }
                    val currentError = error
                    if (currentError != null) {
                        Text(
                            recordingMessageText(currentError),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
            if (confirmDelete && selected != null) {
                RecordingConfirm(
                    title = stringResource(Res.string.recording_hotword_delete),
                    message = stringResource(Res.string.recording_hotword_delete_detail, selected.text),
                    confirm = stringResource(Res.string.recording_ui_delete_confirm),
                    action = { confirmDelete = false; onDelete(selected.id); closePane() },
                    dismiss = { confirmDelete = false },
                    destructive = true,
                )
            }
        }
    }
}

@Composable
private fun hotwordImportLabel(result: RecordingHotwordImport): String =
    stringResource(Res.string.recording_hotword_import_count, result.added, result.existing, result.invalid)

@Composable
private fun HotwordVocabularyNotice(unknown: List<Char>) {
    if (unknown.isEmpty()) return
    InfinityTypographicFootnote(
        text = stringResource(Res.string.recording_hotword_out_of_vocab_detail, unknown.joinToString("、")),
    )
}
