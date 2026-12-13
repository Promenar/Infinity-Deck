package com.promenar.infinity.ui.chat

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.script.ScriptFileApprovalBroker
import com.promenar.infinity.domain.tool.ToolExecutionTargets
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.script_allow_file
import com.promenar.infinity.resources.script_approval_session
import com.promenar.infinity.resources.script_delete_approval
import com.promenar.infinity.resources.script_deny_file
import com.promenar.infinity.resources.script_write_approval
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityIdentifierText
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

@Composable
fun ScriptFileApprovalDialog(broker: ScriptFileApprovalBroker, sessionTitle: (String) -> String? = { null }) {
    val requests by broker.pending.collectAsState()
    val request = requests.firstOrNull() ?: return
    val title = sessionTitle(request.sessionId)?.takeIf(String::isNotBlank)
    InfinityConfirmDialog(
        onDismissRequest = { broker.resolve(request.id, false) },
        title = stringResource(if (request.risk == ToolRisk.DELETE) Res.string.script_delete_approval else Res.string.script_write_approval),
        message = "",
        confirmText = stringResource(Res.string.script_allow_file),
        cancelText = stringResource(Res.string.script_deny_file),
        onConfirm = { broker.resolve(request.id, true) },
        onCancel = { broker.resolve(request.id, false) },
        confirmButtonModifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget),
        cancelButtonModifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget),
        content = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
                BettboxListGroup {
                    Column(
                        modifier = Modifier.padding(InfinitySpacing.Large),
                        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    ) {
                        Text(stringResource(Res.string.script_approval_session, title ?: request.sessionId))
                        if (title != null) InfinityIdentifierText(request.sessionId, style = MaterialTheme.typography.bodySmall)
                        InfinityIdentifierText(ToolExecutionTargets.display(request.target))
                    }
                }
                if (request.preview.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        SelectionContainer {
                            Text(
                                request.preview,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                softWrap = false,
                                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(InfinitySpacing.Medium),
                            )
                        }
                    }
                }
            }
        },
    )
}
