package com.promenar.infinity.ui.hub

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityIndication

/** 保持与会话顶栏等高。快速打开跨工作区，本地筛选仍可按会话末条消息查找。 */
@Composable
internal fun DesktopDirectoryHeader(
    state: AgentHubScreenState,
    actions: AgentHubScreenActions,
    onCommands: () -> Unit,
    newChat: @Composable () -> Unit,
) {
    val cn = Locale.current.language == "zh"
    val palette = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val active = state.searchActive
    val cancel = {
        focus.clearFocus()
        actions.onSearch("")
        actions.onSearchActiveChange(false)
    }
    val filter = if (cn) "筛选会话和助手" else "Filter chats and agents"
    val launch = if (cn) "快速查找" else "Quick open"
    val motion = rememberAnimationsEnabled()
    Crossfade(
        targetState = active,
        animationSpec = if (motion) tween(135) else snap(),
        modifier = Modifier.fillMaxWidth().height(64.dp),
        label = "directory_search_mode",
    ) { filtering ->
        Row(
            Modifier.fillMaxSize().padding(start = 14.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (filtering) {
                LaunchedEffect(active) { if (active) requester.requestFocus() }
                InfinitySearchBar(
                    value = state.searchQuery, onValueChange = actions.onSearch,
                    placeholder = if (cn) "筛选当前列表" else "Filter list",
                    modifier = Modifier.weight(1f).testTag(UiTags.HUB_SEARCH),
                    fieldModifier = Modifier.focusRequester(requester),
                    borderless = true, onEscape = cancel, onSearch = { focus.clearFocus() },
                )
            } else {
                Row(
                    Modifier.weight(1f).height(36.dp).clip(CircleShape)
                        .background(palette.onSurface.copy(alpha = .055f))
                        .border(1.dp, palette.outlineVariant.copy(alpha = .52f), CircleShape)
                        .infinityPointerHand().clickable(
                            interactionSource = null, indication = InfinityIndication,
                            role = Role.Button, onClickLabel = launch, enabled = !active, onClick = onCommands,
                        ).testTag("desktop_quick_open").padding(start = 10.dp, end = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(15.dp), palette.onSurfaceVariant)
                    Text(launch, Modifier.weight(1f), color = palette.onSurfaceVariant, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("⌘K", Modifier.clip(CircleShape).background(palette.onSurface.copy(alpha = .07f))
                        .padding(horizontal = 6.dp, vertical = 2.dp), color = palette.onSurfaceVariant, fontSize = 11.sp,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                }
            }
            val press = remember { MutableInteractionSource() }
            val label = if (!filtering) filter else if (cn) "结束筛选" else "Clear filter"
            Box(
                Modifier.size(34.dp).dimOnPress(press).clickable(
                    interactionSource = press, indication = null, enabled = filtering == active,
                    role = Role.Button, onClickLabel = label,
                ) { if (filtering) cancel() else actions.onSearchActiveChange(true) }
                    .testTag("desktop_directory_filter"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (filtering) Icons.Rounded.FilterListOff else Icons.Rounded.FilterList,
                    label, Modifier.size(18.dp), if (filtering) palette.primary else palette.onSurfaceVariant)
            }
            if (!filtering) Box(Modifier.width(34.dp)) { newChat() }
        }
    }
}
