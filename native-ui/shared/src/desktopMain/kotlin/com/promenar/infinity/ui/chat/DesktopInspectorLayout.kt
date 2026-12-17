package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled

private val tones @Composable get() = MaterialTheme.colorScheme

/** 通过共享面板条目建导航，终端继续交给原有 PTY 宿主。 */
internal class DesktopInspectorLayout(private val shortcuts: DesktopPanelShortcuts? = null) : InspectorLayout() {
    @Composable
    override fun BindPanelShortcuts(sessionId: String, entries: List<PanelHubEntry>, terminal: (() -> Unit)?) {
        shortcuts?.Bind(sessionId, entries, terminal)
    }


    @Composable
    override fun Header(page: ChatPage?, onCollapse: () -> Unit, status: (@Composable () -> Unit)?) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(page?.hubIcon ?: InspectorTerminalIcon, null, Modifier.size(18.dp), tint = tones.primary)
            Text(page?.inspectorTabLabel() ?: inspectorTerminalTabLabel(),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.weight(1f).padding(start = 3.dp)) {
                if (page == ChatPage.Run) status?.invoke()
            }
            TaskIconButton(Icons.Rounded.Close, inspectorWords("收起检视器", "Close inspector"), onCollapse, ChatInspectorTags.COLLAPSE)
        }
        Hairline()
    }

    @Composable
    override fun Navigation(entries: List<PanelHubEntry>, page: ChatPage?, select: (PanelHubEntry) -> Unit, terminal: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().background(tones.onSurface.copy(alpha = .028f)).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // “状态”和“产物”即使还没有内容也保留位置，避免在运行中挤走其他页签。
            entries.sortedBy { it.page.ordinal }.forEach { entry ->
                key(entry.page) {
                    NavItem(entry.page.inspectorTabLabel(), entry.page == page, entry.available,
                        ChatInspectorTags.tab(entry.page), { select(entry) }, entry.description()) { color ->
                        PanelHubIcon(entry, color)
                    }
                }
            }
            NavItem(inspectorTerminalTabLabel(), page == null, true, "chat_inspector_tab_terminal", terminal) { color ->
                Icon(InspectorTerminalIcon, null, Modifier.size(20.dp), tint = color)
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(
    label: String, active: Boolean, enabled: Boolean, tag: String, select: () -> Unit,
    description: String = label,
    icon: @Composable (Color) -> Unit,
) {
    val tint = if (active) tones.primary else tones.onSurfaceVariant
    val shape = RoundedCornerShape(12.dp)
    val fill by androidx.compose.animation.animateColorAsState(
        if (active) tones.primary.copy(alpha = .14f) else Color.Transparent,
        animationSpec = if (rememberAnimationsEnabled()) tween(165) else snap(), label = "deck_item",
    )
    Column(
        Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).background(fill)
            .alpha(if (enabled) 1f else .42f).infinityPointerHand(enabled)
            .semantics { selected = active; contentDescription = description }
            .clickable(enabled = enabled, role = Role.Tab, onClick = select)
            .testTag(tag).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        icon(tint)
        Text(label, color = tint, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable private fun Hairline() = HorizontalDivider(thickness = .5.dp, color = tones.onSurface.copy(alpha = .1f))
