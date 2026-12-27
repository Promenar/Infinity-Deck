package com.promenar.infinity.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.rememberNavController
import com.promenar.infinity.navigation.InfinityPageNavHost
import com.promenar.infinity.navigation.SettingsNavigator
import com.promenar.infinity.navigation.SettingsPaneEntriesSaver
import com.promenar.infinity.navigation.SettingsPaneEntry
import com.promenar.infinity.navigation.SettingsPaneRoots
import com.promenar.infinity.navigation.concreteRoute
import com.promenar.infinity.navigation.isPaneRootEntry
import com.promenar.infinity.navigation.trackSettingsPaneStack
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.common.LocalSettingsMasterSidebarCompact
import com.promenar.infinity.ui.common.ReportInfinityNoticeHorizontalClearance

/** 双列时触控端左列（设置目录）宽度。 */
internal val SettingsListPaneWidth = 320.dp

/** 双列时桌面端左列（紧凑设置目录）宽度：保留完整品牌粒子字标与头像的同时避免右侧过度留白。 */
internal val DesktopSettingsListPaneWidth = 272.dp

/** 去掉导航栏（80dp）后至少要有这么宽才分两列，右列不窄于约 380dp。 */
private const val SettingsTwoPaneMinBodyWidthDp = 700
private const val NavigationRailWidthDp = 80
private const val SettingsTwoPaneMinHeightDp = 480

/** 窗口足够宽（折叠屏内屏、平板或桌面宽窗）时设置页分两列；600–780dp 之间仍是单列整页。 */
internal fun settingsTwoPaneAvailable(widthDp: Int, heightDp: Int): Boolean =
    widthDp - NavigationRailWidthDp >= SettingsTwoPaneMinBodyWidthDp && heightDp >= SettingsTwoPaneMinHeightDp

/** 宽屏设置双栏切换左列根项时对右列 `paneNav` 的决策动作。 */
internal enum class SettingsPaneRootAction {
    /** 目标根页已是右列当前页，无需任何导航操作。 */
    NO_OP,
    /** 目标根页已在右列栈底且上方有子页，弹回该根页即可。 */
    POP_TO_ROOT,
    /** 右列当前栈底并非目标根页（含外部预写或保活切回场景），需整栈替换为目标根页。 */
    REPLACE_ROOT,
}

/**
 * 基于右列真实导航栈（而非外部可预写的 `state.settingsStack`）判定根路由切换动作：
 * 杜绝跨工作区深链切回保活设置页时误走空操作 `popBackStack` 导致右栏滞留旧页。
 */
internal fun resolveSettingsPaneRootAction(
    targetRoute: String,
    actualPaneRootRoute: String?,
    actualCurrentRoute: String?,
): SettingsPaneRootAction = when {
    actualPaneRootRoute != targetRoute -> SettingsPaneRootAction.REPLACE_ROOT
    actualCurrentRoute == targetRoute -> SettingsPaneRootAction.NO_OP
    else -> SettingsPaneRootAction.POP_TO_ROOT
}

/**
 * 宽屏设置页：左列为设置目录（当前根页面高亮），右列为所选设置页及其下层页面，层级在右列内推进与后退。
 * 右列层级记在 [state] 中，切换标签、窗口重建后按原层级恢复；打开终端、知识图谱等整页内容时经 [onNavigateToSecondary] 交给主导航。
 */
@Composable
internal fun SettingsTwoPane(
    state: MainTabsState,
    onNavigateToSecondary: (String) -> Unit,
    paneGraph: NavGraphBuilder.(SettingsNavigator) -> Unit,
    homeContent: @Composable (onNavigateToSecondary: (String) -> Unit, selectedRoute: String?) -> Unit,
) {
    val paneNav = rememberNavController()
    // 右列层级由栈顶变化推出；与右列导航一同跨配置变更保存，条目 id 在恢复后不变。
    var paneEntries by rememberSaveable(stateSaver = SettingsPaneEntriesSaver) { mutableStateOf(emptyList<SettingsPaneEntry>()) }
    val openOutside by rememberUpdatedState(onNavigateToSecondary)
    val navigator = remember(paneNav) {
        SettingsNavigator(paneNav, outside = { openOutside(it) }, paneRootId = { paneEntries.firstOrNull()?.id })
    }
    // 首次组合时的层级：根页面作为起点，其余在图建立后依次压入。
    val initialStack = remember { state.settingsStack.ifEmpty { listOf(state.settingsLastRoot) } }
    DisposableEffect(paneNav) {
        val listener = NavController.OnDestinationChangedListener { controller, _, _ ->
            val entry = controller.currentBackStackEntry ?: return@OnDestinationChangedListener
            val route = entry.concreteRoute() ?: return@OnDestinationChangedListener
            paneEntries = trackSettingsPaneStack(
                paneEntries,
                SettingsPaneEntry(entry.id, route),
                controller.previousBackStackEntry?.id,
            )
            state.settingsStack = paneEntries.map { it.route }
            state.settingsLastRoot = paneEntries.first().route
        }
        paneNav.addOnDestinationChangedListener(listener)
        // 重建后右列导航已恢复原层级时不再重复压入。
        if (paneNav.previousBackStackEntry == null) initialStack.drop(1).forEach { paneNav.navigate(it) }
        onDispose { paneNav.removeOnDestinationChangedListener(listener) }
    }
    val selectRoot: (String) -> Unit = { route ->
        val actualCurrentRoute = paneNav.currentBackStackEntry?.concreteRoute()
        val actualRootRoute = paneEntries.firstOrNull()?.route
            ?: actualCurrentRoute.takeIf { paneNav.previousBackStackEntry == null }
        when (resolveSettingsPaneRootAction(route, actualRootRoute, actualCurrentRoute)) {
            SettingsPaneRootAction.NO_OP -> {
                if (state.settingsStack.firstOrNull() != route) {
                    state.settingsStack = paneEntries.map { it.route }.ifEmpty { listOf(route) }
                    state.settingsLastRoot = route
                }
            }
            SettingsPaneRootAction.POP_TO_ROOT -> {
                // 若返回栈异常未命中目标根页，立即回落到整栈导航替换，避免右栏滞留旧页。
                if (!paneNav.popBackStack(route, inclusive = false)) {
                    paneNav.navigate(route) { popUpTo(paneNav.graph.id) { inclusive = true } }
                }
            }
            SettingsPaneRootAction.REPLACE_ROOT -> {
                paneNav.navigate(route) { popUpTo(paneNav.graph.id) { inclusive = true } }
            }
        }
    }
    val isPaneRoot: (NavBackStackEntry) -> Boolean = { entry -> isPaneRootEntry(paneEntries, entry.id) }
    val density = LocalDensity.current
    var detailStartOffset by remember { mutableStateOf<Dp?>(null) }
    ReportInfinityNoticeHorizontalClearance(
        startOffset = detailStartOffset,
        enabled = detailStartOffset != null,
    )

    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val listPaneWidth = if (isDesktop) DesktopSettingsListPaneWidth else SettingsListPaneWidth

    Row(modifier = Modifier.fillMaxSize().testTag(SettingsTwoPaneTags.ROOT)) {
        Box(
            modifier = Modifier
                .width(listPaneWidth)
                .fillMaxHeight()
                .then(
                    if (isDesktop) {
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f))
                    } else {
                        Modifier
                    },
                )
                .testTag(SettingsTwoPaneTags.LIST),
        ) {
            CompositionLocalProvider(LocalSettingsMasterSidebarCompact provides isDesktop) {
                homeContent(
                    { route ->
                        if (route in SettingsPaneRoots) selectRoot(route) else onNavigateToSecondary(route)
                    },
                    state.settingsStack.firstOrNull() ?: state.settingsLastRoot,
                )
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        // 右列内前进、后退用视差推入（以右列宽度为准并裁剪在右列内）；左列切换根页面时新页盖在旧页上叠化。
        InfinityPageNavHost(
            navController = paneNav,
            startDestination = initialStack.first(),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onGloballyPositioned { coordinates ->
                    if (coordinates.size.width > 0) {
                        val startX = coordinates.positionInRoot().x
                        if (startX >= 0f) {
                            detailStartOffset = with(density) { startX.toDp() }
                        }
                    }
                }
                .testTag(SettingsTwoPaneTags.DETAIL),
            isSameLevel = isPaneRoot,
        ) {
            paneGraph(navigator)
        }
    }
}

object SettingsTwoPaneTags {
    const val ROOT = "settings_two_pane"
    const val LIST = "settings_two_pane_list"
    const val DETAIL = "settings_two_pane_detail"
}
