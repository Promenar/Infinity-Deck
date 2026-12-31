@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.recording

import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_dialog_voice_person
import com.promenar.infinity.resources.recording_save
import com.promenar.infinity.resources.recording_speaker_library
import com.promenar.infinity.resources.recording_speaker_name
import com.promenar.infinity.resources.recording_ui_delete_confirm
import com.promenar.infinity.resources.recording_voice_backup
import com.promenar.infinity.resources.recording_voice_begin
import com.promenar.infinity.resources.recording_voice_empty
import com.promenar.infinity.resources.recording_voice_encrypted_backup
import com.promenar.infinity.resources.recording_voice_enroll
import com.promenar.infinity.resources.recording_voice_local
import com.promenar.infinity.resources.recording_voice_people
import com.promenar.infinity.resources.recording_voice_reading
import com.promenar.infinity.resources.recording_voice_recent
import com.promenar.infinity.resources.recording_voice_record_again
import com.promenar.infinity.resources.recording_voice_remove_confirm
import com.promenar.infinity.resources.recording_voice_remove_person
import com.promenar.infinity.resources.recording_voice_remove_sample
import com.promenar.infinity.resources.recording_voice_sample_count
import com.promenar.infinity.resources.recording_voice_sample_failed
import com.promenar.infinity.resources.recording_voice_samples
import com.promenar.infinity.resources.recording_voice_storage
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val VoiceSeconds = 15

@Composable
internal fun RecordingVoiceLibrary(controller: RecordingController, onBack: () -> Unit) {
    val people by controller.voicePeople.collectAsStateWithLifecycle()
    val model by controller.speakerModel.collectAsStateWithLifecycle()
    val state by controller.state.collectAsStateWithLifecycle()
    var personId by rememberSaveable { mutableStateOf<String?>(null) }
    var enrolling by rememberSaveable { mutableStateOf(false) }
    val person = people.firstOrNull { it.id == personId }
    InfinityPageStack(
        pages = listOfNotNull("enroll".takeIf { enrolling }),
        popped = if (enrolling) emptyList() else null,
        onPop = { enrolling = false },
        modifier = Modifier.fillMaxSize(),
    ) { stack ->
        if (stack.lastOrNull() == "enroll") {
            RecordingVoiceEnrollment(controller) { enrolling = false }
        } else {
            RecordingVoiceLibraryContent(
                people,
                model,
                state.ready && state.activeId == null,
                onBack,
                { personId = it.id },
                { enrolling = true },
                controller::downloadSpeakerModel,
                controller::cancelSpeakerModel,
            )
            if (person != null) RecordingVoicePersonSheet(person, controller) { personId = null }
        }
    }
}

@Composable
internal fun RecordingVoiceLibraryContent(
    people: List<RecordingVoicePerson>,
    model: RecordingAsrModelState,
    ready: Boolean,
    onBack: () -> Unit,
    onPerson: (RecordingVoicePerson) -> Unit,
    onEnroll: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    InfinitySettingsPageLayout(title = stringResource(Res.string.recording_speaker_library), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(Modifier.weight(1f)) {
                item {
                    BettboxListGroup {
                        VoiceInfo(Res.string.recording_voice_storage, Res.string.recording_voice_local)
                        VoiceInfo(Res.string.recording_voice_backup, Res.string.recording_voice_encrypted_backup)
                        if (model != RecordingAsrModelState.Installed) {
                            RecordingAsrControls(model, onDownload, onCancelDownload, inTranscript = true, speaker = true)
                        }
                    }
                }
                item {
                    InfinitySettingsSection(
                        title = stringResource(Res.string.recording_voice_people),
                        modifier = Modifier.padding(top = InfinitySpacing.Large),
                    ) {
                        if (people.isEmpty()) Text(
                            stringResource(Res.string.recording_voice_empty),
                            Modifier.padding(InfinitySpacing.RowHorizontal),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = InfinityTypography.bodyMedium,
                        )
                        people.forEach { person ->
                            val latest = person.samples.maxOfOrNull { it.createdAt }
                            val sampleCountText = pluralStringResource(
                                Res.plurals.recording_voice_sample_count,
                                person.samples.size,
                                person.samples.size,
                            )
                            val recentText = if (latest != null) {
                                stringResource(Res.string.recording_voice_recent, voiceDate(latest))
                            } else null
                            InfinitySettingsItem(
                                title = person.name,
                                subtitleSegments = listOfNotNull(sampleCountText, recentText),
                                leadingContent = { RecordingVoiceAvatar(person.name) },
                                onClick = { onPerson(person) },
                                showChevron = true,
                            )
                        }
                    }
                }
            }
            InfinityPillButton(
                stringResource(Res.string.recording_voice_enroll),
                onEnroll,
                modifier = Modifier.fillMaxWidth().padding(top = InfinitySpacing.Medium),
                enabled = ready && model == RecordingAsrModelState.Installed,
                icon = Icons.Rounded.Mic,
                tone = InfinityPillTone.PRIMARY,
            )
        }
    }
}

@Composable
private fun VoiceInfo(label: StringResource, value: StringResource) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Medium),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f), style = InfinityTypography.bodyMedium)
        Text(stringResource(value), color = MaterialTheme.colorScheme.onSurfaceVariant, style = InfinityTypography.bodySmall)
    }
}

@Composable
internal fun RecordingVoiceAvatar(name: String, size: Dp = InfinitySpacing.RowIconSize) {
    val tint = MaterialTheme.colorScheme.secondary
    Box(Modifier.size(size).background(tint.copy(alpha = .14f), CircleShape), contentAlignment = Alignment.Center) {
        Text(
            name.codePoints().limit(1).toArray().let { String(it, 0, it.size) },
            color = tint,
            style = InfinityTypography.labelSmall,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun RecordingVoicePersonSheet(person: RecordingVoicePerson, controller: RecordingController, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(person.id) { mutableStateOf(person.name) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun change(action: suspend () -> Unit, close: Boolean) {
        if (pending) return
        pending = true
        failed = false
        scope.launch {
            try {
                action()
                if (close) onClose()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failed = true
            } finally {
                pending = false
            }
        }
    }
    if (confirm) {
        RecordingDialog(
            stringResource(Res.string.recording_voice_remove_person),
            { confirm = false },
            icon = Icons.Rounded.Delete,
            width = 412.dp,
            destructive = true,
            dismissEnabled = !pending,
            footer = {
                RecordingDialogActions(
                    stringResource(Res.string.recording_ui_delete_confirm),
                    { change({ controller.deleteVoicePerson(person.id) }, close = true) },
                    { confirm = false },
                    destructive = true,
                    enabled = !pending,
                )
            },
        ) {
            Text(stringResource(Res.string.recording_voice_remove_confirm, person.name), style = InfinityTypography.bodyMedium)
            if (failed) VoiceFailure()
        }
        return
    }
    RecordingDialog(
        stringResource(Res.string.recording_dialog_voice_person),
        onClose,
        icon = Icons.Rounded.Person,
        width = 560.dp,
        subtitle = person.name,
        dismissEnabled = !pending,
        footer = {
            RecordingDialogActions(
                stringResource(Res.string.recording_save),
                { change({ controller.renameVoicePerson(person.id, name.trim()) }, close = true) },
                onClose,
                confirmEnabled = name.isNotBlank(),
                enabled = !pending,
            )
        },
    ) {
        SettingsInput(name, { name = it.take(50) }, stringResource(Res.string.recording_speaker_name))
        RecordingDialogGroup(stringResource(Res.string.recording_voice_samples)) {
            person.samples.forEach { sample ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.Small),
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(sample.source, style = InfinityTypography.bodyMedium)
                        InfinityMetaLine(
                            listOf(voiceDate(sample.createdAt), recordingTimestamp(sample.durationMs)),
                            style = InfinityTypography.labelSmall,
                        )
                    }
                    if (person.samples.size > 1) InfinityPillButton(
                        stringResource(Res.string.recording_voice_remove_sample),
                        { change({ controller.removeVoiceSample(person.id, sample.id) }, close = false) },
                        enabled = !pending,
                        compact = true,
                        tone = InfinityPillTone.DANGER,
                    )
                }
            }
        }
        RecordingDialogGroup {
            RecordingDialogRow(
                stringResource(Res.string.recording_voice_remove_person),
                {
                    failed = false
                    confirm = true
                },
                icon = Icons.Rounded.Delete,
                destructive = true,
                enabled = !pending,
            )
        }
        if (failed) VoiceFailure()
    }
}

@Composable
private fun RecordingVoiceEnrollment(controller: RecordingController, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val visible by rememberUpdatedState(LocalWorkspaceVisible.current)
    var awaitingPermission by remember { mutableStateOf(false) }
    var capture by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(visible) {
        if (!visible) {
            awaitingPermission = false
            capture?.cancel()
        }
    }
    var name by rememberSaveable { mutableStateOf("") }
    var sample by remember { mutableStateOf<FloatArray?>(null) }
    var elapsed by remember { mutableIntStateOf(0) }
    var levels by remember { mutableStateOf(List(32) { 0f }) }
    var failed by remember { mutableStateOf(false) }
    var failureCode by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    fun begin() {
        capture?.cancel()
        elapsed = 0
        sample = null
        levels = List(32) { 0f }
        failed = false
        failureCode = null
        capture = scope.launch {
            try {
                sample = controller.useVoiceMicrophone {
                    captureRecordingVoiceprint(VoiceSeconds) { milliseconds, peak ->
                        withContext(Dispatchers.Main) {
                            elapsed = milliseconds
                            levels = levels.drop(1) + peak
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failureCode = RecordingMessage.CAPTURE_FAILED.code
                failed = true
            } finally {
                capture = null
            }
        }
    }
    val requestMicrophone = rememberMicrophonePermissionRequester { granted ->
        if (!visible || !awaitingPermission) return@rememberMicrophonePermissionRequester
        awaitingPermission = false
        if (granted) begin() else {
            failureCode = recordingUiMessageCode(RecordingUiMessage.PERMISSION_DENIED)
            failed = true
        }
    }
    RecordingStopLifecycleEffect { capture?.cancel() }
    DisposableEffect(Unit) { onDispose { capture?.cancel() } }
    BackHandler(enabled = saving) {}
    val back: (() -> Unit)? = if (saving) null else onClose
    InfinitySettingsPageLayout(title = stringResource(Res.string.recording_voice_enroll), onBack = back) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .animateContentSize(InfinityMotion.contentSizeSpec())
                        .padding(top = InfinitySpacing.Small),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            recordingTimestamp(elapsed.toLong()),
                            Modifier.alignByBaseline(),
                            style = InfinityTypography.headlineLarge.copy(fontFamily = InfinityMonospace, fontSize = 42.sp),
                        )
                        Text(
                            "/ ${recordingTimestamp(VoiceSeconds * 1_000L)}",
                            Modifier.alignByBaseline(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = InfinityTypography.titleMedium.copy(fontFamily = InfinityMonospace),
                        )
                    }
                    val tint = MaterialTheme.colorScheme.primary
                    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                        val step = size.width / levels.size
                        levels.forEachIndexed { index, level ->
                            val x = (index + .5f) * step
                            val amplitude = size.height * (.06f + level.coerceIn(0f, 1f) * .42f)
                            drawLine(
                                tint,
                                Offset(x, center.y - amplitude),
                                Offset(x, center.y + amplitude),
                                strokeWidth = minOf(step * .55f, 3.dp.toPx()),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    BettboxListGroup {
                        Text(
                            stringResource(Res.string.recording_voice_reading),
                            Modifier.padding(InfinitySpacing.Large),
                            style = InfinityTypography.bodyLarge,
                        )
                    }
                    val focus = remember { FocusRequester() }
                    val keyboard = LocalSoftwareKeyboardController.current
                    SettingsInput(
                        name,
                        { name = it.take(50) },
                        stringResource(Res.string.recording_speaker_name),
                        modifier = Modifier.focusRequester(focus),
                    )
                    LaunchedEffect(sample != null) {
                        if (sample != null) {
                            focus.requestFocus()
                            keyboard?.show()
                        }
                    }
                    AnimatedVisibility(
                        visible = failed,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        val code = failureCode
                        VoiceFailure(if (code != null) recordingMessageText(code) else null)
                    }
                }
                InfinityPillRow {
                    InfinityPillButton(
                        stringResource(if (sample == null && capture == null) Res.string.recording_voice_begin else Res.string.recording_voice_record_again),
                        {
                            if (capture != null) {
                                capture?.cancel()
                                elapsed = 0
                                levels = List(32) { 0f }
                            } else if (visible && !awaitingPermission) {
                                awaitingPermission = true
                                requestMicrophone()
                            }
                        },
                        enabled = !saving,
                        icon = Icons.Rounded.Mic,
                        tone = if (sample == null && capture == null) InfinityPillTone.PRIMARY else InfinityPillTone.NEUTRAL,
                    )
                    InfinityPillButton(
                        stringResource(Res.string.recording_save),
                        {
                            val input = sample ?: return@InfinityPillButton
                            scope.launch {
                                saving = true
                                failed = false
                                failureCode = null
                                try {
                                    val voice = controller.enrollVoice(input)
                                    controller.saveVoicePerson(RecordingVoicePerson(name = name.trim(), samples = listOf(voice)))
                                    onClose()
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    failed = true
                                } finally {
                                    saving = false
                                }
                            }
                        },
                        enabled = sample != null && name.isNotBlank() && !saving,
                        tone = InfinityPillTone.PRIMARY,
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceFailure(message: String? = null) {
    Text(
        message ?: stringResource(Res.string.recording_voice_sample_failed),
        color = MaterialTheme.colorScheme.error,
        style = InfinityTypography.bodySmall,
    )
}

private fun voiceDate(time: Long): String = DateFormat.getDateInstance(DateFormat.SHORT).format(Date(time))
