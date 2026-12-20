package com.promenar.infinity.recording

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidate
import com.promenar.infinity.recording.contracts.RecordingHotwordExtractionResult
import com.promenar.infinity.recording.contracts.RecordingKnowledgeDocumentSummary
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_close
import com.promenar.infinity.recording.resources.recording_dialog_hotword_enabled
import com.promenar.infinity.recording.resources.recording_hotword_add
import com.promenar.infinity.recording.resources.recording_hotword_count
import com.promenar.infinity.recording.resources.recording_hotword_delete
import com.promenar.infinity.recording.resources.recording_hotword_delete_detail
import com.promenar.infinity.recording.resources.recording_hotword_drop_sub
import com.promenar.infinity.recording.resources.recording_hotword_drop_title
import com.promenar.infinity.recording.resources.recording_hotword_edit
import com.promenar.infinity.recording.resources.recording_hotword_edit_footnote
import com.promenar.infinity.recording.resources.recording_hotword_empty
import com.promenar.infinity.recording.resources.recording_hotword_homophone_hint
import com.promenar.infinity.recording.resources.recording_hotword_import
import com.promenar.infinity.recording.resources.recording_hotword_import_count
import com.promenar.infinity.recording.resources.recording_hotword_library
import com.promenar.infinity.recording.resources.recording_hotword_no_match
import com.promenar.infinity.recording.resources.recording_hotword_out_of_vocab
import com.promenar.infinity.recording.resources.recording_hotword_out_of_vocab_detail
import com.promenar.infinity.recording.resources.recording_hotword_read_as
import com.promenar.infinity.recording.resources.recording_hotword_review_origin_ai
import com.promenar.infinity.recording.resources.recording_hotword_review_origin_kb
import com.promenar.infinity.recording.resources.recording_hotword_review_origin_kg
import com.promenar.infinity.recording.resources.recording_hotword_review_origin_offline
import com.promenar.infinity.recording.resources.recording_hotword_review_origin_paste
import com.promenar.infinity.recording.resources.recording_hotword_search
import com.promenar.infinity.recording.resources.recording_hotword_spoken
import com.promenar.infinity.recording.resources.recording_hotword_toggle
import com.promenar.infinity.recording.resources.recording_hotword_written
import com.promenar.infinity.recording.resources.recording_save
import com.promenar.infinity.recording.resources.recording_ui_delete_confirm
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private enum class HotwordPane { Edit, Import, Review }

private data class HotwordReviewSession(
    val sourceDisplayName: String,
    val rawTextForAi: String,
    val isKnowledgeGraphOnly: Boolean,
    val detectedLinksOnly: Boolean,
    val candidates: List<RecordingHotwordCandidate>,
    val usedAi: Boolean = false,
    val aiPhase: HotwordAiRefinePhase = HotwordAiRefinePhase.IDLE,
    val canReturnToSource: Boolean = true,
)

@Composable
fun RecordingHotwordLibrary(controller: RecordingController, onBack: () -> Unit) {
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
        hasKnowledgeSource = controller.hasKnowledgeHotwordSource,
        canReadFiles = controller.canReadHotwordFiles,
        aiModelLabel = controller.hotwordAiTargetLabel(),
        onReadFile = if (controller.canReadHotwordFiles) { file -> controller.readHotwordFileText(file) } else null,
        onExtractWithAi = controller::extractHotwordsWithAi,
        onListKnowledgeDocs = controller::listKnowledgeDocumentsForHotwords,
        onCountKgEntities = controller::countKnowledgeGraphEntitiesForHotwords,
        onLoadKgHotwords = controller::loadKnowledgeGraphHotwords,
        onExtractKbDocs = controller::extractKnowledgeDocumentsHotwords,
        onImportCandidates = controller::importHotwordCandidates,
    )
}

@Composable
fun RecordingHotwordLibraryContent(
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
    hasKnowledgeSource: Boolean = false,
    canReadFiles: Boolean = false,
    aiModelLabel: String? = null,
    onReadFile: (suspend (File) -> String)? = null,
    onExtractWithAi: (suspend (String, String?) -> RecordingHotwordExtractionResult)? = null,
    onListKnowledgeDocs: (suspend () -> List<RecordingKnowledgeDocumentSummary>)? = null,
    onCountKgEntities: (suspend () -> Int)? = null,
    onLoadKgHotwords: (suspend (List<String>?, String?) -> RecordingHotwordExtractionResult)? = null,
    onExtractKbDocs: (suspend (List<String>, String?) -> Pair<String, RecordingHotwordExtractionResult>)? = null,
    onImportCandidates: (suspend (List<RecordingHotwordCandidate>) -> RecordingHotwordImport?)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var pane by rememberSaveable { mutableStateOf<HotwordPane?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by rememberSaveable { mutableStateOf("") }
    var spoken by rememberSaveable { mutableStateOf("") }
    var enabled by rememberSaveable { mutableStateOf(true) }
    var importTab by rememberSaveable { mutableStateOf(HotwordImportSourceTab.PASTE_FILE) }
    var importText by rememberSaveable { mutableStateOf("") }
    var loadedFileName by remember { mutableStateOf<String?>(null) }
    var loadedFileChars by remember { mutableStateOf<Int?>(null) }
    var fileReadError by remember { mutableStateOf(false) }
    var kbLoading by remember { mutableStateOf(false) }
    var kbDocuments by remember { mutableStateOf<List<RecordingKnowledgeDocumentSummary>>(emptyList()) }
    var kgEntityCount by remember { mutableIntStateOf(0) }
    var selectedKbIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var kbError by remember { mutableStateOf(false) }
    var reviewSession by remember { mutableStateOf<HotwordReviewSession?>(null) }
    var importResult by remember { mutableStateOf<RecordingHotwordImport?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var dropHover by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val selected = entries.firstOrNull { it.id == selectedId }
    val pasteOriginLabel = stringResource(Res.string.recording_hotword_review_origin_paste)
    val kgOriginLabel = stringResource(Res.string.recording_hotword_review_origin_kg)
    val visible = remember(entries, query) {
        val search = query.trim()
        entries.filter { it.text.contains(search, ignoreCase = true) || it.spoken.contains(search, ignoreCase = true) }
    }
    val computedPreview by produceState<Triple<String, RecordingHotwordExtractionResult, RecordingHotwordImport>?>(
        null, pane, importText, entries,
    ) {
        val text = importText
        value = if (pane == HotwordPane.Import && text.isNotBlank()) {
            withContext(Dispatchers.Default) {
                val extracted = RecordingHotwordExtractor.extractOffline(text, entries, loadedFileName)
                val glossary = RecordingHotwordPolicy.previewImport(text, entries)
                Triple(text, extracted, glossary)
            }
        } else null
    }
    val offlinePreview = computedPreview?.takeIf { it.first == importText }?.second
    val glossaryPreview = computedPreview?.takeIf { it.first == importText }?.third

    LaunchedEffect(pane, importTab, hasKnowledgeSource) {
        if (pane == HotwordPane.Import && importTab == HotwordImportSourceTab.KNOWLEDGE_BASE && hasKnowledgeSource) {
            kbLoading = true
            kbError = false
            try {
                val docs = onListKnowledgeDocs?.invoke().orEmpty()
                val kgCount = onCountKgEntities?.invoke() ?: 0
                kbDocuments = docs
                kgEntityCount = kgCount
                selectedKbIds = selectedKbIds.filterTo(mutableSetOf()) { id -> docs.any { it.id == id } }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                kbError = true
            } finally {
                kbLoading = false
            }
        }
    }

    val pickLocalFile = rememberHotwordFilePicker(
        onReadFile = { file -> checkNotNull(onReadFile).invoke(file) },
        onPicked = { name, text ->
            loadedFileName = name
            loadedFileChars = text.length
            fileReadError = false
            importText = text
            error = null
        },
        onError = {
            fileReadError = true
        },
    )

    fun closePane() {
        focusManager.clearFocus()
        pane = null
        selectedId = null
        reviewSession = null
        error = null
        fileReadError = false
        kbError = false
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

    fun openImportDialog() {
        focusManager.clearFocus()
        importTab = HotwordImportSourceTab.PASTE_FILE
        importText = ""
        loadedFileName = null
        loadedFileChars = null
        fileReadError = false
        selectedKbIds = emptySet()
        kbError = false
        importResult = null
        error = null
        reviewSession = null
        pane = HotwordPane.Import
    }

    fun launchReviewFromPaste() {
        val text = importText
        if (text.isBlank()) return
        val extracted = offlinePreview ?: RecordingHotwordExtractor.extractOffline(text, entries, loadedFileName)
        reviewSession = HotwordReviewSession(
            sourceDisplayName = loadedFileName ?: pasteOriginLabel,
            rawTextForAi = text,
            isKnowledgeGraphOnly = false,
            detectedLinksOnly = extracted.detectedLinksOnly,
            candidates = extracted.candidates,
            usedAi = false,
            aiPhase = HotwordAiRefinePhase.IDLE,
            canReturnToSource = true,
        )
        error = null
        pane = HotwordPane.Review
    }

    if (onReadFile != null) {
        RegisterDesktopDropTarget(
            enabled = ready && !pending,
            priority = 30,
            onDragChanged = { preview -> dropHover = preview != null },
            onDrop = { files ->
                val readable = files.filter { it.isFile }
                if (readable.isEmpty()) return@RegisterDesktopDropTarget false
                scope.launch {
                    pending = true
                    try {
                        val combined = StringBuilder()
                        var firstName: String? = null
                        var count = 0
                        for (file in readable) {
                            val text = runCatching { withContext(Dispatchers.IO) { onReadFile.invoke(file) } }.getOrNull()
                                ?: continue
                            if (text.isBlank()) continue
                            if (firstName == null) firstName = file.name
                            if (combined.isNotEmpty()) combined.append("\n\n")
                            combined.append(text)
                            count++
                            if (combined.length >= 80_000) break
                        }
                        if (combined.isBlank()) {
                            openImportDialog()
                            fileReadError = true
                            return@launch
                        }
                        val label = if (count <= 1) firstName ?: pasteOriginLabel else "$firstName 等 $count 个文件"
                        val raw = combined.toString().take(80_000)
                        val extracted = withContext(Dispatchers.Default) {
                            RecordingHotwordExtractor.extractOffline(raw, entries, label)
                        }
                        reviewSession = HotwordReviewSession(
                            sourceDisplayName = label,
                            rawTextForAi = raw,
                            isKnowledgeGraphOnly = false,
                            detectedLinksOnly = extracted.detectedLinksOnly,
                            candidates = extracted.candidates,
                            canReturnToSource = false,
                        )
                        error = null
                        pane = HotwordPane.Review
                    } finally {
                        pending = false
                    }
                }
                true
            },
        )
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
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(Res.string.recording_hotword_count, entries.count { it.enabled }, entries.size),
                            style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = stringResource(Res.string.recording_hotword_homophone_hint),
                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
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
                            ::openImportDialog,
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

            if (pane == HotwordPane.Edit && !confirmDelete) {
                val title = if (selectedId == null) Res.string.recording_hotword_add else Res.string.recording_hotword_edit
                val deleteExtra: (@Composable () -> Unit)? = if (selected != null) {
                    {
                        InfinityPillButton(
                            stringResource(Res.string.recording_ui_delete_confirm),
                            { focusManager.clearFocus(); confirmDelete = true },
                            enabled = !pending,
                            tone = InfinityPillTone.DANGER,
                        )
                    }
                } else null
                RecordingDialog(
                    stringResource(title),
                    ::closePane,
                    icon = Icons.Rounded.Description,
                    dismissEnabled = !pending,
                    width = 412.dp,
                    footer = {
                        RecordingDialogActions(
                            stringResource(Res.string.recording_save),
                            onConfirm = {
                                if (!pending) {
                                    pending = true
                                    val entry = RecordingHotword(selectedId ?: UUID.randomUUID().toString(), writing, spoken, enabled)
                                    scope.launch {
                                        try {
                                            error = onSave(entry)
                                            if (error == null) closePane()
                                        } finally {
                                            pending = false
                                        }
                                    }
                                }
                            },
                            dismiss = ::closePane,
                            enabled = !pending,
                            confirmEnabled = writing.isNotBlank(),
                            extra = deleteExtra,
                        )
                    },
                ) {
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
                    InfinityTypographicFootnote(text = stringResource(Res.string.recording_hotword_edit_footnote))
                    HotwordVocabularyNotice(unknown?.invoke(writing + " " + spoken).orEmpty())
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

            if (pane == HotwordPane.Import) {
                val kbOriginTemplate = stringResource(Res.string.recording_hotword_review_origin_kb, selectedKbIds.size)
                RecordingHotwordSourceDialog(
                    tab = importTab,
                    onSelectTab = { importTab = it; kbError = false; error = null },
                    hasKnowledgeSource = hasKnowledgeSource,
                    canReadFiles = canReadFiles && onReadFile != null,
                    pasteText = importText,
                    onPasteTextChange = {
                        importText = it
                        if (it.isBlank()) {
                            loadedFileName = null
                            loadedFileChars = null
                        }
                        fileReadError = false
                        error = null
                    },
                    loadedFileName = loadedFileName,
                    loadedFileChars = loadedFileChars,
                    fileReadError = fileReadError,
                    onPickFile = pickLocalFile,
                    offlinePreview = offlinePreview,
                    glossaryPreview = glossaryPreview,
                    kbLoading = kbLoading,
                    kbDocuments = kbDocuments,
                    kgEntityCount = kgEntityCount,
                    selectedKbIds = selectedKbIds,
                    onToggleKbDoc = { id ->
                        selectedKbIds = if (id in selectedKbIds) selectedKbIds - id else selectedKbIds + id
                        kbError = false
                    },
                    kbError = kbError,
                    busy = pending,
                    errorCode = error,
                    onDismiss = ::closePane,
                    onDirectImportGlossary = {
                        if (!pending) {
                            pending = true
                            val text = importText
                            scope.launch {
                                try {
                                    val result = onImport(text)
                                    if (result == null) error = RecordingMessage.HOTWORD_STORAGE.code
                                    else {
                                        importResult = result
                                        closePane()
                                    }
                                } finally {
                                    pending = false
                                }
                            }
                        }
                    },
                    onReviewPaste = ::launchReviewFromPaste,
                    onReviewKgEntities = {
                        val loadKg = onLoadKgHotwords ?: return@RecordingHotwordSourceDialog
                        if (!pending) {
                            pending = true
                            kbError = false
                            scope.launch {
                                try {
                                    val extracted = loadKg(null, kgOriginLabel)
                                    reviewSession = HotwordReviewSession(
                                        sourceDisplayName = kgOriginLabel,
                                        rawTextForAi = "",
                                        isKnowledgeGraphOnly = true,
                                        detectedLinksOnly = false,
                                        candidates = extracted.candidates,
                                        canReturnToSource = true,
                                    )
                                    pane = HotwordPane.Review
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    kbError = true
                                } finally {
                                    pending = false
                                }
                            }
                        }
                    },
                    onReviewKbDocuments = {
                        val extractDocs = onExtractKbDocs ?: return@RecordingHotwordSourceDialog
                        val docIds = selectedKbIds.toList()
                        if (docIds.isEmpty() || pending) return@RecordingHotwordSourceDialog
                        pending = true
                        kbError = false
                        scope.launch {
                            try {
                                val (rawText, extracted) = extractDocs(docIds, kbOriginTemplate)
                                reviewSession = HotwordReviewSession(
                                    sourceDisplayName = kbOriginTemplate,
                                    rawTextForAi = rawText,
                                    isKnowledgeGraphOnly = false,
                                    detectedLinksOnly = extracted.detectedLinksOnly,
                                    candidates = extracted.candidates,
                                    canReturnToSource = true,
                                )
                                pane = HotwordPane.Review
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                kbError = true
                            } finally {
                                pending = false
                            }
                        }
                    },
                )
            }

            val activeReview = reviewSession
            if (pane == HotwordPane.Review && activeReview != null) {
                val reviewSubtitle = when {
                    activeReview.isKnowledgeGraphOnly -> activeReview.sourceDisplayName
                    activeReview.usedAi -> stringResource(
                        Res.string.recording_hotword_review_origin_ai,
                        activeReview.sourceDisplayName,
                    )
                    else -> stringResource(
                        Res.string.recording_hotword_review_origin_offline,
                        activeReview.sourceDisplayName,
                    )
                }
                RecordingHotwordReviewDialog(
                    originSubtitle = reviewSubtitle,
                    detectedLinksOnly = activeReview.detectedLinksOnly,
                    candidates = activeReview.candidates,
                    usedAi = activeReview.usedAi,
                    canRunAi = activeReview.rawTextForAi.isNotBlank() && onExtractWithAi != null,
                    aiModelLabel = aiModelLabel,
                    aiPhase = activeReview.aiPhase,
                    committing = pending,
                    errorCode = error,
                    onToggleCandidate = { index ->
                        reviewSession = activeReview.copy(
                            candidates = activeReview.candidates.mapIndexed { idx, item ->
                                if (idx == index && !item.alreadyExists) item.copy(selected = !item.selected) else item
                            },
                        )
                    },
                    onToggleAll = {
                        val selectable = activeReview.candidates.filterNot { it.alreadyExists }
                        val allSelected = selectable.isNotEmpty() && selectable.all { it.selected }
                        reviewSession = activeReview.copy(
                            candidates = activeReview.candidates.map { item ->
                                if (item.alreadyExists) item else item.copy(selected = !allSelected)
                            },
                        )
                    },
                    onRunAiRefine = {
                        val extractAi = onExtractWithAi ?: return@RecordingHotwordReviewDialog
                        if (activeReview.aiPhase == HotwordAiRefinePhase.RUNNING || pending) return@RecordingHotwordReviewDialog
                        reviewSession = activeReview.copy(aiPhase = HotwordAiRefinePhase.RUNNING)
                        scope.launch {
                            try {
                                val refined = extractAi(activeReview.rawTextForAi, activeReview.sourceDisplayName)
                                reviewSession = activeReview.copy(
                                    candidates = refined.candidates,
                                    usedAi = true,
                                    aiPhase = HotwordAiRefinePhase.DONE,
                                )
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                reviewSession = activeReview.copy(aiPhase = HotwordAiRefinePhase.FAILED)
                            }
                        }
                    },
                    onCommit = {
                        if (!pending) {
                            pending = true
                            val list = activeReview.candidates
                            scope.launch {
                                try {
                                    val result = if (onImportCandidates != null) {
                                        onImportCandidates(list)
                                    } else {
                                        val encoded = list.filter { it.selected && !it.alreadyExists }
                                            .joinToString("\n") { c ->
                                                if (c.spoken.isBlank()) c.text else "${c.text}=${c.spoken}"
                                            }
                                        onImport(encoded)
                                    }
                                    if (result == null) error = RecordingMessage.HOTWORD_STORAGE.code
                                    else {
                                        importResult = result
                                        closePane()
                                    }
                                } finally {
                                    pending = false
                                }
                            }
                        }
                    },
                    onBack = if (activeReview.canReturnToSource) {
                        {
                            error = null
                            pane = HotwordPane.Import
                        }
                    } else null,
                    onDismiss = ::closePane,
                )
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

            DesktopDropOverlay(
                visible = dropHover,
                icon = Icons.Rounded.Description,
                title = stringResource(Res.string.recording_hotword_drop_title),
                subtitle = stringResource(Res.string.recording_hotword_drop_sub),
            )
        }
    }
}

/** 供 Android 第三方分享（IMA / 钉钉 / 网盘等）直达候选勾选确认弹窗的共享宿主。 */
@Composable
fun RecordingHotwordExternalReviewHost(
    sourceLabel: String,
    rawText: String,
    controller: RecordingController,
    onDismiss: () -> Unit,
    onImported: (result: RecordingHotwordImport, summaryMessage: String) -> Unit,
) {
    val entries by controller.hotwords.collectAsStateWithLifecycle()
    val initial = remember(sourceLabel, rawText, entries) {
        RecordingHotwordExtractor.extractOffline(rawText, entries, sourceLabel)
    }
    var review by remember(sourceLabel, rawText) {
        mutableStateOf(
            HotwordReviewSession(
                sourceDisplayName = sourceLabel,
                rawTextForAi = rawText,
                isKnowledgeGraphOnly = false,
                detectedLinksOnly = initial.detectedLinksOnly,
                candidates = initial.candidates,
                canReturnToSource = false,
            ),
        )
    }
    var committing by remember { mutableStateOf(false) }
    var errorCode by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val aiLabel = remember(controller) { controller.hotwordAiTargetLabel() }

    val originSubtitle = if (review.usedAi) {
        stringResource(Res.string.recording_hotword_review_origin_ai, review.sourceDisplayName)
    } else {
        stringResource(Res.string.recording_hotword_review_origin_offline, review.sourceDisplayName)
    }

    RecordingHotwordReviewDialog(
        originSubtitle = originSubtitle,
        detectedLinksOnly = review.detectedLinksOnly,
        candidates = review.candidates,
        usedAi = review.usedAi,
        canRunAi = rawText.isNotBlank(),
        aiModelLabel = aiLabel,
        aiPhase = review.aiPhase,
        committing = committing,
        errorCode = errorCode,
        onToggleCandidate = { index ->
            review = review.copy(
                candidates = review.candidates.mapIndexed { idx, item ->
                    if (idx == index && !item.alreadyExists) item.copy(selected = !item.selected) else item
                },
            )
        },
        onToggleAll = {
            val selectable = review.candidates.filterNot { it.alreadyExists }
            val allSelected = selectable.isNotEmpty() && selectable.all { it.selected }
            review = review.copy(
                candidates = review.candidates.map { item ->
                    if (item.alreadyExists) item else item.copy(selected = !allSelected)
                },
            )
        },
        onRunAiRefine = {
            if (review.aiPhase == HotwordAiRefinePhase.RUNNING || committing) return@RecordingHotwordReviewDialog
            review = review.copy(aiPhase = HotwordAiRefinePhase.RUNNING)
            scope.launch {
                try {
                    val refined = controller.extractHotwordsWithAi(rawText, sourceLabel)
                    review = review.copy(
                        candidates = refined.candidates,
                        usedAi = true,
                        aiPhase = HotwordAiRefinePhase.DONE,
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    review = review.copy(aiPhase = HotwordAiRefinePhase.FAILED)
                }
            }
        },
        onCommit = {
            if (committing) return@RecordingHotwordReviewDialog
            committing = true
            errorCode = null
            val chosen = review.candidates
            scope.launch {
                try {
                    val result = controller.importHotwordCandidates(chosen)
                    if (result == null) {
                        errorCode = RecordingMessage.HOTWORD_STORAGE.code
                    } else {
                        val summary = org.jetbrains.compose.resources.getString(
                            Res.string.recording_hotword_import_count,
                            result.added,
                            result.existing,
                            result.invalid,
                        )
                        onImported(result, summary)
                    }
                } finally {
                    committing = false
                }
            }
        },
        onBack = null,
        onDismiss = onDismiss,
    )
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
