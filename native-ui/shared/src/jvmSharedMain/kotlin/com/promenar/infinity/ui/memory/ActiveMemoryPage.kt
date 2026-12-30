@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.memory

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.ltm_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate

/** 资料库自带导航列时沿用外列，展开后按可用宽度决定面板数量。 */
@Composable
internal fun ActiveMemoryPage(
    viewModel: LongTermMemoryViewModel,
    newIds: Set<String>,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
    leading: @Composable () -> Unit,
) {
    val chinese = stringResource(Res.string.ltm_title).any { it in '\u4e00'..'\u9fff' }
    val d = remember(viewModel, chinese) { viewModel.createDesk(chinese) }
    val sessions by viewModel.directory.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    LaunchedEffect(d, items, sessions, newIds, enabled) {
        val agents = items.mapNotNull { row ->
            val id = row.memory.sourceAgentId ?: return@mapNotNull null
            row.agentName?.let { id to it }
        }.toMap()
        d.bind(items.map { it.memory }, sessions, agents, newIds, enabled)
    }
    LaunchedEffect(d) {
        while (true) {
            d.today = LocalDate.now()
            delay(60_000)
        }
    }
    BackHandler(enabled = d.inAgents || d.editing || d.batch || d.searching || d.trace ||
        d.moving || d.confirmDelete || d.detail && d.stacked) { d.back() }
    BoxWithConstraints(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        val textScale = LocalDensity.current.fontScale
        val form = when {
            maxWidth >= 1060.dp && !embedded -> 2
            maxWidth >= 700.dp -> 1
            else -> 0
        }
        SideEffect {
            d.form = form
            d.scale = (textScale * 100).toInt()
        }
        MemoryWorkspace(d, leading)
    }
}
