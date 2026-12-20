package com.promenar.infinity.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_cancel
import com.promenar.infinity.recording.resources.recording_draft_after
import com.promenar.infinity.recording.resources.recording_generate_summary
import com.promenar.infinity.recording.resources.recording_organize_consent_allow
import com.promenar.infinity.recording.resources.recording_organize_consent_note
import com.promenar.infinity.recording.resources.recording_organize_consent_title
import com.promenar.infinity.recording.resources.recording_organize_edited_badge
import com.promenar.infinity.recording.resources.recording_organize_elapsed_sec
import com.promenar.infinity.recording.resources.recording_organize_enable_organize
import com.promenar.infinity.recording.resources.recording_organize_error_empty
import com.promenar.infinity.recording.resources.recording_organize_error_language
import com.promenar.infinity.recording.resources.recording_organize_error_model
import com.promenar.infinity.recording.resources.recording_organize_error_storage
import com.promenar.infinity.recording.resources.recording_organize_error_timeout
import com.promenar.infinity.recording.resources.recording_organize_failed_empty_note
import com.promenar.infinity.recording.resources.recording_organize_failed_empty_note_switch
import com.promenar.infinity.recording.resources.recording_organize_failed_kept_default
import com.promenar.infinity.recording.resources.recording_organize_failed_title
import com.promenar.infinity.recording.resources.recording_organize_failed_wait_sec
import com.promenar.infinity.recording.resources.recording_organize_go_settings
import com.promenar.infinity.recording.resources.recording_organize_live_covered
import com.promenar.infinity.recording.resources.recording_organize_live_lag
import com.promenar.infinity.recording.resources.recording_organize_live_note
import com.promenar.infinity.recording.resources.recording_organize_live_title
import com.promenar.infinity.recording.resources.recording_organize_open_settings
import com.promenar.infinity.recording.resources.recording_organize_raw_title
import com.promenar.infinity.recording.resources.recording_organize_rerun_note_default
import com.promenar.infinity.recording.resources.recording_organize_rerun_title
import com.promenar.infinity.recording.resources.recording_organize_retry
import com.promenar.infinity.recording.resources.recording_organize_retry_countdown_sec
import com.promenar.infinity.recording.resources.recording_organize_retry_pending_soon
import com.promenar.infinity.recording.resources.recording_organize_route_cloud
import com.promenar.infinity.recording.resources.recording_organize_route_local
import com.promenar.infinity.recording.resources.recording_organize_running_title
import com.promenar.infinity.recording.resources.recording_organize_speakers_progress
import com.promenar.infinity.recording.resources.recording_organize_stage_overview
import com.promenar.infinity.recording.resources.recording_organize_stage_points
import com.promenar.infinity.recording.resources.recording_organize_stage_publish
import com.promenar.infinity.recording.resources.recording_organize_stale_append_action
import com.promenar.infinity.recording.resources.recording_organize_stale_append_duration
import com.promenar.infinity.recording.resources.recording_organize_stale_canceled
import com.promenar.infinity.recording.resources.recording_organize_stale_canceled_note
import com.promenar.infinity.recording.resources.recording_organize_stale_segments
import com.promenar.infinity.recording.resources.recording_organize_start_now
import com.promenar.infinity.recording.resources.recording_organize_step_of
import com.promenar.infinity.recording.resources.recording_organize_switch_local
import com.promenar.infinity.recording.resources.recording_organize_time_today
import com.promenar.infinity.recording.resources.recording_organize_unavailable_note
import com.promenar.infinity.recording.resources.recording_organize_unavailable_reason
import com.promenar.infinity.recording.resources.recording_organize_unavailable_title
import com.promenar.infinity.recording.resources.recording_organize_unknown_model
import com.promenar.infinity.recording.resources.recording_organize_updated_badge
import com.promenar.infinity.recording.resources.recording_organize_version_current
import com.promenar.infinity.recording.resources.recording_organize_version_old
import com.promenar.infinity.recording.resources.recording_organize_wait_cloud_preprocess_note
import com.promenar.infinity.recording.resources.recording_organize_wait_cloud_queue_note
import com.promenar.infinity.recording.resources.recording_organize_wait_cloud_ready_note
import com.promenar.infinity.recording.resources.recording_organize_wait_cloud_title
import com.promenar.infinity.recording.resources.recording_organize_wait_local_note
import com.promenar.infinity.recording.resources.recording_organize_wait_local_title
import com.promenar.infinity.recording.resources.recording_organize_wait_speakers_note
import com.promenar.infinity.recording.resources.recording_organize_wait_speakers_title
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

enum class RecordingOrganizeTone { Neutral, Running, Warning, Error }

data class RecordingOrganizeCardAction(
    val label: String,
    val onClick: () -> Unit,
)

data class RecordingOrganizeCardModel(
    val tone: RecordingOrganizeTone,
    val icon: ImageVector?,
    val titleSegments: List<String>,
    val engine: RecordingOrganizeEngine?,
    val metaSegments: List<String> = emptyList(),
    val progress: Float? = null,
    val note: String? = null,
    val footerStatus: String? = null,
    val footerIcon: ImageVector? = null,
    val primaryAction: RecordingOrganizeCardAction? = null,
    val secondaryAction: RecordingOrganizeCardAction? = null,
    val spinning: Boolean = false,
)

@Composable
fun rememberRecordingOrganizeNowMs(
    session: RecordingSession?,
    screenState: RecordingScreenState,
): Long {
    val active = session != null && screenState.activeId == session.id
    val running = session != null && !active && (
        screenState.organizeRun?.let {
            it.sessionId == session.id && it.stage != RecordingOrganizeStage.LiveDraft && it.startedAtEpochMs > 0L
        } == true
    )
    val retryPending = session != null && !active && session.lastOrganizeFailure?.retryAtEpochMs != null
    val needsTick = !LocalInspectionMode.current && (running || retryPending)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session?.id, running, retryPending, needsTick) {
        now = System.currentTimeMillis()
        while (needsTick) {
            delay(1_000L)
            now = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
fun formatRecordingOrganizeTime(
    epochMs: Long,
    includeTodayPrefix: Boolean = true,
): String {
    if (epochMs <= 0L) return ""
    val locale = rememberRecordingLocale()
    val timeFormat = remember(locale) {
        DateFormat.getTimeInstance(DateFormat.SHORT, locale)
    }
    val dateTimeFormat = remember(locale) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
    }
    val todayAndNow = remember(epochMs, locale) {
        val cal = Calendar.getInstance()
        val nowYear = cal.get(Calendar.YEAR)
        val nowDay = cal.get(Calendar.DAY_OF_YEAR)
        cal.timeInMillis = epochMs
        cal.get(Calendar.YEAR) == nowYear && cal.get(Calendar.DAY_OF_YEAR) == nowDay
    }
    return if (todayAndNow) {
        val formattedTime = timeFormat.format(Date(epochMs))
        if (includeTodayPrefix) stringResource(Res.string.recording_organize_time_today, formattedTime)
        else formattedTime
    } else {
        dateTimeFormat.format(Date(epochMs))
    }
}

@Composable
fun RecordingOrganizeEngine.segments(): List<String> {
    val routeText = stringResource(if (cloud) Res.string.recording_organize_route_cloud else Res.string.recording_organize_route_local)
    val modelText = model.ifBlank { stringResource(Res.string.recording_organize_unknown_model) }
    return buildList {
        add(routeText)
        if (cloud && provider.isNotBlank()) add(provider)
        add(modelText)
    }
}

@Composable
private fun RecordingOrganizeEngine.inlineDescription(): String = segments().joinToString(" ")

@Composable
fun recordingOrganizeSourceLabel(source: RecordingOrganizeSource): String {
    val timeText = formatRecordingOrganizeTime(source.completedAt, includeTodayPrefix = true)
    val engineText = source.engine.inlineDescription()
    return if (timeText.isNotBlank()) "$timeText $engineText" else engineText
}

@Composable
fun recordingOrganizeCardModel(
    state: RecordingOrganizeState,
    current: RecordingSession,
    localReady: Boolean,
    onRetry: () -> Unit,
    onReorganizeWithConfirm: () -> Unit,
    onCancel: () -> Unit,
    onConsent: () -> Unit,
    onSwitchToLocal: () -> Unit,
    onSettings: () -> Unit,
): RecordingOrganizeCardModel? {
    val canSwitchLocal = localReady && current.mode != RecordingMode.Local
    return when (state) {
        is RecordingOrganizeState.LiveDraft -> RecordingOrganizeCardModel(
            tone = RecordingOrganizeTone.Running,
            icon = null,
            titleSegments = listOf(
                stringResource(Res.string.recording_organize_live_title),
                stringResource(Res.string.recording_organize_live_covered, recordingTimestamp(state.coveredAudioMs)),
            ),
            engine = state.engine,
            metaSegments = listOf(stringResource(Res.string.recording_organize_live_lag, state.lagSeconds)),
            note = stringResource(Res.string.recording_organize_live_note),
            spinning = state.running,
        )

        is RecordingOrganizeState.LiveAfterRecording -> RecordingOrganizeCardModel(
            tone = RecordingOrganizeTone.Neutral,
            icon = Icons.Rounded.Schedule,
            titleSegments = listOf(stringResource(Res.string.recording_draft_after)),
            engine = state.engine,
            note = stringResource(Res.string.recording_organize_live_note),
        )

        is RecordingOrganizeState.RunningFirstTime -> RecordingOrganizeCardModel(
            tone = RecordingOrganizeTone.Running,
            icon = null,
            titleSegments = buildList {
                add(stringResource(Res.string.recording_organize_running_title))
                if (state.run.totalSteps > 1) {
                    add(stringResource(Res.string.recording_organize_step_of, state.run.step, state.run.totalSteps))
                }
            },
            engine = state.run.engine,
            metaSegments = buildList {
                add(stageLabel(state.run.stage))
                if (state.run.startedAtEpochMs > 0L) {
                    add(stringResource(Res.string.recording_organize_elapsed_sec, state.elapsedSeconds))
                }
            },
            progress = state.progress,
            primaryAction = RecordingOrganizeCardAction(stringResource(Res.string.recording_cancel), onCancel),
            spinning = true,
        )

        is RecordingOrganizeState.RunningRerun -> {
            // 下方版本标签已展示既有整理稿时间与模型，状态卡说明保持简洁不重复。
            RecordingOrganizeCardModel(
                tone = RecordingOrganizeTone.Running,
                icon = null,
                titleSegments = buildList {
                    add(stringResource(Res.string.recording_organize_rerun_title))
                    if (state.run.totalSteps > 1) {
                        add(stringResource(Res.string.recording_organize_step_of, state.run.step, state.run.totalSteps))
                    }
                },
                engine = state.run.engine,
                metaSegments = buildList {
                    add(stageLabel(state.run.stage))
                    if (state.run.startedAtEpochMs > 0L) {
                        add(stringResource(Res.string.recording_organize_elapsed_sec, state.elapsedSeconds))
                    }
                },
                progress = state.progress,
                note = stringResource(Res.string.recording_organize_rerun_note_default),
                primaryAction = RecordingOrganizeCardAction(stringResource(Res.string.recording_cancel), onCancel),
                spinning = true,
            )
        }

        is RecordingOrganizeState.FailedKeptOld -> {
            val retryStatus = failureRetryNote(state.retryRemainingSeconds)
            val failedWaitSec = (state.failure.elapsedMs / 1000L).toInt()
            RecordingOrganizeCardModel(
                tone = RecordingOrganizeTone.Error,
                icon = Icons.Rounded.ErrorOutline,
                titleSegments = listOf(
                    stringResource(Res.string.recording_organize_failed_title),
                    errorKindLabel(state.failure.kind),
                ),
                engine = state.engine,
                metaSegments = buildList {
                    val failTime = formatRecordingOrganizeTime(state.failure.failedAt, includeTodayPrefix = false)
                    if (failTime.isNotBlank()) add(failTime)
                    if (failedWaitSec > 0) add(stringResource(Res.string.recording_organize_failed_wait_sec, failedWaitSec))
                },
                note = stringResource(Res.string.recording_organize_failed_kept_default),
                footerStatus = retryStatus,
                footerIcon = Icons.Rounded.Schedule.takeIf { retryStatus != null },
                primaryAction = RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_retry), onRetry),
                secondaryAction = if (canSwitchLocal) {
                    RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_switch_local), onSwitchToLocal)
                } else {
                    RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_go_settings), onSettings)
                },
            )
        }

        is RecordingOrganizeState.FailedEmpty -> {
            val baseNote = stringResource(
                if (state.canSwitchToLocal && canSwitchLocal) Res.string.recording_organize_failed_empty_note_switch
                else Res.string.recording_organize_failed_empty_note,
            )
            val retryStatus = failureRetryNote(state.retryRemainingSeconds)
            val failedWaitSec = (state.failure.elapsedMs / 1000L).toInt()
            RecordingOrganizeCardModel(
                tone = RecordingOrganizeTone.Error,
                icon = Icons.Rounded.ErrorOutline,
                titleSegments = listOf(
                    stringResource(Res.string.recording_organize_failed_title),
                    errorKindLabel(state.failure.kind),
                ),
                engine = state.engine,
                metaSegments = buildList {
                    val failTime = formatRecordingOrganizeTime(state.failure.failedAt, includeTodayPrefix = false)
                    if (failTime.isNotBlank()) add(failTime)
                    if (failedWaitSec > 0) add(stringResource(Res.string.recording_organize_failed_wait_sec, failedWaitSec))
                },
                note = baseNote,
                footerStatus = retryStatus,
                footerIcon = Icons.Rounded.Schedule.takeIf { retryStatus != null },
                primaryAction = RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_retry), onRetry),
                secondaryAction = if (state.canSwitchToLocal && canSwitchLocal) {
                    RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_switch_local), onSwitchToLocal)
                } else {
                    RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_go_settings), onSettings)
                },
            )
        }

        is RecordingOrganizeState.AwaitingConsent -> RecordingOrganizeCardModel(
            tone = RecordingOrganizeTone.Warning,
            icon = Icons.Rounded.Lock,
            titleSegments = listOf(stringResource(Res.string.recording_organize_consent_title)),
            engine = state.engine,
            note = stringResource(Res.string.recording_organize_consent_note),
            primaryAction = RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_consent_allow), onConsent),
            secondaryAction = if (state.canSwitchToLocal && !state.activeRecording) {
                RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_switch_local), onSwitchToLocal)
            } else {
                RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_go_settings), onSettings)
            },
        )

        is RecordingOrganizeState.WaitingLocal -> RecordingOrganizeCardModel(
            tone = RecordingOrganizeTone.Neutral,
            icon = if (LocalPlatformCapabilities.current.isDesktop) Icons.Rounded.Computer else Icons.Rounded.PhoneAndroid,
            titleSegments = listOf(stringResource(Res.string.recording_organize_wait_local_title)),
            engine = state.engine,
            note = stringResource(Res.string.recording_organize_wait_local_note),
        )

        is RecordingOrganizeState.WaitingCloud -> {
            val noteRes = when {
                state.waitingPreprocess -> Res.string.recording_organize_wait_cloud_preprocess_note
                state.queuedBehindOther -> Res.string.recording_organize_wait_cloud_queue_note
                else -> Res.string.recording_organize_wait_cloud_ready_note
            }
            RecordingOrganizeCardModel(
                tone = RecordingOrganizeTone.Neutral,
                icon = Icons.Rounded.Schedule,
                titleSegments = listOf(stringResource(Res.string.recording_organize_wait_cloud_title)),
                engine = state.engine,
                note = stringResource(noteRes),
                primaryAction = if (!state.waitingPreprocess) {
                    RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_start_now), onRetry)
                } else null,
            )
        }

        is RecordingOrganizeState.WaitingSpeakers -> {
            val pct = (state.progressFraction * 100f).toInt().coerceIn(0, 100)
            RecordingOrganizeCardModel(
                tone = RecordingOrganizeTone.Neutral,
                icon = Icons.Rounded.RecordVoiceOver,
                titleSegments = listOf(stringResource(Res.string.recording_organize_wait_speakers_title)),
                engine = state.engine,
                metaSegments = if (pct > 0) listOf(stringResource(Res.string.recording_organize_speakers_progress, pct)) else emptyList(),
                progress = state.progressFraction.takeIf { it > 0f }?.coerceIn(0f, 1f),
                note = stringResource(Res.string.recording_organize_wait_speakers_note),
            )
        }

        is RecordingOrganizeState.Unavailable -> RecordingOrganizeCardModel(
            tone = RecordingOrganizeTone.Warning,
            icon = Icons.Rounded.CloudOff,
            titleSegments = listOf(
                stringResource(Res.string.recording_organize_unavailable_title),
                stringResource(Res.string.recording_organize_unavailable_reason),
            ),
            engine = null,
            note = stringResource(Res.string.recording_organize_unavailable_note),
            primaryAction = RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_open_settings), onSettings),
        )

        is RecordingOrganizeState.StaleNewSegments -> {
            val title = if (state.canceled) {
                stringResource(Res.string.recording_organize_stale_canceled)
            } else {
                stringResource(Res.string.recording_organize_stale_segments, state.addedSegments.coerceAtLeast(1))
            }
            val meta = if (!state.canceled && state.addedDurationMs > 0L) {
                listOf(stringResource(Res.string.recording_organize_stale_append_duration, recordingTimestamp(state.addedDurationMs)))
            } else emptyList()
            val actionLabel = if (state.canceled && current.organized.isBlank()) {
                stringResource(Res.string.recording_generate_summary)
            } else {
                stringResource(Res.string.recording_organize_stale_append_action)
            }
            val onPrimary = if (!state.canceled && current.manualEdit && current.organized.isNotBlank()) {
                onReorganizeWithConfirm
            } else {
                onRetry
            }
            RecordingOrganizeCardModel(
                tone = RecordingOrganizeTone.Neutral,
                icon = Icons.Rounded.Schedule,
                titleSegments = listOf(title),
                engine = state.engine,
                metaSegments = meta,
                note = if (state.canceled) {
                    stringResource(Res.string.recording_organize_stale_canceled_note, current.segments.size)
                } else null,
                primaryAction = RecordingOrganizeCardAction(actionLabel, onPrimary),
            )
        }

        is RecordingOrganizeState.RawOnly -> RecordingOrganizeCardModel(
            tone = RecordingOrganizeTone.Neutral,
            icon = Icons.AutoMirrored.Rounded.Notes,
            titleSegments = listOf(stringResource(Res.string.recording_organize_raw_title)),
            engine = null,
            note = null,
            primaryAction = RecordingOrganizeCardAction(stringResource(Res.string.recording_organize_enable_organize), onSettings),
        )

        is RecordingOrganizeState.Completed,
        RecordingOrganizeState.IdleEmpty,
        -> null
    }
}

@Composable
private fun stageLabel(stage: RecordingOrganizeStage): String = when (stage) {
    RecordingOrganizeStage.LiveDraft -> stringResource(Res.string.recording_organize_live_title)
    RecordingOrganizeStage.Points -> stringResource(Res.string.recording_organize_stage_points)
    RecordingOrganizeStage.Overview -> stringResource(Res.string.recording_organize_stage_overview)
    RecordingOrganizeStage.Publish -> stringResource(Res.string.recording_organize_stage_publish)
}

@Composable
private fun errorKindLabel(kind: RecordingOrganizeErrorKind): String = when (kind) {
    RecordingOrganizeErrorKind.Timeout -> stringResource(Res.string.recording_organize_error_timeout)
    RecordingOrganizeErrorKind.ModelError -> stringResource(Res.string.recording_organize_error_model)
    RecordingOrganizeErrorKind.LanguageMismatch -> stringResource(Res.string.recording_organize_error_language)
    RecordingOrganizeErrorKind.EmptyOutput -> stringResource(Res.string.recording_organize_error_empty)
    RecordingOrganizeErrorKind.StorageError -> stringResource(Res.string.recording_organize_error_storage)
}

@Composable
private fun failureRetryNote(remainingSeconds: Int?): String? = when {
    remainingSeconds == null -> null
    remainingSeconds > 0 -> stringResource(Res.string.recording_organize_retry_countdown_sec, remainingSeconds)
    else -> stringResource(Res.string.recording_organize_retry_pending_soon)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordingOrganizeStatusCard(
    model: RecordingOrganizeCardModel,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val (container, accent) = when (model.tone) {
        RecordingOrganizeTone.Neutral -> scheme.surfaceContainer to scheme.onSurfaceVariant
        RecordingOrganizeTone.Running -> scheme.surfaceContainer to scheme.primary
        RecordingOrganizeTone.Warning -> domain.warningContainer to domain.warning
        RecordingOrganizeTone.Error -> scheme.errorContainer.copy(alpha = .55f) to scheme.error
    }
    val titleColor = if (model.tone == RecordingOrganizeTone.Warning) domain.onWarningContainer else scheme.onSurface
    val bodyColor = if (model.tone == RecordingOrganizeTone.Warning) {
        domain.onWarningContainer.copy(alpha = .82f)
    } else {
        scheme.onSurfaceVariant
    }
    val inlinePrimaryAction = model.footerStatus == null && model.secondaryAction == null && model.primaryAction != null
    Surface(
        shape = InfinityShapeTokens.Large,
        color = container,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RecordingOrganizeStatusBadge(model, accent)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        InfinityMetaLine(
                            segments = model.titleSegments,
                            style = InfinityTypography.titleSmall,
                            color = titleColor,
                            maxLines = 1,
                        )
                    }
                    val engine = model.engine
                    val meta = (if (engine != null) engine.segments() else emptyList()) + model.metaSegments
                    if (meta.isNotEmpty()) {
                        val keepMultiLine = model.tone == RecordingOrganizeTone.Error || model.tone == RecordingOrganizeTone.Warning
                        if (keepMultiLine) {
                            InfinityMetaLine(
                                segments = meta,
                                style = InfinityTypography.bodySmall,
                                color = bodyColor,
                            )
                        } else {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                InfinityMetaLine(
                                    segments = meta,
                                    style = InfinityTypography.bodySmall,
                                    color = bodyColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                val primaryInline = model.primaryAction
                if (inlinePrimaryAction && primaryInline != null) {
                    InfinityPillButton(
                        text = primaryInline.label,
                        onClick = primaryInline.onClick,
                        compact = true,
                        tone = if (model.tone == RecordingOrganizeTone.Running) {
                            InfinityPillTone.NEUTRAL
                        } else {
                            InfinityPillTone.PRIMARY
                        },
                    )
                }
            }
            val progressValue = model.progress
            if (progressValue != null) {
                InfinityLinearProgressIndicator(
                    progress = { progressValue },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = accent,
                    trackColor = scheme.surfaceContainerHighest,
                )
            }
            val noteText = model.note
            if (noteText != null) {
                Text(noteText.keepCjkTailTogether(), style = InfinityTypography.bodySmall.forReading(), color = bodyColor)
            }
            if (!inlinePrimaryAction && (model.footerStatus != null || model.primaryAction != null || model.secondaryAction != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (model.footerStatus != null) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            val footerIcon = model.footerIcon
                            if (footerIcon != null) {
                                Icon(
                                    imageVector = footerIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = bodyColor.copy(alpha = 0.85f),
                                )
                            }
                            InfinityScrollingLine(Modifier.weight(1f)) {
                                Text(
                                    text = model.footerStatus.keepCjkTailTogether(),
                                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = bodyColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val secondary = model.secondaryAction
                        if (secondary != null) {
                            InfinityPillButton(secondary.label, secondary.onClick, compact = true)
                        }
                        val primary = model.primaryAction
                        if (primary != null) {
                            InfinityPillButton(
                                text = primary.label,
                                onClick = primary.onClick,
                                compact = true,
                                tone = if (model.tone == RecordingOrganizeTone.Running) {
                                    InfinityPillTone.NEUTRAL
                                } else {
                                    InfinityPillTone.PRIMARY
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingOrganizeStatusBadge(
    model: RecordingOrganizeCardModel,
    accent: Color,
) {
    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
        val brandModel = model.engine?.model?.takeIf { it.isNotBlank() }
        when {
            model.spinning -> {
                InfinityCircularProgressIndicator(Modifier.size(36.dp), color = accent, strokeWidth = 2.dp)
                if (brandModel != null) ModelBrandIcon(brandModel, Modifier.size(18.dp))
            }
            model.icon != null -> Box(
                Modifier.size(36.dp).background(accent.copy(alpha = .14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(model.icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = accent)
            }
            brandModel != null -> Box(
                Modifier.size(36.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                ModelBrandIcon(brandModel, Modifier.size(20.dp))
            }
        }
    }
}

/** 整理稿已完成时页头下方的来源行：模型品牌图标、路线与模型、完成时间，以及刚更新或已编辑标记。 */
@Composable
fun RecordingProvenanceRow(
    source: RecordingOrganizeSource?,
    justUpdated: Boolean,
    manualEdit: Boolean,
    modifier: Modifier = Modifier,
) {
    if (source == null && !justUpdated && !manualEdit) return
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val timeText = if (source != null) formatRecordingOrganizeTime(source.completedAt, includeTodayPrefix = true) else ""
    val engineSegments = if (source != null) source.engine.segments() else emptyList()
    val editedBadge = if (manualEdit) stringResource(Res.string.recording_organize_edited_badge) else null
    val metaSegments = buildList {
        if (source != null) {
            addAll(engineSegments)
            if (timeText.isNotBlank()) add(timeText)
        }
        if (editedBadge != null) add(editedBadge)
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (source != null) {
            ModelBrandIcon(source.model.ifBlank { null }, Modifier.size(16.dp))
        }
        if (metaSegments.isNotEmpty()) {
            InfinityScrollingLine(Modifier.weight(1f)) {
                InfinityMetaLine(
                    segments = metaSegments,
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (justUpdated) {
            Surface(shape = RoundedCornerShape(50), color = domain.successContainer) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(14.dp), tint = domain.success)
                    Text(
                        stringResource(Res.string.recording_organize_updated_badge),
                        style = InfinityTypography.labelSmall,
                        color = domain.onSuccessContainer,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 正在重新整理或整理失败保留旧稿时，正文上方的版本来源标签。 */
@Composable
fun RecordingVersionLabel(
    isPrevious: Boolean,
    source: RecordingOrganizeSource?,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(if (isPrevious) Res.string.recording_organize_version_old else Res.string.recording_organize_version_current)
    val timeText = if (source != null) formatRecordingOrganizeTime(source.completedAt, includeTodayPrefix = true) else ""
    val engineSegments = if (source != null) source.engine.segments() else emptyList()
    val segments = buildList {
        add(label)
        if (timeText.isNotBlank()) add(timeText)
        if (source != null) {
            addAll(engineSegments)
        }
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.History, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        InfinityScrollingLine(Modifier.weight(1f, fill = false)) {
            InfinityMetaLine(
                segments = segments,
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
