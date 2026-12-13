package com.promenar.infinity.ui.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.model.AgentPromptRevision
import com.promenar.infinity.platform.LocalAppLocale
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_prompt_history_caption
import com.promenar.infinity.resources.agent_prompt_history_chars
import com.promenar.infinity.resources.agent_prompt_history_close
import com.promenar.infinity.resources.agent_prompt_history_current
import com.promenar.infinity.resources.agent_prompt_history_diff_caption
import com.promenar.infinity.resources.agent_prompt_history_empty
import com.promenar.infinity.resources.agent_prompt_history_empty_content
import com.promenar.infinity.resources.agent_prompt_history_is_current
import com.promenar.infinity.resources.agent_prompt_history_restore
import com.promenar.infinity.resources.agent_prompt_history_restore_caption
import com.promenar.infinity.resources.agent_prompt_history_sheet_title
import com.promenar.infinity.resources.agent_prompt_history_source_agent
import com.promenar.infinity.resources.agent_prompt_history_source_rollback
import com.promenar.infinity.resources.agent_prompt_history_source_user
import com.promenar.infinity.resources.agent_prompt_history_title
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.diff.FileDiffView
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 当前内容对应的版本：最新一个与当前提示词相同的版本；没有相同内容时为空。 */
internal fun currentRevisionId(revisions: List<AgentPromptRevision>, currentPrompt: String): String? =
    revisions.firstOrNull { it.content == currentPrompt }?.id

/**
 * 提示词历史版本页：最近 20 版，最新在前；每版显示时间、来源（我 / 智能体 / 恢复）与字数，当前版本用主色描边。
 * 点开任意一版，底部面板给出它与当前内容的差异，可“恢复此版本”。
 */
@Composable
internal fun AgentPromptHistoryDialog(
    show: Boolean,
    revisions: List<AgentPromptRevision>,
    currentPrompt: String,
    onRestore: (AgentPromptRevision) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    InfinityFullscreenDialog(onDismissRequest = onDismiss, systemBarColor = MaterialTheme.colorScheme.background) {
        // 对话框窗口里没有外层 Surface，标题等未指定颜色的文字要靠这里提供内容色，否则在深色下是黑字。
        Surface(color = MaterialTheme.colorScheme.background) {
            AgentPromptHistoryContent(
                revisions = revisions,
                currentPrompt = currentPrompt,
                onBack = onDismiss,
                onSelect = { selectedId = it.id },
                modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
            )
        }
    }
    AgentPromptRevisionSheet(
        revision = revisions.firstOrNull { it.id == selectedId },
        currentPrompt = currentPrompt,
        isCurrent = selectedId != null && selectedId == currentRevisionId(revisions, currentPrompt),
        onRestore = { revision ->
            selectedId = null
            onRestore(revision)
        },
        onDismiss = { selectedId = null },
    )
}

@Composable
internal fun AgentPromptHistoryContent(
    revisions: List<AgentPromptRevision>,
    currentPrompt: String,
    onBack: () -> Unit,
    onSelect: (AgentPromptRevision) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentId = remember(revisions, currentPrompt) { currentRevisionId(revisions, currentPrompt) }
    Column(modifier.fillMaxSize().testTag("agent_prompt_history")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityBackButton(onClick = onBack)
            Text(
                text = stringResource(Res.string.agent_prompt_history_title),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = stringResource(Res.string.agent_prompt_history_caption),
                    style = MaterialTheme.typography.bodySmall.forReading(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (revisions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.agent_prompt_history_empty),
                        style = MaterialTheme.typography.bodyMedium.forReading(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp).testTag("agent_prompt_history_empty"),
                    )
                }
            }
            items(revisions, key = { it.id }) { revision ->
                AgentPromptRevisionRow(revision, isCurrent = revision.id == currentId, onClick = { onSelect(revision) })
            }
        }
    }
}

@Composable
private fun AgentPromptRevisionRow(revision: AgentPromptRevision, isCurrent: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = InfinityShapeTokens.Field,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) scheme.primary else scheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag("agent_prompt_revision_${revision.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = revisionMeta(revision, isCurrent),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = revision.content.lineSequence().lastOrNull { it.isNotBlank() }
                        ?: stringResource(Res.string.agent_prompt_history_empty_content),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 元数据分段：时间、来源、字数、当前。 */
@Composable
private fun revisionMeta(revision: AgentPromptRevision, isCurrent: Boolean): List<String> =
    buildList {
        add(revisionTime(revision.createdAt))
        add(revisionSource(revision.source))
        add(pluralStringResource(Res.plurals.agent_prompt_history_chars, revision.content.length, revision.content.length))
        if (isCurrent) add(stringResource(Res.string.agent_prompt_history_current))
    }

@Composable
internal fun revisionSource(source: AgentPromptRevision.Source): String = stringResource(
    when (source) {
        AgentPromptRevision.Source.USER -> Res.string.agent_prompt_history_source_user
        AgentPromptRevision.Source.AGENT -> Res.string.agent_prompt_history_source_agent
        AgentPromptRevision.Source.ROLLBACK -> Res.string.agent_prompt_history_source_rollback
    },
)

@Composable
private fun revisionTime(millis: Long): String {
    val appLocale = LocalAppLocale.current
    return remember(millis, appLocale) {
        val locale = if (appLocale == "system" || appLocale.isBlank()) {
            Locale.getDefault()
        } else {
            Locale.forLanguageTag(appLocale)
        }
        val pattern = if (locale.language == "zh") "M月d日 HH:mm" else "MMM d, HH:mm"
        DateTimeFormatter.ofPattern(pattern, locale)
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(millis))
    }
}

/** 版本详情：与当前内容的差异（删去的是当前有、此版本没有的行），以及恢复入口。 */
@Composable
internal fun AgentPromptRevisionSheet(
    revision: AgentPromptRevision?,
    currentPrompt: String,
    isCurrent: Boolean,
    onRestore: (AgentPromptRevision) -> Unit,
    onDismiss: () -> Unit,
) {
    InfinityBottomSheet(
        show = revision != null,
        onDismiss = onDismiss,
        title = revision?.let { stringResource(Res.string.agent_prompt_history_sheet_title, revisionTime(it.createdAt), revisionSource(it.source)) },
    ) {
        val shown = revision ?: return@InfinityBottomSheet
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp).testTag("agent_prompt_revision_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(if (isCurrent) Res.string.agent_prompt_history_is_current else Res.string.agent_prompt_history_diff_caption),
                style = MaterialTheme.typography.bodySmall.forReading(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FileDiffView(
                oldText = if (isCurrent) shown.content else currentPrompt,
                newText = shown.content,
                maxViewportHeight = 320.dp,
            )
            InfinityPillRow(Modifier.fillMaxWidth(), stackedSpacing = 8.dp) {
                InfinityPillButton(
                    stringResource(if (isCurrent) Res.string.agent_prompt_history_close else Res.string.common_btn_cancel),
                    onDismiss,
                    Modifier.testTag("agent_prompt_revision_close"),
                )
                if (!isCurrent) {
                    InfinityPillButton(
                        stringResource(Res.string.agent_prompt_history_restore),
                        { onRestore(shown) },
                        Modifier.testTag("agent_prompt_revision_restore"),
                        tone = InfinityPillTone.PRIMARY,
                    )
                }
            }
            if (!isCurrent) {
                Text(
                    text = stringResource(Res.string.agent_prompt_history_restore_caption),
                    style = MaterialTheme.typography.bodySmall.forReading(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
