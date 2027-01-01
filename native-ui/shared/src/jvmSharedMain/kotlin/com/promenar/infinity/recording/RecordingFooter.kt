package com.promenar.infinity.recording

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_continue_action
import com.promenar.infinity.resources.recording_discard
import com.promenar.infinity.resources.recording_finish_save
import com.promenar.infinity.resources.recording_pause
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import org.jetbrains.compose.resources.stringResource

internal enum class RecordingFooterLayout { AllLabels, ToggleIcon, TwoIcons, ShortSave }

/** 三个间隙各 6dp。暂停和继续使用两者中较宽的尺寸，切换时保留按钮位置。 */
internal fun recordingFooterLayout(available: Dp, save: Dp, toggle: Dp, discard: Dp): RecordingFooterLayout {
    val icon = 48.dp
    val spaces = 18.dp
    return when {
        available >= save + toggle + discard + spaces -> RecordingFooterLayout.AllLabels
        available >= save + icon + discard + spaces -> RecordingFooterLayout.ToggleIcon
        available >= save + icon + icon + spaces -> RecordingFooterLayout.TwoIcons
        else -> RecordingFooterLayout.ShortSave
    }
}

@Composable
internal fun RecordingActiveActions(
    paused: Boolean,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
) {
    val finishText = stringResource(Res.string.recording_finish_save)
    val pauseText = stringResource(Res.string.recording_pause)
    val resumeText = stringResource(Res.string.recording_continue_action)
    val discardText = stringResource(Res.string.recording_discard)
    val toggleText = if (paused) resumeText else pauseText
    val toggleIcon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
    val haptics = LocalInfinityHaptics.current
    val toggle = {
        haptics.perform(if (paused) InfinityHapticEvent.TOGGLE_ON else InfinityHapticEvent.TOGGLE_OFF)
        onPauseResume()
    }
    val widths = remember(measurer, density, style, finishText, pauseText, resumeText, discardText) {
        fun width(label: String) = with(density) {
            measurer.measure(label, style, softWrap = false).size.width.toDp()
        }
        // 紧凑按钮左右留白、图标和间距，额外预留字形取整余量。
        Triple(width(finishText) + 48.dp, maxOf(width(pauseText), width(resumeText)) + 48.dp, width(discardText) + 28.dp)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
        val layout = recordingFooterLayout(maxWidth, widths.first, widths.second, widths.third)
        val short = layout == RecordingFooterLayout.ShortSave
        Row(
            Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (layout == RecordingFooterLayout.AllLabels || layout == RecordingFooterLayout.ToggleIcon) {
                InfinityPillButton(
                    text = discardText, compact = true, tone = InfinityPillTone.DANGER,
                    onClick = {
                        haptics.perform(InfinityHapticEvent.DESTRUCTIVE)
                        onDiscard()
                    },
                )
            } else {
                InfinityIconButton(
                    icon = Icons.Rounded.Delete, contentDescription = discardText, onClick = onDiscard,
                    variant = InfinityIconButtonVariant.DestructiveSurface,
                )
            }
            Spacer(Modifier.weight(1f))
            if (layout == RecordingFooterLayout.AllLabels) {
                InfinityPillButton(toggleText, toggle, compact = true, icon = toggleIcon)
            } else {
                InfinityIconButton(
                    icon = toggleIcon, contentDescription = toggleText, onClick = toggle,
                    variant = InfinityIconButtonVariant.Surface,
                )
            }
            InfinityPillButton(
                text = if (short) stringResource(Res.string.shared_btn_save) else finishText,
                modifier = if (short) Modifier.semantics { contentDescription = finishText } else Modifier,
                onClick = {
                    haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                    onFinish()
                },
                compact = true, tone = InfinityPillTone.PRIMARY, icon = Icons.Rounded.Stop,
            )
        }
    }
}
