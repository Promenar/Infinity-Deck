package com.promenar.infinity.ui.library

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_directory
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.IslandNavigationRail
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.ambientGlassInfiltration
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.hub.HubNavigationRailWidth
import com.promenar.infinity.ui.hub.HubSessionStripWidth
import com.promenar.infinity.ui.hub.HubStripWidth
import com.promenar.infinity.ui.runtime.LocalRuntimeEntry
import com.promenar.infinity.ui.runtime.RuntimeEntry
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.onSelectionIndicator
import com.promenar.infinity.ui.theme.selectionIndicator
import org.jetbrains.compose.resources.stringResource

/** 桌面主导航独立常驻。内屏合并栏复用主导航的起始安全区，图标仍占 40dp。 */
internal fun libraryExpandedInset(desktop: Boolean, railWidth: Dp): Dp =
    if (desktop) HubStripWidth else HubSessionStripWidth + (railWidth - HubNavigationRailWidth).coerceAtLeast(0.dp)

/** 相同图标与名称不代表相同来源，位置与快捷项均按稳定页面键定位。 */
internal class LibraryStripIndex(entries: List<LibraryNavEntry>) {
    val byKey = entries.associateBy { it.key }
    private val shortcuts = byKey.keys.filter {
        it == LibraryPageKeys.OVERVIEW || it == LibraryPageKeys.TRANSFERS || it == LibraryPageKeys.MEMORY
    }
    private val ordinals = buildMap<String, Int> {
        byKey.values.groupBy { it.icon }.values.forEach { group ->
            if (group.size > 1) group.forEachIndexed { i, entry -> put(entry.key, i + 1) }
        }
    }

    fun ordinal(entry: LibraryNavEntry): Int? = ordinals[entry.key]

    fun shortcutKeys(current: String): List<String> = listOf(current) + shortcuts.filterNot { it == current }

    fun selectedKey(stack: List<String>): String {
        // 概览也能直接推入具体目录。文档沿用最近来源，文件预览优先命中固定目录。
        for (key in stack.asReversed()) {
            if (key in byKey) return key
            val ref = (LibraryPageKeys.parse(key) as? LibraryPage.Browse)?.ref ?: continue
            val folder = LibraryPageKeys.browse(ref)
            if (folder in byKey) return folder
            val root = LibraryPageKeys.browse(FileRef(ref.locationId, "/"))
            if (root in byKey) return root
        }
        return LibraryPageKeys.OVERVIEW
    }
}

@Composable
internal fun LibraryMergedStrip(host: LibraryPageHost) {
    val groups = rememberLibraryNavGroups(host)
    val entries = remember(groups) { groups.flatMap { it.entries } }
    val index = remember(entries) { LibraryStripIndex(entries) }
    val nav = host.navigator
    val current = index.selectedKey(nav.stack)
    val enabled = LocalWorkspaceVisible.current && nav.expanded
    val motion = rememberAnimationsEnabled()
    var directoryOpen by remember(enabled) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(colors.background)
            .ambientGlassInfiltration(enabled = enabled)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .testTag(LibraryTags.STRIP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(7.dp))
        Box(Modifier.infinityMenuHost(directoryOpen)) {
            InfinityIconButton(
                Icons.Rounded.FolderOpen, stringResource(Res.string.library_directory),
                onClick = { directoryOpen = true },
                modifier = Modifier.size(HubSessionStripWidth).testTag(LibraryTags.DIRECTORY),
                enabled = enabled,
            )
            InfinityDropdownMenu(
                expanded = directoryOpen,
                onDismissRequest = { directoryOpen = false },
                minWidth = 230.dp,
                offset = DpOffset(5.dp, 0.dp),
            ) {
                groups.forEachIndexed { i, group ->
                    if (i > 0) HorizontalDivider()
                    group.entries.forEach { entry ->
                        InfinityMenuItem(
                            text = { Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(entry.icon, contentDescription = null) },
                            selected = entry.key == current,
                            modifier = Modifier.testTag(LibraryTags.navItem(entry.key)),
                            onClick = {
                                directoryOpen = false
                                if (entry.key == LibraryPageKeys.ASK) host.ask.onOpen()
                                else if (entry.key != current) nav.openRoot(entry.key)
                            },
                        )
                    }
                }
            }
        }
        // 先为主导航与运行入口留足高度，短屏只有资料快捷项可滚动。
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Crossfade(current, animationSpec = tween(if (motion) 145 else 0), label = "当前资料位置") { locationKey ->
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    index.shortcutKeys(locationKey).forEach { itemKey ->
                        val item = index.byKey[itemKey] ?: return@forEach
                        key(itemKey) {
                            val active = locationKey == itemKey
                            LibraryShortcut(item, active, enabled, index.ordinal(item)) {
                                if (active) directoryOpen = true else nav.openRoot(itemKey)
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.width(20.dp).padding(vertical = 7.dp), .65.dp, colors.outlineVariant)
        IslandNavigationRail(
            selectedTab = AppTab.LIBRARY,
            onTabSelected = { if (enabled) nav.selectWorkspace(it) },
            modifier = Modifier.padding(bottom = 8.dp).testTag(LibraryTags.WORKSPACES),
            compact = true,
        )
        if (LocalRuntimeEntry.current != null) {
            Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                RuntimeEntry(enabled = enabled)
            }
        }
    }
}

@Composable
private fun LibraryShortcut(
    item: LibraryNavEntry,
    active: Boolean,
    enabled: Boolean,
    ordinal: Int?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(13.dp))
            .background(if (active) colors.selectionIndicator(colors.background) else colors.background)
            .infinityPointerHand(enabled)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = item.title; selected = active }
            .testTag(LibraryTags.navItem(item.key)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(item.icon, null, Modifier.size(20.dp), if (active) colors.onSelectionIndicator else colors.onSurfaceVariant)
        if (ordinal != null) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(1.dp).size(14.dp).background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(ordinal.toString(), color = colors.onPrimary, fontSize = 9.sp, lineHeight = 10.sp, maxLines = 1, softWrap = false)
            }
        }
        item.statusDotColor?.let {
            Box(Modifier.align(Alignment.BottomEnd).padding(6.dp).size(6.dp).background(it, CircleShape))
        }
    }
}
